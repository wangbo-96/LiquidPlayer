package com.github.wangbo96.liquidplayer.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.extractor.ChunkIndex
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.SeekMap
import androidx.media3.extractor.TrackOutput
import androidx.media3.extractor.mp4.FragmentedMp4Extractor
import android.net.Uri
import kotlin.math.max

/**
 * 为缺乏 `sidx` / `mehd` 索引的无索引分片 MP4（unindexed fMP4）提供轻量级回退索引支持：
 * - 正常 MP4、已带 `sidx` 的 fMP4 以及其他容器格式保持原生零开销；
 * - 仅当 `FragmentedMp4Extractor` 对已知长度的本地文件上报 `Unseekable` `SeekMap` 时，
 *   按 box size 跳过 `mdat` 快速扫描 `moof`（`tfhd`/`tfdt`/`trun`），构建分片级 [ChunkIndex]，
 *   让总时长显示、进度条拖动、横滑快进退与关键帧跳转立即恢复正常。
 */
@OptIn(UnstableApi::class)
internal class LiquidExtractorsFactory(
    private val delegate: ExtractorsFactory = DefaultExtractorsFactory(),
) : ExtractorsFactory {

    override fun createExtractors(): Array<Extractor> {
        return wrapExtractors(delegate.createExtractors())
    }

    override fun createExtractors(
        uri: Uri,
        responseHeaders: MutableMap<String, MutableList<String>>,
    ): Array<Extractor> {
        return wrapExtractors(delegate.createExtractors(uri, responseHeaders))
    }

    private fun wrapExtractors(extractors: Array<Extractor>): Array<Extractor> {
        return Array(extractors.size) { index ->
            val extractor = extractors[index]
            if (extractor is FragmentedMp4Extractor) {
                SeekableFragmentedMp4Extractor(extractor)
            } else {
                extractor
            }
        }
    }
}

/**
 * 包装 [FragmentedMp4Extractor]，在其上报不可定位 `SeekMap` 时通过 pure `RESULT_SEEK`
 * 状态机扫描文件内的 `moof` 分片，兼容 `file://`、`content://` 与 `liquidvault://` 数据源。
 */
@OptIn(UnstableApi::class)
internal class SeekableFragmentedMp4Extractor(
    private val delegate: Extractor,
) : Extractor {

    private enum class ScanState {
        IDLE,
        SCANNING_HEADER,
        SCANNING_BOX_BODY,
        DONE_NEED_RESUME,
        DONE,
    }

    private var realOutput: ExtractorOutput? = null
    private var proxyOutput: ProxyExtractorOutput? = null

    private var scanState: ScanState = ScanState.IDLE
    private var needsFallbackScan: Boolean = false
    private var hasAttemptedScan: Boolean = false
    private var hasInjectedSeekMap: Boolean = false

    private var resumePosition: Long = 0L
    private var scanOffset: Long = 0L
    private var pendingBoxType: Int = 0
    private var pendingBoxSize: Long = 0L
    private var pendingHeaderSize: Int = 0
    private var pendingBoxOffset: Long = 0L

    private val headerBuffer = ByteArray(16)
    private val indexBuilder = UnindexedFmp4IndexBuilder()

    override fun sniff(input: ExtractorInput): Boolean = delegate.sniff(input)

    override fun init(output: ExtractorOutput) {
        realOutput = output
        val proxy = ProxyExtractorOutput(output)
        proxyOutput = proxy
        delegate.init(proxy)
    }

    override fun read(input: ExtractorInput, seekPosition: PositionHolder): Int {
        when (scanState) {
            ScanState.DONE_NEED_RESUME -> {
                if (input.position != resumePosition) {
                    seekPosition.position = resumePosition
                    return Extractor.RESULT_SEEK
                }
                scanState = ScanState.DONE
            }

            ScanState.SCANNING_HEADER,
            ScanState.SCANNING_BOX_BODY,
            -> {
                return stepFallbackScan(input, seekPosition)
            }

            ScanState.IDLE,
            ScanState.DONE,
            -> Unit
        }

        val result = delegate.read(input, seekPosition)

        if (needsFallbackScan && !hasAttemptedScan && result == Extractor.RESULT_CONTINUE) {
            hasAttemptedScan = true
            needsFallbackScan = false
            val fileLength = input.length
            if (fileLength != C.LENGTH_UNSET.toLong() && fileLength > 16L) {
                resumePosition = input.position
                scanOffset = 0L
                indexBuilder.reset(fileLength)
                scanState = ScanState.SCANNING_HEADER
                seekPosition.position = 0L
                return Extractor.RESULT_SEEK
            }
            scanState = ScanState.DONE
        }

        return result
    }

    override fun seek(position: Long, timeUs: Long) {
        // 若宿主主动触发 seek，取消任何未完成的扫描态并把控制权还给原生解复用器
        if (scanState == ScanState.SCANNING_HEADER ||
            scanState == ScanState.SCANNING_BOX_BODY ||
            scanState == ScanState.DONE_NEED_RESUME
        ) {
            scanState = ScanState.DONE
        }
        delegate.seek(position, timeUs)
    }

    override fun release() {
        delegate.release()
    }

    private fun stepFallbackScan(input: ExtractorInput, seekPosition: PositionHolder): Int {
        val fileLength = input.length
        if (fileLength == C.LENGTH_UNSET.toLong()) {
            return finishScan(seekPosition)
        }

        while (true) {
            if (scanState == ScanState.SCANNING_HEADER) {
                if (scanOffset >= fileLength || fileLength - scanOffset < 8L) {
                    return finishScan(seekPosition)
                }
                if (input.position != scanOffset) {
                    seekPosition.position = scanOffset
                    return Extractor.RESULT_SEEK
                }

                val headerOk = input.readFully(headerBuffer, 0, 8, /* allowEndOfInput = */ true)
                if (!headerOk) {
                    return finishScan(seekPosition)
                }

                val rawSize = readUInt32BE(headerBuffer, 0)
                val boxType = readInt32BE(headerBuffer, 4)
                val headerSize: Int
                val boxSize: Long
                when (rawSize) {
                    1L -> {
                        if (fileLength - scanOffset < 16L) {
                            return finishScan(seekPosition)
                        }
                        if (!input.readFully(headerBuffer, 8, 8, /* allowEndOfInput = */ true)) {
                            return finishScan(seekPosition)
                        }
                        headerSize = 16
                        boxSize = readInt64BE(headerBuffer, 8)
                    }

                    0L -> {
                        headerSize = 8
                        boxSize = fileLength - scanOffset
                    }

                    else -> {
                        headerSize = 8
                        boxSize = rawSize
                    }
                }

                if (boxSize < headerSize || scanOffset + boxSize > fileLength) {
                    return finishScan(seekPosition)
                }

                pendingBoxOffset = scanOffset
                pendingBoxType = boxType
                pendingBoxSize = boxSize
                pendingHeaderSize = headerSize
                scanState = ScanState.SCANNING_BOX_BODY
            }

            if (scanState == ScanState.SCANNING_BOX_BODY) {
                val payloadSize = pendingBoxSize - pendingHeaderSize
                val nextOffset = pendingBoxOffset + pendingBoxSize
                val shouldParsePayload = (pendingBoxType == BOX_MOOV || pendingBoxType == BOX_MOOF) &&
                    payloadSize in 1L..MAX_PARSABLE_BOX_PAYLOAD_BYTES

                if (shouldParsePayload) {
                    val payloadBytes = ByteArray(payloadSize.toInt())
                    if (!input.readFully(payloadBytes, 0, payloadBytes.size, /* allowEndOfInput = */ true)) {
                        return finishScan(seekPosition)
                    }
                    when (pendingBoxType) {
                        BOX_MOOV -> indexBuilder.parseMoovPayload(payloadBytes)
                        BOX_MOOF -> {
                            indexBuilder.parseMoofPayload(pendingBoxOffset, payloadBytes)
                            if (indexBuilder.fragmentCount >= MAX_SCANNED_FRAGMENTS) {
                                return finishScan(seekPosition)
                            }
                        }
                    }
                    scanOffset = nextOffset
                    scanState = ScanState.SCANNING_HEADER
                    continue
                }

                // 对于 mdat / free 等非索引盒，小体积直接跳过，大体积通过 RESULT_SEEK 瞬移
                if (payloadSize <= SMALL_SKIP_THRESHOLD_BYTES) {
                    input.skipFully(payloadSize.toInt())
                    scanOffset = nextOffset
                    scanState = ScanState.SCANNING_HEADER
                    continue
                }

                scanOffset = nextOffset
                scanState = ScanState.SCANNING_HEADER
                if (scanOffset >= fileLength) {
                    return finishScan(seekPosition)
                }
                seekPosition.position = scanOffset
                return Extractor.RESULT_SEEK
            }
        }
    }

    private fun finishScan(seekPosition: PositionHolder): Int {
        val chunkIndex = indexBuilder.buildChunkIndex()
        if (chunkIndex != null) {
            hasInjectedSeekMap = true
            realOutput?.seekMap(chunkIndex)
        }
        scanState = ScanState.DONE_NEED_RESUME
        seekPosition.position = resumePosition
        return Extractor.RESULT_SEEK
    }

    private inner class ProxyExtractorOutput(
        private val real: ExtractorOutput,
    ) : ExtractorOutput {

        override fun track(id: Int, type: Int): TrackOutput = real.track(id, type)

        override fun endTracks() = real.endTracks()

        override fun seekMap(seekMap: SeekMap) {
            if (hasInjectedSeekMap) {
                // 已注入精确扫描的 ChunkIndex 时，忽略后续来自原生解复用器的 Unseekable 回调
                if (seekMap.isSeekable && seekMap.durationUs != C.TIME_UNSET) {
                    real.seekMap(seekMap)
                }
                return
            }

            if (!seekMap.isSeekable || seekMap.durationUs == C.TIME_UNSET) {
                needsFallbackScan = true
            }
            real.seekMap(seekMap)
        }
    }

    companion object {
        private const val MAX_PARSABLE_BOX_PAYLOAD_BYTES = 4L * 1024L * 1024L
        private const val SMALL_SKIP_THRESHOLD_BYTES = 256L * 1024L
        private const val MAX_SCANNED_FRAGMENTS = 20_000
    }
}

/**
 * 纯 JVM 无依赖的分片 MP4（fMP4）索引构建器：
 * 解析 `moov`（`trak`/`mdhd`/`hdlr`/`mvex`/`trex`）与各 `moof`（`tfhd`/`tfdt`/`trun`），
 * 输出可直接供 Media3 [ExtractorOutput.seekMap] 使用的 [ChunkIndex]。
 */
@OptIn(UnstableApi::class)
internal class UnindexedFmp4IndexBuilder {

    private data class TrackMeta(
        val trackId: Long,
        val handlerType: Int,
        val timescale: Long,
    )

    private data class FragmentEntry(
        val offset: Long,
        val startTimeUs: Long,
        val durationUs: Long,
    )

    private var fileLength: Long = 0L
    private val tracks = mutableListOf<TrackMeta>()
    private val defaultSampleDurationByTrack = mutableMapOf<Long, Long>()
    private var primaryTrack: TrackMeta? = null
    private val fragments = mutableListOf<FragmentEntry>()

    val fragmentCount: Int
        get() = fragments.size

    fun reset(totalFileLength: Long) {
        fileLength = totalFileLength
        tracks.clear()
        defaultSampleDurationByTrack.clear()
        primaryTrack = null
        fragments.clear()
    }

    fun parseMoovPayload(data: ByteArray) {
        forEachChildBox(data, 0, data.size) { type, payloadStart, payloadEnd ->
            when (type) {
                BOX_TRAK -> parseTrak(data, payloadStart, payloadEnd)
                BOX_MVEX -> parseMvex(data, payloadStart, payloadEnd)
            }
        }
        primaryTrack = tracks.firstOrNull { it.handlerType == HANDLER_VIDEO && it.timescale > 0L }
            ?: tracks.firstOrNull { it.handlerType == HANDLER_AUDIO && it.timescale > 0L }
            ?: tracks.firstOrNull { it.timescale > 0L }
    }

    fun parseMoofPayload(moofOffset: Long, data: ByteArray) {
        val target = primaryTrack ?: return
        var foundForTarget = false
        var startTimeUs = 0L
        var fragmentDurationTicks = 0L

        forEachChildBox(data, 0, data.size) { type, payloadStart, payloadEnd ->
            if (type != BOX_TRAF) return@forEachChildBox

            var trackId = -1L
            var defaultSampleDuration = -1L
            var baseMediaDecodeTime = -1L
            var trafDurationTicks = 0L

            forEachChildBox(data, payloadStart, payloadEnd) { childType, childStart, childEnd ->
                val childLen = childEnd - childStart
                when (childType) {
                    BOX_TFHD -> {
                        if (childLen >= 8) {
                            val flags = readUInt24BE(data, childStart + 1)
                            trackId = readUInt32BE(data, childStart + 4)
                            var cursor = childStart + 8
                            if ((flags and 0x000001) != 0) cursor += 8 // base_data_offset
                            if ((flags and 0x000002) != 0) cursor += 4 // sample_description_index
                            if ((flags and 0x000008) != 0 && cursor + 4 <= childEnd) {
                                defaultSampleDuration = readUInt32BE(data, cursor)
                            }
                        }
                    }

                    BOX_TFDT -> {
                        if (childLen >= 8) {
                            val version = data[childStart].toInt() and 0xFF
                            baseMediaDecodeTime = if (version == 1 && childLen >= 12) {
                                readInt64BE(data, childStart + 4)
                            } else {
                                readUInt32BE(data, childStart + 4)
                            }
                        }
                    }

                    BOX_TRUN -> {
                        if (childLen >= 8) {
                            val flags = readUInt24BE(data, childStart + 1)
                            val sampleCount = readUInt32BE(data, childStart + 4).toInt()
                            var cursor = childStart + 8
                            if ((flags and 0x000001) != 0) cursor += 4 // data_offset
                            if ((flags and 0x000004) != 0) cursor += 4 // first_sample_flags

                            val hasDuration = (flags and 0x000100) != 0
                            val hasSize = (flags and 0x000200) != 0
                            val hasFlags = (flags and 0x000400) != 0
                            val hasCto = (flags and 0x000800) != 0

                            val fallbackDuration = if (defaultSampleDuration > 0L) {
                                defaultSampleDuration
                            } else {
                                defaultSampleDurationByTrack[target.trackId] ?: 0L
                            }

                            var entryStride = 0
                            if (hasDuration) entryStride += 4
                            if (hasSize) entryStride += 4
                            if (hasFlags) entryStride += 4
                            if (hasCto) entryStride += 4

                            if (sampleCount > 0) {
                                if (hasDuration && entryStride > 0) {
                                    for (i in 0 until sampleCount) {
                                        if (cursor + 4 > childEnd) break
                                        trafDurationTicks += readUInt32BE(data, cursor)
                                        cursor += entryStride
                                    }
                                } else if (fallbackDuration > 0L) {
                                    trafDurationTicks += fallbackDuration * sampleCount.toLong()
                                }
                            }
                        }
                    }
                }
            }

            if (trackId == target.trackId && baseMediaDecodeTime >= 0L) {
                foundForTarget = true
                startTimeUs = Util.scaleLargeTimestamp(baseMediaDecodeTime, C.MICROS_PER_SECOND, target.timescale)
                fragmentDurationTicks += trafDurationTicks
            }
        }

        if (foundForTarget) {
            val durationUs = if (fragmentDurationTicks > 0L) {
                Util.scaleLargeTimestamp(fragmentDurationTicks, C.MICROS_PER_SECOND, target.timescale)
            } else {
                0L
            }
            fragments.add(
                FragmentEntry(
                    offset = moofOffset,
                    startTimeUs = startTimeUs,
                    durationUs = durationUs,
                )
            )
        }
    }

    fun buildChunkIndex(): ChunkIndex? {
        if (fragments.isEmpty()) {
            return null
        }

        val sorted = fragments.sortedBy { it.startTimeUs }
        val count = sorted.size
        val firstStartUs = sorted.first().startTimeUs
        val sizes = IntArray(count)
        val offsets = LongArray(count)
        val durationsUs = LongArray(count)
        val timesUs = LongArray(count)

        for (i in 0 until count) {
            val entry = sorted[i]
            val normalizedTimeUs = (entry.startTimeUs - firstStartUs).coerceAtLeast(0L)
            offsets[i] = entry.offset
            timesUs[i] = normalizedTimeUs

            val sizeLong = if (i < count - 1) {
                (sorted[i + 1].offset - entry.offset).coerceAtLeast(1L)
            } else {
                (fileLength - entry.offset).coerceAtLeast(1L)
            }
            sizes[i] = sizeLong.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

            val computedDurationUs = when {
                i < count - 1 -> {
                    val deltaUs = (sorted[i + 1].startTimeUs - entry.startTimeUs).coerceAtLeast(0L)
                    max(deltaUs, entry.durationUs)
                }
                entry.durationUs > 0L -> entry.durationUs
                count > 1 -> durationsUs[i - 1]
                else -> 0L
            }
            durationsUs[i] = computedDurationUs
        }

        val totalDurationUs = timesUs.last() + durationsUs.last()
        if (totalDurationUs <= 0L) {
            return null
        }
        return ChunkIndex(sizes, offsets, durationsUs, timesUs)
    }

    private fun parseTrak(data: ByteArray, start: Int, end: Int) {
        var trackId = -1L
        var handlerType = 0
        var timescale = 0L

        forEachChildBox(data, start, end) { type, payloadStart, payloadEnd ->
            when (type) {
                BOX_TKHD -> {
                    val len = payloadEnd - payloadStart
                    if (len >= 16) {
                        val version = data[payloadStart].toInt() and 0xFF
                        val idOffset = if (version == 1) payloadStart + 20 else payloadStart + 12
                        if (idOffset + 4 <= payloadEnd) {
                            trackId = readUInt32BE(data, idOffset)
                        }
                    }
                }

                BOX_MDIA -> {
                    forEachChildBox(data, payloadStart, payloadEnd) { mdiaType, mdiaStart, mdiaEnd ->
                        val len = mdiaEnd - mdiaStart
                        when (mdiaType) {
                            BOX_MDHD -> {
                                if (len >= 16) {
                                    val version = data[mdiaStart].toInt() and 0xFF
                                    val tsOffset = if (version == 1) mdiaStart + 20 else mdiaStart + 12
                                    if (tsOffset + 4 <= mdiaEnd) {
                                        timescale = readUInt32BE(data, tsOffset)
                                    }
                                }
                            }

                            BOX_HDLR -> {
                                if (len >= 12) {
                                    handlerType = readInt32BE(data, mdiaStart + 8)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (trackId >= 0L && timescale > 0L) {
            tracks.add(TrackMeta(trackId = trackId, handlerType = handlerType, timescale = timescale))
        }
    }

    private fun parseMvex(data: ByteArray, start: Int, end: Int) {
        forEachChildBox(data, start, end) { type, payloadStart, payloadEnd ->
            if (type == BOX_TREX && payloadEnd - payloadStart >= 16) {
                val trackId = readUInt32BE(data, payloadStart + 4)
                val defaultSampleDuration = readUInt32BE(data, payloadStart + 12)
                if (defaultSampleDuration > 0L) {
                    defaultSampleDurationByTrack[trackId] = defaultSampleDuration
                }
            }
        }
    }

    private inline fun forEachChildBox(
        data: ByteArray,
        start: Int,
        end: Int,
        action: (type: Int, payloadStart: Int, payloadEnd: Int) -> Unit,
    ) {
        var cursor = start
        while (cursor + 8 <= end) {
            val rawSize = readUInt32BE(data, cursor)
            val type = readInt32BE(data, cursor + 4)
            val headerSize: Int
            val boxSize: Long
            when (rawSize) {
                1L -> {
                    if (cursor + 16 > end) return
                    headerSize = 16
                    boxSize = readInt64BE(data, cursor + 8)
                }

                0L -> {
                    headerSize = 8
                    boxSize = (end - cursor).toLong()
                }

                else -> {
                    headerSize = 8
                    boxSize = rawSize
                }
            }
            if (boxSize < headerSize || cursor + boxSize > end) {
                return
            }
            val payloadStart = cursor + headerSize
            val payloadEnd = (cursor + boxSize).toInt()
            action(type, payloadStart, payloadEnd)
            cursor = payloadEnd
        }
    }
}

private const val BOX_MOOV = 0x6D6F6F76 // "moov"
private const val BOX_TRAK = 0x7472616B // "trak"
private const val BOX_TKHD = 0x746B6864 // "tkhd"
private const val BOX_MDIA = 0x6D646961 // "mdia"
private const val BOX_MDHD = 0x6D646864 // "mdhd"
private const val BOX_HDLR = 0x68646C72 // "hdlr"
private const val BOX_MVEX = 0x6D766578 // "mvex"
private const val BOX_TREX = 0x74726578 // "trex"
private const val BOX_MOOF = 0x6D6F6F66 // "moof"
private const val BOX_TRAF = 0x74726166 // "traf"
private const val BOX_TFHD = 0x74666864 // "tfhd"
private const val BOX_TFDT = 0x74666474 // "tfdt"
private const val BOX_TRUN = 0x7472756E // "trun"

private const val HANDLER_VIDEO = 0x76696465 // "vide"
private const val HANDLER_AUDIO = 0x736F756E // "soun"

private fun readUInt24BE(data: ByteArray, offset: Int): Int {
    return ((data[offset].toInt() and 0xFF) shl 16) or
        ((data[offset + 1].toInt() and 0xFF) shl 8) or
        (data[offset + 2].toInt() and 0xFF)
}

private fun readUInt32BE(data: ByteArray, offset: Int): Long {
    return readInt32BE(data, offset).toLong() and 0xFFFFFFFFL
}

private fun readInt32BE(data: ByteArray, offset: Int): Int {
    return ((data[offset].toInt() and 0xFF) shl 24) or
        ((data[offset + 1].toInt() and 0xFF) shl 16) or
        ((data[offset + 2].toInt() and 0xFF) shl 8) or
        (data[offset + 3].toInt() and 0xFF)
}

private fun readInt64BE(data: ByteArray, offset: Int): Long {
    val high = readUInt32BE(data, offset)
    val low = readUInt32BE(data, offset + 4)
    return (high shl 32) or low
}
