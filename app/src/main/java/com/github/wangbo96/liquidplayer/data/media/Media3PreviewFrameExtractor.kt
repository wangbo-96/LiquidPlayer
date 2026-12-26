package com.github.wangbo96.liquidplayer.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.media.Image
import android.media.MediaCodec
import android.media.MediaFormat
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.DataReader
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.MediaFormatUtil
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.extractor.DefaultExtractorInput
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.DiscardingTrackOutput
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.SeekMap
import androidx.media3.extractor.TrackOutput
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.util.concurrent.Semaphore

/**
 * 基于 Media3 解封装器 + 系统 `MediaCodec` 的兜底抽帧器。
 *
 * 使用场景：`nextlib-mediainfo` 预编译的 FFmpeg 动态库虽开启全部解封装器（可解析 `.avi` 等容器元数据），
 * 但仅编入 H.264 / HEVC / MPEG-2 / VP8 / VP9 等少数视频软解器，缺少 MPEG-4 part 2（Xvid / DivX）、
 * H.263、AV1 等解码器。本工具复用应用已引入的 `media3-extractor`（含 `AviExtractor`、`FlvExtractor`、
 * `MatroskaExtractor`、`TsExtractor` 等）与系统 `MediaCodec`（如 `c2.android.mpeg4.decoder`）直接解出预览帧，
 * 零新增依赖、零 EGL / Surface 开销。
 */
@OptIn(UnstableApi::class)
internal object Media3PreviewFrameExtractor {

    private const val TAG = "Media3FrameExtractor"
    private const val MAX_CONCURRENT_CODEC_JOBS = 2
    private const val MAX_HEADER_READ_STEPS = 200
    private const val MAX_SAMPLES_PER_ATTEMPT = 45
    private const val MAX_CLOSEST_SAMPLES_PER_ATTEMPT = 90
    private const val MAX_DECODE_STEPS = 160
    private const val MAX_CLOSEST_DECODE_STEPS = 240
    private const val MAX_ATTEMPT_DURATION_MS = 2_500L
    private const val MAX_CLOSEST_ATTEMPT_DURATION_MS = 3_000L
    private const val CLOSEST_TOLERANCE_US = 80_000L
    private const val INPUT_TIMEOUT_US = 5_000L
    private const val OUTPUT_TIMEOUT_US = 10_000L

    private val codecSemaphore = Semaphore(MAX_CONCURRENT_CODEC_JOBS, true)

    private data class EncodedSample(
        val data: ByteArray,
        val timeUs: Long,
        val flags: Int,
    )

    /**
     * 按智能预览时间点（12%，暗帧自动跳 28%/45%，失败兜底 0ms）抽取缩放后的封面帧。
     * 传入 [dataSourceFactory] 时可直接从自定义协议（如 `liquidvault://` 密文流）内存解码，绝不落地临时明文文件。
     */
    fun extractBestPreviewFrame(
        context: Context,
        uri: Uri,
        filePath: String = "",
        maxDimensionPx: Int = 512,
        initialDurationMs: Long = 0L,
        dataSourceFactory: DataSource.Factory? = null,
    ): ExtractedPreviewFrame {
        return extractFrameInternal(
            context = context,
            uri = uri,
            filePath = filePath,
            maxDimensionPx = maxDimensionPx,
            initialDurationMs = initialDurationMs,
            targetPositionMs = null,
            preferClosest = false,
            dataSourceFactory = dataSourceFactory,
        )
    }

    /**
     * 按用户指定时间点 [positionMs] 抽取单帧（不做暗帧跳过）；
     * [preferClosest] 为 true 时在关键帧后继续解码至目标时间戳附近以提升保存封面的精确度。
     */
    fun extractFrameAtPosition(
        context: Context,
        uri: Uri,
        positionMs: Long,
        filePath: String = "",
        maxDimensionPx: Int = 640,
        initialDurationMs: Long = 0L,
        preferClosest: Boolean = false,
        dataSourceFactory: DataSource.Factory? = null,
    ): ExtractedPreviewFrame {
        return extractFrameInternal(
            context = context,
            uri = uri,
            filePath = filePath,
            maxDimensionPx = maxDimensionPx,
            initialDurationMs = initialDurationMs,
            targetPositionMs = positionMs.coerceAtLeast(0L),
            preferClosest = preferClosest,
            dataSourceFactory = dataSourceFactory,
        )
    }

    private fun extractFrameInternal(
        context: Context,
        uri: Uri,
        filePath: String,
        maxDimensionPx: Int,
        initialDurationMs: Long,
        targetPositionMs: Long?,
        preferClosest: Boolean,
        dataSourceFactory: DataSource.Factory?,
    ): ExtractedPreviewFrame {
        codecSemaphore.acquire()
        var dataSource: DataSource? = null
        var extractor: Extractor? = null
        var codec: MediaCodec? = null
        var durationMs = initialDurationMs.coerceAtLeast(0L)
        var width = 0
        var height = 0

        try {
            val targetUri = if (dataSourceFactory != null) {
                uri
            } else {
                VideoMediaInspector.resolveReadableVideoFile(context, uri, filePath)
                    ?.let(Uri::fromFile)
                    ?: uri
            }
            val ds = (dataSourceFactory ?: DefaultDataSource.Factory(context.applicationContext)).createDataSource()
            dataSource = ds

            val (openedLength, firstInput) = openInput(ds, targetUri, 0L)
            var currentInput = firstInput

            val matched = findMatchingExtractor(ds, targetUri, currentInput, openedLength)
                ?: return ExtractedPreviewFrame(durationMs = durationMs)
            extractor = matched.first
            currentInput = matched.second

            val trackCollector = SingleVideoTrackOutput()
            val extractorOutput = object : ExtractorOutput {
                override fun track(id: Int, type: Int): TrackOutput {
                    if (type == C.TRACK_TYPE_VIDEO && trackCollector.claimedTrackId == C.INDEX_UNSET) {
                        trackCollector.claimedTrackId = id
                        return trackCollector
                    }
                    return DiscardingTrackOutput()
                }

                override fun endTracks() {
                    trackCollector.tracksEnded = true
                }

                override fun seekMap(seekMap: SeekMap) {
                    trackCollector.seekMap = seekMap
                }
            }

            extractor.init(extractorOutput)

            // 读取容器头，直到拿到视频轨 Format 与 SeekMap
            val positionHolder = PositionHolder()
            var headerSteps = 0
            while (headerSteps < MAX_HEADER_READ_STEPS &&
                (!trackCollector.tracksEnded || trackCollector.seekMap == null || trackCollector.videoFormat == null)
            ) {
                headerSteps++
                positionHolder.position = 0L
                val readResult = extractor.read(currentInput, positionHolder)
                if (readResult == Extractor.RESULT_SEEK) {
                    currentInput = openInput(ds, targetUri, positionHolder.position).second
                } else if (readResult == Extractor.RESULT_END_OF_INPUT) {
                    break
                }
            }

            val videoFormat = trackCollector.videoFormat
                ?: return ExtractedPreviewFrame(durationMs = durationMs)
            val mime = videoFormat.sampleMimeType
                ?: return ExtractedPreviewFrame(durationMs = durationMs)

            val seekMap = trackCollector.seekMap
            if (seekMap != null && seekMap.durationUs != C.TIME_UNSET && seekMap.durationUs > 0L) {
                durationMs = seekMap.durationUs / 1_000L
            }

            val rotationDegrees = ((videoFormat.rotationDegrees % 360) + 360) % 360
            val rawW = videoFormat.width.coerceAtLeast(0)
            val rawH = videoFormat.height.coerceAtLeast(0)
            if (rotationDegrees == 90 || rotationDegrees == 270) {
                width = rawH
                height = rawW
            } else {
                width = rawW
                height = rawH
            }

            val mediaFormat = MediaFormatUtil.createMediaFormatFromFormat(videoFormat)
            codec = MediaCodec.createDecoderByType(mime).apply {
                configure(mediaFormat, null, null, 0)
                start()
            }

            val candidates = VideoMediaInspector.computePreviewFramePositionsMs(durationMs)
            val isSeekable = seekMap?.isSeekable == true
            var bestBitmap: Bitmap? = null
            var bestLuma = -1.0
            var bestStdDev = -1.0
            var bestIsDarkOrFlat = true
            var needsFlush = false
            var inputHolder = currentInput

            // 内部辅助：按指定时间点（毫秒）解出单帧预览图
            fun decodeSingleFrameAt(posMs: Long, targetTimeUs: Long?): Bitmap? {
                var inputEof = false
                var eosQueued = false
                var fedSamples = 0
                var steps = 0
                val maxSamples = if (targetTimeUs != null) MAX_CLOSEST_SAMPLES_PER_ATTEMPT else MAX_SAMPLES_PER_ATTEMPT
                val maxSteps = if (targetTimeUs != null) MAX_CLOSEST_DECODE_STEPS else MAX_DECODE_STEPS
                val maxDurationMs = if (targetTimeUs != null) MAX_CLOSEST_ATTEMPT_DURATION_MS else MAX_ATTEMPT_DURATION_MS
                val deadlineMs = SystemClock.elapsedRealtime() + maxDurationMs
                var lastDecoded: Bitmap? = null

                if (isSeekable) {
                    val seekTargetUs = posMs.coerceAtLeast(0L) * 1_000L
                    val seekPoint = seekMap!!.getSeekPoints(seekTargetUs).first
                    extractor.seek(seekPoint.position, seekPoint.timeUs)
                    inputHolder = openInput(ds, targetUri, seekPoint.position).second
                    trackCollector.clearBufferedSamples()
                }
                if (needsFlush) {
                    codec.flush()
                }
                needsFlush = true

                val bufferInfo = MediaCodec.BufferInfo()
                while (steps < maxSteps && SystemClock.elapsedRealtime() < deadlineMs) {
                    steps++
                    if (trackCollector.samples.isEmpty() && !inputEof && fedSamples < maxSamples) {
                        positionHolder.position = 0L
                        val readResult = extractor.read(inputHolder, positionHolder)
                        when (readResult) {
                            Extractor.RESULT_SEEK -> {
                                inputHolder = openInput(ds, targetUri, positionHolder.position).second
                            }
                            Extractor.RESULT_END_OF_INPUT -> {
                                inputEof = true
                            }
                            else -> Unit
                        }
                    }

                    if (trackCollector.samples.isNotEmpty() && fedSamples < maxSamples) {
                        val inIdx = codec.dequeueInputBuffer(INPUT_TIMEOUT_US)
                        if (inIdx >= 0) {
                            val sample = trackCollector.samples.removeFirst()
                            val inBuf = codec.getInputBuffer(inIdx)
                            if (inBuf != null && sample.data.size <= inBuf.capacity()) {
                                inBuf.clear()
                                inBuf.put(sample.data)
                                val codecFlags = if ((sample.flags and C.BUFFER_FLAG_KEY_FRAME) != 0) {
                                    MediaCodec.BUFFER_FLAG_KEY_FRAME
                                } else {
                                    0
                                }
                                codec.queueInputBuffer(inIdx, 0, sample.data.size, sample.timeUs, codecFlags)
                                fedSamples++
                            } else {
                                codec.queueInputBuffer(inIdx, 0, 0, 0L, 0)
                            }
                        }
                    } else if ((inputEof || fedSamples >= maxSamples) && !eosQueued) {
                        val inIdx = codec.dequeueInputBuffer(INPUT_TIMEOUT_US)
                        if (inIdx >= 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            eosQueued = true
                        }
                    }

                    val outIdx = codec.dequeueOutputBuffer(bufferInfo, OUTPUT_TIMEOUT_US)
                    if (outIdx >= 0) {
                        val isEos = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                        var decoded: Bitmap? = null
                        if (bufferInfo.size > 0) {
                            val image = runCatching { codec.getOutputImage(outIdx) }.getOrNull()
                            if (image != null) {
                                decoded = try {
                                    imageToScaledBitmap(image, maxDimensionPx, rotationDegrees)
                                } finally {
                                    runCatching { image.close() }
                                }
                            } else {
                                val outBuf = codec.getOutputBuffer(outIdx)
                                if (outBuf != null) {
                                    decoded = byteBufferToScaledBitmap(
                                        buffer = outBuf,
                                        bufferInfo = bufferInfo,
                                        outputFormat = codec.outputFormat,
                                        maxDimensionPx = maxDimensionPx,
                                        rotationDegrees = rotationDegrees,
                                    )
                                }
                            }
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if (decoded != null) {
                            if (targetTimeUs == null || bufferInfo.presentationTimeUs >= targetTimeUs - CLOSEST_TOLERANCE_US) {
                                lastDecoded?.takeIf { it !== decoded }?.recycle()
                                return decoded
                            }
                            // 尚未达到目标时间点，保留最新解码帧继续向后推进
                            lastDecoded?.takeIf { it !== decoded }?.recycle()
                            lastDecoded = decoded
                        }
                        if (isEos) {
                            return lastDecoded
                        }
                    }
                }
                return lastDecoded
            }

            // 手动指定时间点模式：不做暗帧跳过，直接按目标位置抽帧
            if (targetPositionMs != null) {
                val safePosMs = VideoMediaInspector.clampCoverPositionMs(targetPositionMs, durationMs)
                val seekTargetUs = if (preferClosest && isSeekable && safePosMs > 0L) {
                    safePosMs * 1_000L
                } else {
                    null
                }
                val frame = decodeSingleFrameAt(safePosMs, seekTargetUs)
                    ?: if (isSeekable && safePosMs > 0L) decodeSingleFrameAt(0L, null) else null
                if (frame != null) {
                    val (meanLuma, stdDev) = VideoMediaInspector.measureBitmapLuma(frame)
                    return ExtractedPreviewFrame(
                        bitmap = frame,
                        durationMs = durationMs,
                        width = width,
                        height = height,
                        isDarkOrFlat = VideoMediaInspector.isDarkOrFlatLuma(meanLuma, stdDev),
                        lumaMean = meanLuma,
                        lumaStdDev = stdDev,
                    )
                }
                return ExtractedPreviewFrame(
                    durationMs = durationMs,
                    width = width,
                    height = height,
                )
            }

            // 不可寻址流只顺序解一次，避免无效重复 seek
            val effectiveCandidates = if (isSeekable) candidates else listOf(0L)
            for (posMs in effectiveCandidates) {
                val frame = decodeSingleFrameAt(posMs, null) ?: continue
                val (meanLuma, stdDev) = VideoMediaInspector.measureBitmapLuma(frame)
                if (!VideoMediaInspector.isDarkOrFlatLuma(meanLuma, stdDev)) {
                    if (bestBitmap != null && bestBitmap !== frame) {
                        bestBitmap.recycle()
                    }
                    return ExtractedPreviewFrame(
                        bitmap = frame,
                        durationMs = durationMs,
                        width = width,
                        height = height,
                        isDarkOrFlat = false,
                        lumaMean = meanLuma,
                        lumaStdDev = stdDev,
                    )
                }
                if (bestBitmap == null || stdDev > bestStdDev || (stdDev == bestStdDev && meanLuma > bestLuma)) {
                    bestBitmap?.recycle()
                    bestBitmap = frame
                    bestLuma = meanLuma
                    bestStdDev = stdDev
                    bestIsDarkOrFlat = true
                } else if (frame !== bestBitmap) {
                    frame.recycle()
                }
            }

            // 若全部候选时间点均未取到帧且容器可寻址，最后回退尝试 0ms 开头帧
            if (bestBitmap == null && isSeekable && 0L !in effectiveCandidates) {
                val zeroFrame = decodeSingleFrameAt(0L, null)
                if (zeroFrame != null) {
                    val (meanLuma, stdDev) = VideoMediaInspector.measureBitmapLuma(zeroFrame)
                    bestBitmap = zeroFrame
                    bestLuma = meanLuma
                    bestStdDev = stdDev
                    bestIsDarkOrFlat = VideoMediaInspector.isDarkOrFlatLuma(meanLuma, stdDev)
                }
            }

            return ExtractedPreviewFrame(
                bitmap = bestBitmap,
                durationMs = durationMs,
                width = width,
                height = height,
                isDarkOrFlat = bestIsDarkOrFlat,
                lumaMean = bestLuma.coerceAtLeast(0.0),
                lumaStdDev = bestStdDev.coerceAtLeast(0.0),
            )
        } catch (t: Throwable) {
            Log.w(
                TAG,
                "Media3 fallback extraction failed: scheme=${uri.scheme}, err=${t.javaClass.simpleName}: ${t.message}",
            )
            return ExtractedPreviewFrame(
                durationMs = durationMs,
                width = width,
                height = height,
            )
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor?.release() }
            runCatching { dataSource?.close() }
            codecSemaphore.release()
        }
    }

    private fun openInput(
        dataSource: DataSource,
        uri: Uri,
        position: Long,
    ): Pair<Long, ExtractorInput> {
        runCatching { dataSource.close() }
        val length = dataSource.open(DataSpec(uri, position, C.LENGTH_UNSET.toLong()))
        return length to DefaultExtractorInput(dataSource, position, length)
    }

    private fun findMatchingExtractor(
        dataSource: DataSource,
        uri: Uri,
        initialInput: ExtractorInput,
        length: Long,
    ): Pair<Extractor, ExtractorInput>? {
        val candidates = DefaultExtractorsFactory().createExtractors(uri, emptyMap())
        var input = initialInput
        for (candidate in candidates) {
            val matched = try {
                candidate.sniff(input)
            } catch (_: EOFException) {
                false
            } catch (_: Throwable) {
                false
            }
            if (matched) {
                // sniff 仅推进 peek 指针；重建从 0 开始的干净输入以便 read 从文件头完整解析
                val cleanInput = if (input.position != 0L) {
                    openInput(dataSource, uri, 0L).second
                } else {
                    input.resetPeekPosition()
                    input
                }
                return candidate to cleanInput
            }
            if (input.position != 0L || (length != C.LENGTH_UNSET.toLong() && input.peekPosition >= length)) {
                input = openInput(dataSource, uri, 0L).second
            } else {
                input.resetPeekPosition()
            }
        }
        return null
    }

    private class SingleVideoTrackOutput : TrackOutput {
        var claimedTrackId: Int = C.INDEX_UNSET
        var tracksEnded: Boolean = false
        var seekMap: SeekMap? = null
        var videoFormat: Format? = null
        val samples: ArrayDeque<EncodedSample> = ArrayDeque()

        private val pendingBytes = ByteArrayOutputStream()
        private val scratch = ByteArray(16 * 1024)

        fun clearBufferedSamples() {
            samples.clear()
            pendingBytes.reset()
        }

        override fun format(format: Format) {
            if (videoFormat == null && MimeTypes.isVideo(format.sampleMimeType)) {
                videoFormat = format
            }
        }

        override fun sampleData(
            input: DataReader,
            length: Int,
            allowEndOfInput: Boolean,
            sampleDataPart: Int,
        ): Int {
            val toRead = minOf(length, scratch.size)
            val bytesRead = input.read(scratch, 0, toRead)
            if (bytesRead == C.RESULT_END_OF_INPUT) {
                if (allowEndOfInput) {
                    return C.RESULT_END_OF_INPUT
                }
                throw EOFException()
            }
            if (sampleDataPart == TrackOutput.SAMPLE_DATA_PART_MAIN && bytesRead > 0) {
                pendingBytes.write(scratch, 0, bytesRead)
            }
            return bytesRead
        }

        override fun sampleData(
            data: ParsableByteArray,
            length: Int,
            sampleDataPart: Int,
        ) {
            if (sampleDataPart != TrackOutput.SAMPLE_DATA_PART_MAIN) {
                data.skipBytes(length)
                return
            }
            var remaining = length
            while (remaining > 0) {
                val chunk = minOf(remaining, scratch.size)
                data.readBytes(scratch, 0, chunk)
                pendingBytes.write(scratch, 0, chunk)
                remaining -= chunk
            }
        }

        override fun sampleMetadata(
            timeUs: Long,
            flags: Int,
            size: Int,
            offset: Int,
            cryptoData: TrackOutput.CryptoData?,
        ) {
            val allBytes = pendingBytes.toByteArray()
            pendingBytes.reset()
            val end = (allBytes.size - offset).coerceIn(0, allBytes.size)
            val start = (end - size).coerceIn(0, end)
            if (offset > 0 && end < allBytes.size) {
                pendingBytes.write(allBytes, end, allBytes.size - end)
            }
            if (end > start) {
                val sampleBytes = allBytes.copyOfRange(start, end)
                samples.addLast(EncodedSample(sampleBytes, timeUs, flags))
            }
        }
    }

    /**
     * 计算保持宽高比且最长边不超过 [maxDimensionPx] 的输出尺寸。
     */
    internal fun computeTargetSize(srcWidth: Int, srcHeight: Int, maxDimensionPx: Int): Pair<Int, Int> {
        if (srcWidth <= 0 || srcHeight <= 0) {
            return 0 to 0
        }
        if (maxDimensionPx <= 0 || maxOf(srcWidth, srcHeight) <= maxDimensionPx) {
            return srcWidth to srcHeight
        }
        val ratio = maxDimensionPx.toFloat() / maxOf(srcWidth, srcHeight).toFloat()
        val dstW = (srcWidth * ratio).toInt().coerceAtLeast(1)
        val dstH = (srcHeight * ratio).toInt().coerceAtLeast(1)
        return dstW to dstH
    }

    /**
     * 将单帧 YUV420 平面像素按 BT.601 限幅公式直接降采样转换为 ARGB_8888 数组。
     */
    internal fun yuv420ToScaledArgb(
        yBytes: ByteArray,
        uBytes: ByteArray,
        vBytes: ByteArray,
        yRowStride: Int,
        yPixelStride: Int,
        uvRowStride: Int,
        uvPixelStride: Int,
        cropLeft: Int,
        cropTop: Int,
        cropWidth: Int,
        cropHeight: Int,
        dstWidth: Int,
        dstHeight: Int,
    ): IntArray {
        val pixels = IntArray(dstWidth * dstHeight)
        for (dstY in 0 until dstHeight) {
            val srcY = cropTop + (dstY.toLong() * cropHeight / dstHeight).toInt().coerceIn(0, cropHeight - 1)
            val yRowOffset = srcY * yRowStride
            val uvRowOffset = (srcY shr 1) * uvRowStride
            val dstRowOffset = dstY * dstWidth

            for (dstX in 0 until dstWidth) {
                val srcX = cropLeft + (dstX.toLong() * cropWidth / dstWidth).toInt().coerceIn(0, cropWidth - 1)
                val yIdx = yRowOffset + srcX * yPixelStride
                val uvIdx = uvRowOffset + (srcX shr 1) * uvPixelStride

                val y = if (yIdx in yBytes.indices) yBytes[yIdx].toInt() and 0xFF else 16
                val u = if (uvIdx in uBytes.indices) uBytes[uvIdx].toInt() and 0xFF else 128
                val v = if (uvIdx in vBytes.indices) vBytes[uvIdx].toInt() and 0xFF else 128

                val c = (y - 16).coerceAtLeast(0)
                val d = u - 128
                val e = v - 128

                val r = ((298 * c + 409 * e + 128) shr 8).coerceIn(0, 255)
                val g = ((298 * c - 100 * d - 208 * e + 128) shr 8).coerceIn(0, 255)
                val b = ((298 * c + 516 * d + 128) shr 8).coerceIn(0, 255)
                pixels[dstRowOffset + dstX] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        return pixels
    }

    private fun imageToScaledBitmap(
        image: Image,
        maxDimensionPx: Int,
        rotationDegrees: Int,
    ): Bitmap? {
        val crop = image.cropRect
        val cropW = crop.width().coerceAtLeast(0)
        val cropH = crop.height().coerceAtLeast(0)
        if (cropW <= 0 || cropH <= 0 || image.planes.size < 3) {
            return null
        }
        val (dstW, dstH) = computeTargetSize(cropW, cropH, maxDimensionPx)
        if (dstW <= 0 || dstH <= 0) {
            return null
        }

        val yPlane = image.planes[0]
        val uPlane = image.planes[1]
        val vPlane = image.planes[2]

        val yBytes = ByteArray(yPlane.buffer.remaining()).also { yPlane.buffer.duplicate().get(it) }
        val uBytes = ByteArray(uPlane.buffer.remaining()).also { uPlane.buffer.duplicate().get(it) }
        val vBytes = ByteArray(vPlane.buffer.remaining()).also { vPlane.buffer.duplicate().get(it) }

        val argb = yuv420ToScaledArgb(
            yBytes = yBytes,
            uBytes = uBytes,
            vBytes = vBytes,
            yRowStride = yPlane.rowStride,
            yPixelStride = yPlane.pixelStride,
            uvRowStride = uPlane.rowStride,
            uvPixelStride = uPlane.pixelStride,
            cropLeft = crop.left,
            cropTop = crop.top,
            cropWidth = cropW,
            cropHeight = cropH,
            dstWidth = dstW,
            dstHeight = dstH,
        )
        return finalizeBitmap(argb, dstW, dstH, rotationDegrees)
    }

    private fun byteBufferToScaledBitmap(
        buffer: java.nio.ByteBuffer,
        bufferInfo: MediaCodec.BufferInfo,
        outputFormat: MediaFormat,
        maxDimensionPx: Int,
        rotationDegrees: Int,
    ): Bitmap? {
        val width = outputFormat.getIntegerOrDefault(MediaFormat.KEY_WIDTH, 0)
        val height = outputFormat.getIntegerOrDefault(MediaFormat.KEY_HEIGHT, 0)
        if (width <= 0 || height <= 0) {
            return null
        }
        val stride = outputFormat.getIntegerOrDefault(MediaFormat.KEY_STRIDE, width).coerceAtLeast(width)
        val sliceHeight = outputFormat.getIntegerOrDefault(MediaFormat.KEY_SLICE_HEIGHT, height).coerceAtLeast(height)
        val cropLeft = outputFormat.getIntegerOrDefault("crop-left", 0).coerceIn(0, width - 1)
        val cropTop = outputFormat.getIntegerOrDefault("crop-top", 0).coerceIn(0, height - 1)
        val cropRight = outputFormat.getIntegerOrDefault("crop-right", width - 1).coerceIn(cropLeft, width - 1)
        val cropBottom = outputFormat.getIntegerOrDefault("crop-bottom", height - 1).coerceIn(cropTop, height - 1)
        val cropW = cropRight - cropLeft + 1
        val cropH = cropBottom - cropTop + 1

        val (dstW, dstH) = computeTargetSize(cropW, cropH, maxDimensionPx)
        if (dstW <= 0 || dstH <= 0) {
            return null
        }

        val dup = buffer.duplicate()
        dup.position(bufferInfo.offset)
        dup.limit((bufferInfo.offset + bufferInfo.size).coerceAtMost(dup.capacity()))
        val raw = ByteArray(dup.remaining())
        dup.get(raw)

        val ySize = stride * sliceHeight
        val colorFormat = outputFormat.getIntegerOrDefault(MediaFormat.KEY_COLOR_FORMAT, 0)
        val isSemiPlanar = colorFormat == 21 || colorFormat == 39 // NV12 / QCOM packed semi-planar
        val uvPlaneSize = (stride / 2) * (sliceHeight / 2)
        if (raw.size < ySize + uvPlaneSize) {
            return null
        }

        val argb = if (isSemiPlanar) {
            val uSlice = raw.copyOfRange(ySize, raw.size)
            val vSlice = raw.copyOfRange((ySize + 1).coerceAtMost(raw.size), raw.size)
            yuv420ToScaledArgb(
                yBytes = raw,
                uBytes = uSlice,
                vBytes = vSlice,
                yRowStride = stride,
                yPixelStride = 1,
                uvRowStride = stride,
                uvPixelStride = 2,
                cropLeft = cropLeft,
                cropTop = cropTop,
                cropWidth = cropW,
                cropHeight = cropH,
                dstWidth = dstW,
                dstHeight = dstH,
            )
        } else {
            val uSlice = raw.copyOfRange(ySize, (ySize + uvPlaneSize).coerceAtMost(raw.size))
            val vStart = (ySize + uvPlaneSize).coerceAtMost(raw.size)
            val vSlice = raw.copyOfRange(vStart, (vStart + uvPlaneSize).coerceAtMost(raw.size))
            yuv420ToScaledArgb(
                yBytes = raw,
                uBytes = uSlice,
                vBytes = vSlice,
                yRowStride = stride,
                yPixelStride = 1,
                uvRowStride = stride / 2,
                uvPixelStride = 1,
                cropLeft = cropLeft,
                cropTop = cropTop,
                cropWidth = cropW,
                cropHeight = cropH,
                dstWidth = dstW,
                dstHeight = dstH,
            )
        }
        return finalizeBitmap(argb, dstW, dstH, rotationDegrees)
    }

    private fun finalizeBitmap(
        argb: IntArray,
        dstW: Int,
        dstH: Int,
        rotationDegrees: Int,
    ): Bitmap {
        val base = Bitmap.createBitmap(argb, dstW, dstH, Bitmap.Config.ARGB_8888)
        if (rotationDegrees == 0) {
            return base
        }
        val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
        val rotated = Bitmap.createBitmap(base, 0, 0, dstW, dstH, matrix, true)
        if (rotated !== base) {
            base.recycle()
        }
        return rotated
    }

    private fun MediaFormat.getIntegerOrDefault(key: String, defaultValue: Int): Int {
        return if (containsKey(key)) {
            runCatching { getInteger(key) }.getOrDefault(defaultValue)
        } else {
            defaultValue
        }
    }
}
