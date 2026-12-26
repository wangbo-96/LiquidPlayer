package com.github.wangbo96.liquidplayer.data.media

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.system.Os
import android.system.OsConstants
import android.util.Log
import io.github.anilbeesetti.nextlib.mediainfo.MediaInfo
import io.github.anilbeesetti.nextlib.mediainfo.MediaInfoBuilder
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.Semaphore
import kotlin.math.sqrt

/**
 * 通过 FFmpeg（`nextlib-mediainfo`）解析出的视频元数据。
 */
data class FfmpegVideoMetadata(
    val durationMs: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val videoCodec: String = "",
    val audioCodec: String = "",
    val bitrateBps: Long = 0L,
    val frameRate: Float = 0f,
    val audioSampleRateHz: Int = 0,
    val audioChannelCount: Int = 0,
)

/**
 * 智能预览封面抽帧结果（顺便带回解析到的时长与分辨率，避免重复打开文件）。
 */
data class ExtractedPreviewFrame(
    val bitmap: Bitmap? = null,
    val durationMs: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val usedFfmpeg: Boolean = false,
    val isDarkOrFlat: Boolean = false,
    val lumaMean: Double = 0.0,
    val lumaStdDev: Double = 0.0,
)

/**
 * 视频元数据与智能预览封面提取工具：
 * - 按时长百分比（默认 12%，限制在 1.5s~60s）避开第 0 帧与片头黑屏；
 * - 对候选帧执行轻量亮度/方差检测，遇到纯黑或暗淡淡入帧自动往后跳至 28%/45% 重试；
 * - 优先走系统 `MediaMetadataRetriever`，失败时自动回退至 `nextlib-mediainfo`（FFmpeg），
 *   彻底解决 `.avi`、`.rmvb`、`.flv`、`.wmv` 等老/特殊容器无信息、无封面的问题。
 */
object VideoMediaInspector {

    private const val TAG = "VideoMediaInspector"
    private const val PRIMARY_PREVIEW_RATIO = 0.12
    private const val SECOND_PREVIEW_RATIO = 0.28
    private const val THIRD_PREVIEW_RATIO = 0.45
    private const val MIN_PRIMARY_MS = 1_500L
    private const val MAX_PRIMARY_MS = 60_000L
    private const val SHORT_VIDEO_THRESHOLD_MS = 2_000L
    private const val DARK_LUMA_THRESHOLD = 24.0
    private const val FLAT_LUMA_THRESHOLD = 45.0
    private const val FLAT_STDDEV_THRESHOLD = 10.0
    private const val SOLID_STDDEV_THRESHOLD = 6.0
    private const val SAMPLE_GRID_SIZE = 12
    private const val MAX_CONCURRENT_FFMPEG_JOBS = 2
    private const val HEX_CHARS = "0123456789abcdef"

    private val ffmpegSemaphore = Semaphore(MAX_CONCURRENT_FFMPEG_JOBS, true)

    /**
     * 将手动选帧的时间点钳制在视频安全范围内（预留尾部 120ms，避免末尾越界导致黑帧或空帧）。
     */
    fun clampCoverPositionMs(positionMs: Long, durationMs: Long): Long {
        val safePos = positionMs.coerceAtLeast(0L)
        if (durationMs <= 0L) {
            return safePos
        }
        val safeMax = if (durationMs > 240L) durationMs - 120L else durationMs
        return safePos.coerceIn(0L, safeMax)
    }

    /**
     * 根据任意 `mediaKey` 生成稳定的自定义封面文件名（SHA-256 前 32 位十六进制 + `.jpg`），
     * 避免路径分隔符或特殊字符引起的文件系统异常。
     */
    fun buildCustomCoverFileName(mediaKey: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(mediaKey.toByteArray(Charsets.UTF_8))
        val hex = buildString(32) {
            for (index in 0 until 16) {
                val v = digest[index].toInt() and 0xFF
                append(HEX_CHARS[v ushr 4])
                append(HEX_CHARS[v and 0x0F])
            }
        }
        return "$hex.jpg"
    }

    /**
     * 将封面 [Bitmap] 原子写入目标 JPEG 文件（先写 `.tmp` 并 `fsync`，再重命名覆盖），避免留下损坏图片。
     */
    fun saveBitmapAsJpegAtomically(
        bitmap: Bitmap,
        targetFile: File,
        quality: Int = 85,
    ): Boolean {
        val parent = targetFile.parentFile
        if (parent != null && !parent.exists()) {
            parent.mkdirs()
        }
        val tempFile = File(targetFile.parentFile, "${targetFile.name}.tmp")
        if (tempFile.exists()) {
            tempFile.delete()
        }
        return try {
            val compressed = FileOutputStream(tempFile).use { fos ->
                val ok = bitmap.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(50, 100), fos)
                fos.flush()
                runCatching { fos.fd.sync() }
                ok
            }
            if (!compressed || !tempFile.exists() || tempFile.length() <= 0L) {
                tempFile.delete()
                return false
            }
            if (targetFile.exists()) {
                targetFile.delete()
            }
            val renamed = tempFile.renameTo(targetFile)
            if (!renamed) {
                tempFile.delete()
            }
            renamed && targetFile.exists() && targetFile.length() > 0L
        } catch (_: Throwable) {
            tempFile.delete()
            false
        }
    }

    /**
     * 计算预览封面的候选抽帧时间戳（毫秒），避开第 0 帧并按顺序提供暗帧重试位置。
     */
    fun computePreviewFramePositionsMs(durationMs: Long): List<Long> {
        if (durationMs <= 0L) {
            return listOf(1_000L, 0L)
        }
        if (durationMs < SHORT_VIDEO_THRESHOLD_MS) {
            val shortPrimary = (durationMs / 3L).coerceAtLeast(0L)
            return listOf(shortPrimary, 0L).distinct()
        }
        val safeMax = (durationMs - 200L).coerceAtLeast(0L)
        val primary = (durationMs * PRIMARY_PREVIEW_RATIO).toLong()
            .coerceIn(MIN_PRIMARY_MS, MAX_PRIMARY_MS)
            .coerceAtMost(safeMax)
        val second = (durationMs * SECOND_PREVIEW_RATIO).toLong()
            .coerceIn(primary + 500L, safeMax)
        val third = (durationMs * THIRD_PREVIEW_RATIO).toLong()
            .coerceIn(second + 500L, safeMax)
        return listOf(primary, second, third).distinct()
    }

    /**
     * 将预览抽帧时间点（毫秒）转换为 `nextlib-mediainfo` 底层 `av_rescale_q` 所需的微秒时间戳。
     * 负值统一返回 `-1L`，交由 FFmpeg 自动选取视频流 1/3 位置。
     */
    fun toFfmpegFramePositionUs(positionMs: Long): Long {
        if (positionMs < 0L) {
            return -1L
        }
        return positionMs.coerceAtMost(Long.MAX_VALUE / 1_000L) * 1_000L
    }

    /**
     * 根据 BT.601 感知亮度平均值与标准差，判断一帧采样像素是否过于黑暗或接近纯色。
     */
    fun analyzeFrameLuma(argbPixels: IntArray): Pair<Double, Double> {
        if (argbPixels.isEmpty()) {
            return 0.0 to 0.0
        }
        var sum = 0.0
        val lumas = DoubleArray(argbPixels.size)
        for (i in argbPixels.indices) {
            val color = argbPixels[i]
            val r = (color ushr 16) and 0xFF
            val g = (color ushr 8) and 0xFF
            val b = color and 0xFF
            val luma = 0.299 * r + 0.587 * g + 0.114 * b
            lumas[i] = luma
            sum += luma
        }
        val mean = sum / argbPixels.size
        var varianceSum = 0.0
        for (luma in lumas) {
            val diff = luma - mean
            varianceSum += diff * diff
        }
        val stdDev = sqrt(varianceSum / argbPixels.size)
        return mean to stdDev
    }

    /**
     * 判断给定亮度统计是否属于“疑似黑屏/暗淡纯色/异常单色帧”（如硬件解码器输出的纯绿异常帧）。
     */
    fun isDarkOrFlatLuma(meanLuma: Double, stdDev: Double): Boolean {
        return meanLuma < DARK_LUMA_THRESHOLD ||
            stdDev < SOLID_STDDEV_THRESHOLD ||
            (meanLuma < FLAT_LUMA_THRESHOLD && stdDev < FLAT_STDDEV_THRESHOLD)
    }

    /**
     * 在两张候选兜底帧之间择优（优先保留画面信息更丰富、标准差更高的帧，其次比较亮度）。
     */
    private fun pickBetterFallback(
        current: ExtractedPreviewFrame?,
        candidate: ExtractedPreviewFrame,
    ): ExtractedPreviewFrame {
        if (current == null || current.bitmap == null) {
            return candidate
        }
        val currentBmp = current.bitmap
        val candidateBmp = candidate.bitmap ?: return current
        val preferCandidate = when {
            candidate.isDarkOrFlat != current.isDarkOrFlat -> !candidate.isDarkOrFlat
            candidate.lumaStdDev != current.lumaStdDev -> candidate.lumaStdDev > current.lumaStdDev
            else -> candidate.lumaMean > current.lumaMean
        }
        return if (preferCandidate) {
            if (currentBmp !== candidateBmp) currentBmp.recycle()
            candidate
        } else {
            if (candidateBmp !== currentBmp) candidateBmp.recycle()
            current
        }
    }

    /**
     * 从任意 [Bitmap] 上稀疏采样 12x12 网格计算感知亮度均值与标准差（微秒级开销）。
     */
    fun measureBitmapLuma(bitmap: Bitmap): Pair<Double, Double> {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return 0.0 to 0.0
        val cols = minOf(SAMPLE_GRID_SIZE, w)
        val rows = minOf(SAMPLE_GRID_SIZE, h)
        val pixels = IntArray(cols * rows)
        var idx = 0
        for (r in 0 until rows) {
            val y = ((r + 0.5) * h / rows).toInt().coerceIn(0, h - 1)
            for (c in 0 until cols) {
                val x = ((c + 0.5) * w / cols).toInt().coerceIn(0, w - 1)
                pixels[idx++] = bitmap.getPixel(x, y)
            }
        }
        return analyzeFrameLuma(pixels)
    }

    /**
     * 按最长边不超过 [maxDimension] 对 Bitmap 做等比缩小；若无需缩放则原样返回。
     */
    fun scaleBitmapDownIfNeeded(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (maxDimension <= 0 || (w <= maxDimension && h <= maxDimension)) {
            return bitmap
        }
        val ratio = maxDimension.toFloat() / maxOf(w, h).toFloat()
        val targetW = (w * ratio).toInt().coerceAtLeast(1)
        val targetH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    /**
     * 将 FFmpeg 返回的编码短名（如 `h264`, `mpeg4`, `ac3`）映射为友好展示名称。
     */
    fun formatFfmpegCodecName(rawCodec: String): String {
        val normalized = rawCodec.trim().lowercase(Locale.ROOT)
        if (normalized.isEmpty()) return ""
        return when (normalized) {
            "h264", "avc", "avc1" -> "H.264 (AVC)"
            "hevc", "h265", "hvc1", "hev1" -> "H.265 (HEVC)"
            "av1", "av01" -> "AV1"
            "vp9" -> "VP9"
            "vp8" -> "VP8"
            "mpeg4", "msmpeg4", "msmpeg4v1", "msmpeg4v2", "msmpeg4v3", "xvid", "divx" -> "MPEG-4"
            "mpeg2video", "mpeg2" -> "MPEG-2"
            "mpeg1video", "mpeg1" -> "MPEG-1"
            "wmv1", "wmv2", "wmv3", "vc1" -> "WMV / VC-1"
            "rv40", "rv30", "rv20", "rv10" -> "RealVideo"
            "flv1", "vp6f", "vp6" -> "FLV"
            "theora" -> "Theora"
            "aac", "aac_latm" -> "AAC"
            "ac3" -> "AC-3 (Dolby)"
            "eac3" -> "E-AC-3 (Dolby Digital+)"
            "opus" -> "Opus"
            "vorbis" -> "Vorbis"
            "flac" -> "FLAC"
            "mp3", "mp3float" -> "MP3"
            "mp2" -> "MP2"
            "dts", "dca" -> "DTS"
            "wmav1", "wmav2", "wmapro" -> "WMA"
            "cook" -> "RealAudio"
            else -> normalized.uppercase(Locale.ROOT)
        }
    }

    /**
     * 通过 FFmpeg（`nextlib-mediainfo`）打开视频并安全执行 [block]，确保 PFD 与 native 句柄零泄漏。
     *
     * 关键约束：`nextlib-mediainfo` 的 `from(pfd)` 底层使用 FFmpeg `pipe:<fd>` 协议，该协议强制标记为
     * 不可寻址（`is_streamed = 1` 且无 `url_seek`），会导致 `.avi` 等容器无法定位索引与关键帧而抽帧失败。
     * 因此优先使用本地可读路径（含 MediaStore `_data` 解析），其次使用可寻址的 `/proc/self/fd/<fd>`（FFmpeg `file:` 协议），
     * 仅在前两者均不可用时才回退至 `from(pfd)`。
     */
    private fun <T> withMediaInfo(
        context: Context,
        uri: Uri,
        filePath: String = "",
        block: (MediaInfo) -> T,
    ): T? {
        ffmpegSemaphore.acquire()
        var mediaInfo: MediaInfo? = null
        var openSource = "none"
        return try {
            val localFile = resolveReadableVideoFile(context, uri, filePath)
            if (localFile != null) {
                openSource = "file"
                mediaInfo = runCatching {
                    MediaInfoBuilder().from(localFile.absolutePath).build()
                }.getOrNull()
                if (mediaInfo != null) {
                    return block(mediaInfo!!)
                }
            }

            if (uri.scheme.equals("content", ignoreCase = true)) {
                context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    // 先尝试 /proc/self/fd/<fd> 走 FFmpeg file: 协议以保留完整 lseek64 寻址能力
                    openSource = "procfs"
                    mediaInfo = runCatching {
                        MediaInfoBuilder().from("/proc/self/fd/${pfd.fd}").build()
                    }.getOrNull()

                    if (mediaInfo == null) {
                        runCatching { Os.lseek(pfd.fileDescriptor, 0L, OsConstants.SEEK_SET) }
                        openSource = "pipe"
                        mediaInfo = runCatching {
                            MediaInfoBuilder().from(pfd).build()
                        }.getOrNull()
                    }

                    val ready = mediaInfo ?: run {
                        Log.w(
                            TAG,
                            "FFmpeg open failed: scheme=${uri.scheme}, ext=${extractSafeExtension(uri, filePath)}, source=$openSource",
                        )
                        return null
                    }
                    // 在 PFD 关闭前完成读取与 native 释放，防止任何底层描述符竞态
                    return try {
                        block(ready)
                    } finally {
                        runCatching { ready.release() }
                        mediaInfo = null
                    }
                }
            }

            Log.w(
                TAG,
                "FFmpeg open returned null: scheme=${uri.scheme}, ext=${extractSafeExtension(uri, filePath)}, source=$openSource",
            )
            null
        } catch (t: Throwable) {
            Log.w(
                TAG,
                "FFmpeg execution error: scheme=${uri.scheme}, ext=${extractSafeExtension(uri, filePath)}, source=$openSource, err=${t.javaClass.simpleName}: ${t.message}",
            )
            null
        } finally {
            runCatching { mediaInfo?.release() }
            ffmpegSemaphore.release()
        }
    }

    /**
     * 使用 FFmpeg（`nextlib-mediainfo`）提取完整视频元数据。
     */
    fun readFfmpegMetadata(
        context: Context,
        uri: Uri,
        filePath: String = "",
    ): FfmpegVideoMetadata? {
        return withMediaInfo(context, uri, filePath) { info ->
            val vStream = info.videoStream
            val aStream = info.audioStreams.firstOrNull()

            var width = vStream?.frameWidth?.coerceAtLeast(0) ?: 0
            var height = vStream?.frameHeight?.coerceAtLeast(0) ?: 0
            val rotation = ((vStream?.rotation ?: 0) % 360 + 360) % 360
            if (rotation == 90 || rotation == 270) {
                val tmp = width
                width = height
                height = tmp
            }

            val videoBitrate = vStream?.bitRate?.coerceAtLeast(0L) ?: 0L
            val audioBitrate = aStream?.bitRate?.coerceAtLeast(0L) ?: 0L
            val combinedBitrate = when {
                videoBitrate > 0L && audioBitrate > 0L -> videoBitrate + audioBitrate
                videoBitrate > 0L -> videoBitrate
                else -> audioBitrate
            }

            FfmpegVideoMetadata(
                durationMs = info.duration.coerceAtLeast(0L),
                width = width,
                height = height,
                videoCodec = formatFfmpegCodecName(vStream?.codecName.orEmpty()),
                audioCodec = formatFfmpegCodecName(aStream?.codecName.orEmpty()),
                bitrateBps = combinedBitrate,
                frameRate = (vStream?.frameRate ?: 0.0).toFloat().takeIf { it.isFinite() && it > 0f } ?: 0f,
                audioSampleRateHz = aStream?.sampleRate?.coerceAtLeast(0) ?: 0,
                audioChannelCount = aStream?.channels?.coerceAtLeast(0) ?: 0,
            )
        }
    }

    /**
     * 智能抽取最具预览效果的视频封面帧：
     * 1. 先用系统 `MediaMetadataRetriever` 在 12%（暗帧自动跳 28%/45%）处取帧；
     * 2. 若失败或未取到有效帧，自动回退至 FFmpeg（`nextlib-mediainfo`）按同样策略取帧。
     */
    fun extractBestPreviewFrame(
        context: Context,
        uri: Uri,
        filePath: String = "",
        maxDimensionPx: Int = 512,
        knownDurationMs: Long = 0L,
    ): ExtractedPreviewFrame {
        var durationMs = knownDurationMs.coerceAtLeast(0L)
        var width = 0
        var height = 0

        // 第一阶段：优先使用系统原生 MediaMetadataRetriever（速度快、硬件解码友好）
        val systemResult = tryExtractWithSystemRetriever(
            context = context,
            uri = uri,
            filePath = filePath,
            maxDimensionPx = maxDimensionPx,
            initialDurationMs = durationMs,
        )
        if (systemResult.durationMs > 0L) durationMs = systemResult.durationMs
        if (systemResult.width > 0) width = systemResult.width
        if (systemResult.height > 0) height = systemResult.height
        if (systemResult.bitmap != null && !systemResult.isDarkOrFlat) {
            return systemResult.copy(
                durationMs = durationMs,
                width = width,
                height = height,
                usedFfmpeg = false,
            )
        }
        // 系统原生返回纯黑/纯绿等单色异常帧时先暂存兜底，继续尝试 FFmpeg 与 Media3 纠正
        var fallback: ExtractedPreviewFrame? = if (systemResult.bitmap != null) {
            systemResult.copy(durationMs = durationMs, width = width, height = height, usedFfmpeg = false)
        } else {
            null
        }

        // 第二阶段：系统原生失败或仅产出异常单色帧（常见于 .avi / .rmvb / .flv 或部分硬件异常 .mp4），无缝回退 FFmpeg
        val ffmpegResult = tryExtractWithFfmpeg(
            context = context,
            uri = uri,
            filePath = filePath,
            maxDimensionPx = maxDimensionPx,
            initialDurationMs = durationMs,
        )
        if (ffmpegResult.durationMs > 0L) durationMs = ffmpegResult.durationMs
        if (ffmpegResult.width > 0) width = ffmpegResult.width
        if (ffmpegResult.height > 0) height = ffmpegResult.height
        if (ffmpegResult.bitmap != null && !ffmpegResult.isDarkOrFlat) {
            fallback?.bitmap?.takeIf { it !== ffmpegResult.bitmap }?.recycle()
            return ffmpegResult.copy(
                durationMs = durationMs,
                width = width,
                height = height,
                usedFfmpeg = true,
            )
        }
        if (ffmpegResult.bitmap != null) {
            fallback = pickBetterFallback(
                fallback,
                ffmpegResult.copy(durationMs = durationMs, width = width, height = height, usedFfmpeg = true),
            )
        }

        // 第三阶段：nextlib-mediainfo 缺少 MPEG-4 part 2 等视频解码器时，复用 Media3 解封装器 + 系统 MediaCodec 解帧
        val media3Result = Media3PreviewFrameExtractor.extractBestPreviewFrame(
            context = context,
            uri = uri,
            filePath = filePath,
            maxDimensionPx = maxDimensionPx,
            initialDurationMs = durationMs,
        )
        if (media3Result.durationMs > 0L) durationMs = media3Result.durationMs
        if (media3Result.width > 0) width = media3Result.width
        if (media3Result.height > 0) height = media3Result.height
        if (media3Result.bitmap != null && !media3Result.isDarkOrFlat) {
            fallback?.bitmap?.takeIf { it !== media3Result.bitmap }?.recycle()
            return media3Result.copy(
                durationMs = durationMs,
                width = width,
                height = height,
                usedFfmpeg = false,
            )
        }
        if (media3Result.bitmap != null) {
            fallback = pickBetterFallback(
                fallback,
                media3Result.copy(durationMs = durationMs, width = width, height = height, usedFfmpeg = false),
            )
        }

        return fallback?.copy(
            durationMs = durationMs,
            width = width,
            height = height,
        ) ?: ExtractedPreviewFrame(
            durationMs = durationMs,
            width = width,
            height = height,
        )
    }

    private fun tryExtractWithSystemRetriever(
        context: Context,
        uri: Uri,
        filePath: String,
        maxDimensionPx: Int,
        initialDurationMs: Long,
    ): ExtractedPreviewFrame {
        val retriever = MediaMetadataRetriever()
        var durationMs = initialDurationMs
        var width = 0
        var height = 0
        var bestBitmap: Bitmap? = null
        var bestLuma = -1.0
        var bestStdDev = -1.0
        var bestIsDarkOrFlat = true

        try {
            val localFile = resolveReadableLocalFile(uri, filePath)
            if (localFile != null) {
                retriever.setDataSource(localFile.absolutePath)
            } else {
                retriever.setDataSource(context, uri)
            }

            if (durationMs <= 0L) {
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
            }
            width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull()?.coerceAtLeast(0) ?: 0
            height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull()?.coerceAtLeast(0) ?: 0

            val candidatePositionsMs = computePreviewFramePositionsMs(durationMs)
            for (posMs in candidatePositionsMs) {
                val timeUs = posMs * 1_000L
                val raw = grabSystemFrame(retriever, timeUs, maxDimensionPx) ?: continue
                val normalized = normalizeExtractedBitmap(raw, maxDimensionPx)
                val (meanLuma, stdDev) = measureBitmapLuma(normalized)

                if (!isDarkOrFlatLuma(meanLuma, stdDev)) {
                    if (bestBitmap != null && bestBitmap !== normalized) {
                        bestBitmap.recycle()
                    }
                    return ExtractedPreviewFrame(
                        bitmap = normalized,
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
                    bestBitmap = normalized
                    bestLuma = meanLuma
                    bestStdDev = stdDev
                    bestIsDarkOrFlat = true
                } else if (normalized !== bestBitmap) {
                    normalized.recycle()
                }
            }

            // 若指定时间点均未取到帧，做一次不指定时间点的最终兜底
            if (bestBitmap == null) {
                val fallback = retriever.frameAtTime
                if (fallback != null) {
                    val normalized = normalizeExtractedBitmap(fallback, maxDimensionPx)
                    val (meanLuma, stdDev) = measureBitmapLuma(normalized)
                    bestBitmap = normalized
                    bestLuma = meanLuma
                    bestStdDev = stdDev
                    bestIsDarkOrFlat = isDarkOrFlatLuma(meanLuma, stdDev)
                }
            }
        } catch (_: Throwable) {
            // 系统原生解封装失败（常见于 .avi 等容器），交由 FFmpeg 回退
        } finally {
            runCatching { retriever.release() }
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
    }

    /**
     * 按用户手动指定的时间点 [positionMs] 抽取封面帧（不做暗帧跳过，保留用户选择的任意画面）：
     * - 当 [positionMs] `< 0L` 时自动复用 [extractBestPreviewFrame] 选择默认代表帧并解析时长；
     * - 依次尝试系统 `MediaMetadataRetriever` → FFmpeg（`nextlib-mediainfo`）→ `Media3PreviewFrameExtractor`。
     */
    fun extractFrameAtPosition(
        context: Context,
        uri: Uri,
        positionMs: Long,
        filePath: String = "",
        maxDimensionPx: Int = 640,
        knownDurationMs: Long = 0L,
        preferClosest: Boolean = false,
    ): ExtractedPreviewFrame {
        if (positionMs < 0L) {
            return extractBestPreviewFrame(
                context = context,
                uri = uri,
                filePath = filePath,
                maxDimensionPx = maxDimensionPx,
                knownDurationMs = knownDurationMs,
            )
        }

        val safePosMs = clampCoverPositionMs(positionMs, knownDurationMs)
        var durationMs = knownDurationMs.coerceAtLeast(0L)
        var width = 0
        var height = 0

        // 第一阶段：系统原生 MediaMetadataRetriever（拖动预览优先 CLOSEST_SYNC，保存时优先 CLOSEST）
        val systemResult = tryExtractSingleFrameWithSystemRetriever(
            context = context,
            uri = uri,
            filePath = filePath,
            positionMs = safePosMs,
            maxDimensionPx = maxDimensionPx,
            initialDurationMs = durationMs,
            preferClosest = preferClosest,
        )
        if (systemResult.durationMs > 0L) durationMs = systemResult.durationMs
        if (systemResult.width > 0) width = systemResult.width
        if (systemResult.height > 0) height = systemResult.height
        if (systemResult.bitmap != null) {
            return systemResult.copy(
                durationMs = durationMs,
                width = width,
                height = height,
                usedFfmpeg = false,
            )
        }

        // 第二阶段：回退至 FFmpeg（nextlib-mediainfo）按微秒定位抽帧
        val ffmpegResult = tryExtractSingleFrameWithFfmpeg(
            context = context,
            uri = uri,
            filePath = filePath,
            positionMs = clampCoverPositionMs(positionMs, durationMs),
            maxDimensionPx = maxDimensionPx,
            initialDurationMs = durationMs,
        )
        if (ffmpegResult.durationMs > 0L) durationMs = ffmpegResult.durationMs
        if (ffmpegResult.width > 0) width = ffmpegResult.width
        if (ffmpegResult.height > 0) height = ffmpegResult.height
        if (ffmpegResult.bitmap != null) {
            return ffmpegResult.copy(
                durationMs = durationMs,
                width = width,
                height = height,
                usedFfmpeg = true,
            )
        }

        // 第三阶段：回退至 Media3 解封装器 + 系统 MediaCodec 抽帧
        val media3Result = Media3PreviewFrameExtractor.extractFrameAtPosition(
            context = context,
            uri = uri,
            positionMs = clampCoverPositionMs(positionMs, durationMs),
            filePath = filePath,
            maxDimensionPx = maxDimensionPx,
            initialDurationMs = durationMs,
            preferClosest = preferClosest,
        )
        if (media3Result.durationMs > 0L) durationMs = media3Result.durationMs
        if (media3Result.width > 0) width = media3Result.width
        if (media3Result.height > 0) height = media3Result.height
        return media3Result.copy(
            durationMs = durationMs,
            width = width,
            height = height,
            usedFfmpeg = false,
        )
    }

    private fun tryExtractSingleFrameWithSystemRetriever(
        context: Context,
        uri: Uri,
        filePath: String,
        positionMs: Long,
        maxDimensionPx: Int,
        initialDurationMs: Long,
        preferClosest: Boolean,
    ): ExtractedPreviewFrame {
        val retriever = MediaMetadataRetriever()
        var durationMs = initialDurationMs
        var width = 0
        var height = 0
        try {
            val localFile = resolveReadableLocalFile(uri, filePath)
            if (localFile != null) {
                retriever.setDataSource(localFile.absolutePath)
            } else {
                retriever.setDataSource(context, uri)
            }
            if (durationMs <= 0L) {
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
            }
            width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull()?.coerceAtLeast(0) ?: 0
            height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull()?.coerceAtLeast(0) ?: 0

            val timeUs = clampCoverPositionMs(positionMs, durationMs) * 1_000L
            val primaryOption = if (preferClosest) {
                MediaMetadataRetriever.OPTION_CLOSEST
            } else {
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC
            }
            val raw = grabSystemFrame(retriever, timeUs, maxDimensionPx, primaryOption)
                ?: if (preferClosest) {
                    grabSystemFrame(retriever, timeUs, maxDimensionPx, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                } else {
                    null
                }
                ?: return ExtractedPreviewFrame(durationMs = durationMs, width = width, height = height)
            val normalized = normalizeExtractedBitmap(raw, maxDimensionPx)
            val (meanLuma, stdDev) = measureBitmapLuma(normalized)
            return ExtractedPreviewFrame(
                bitmap = normalized,
                durationMs = durationMs,
                width = width,
                height = height,
                usedFfmpeg = false,
                isDarkOrFlat = isDarkOrFlatLuma(meanLuma, stdDev),
                lumaMean = meanLuma,
                lumaStdDev = stdDev,
            )
        } catch (_: Throwable) {
            return ExtractedPreviewFrame(durationMs = durationMs, width = width, height = height)
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun tryExtractSingleFrameWithFfmpeg(
        context: Context,
        uri: Uri,
        filePath: String,
        positionMs: Long,
        maxDimensionPx: Int,
        initialDurationMs: Long,
    ): ExtractedPreviewFrame {
        return withMediaInfo(context, uri, filePath) { info ->
            val vStream = info.videoStream
            var width = vStream?.frameWidth?.coerceAtLeast(0) ?: 0
            var height = vStream?.frameHeight?.coerceAtLeast(0) ?: 0
            val rotation = ((vStream?.rotation ?: 0) % 360 + 360) % 360
            if (rotation == 90 || rotation == 270) {
                val tmp = width
                width = height
                height = tmp
            }
            val durationMs = if (info.duration > 0L) info.duration else initialDurationMs
            if (vStream == null || !info.supportsFrameLoading) {
                return@withMediaInfo ExtractedPreviewFrame(
                    durationMs = durationMs,
                    width = width,
                    height = height,
                )
            }
            val posUs = toFfmpegFramePositionUs(clampCoverPositionMs(positionMs, durationMs))
            val raw = runCatching { info.getFrameAt(posUs) }.getOrNull()
                ?: runCatching { info.getFrame(posUs) }.getOrNull()
                ?: return@withMediaInfo ExtractedPreviewFrame(
                    durationMs = durationMs,
                    width = width,
                    height = height,
                )
            val normalized = normalizeExtractedBitmap(raw, maxDimensionPx)
            val (meanLuma, stdDev) = measureBitmapLuma(normalized)
            ExtractedPreviewFrame(
                bitmap = normalized,
                durationMs = durationMs,
                width = width,
                height = height,
                usedFfmpeg = true,
                isDarkOrFlat = isDarkOrFlatLuma(meanLuma, stdDev),
                lumaMean = meanLuma,
                lumaStdDev = stdDev,
            )
        } ?: ExtractedPreviewFrame(durationMs = initialDurationMs)
    }

    private fun grabSystemFrame(
        retriever: MediaMetadataRetriever,
        timeUs: Long,
        maxDimensionPx: Int,
        option: Int = MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
    ): Bitmap? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1 && maxDimensionPx > 0) {
            runCatching {
                retriever.getScaledFrameAtTime(
                    timeUs,
                    option,
                    maxDimensionPx,
                    maxDimensionPx,
                )
            }.getOrNull() ?: runCatching {
                retriever.getFrameAtTime(timeUs, option)
            }.getOrNull()
        } else {
            runCatching {
                retriever.getFrameAtTime(timeUs, option)
            }.getOrNull()
        }
    }

    private fun tryExtractWithFfmpeg(
        context: Context,
        uri: Uri,
        filePath: String,
        maxDimensionPx: Int,
        initialDurationMs: Long,
    ): ExtractedPreviewFrame {
        return withMediaInfo(context, uri, filePath) { info ->
            val vStream = info.videoStream
            var width = vStream?.frameWidth?.coerceAtLeast(0) ?: 0
            var height = vStream?.frameHeight?.coerceAtLeast(0) ?: 0
            val rotation = ((vStream?.rotation ?: 0) % 360 + 360) % 360
            if (rotation == 90 || rotation == 270) {
                val tmp = width
                width = height
                height = tmp
            }
            val durationMs = if (info.duration > 0L) info.duration else initialDurationMs
            if (vStream == null || !info.supportsFrameLoading) {
                Log.d(
                    TAG,
                    "FFmpeg cannot load frames, will try Media3 fallback: ext=${extractSafeExtension(uri, filePath)}, hasVideo=${vStream != null}, supportsFrameLoading=${info.supportsFrameLoading}, durationMs=$durationMs, codec=${vStream?.codecName.orEmpty()}",
                )
                return@withMediaInfo ExtractedPreviewFrame(
                    bitmap = null,
                    durationMs = durationMs,
                    width = width,
                    height = height,
                )
            }

            var bestBitmap: Bitmap? = null
            var bestLuma = -1.0
            var bestStdDev = -1.0
            var bestIsDarkOrFlat = true
            val candidates = computePreviewFramePositionsMs(durationMs)
            for (posMs in candidates) {
                // nextlib-mediainfo 底层按 AV_TIME_BASE(微秒) 换算时间戳，必须将毫秒乘以 1000
                val posUs = toFfmpegFramePositionUs(posMs)
                val raw = runCatching { info.getFrameAt(posUs) }.getOrNull()
                    ?: runCatching { info.getFrame(posUs) }.getOrNull()
                    ?: continue
                val normalized = normalizeExtractedBitmap(raw, maxDimensionPx)
                val (meanLuma, stdDev) = measureBitmapLuma(normalized)

                if (!isDarkOrFlatLuma(meanLuma, stdDev)) {
                    if (bestBitmap != null && bestBitmap !== normalized) {
                        bestBitmap.recycle()
                    }
                    return@withMediaInfo ExtractedPreviewFrame(
                        bitmap = normalized,
                        durationMs = durationMs,
                        width = width,
                        height = height,
                        usedFfmpeg = true,
                        isDarkOrFlat = false,
                        lumaMean = meanLuma,
                        lumaStdDev = stdDev,
                    )
                }

                if (bestBitmap == null || stdDev > bestStdDev || (stdDev == bestStdDev && meanLuma > bestLuma)) {
                    bestBitmap?.recycle()
                    bestBitmap = normalized
                    bestLuma = meanLuma
                    bestStdDev = stdDev
                    bestIsDarkOrFlat = true
                } else if (normalized !== bestBitmap) {
                    normalized.recycle()
                }
            }

            // 最后尝试让 FFmpeg 自动选择默认帧（-1，底层定位到流时长 1/3 处）
            if (bestBitmap == null) {
                val autoFrame = runCatching { info.getFrameAt(-1L) }.getOrNull()
                    ?: runCatching { info.getFrame(-1L) }.getOrNull()
                if (autoFrame != null) {
                    val normalized = normalizeExtractedBitmap(autoFrame, maxDimensionPx)
                    val (meanLuma, stdDev) = measureBitmapLuma(normalized)
                    bestBitmap = normalized
                    bestLuma = meanLuma
                    bestStdDev = stdDev
                    bestIsDarkOrFlat = isDarkOrFlatLuma(meanLuma, stdDev)
                } else {
                    Log.w(
                        TAG,
                        "FFmpeg frame decode returned null: ext=${extractSafeExtension(uri, filePath)}, durationMs=$durationMs, size=${width}x$height, codec=${vStream.codecName}",
                    )
                }
            }

            ExtractedPreviewFrame(
                bitmap = bestBitmap,
                durationMs = durationMs,
                width = width,
                height = height,
                usedFfmpeg = bestBitmap != null,
                isDarkOrFlat = bestIsDarkOrFlat,
                lumaMean = bestLuma.coerceAtLeast(0.0),
                lumaStdDev = bestStdDev.coerceAtLeast(0.0),
            )
        } ?: ExtractedPreviewFrame(durationMs = initialDurationMs)
    }

    private fun normalizeExtractedBitmap(raw: Bitmap, maxDimensionPx: Int): Bitmap {
        val scaled = scaleBitmapDownIfNeeded(raw, maxDimensionPx)
        if (scaled !== raw) {
            raw.recycle()
        }
        return scaled
    }

    /**
     * 解析本地可直接读取的视频文件（先检查显式路径与 `file://`，再尝试 MediaStore `_data`）。
     */
    internal fun resolveReadableVideoFile(context: Context, uri: Uri, filePath: String): File? {
        return resolveReadableLocalFile(uri, filePath)
            ?: resolveReadableMediaStoreFile(context, uri)
    }

    private fun resolveReadableLocalFile(uri: Uri, filePath: String): File? {
        if (filePath.isNotBlank()) {
            val file = File(filePath)
            if (file.exists() && file.isFile && file.canRead()) {
                return file
            }
        }
        if (uri.scheme.equals("file", ignoreCase = true)) {
            val path = uri.path
            if (!path.isNullOrBlank()) {
                val file = File(path)
                if (file.exists() && file.isFile && file.canRead()) {
                    return file
                }
            }
        }
        return null
    }

    /**
     * 针对 MediaStore `content://media/...` URI 解析真实文件路径（仅当应用可直接读取时返回），
     * 避免 FFmpeg 退化到不可寻址的 `pipe:<fd>` 协议。
     */
    @Suppress("DEPRECATION")
    private fun resolveReadableMediaStoreFile(context: Context, uri: Uri): File? {
        if (!uri.scheme.equals("content", ignoreCase = true) || uri.authority != MediaStore.AUTHORITY) {
            return null
        }
        val path = runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(MediaStore.MediaColumns.DATA),
                null,
                null,
                null,
            )?.use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                val dataIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
                if (dataIdx < 0) return@use null
                cursor.getString(dataIdx)
            }
        }.getOrNull()
        if (path.isNullOrBlank()) {
            return null
        }
        val file = File(path)
        return if (file.exists() && file.isFile && file.canRead()) file else null
    }

    private fun extractSafeExtension(uri: Uri, filePath: String): String {
        val fromPath = filePath.substringAfterLast('.', "").lowercase(Locale.ROOT)
        if (fromPath.isNotEmpty() && fromPath.length <= 8 && fromPath.all { it.isLetterOrDigit() }) {
            return fromPath
        }
        val fromUri = uri.lastPathSegment?.substringAfterLast('.', "")?.lowercase(Locale.ROOT).orEmpty()
        if (fromUri.isNotEmpty() && fromUri.length <= 8 && fromUri.all { it.isLetterOrDigit() }) {
            return fromUri
        }
        return "unknown"
    }
}
