package com.github.wangbo96.liquidplayer.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class UnindexedFmp4SeekSupportTest {

    @Test
    fun `builds seekable ChunkIndex with total duration from moov and moof boxes`() {
        val builder = UnindexedFmp4IndexBuilder()
        builder.reset(totalFileLength = 500_000L)

        // video track id=1, timescale=6000; audio track id=2, timescale=44100
        val moovPayload = concat(
            buildTrakBox(trackId = 1, timescale = 6000, handler = "vide"),
            buildTrakBox(trackId = 2, timescale = 44100, handler = "soun"),
            buildMvexBox(trackId = 1, defaultSampleDuration = 200),
        )
        builder.parseMoovPayload(moovPayload)

        // Fragment 0 at offset 1200, baseTime=0, 15 samples * 200 ticks = 3000 ticks = 0.5s
        val moof0 = concat(
            buildTrafBox(trackId = 1, baseDecodeTime = 0L, defaultSampleDuration = 0L, sampleCount = 15, sampleDurations = null),
            buildTrafBox(trackId = 2, baseDecodeTime = 0L, defaultSampleDuration = 1024L, sampleCount = 22, sampleDurations = null),
        )
        // Fragment 1 at offset 150_000, baseTime=3000 (0.5s), explicit sample durations totaling 6000 ticks (1.0s)
        val moof1 = buildTrafBox(
            trackId = 1,
            baseDecodeTime = 3000L,
            defaultSampleDuration = 0L,
            sampleCount = 3,
            sampleDurations = listOf(2000L, 2000L, 2000L),
        )
        // Fragment 2 at offset 320_000, baseTime=9000 (1.5s), tfhd defaultSampleDuration=300 * 10 = 3000 ticks (0.5s)
        val moof2 = buildTrafBox(
            trackId = 1,
            baseDecodeTime = 9000L,
            defaultSampleDuration = 300L,
            sampleCount = 10,
            sampleDurations = null,
        )

        builder.parseMoofPayload(moofOffset = 1_200L, data = moof0)
        builder.parseMoofPayload(moofOffset = 150_000L, data = moof1)
        builder.parseMoofPayload(moofOffset = 320_000L, data = moof2)

        val chunkIndex = builder.buildChunkIndex()
        assertNotNull(chunkIndex)
        chunkIndex!!

        assertTrue(chunkIndex.isSeekable)
        assertEquals(3, chunkIndex.length)
        assertEquals(2_000_000L, chunkIndex.durationUs)
        assertEquals(1_200L, chunkIndex.offsets[0])
        assertEquals(150_000L, chunkIndex.offsets[1])
        assertEquals(320_000L, chunkIndex.offsets[2])
        assertEquals(0L, chunkIndex.timesUs[0])
        assertEquals(500_000L, chunkIndex.timesUs[1])
        assertEquals(1_500_000L, chunkIndex.timesUs[2])

        val seekPoints = chunkIndex.getSeekPoints(900_000L)
        assertEquals(500_000L, seekPoints.first.timeUs)
        assertEquals(150_000L, seekPoints.first.position)
    }

    @Test
    fun `returns null when no fragments match primary track`() {
        val builder = UnindexedFmp4IndexBuilder()
        builder.reset(totalFileLength = 100_000L)
        builder.parseMoovPayload(buildTrakBox(trackId = 1, timescale = 1000, handler = "vide"))

        assertNull(builder.buildChunkIndex())
    }

    @Test
    fun `normalizes non-zero initial baseMediaDecodeTime to start at zero`() {
        val builder = UnindexedFmp4IndexBuilder()
        builder.reset(totalFileLength = 200_000L)
        builder.parseMoovPayload(buildTrakBox(trackId = 1, timescale = 1000, handler = "vide"))

        builder.parseMoofPayload(
            moofOffset = 1_000L,
            data = buildTrafBox(trackId = 1, baseDecodeTime = 10_000L, defaultSampleDuration = 100L, sampleCount = 10, sampleDurations = null),
        )
        builder.parseMoofPayload(
            moofOffset = 80_000L,
            data = buildTrafBox(trackId = 1, baseDecodeTime = 11_000L, defaultSampleDuration = 100L, sampleCount = 15, sampleDurations = null),
        )

        val chunkIndex = builder.buildChunkIndex()!!
        assertEquals(0L, chunkIndex.timesUs[0])
        assertEquals(1_000_000L, chunkIndex.timesUs[1])
        assertEquals(2_500_000L, chunkIndex.durationUs)
    }

    private fun buildTrakBox(trackId: Int, timescale: Int, handler: String): ByteArray {
        val tkhdPayload = ByteArrayOutputStream().apply {
            write(0) // version 0
            write(byteArrayOf(0, 0, 0)) // flags
            writeInt(0) // creation_time
            writeInt(0) // modification_time
            writeInt(trackId)
            writeInt(0) // reserved
            writeInt(0) // duration
        }.toByteArray()

        val mdhdPayload = ByteArrayOutputStream().apply {
            write(0) // version 0
            write(byteArrayOf(0, 0, 0)) // flags
            writeInt(0) // creation_time
            writeInt(0) // modification_time
            writeInt(timescale)
            writeInt(0) // duration
        }.toByteArray()

        val hdlrPayload = ByteArrayOutputStream().apply {
            write(0) // version 0
            write(byteArrayOf(0, 0, 0)) // flags
            writeInt(0) // pre_defined
            write(handler.toByteArray(Charsets.US_ASCII))
            writeInt(0)
        }.toByteArray()

        val mdia = box("mdia", concat(box("mdhd", mdhdPayload), box("hdlr", hdlrPayload)))
        return box("trak", concat(box("tkhd", tkhdPayload), mdia))
    }

    private fun buildMvexBox(trackId: Int, defaultSampleDuration: Int): ByteArray {
        val trexPayload = ByteArrayOutputStream().apply {
            write(0)
            write(byteArrayOf(0, 0, 0))
            writeInt(trackId)
            writeInt(1) // default_sample_description_index
            writeInt(defaultSampleDuration)
            writeInt(0) // default_sample_size
            writeInt(0) // default_sample_flags
        }.toByteArray()
        return box("mvex", box("trex", trexPayload))
    }

    private fun buildTrafBox(
        trackId: Int,
        baseDecodeTime: Long,
        defaultSampleDuration: Long,
        sampleCount: Int,
        sampleDurations: List<Long>?,
    ): ByteArray {
        val tfhdFlags = if (defaultSampleDuration > 0L) 0x000008 else 0x000000
        val tfhdPayload = ByteArrayOutputStream().apply {
            write(0)
            writeUInt24(tfhdFlags)
            writeInt(trackId)
            if (defaultSampleDuration > 0L) {
                writeInt(defaultSampleDuration.toInt())
            }
        }.toByteArray()

        val tfdtPayload = ByteArrayOutputStream().apply {
            write(1) // version 1 (64-bit)
            write(byteArrayOf(0, 0, 0))
            writeLong(baseDecodeTime)
        }.toByteArray()

        val trunFlags = if (sampleDurations != null) 0x000100 else 0x000000
        val trunPayload = ByteArrayOutputStream().apply {
            write(0)
            writeUInt24(trunFlags)
            writeInt(sampleCount)
            sampleDurations?.forEach { writeInt(it.toInt()) }
        }.toByteArray()

        return box("traf", concat(box("tfhd", tfhdPayload), box("tfdt", tfdtPayload), box("trun", trunPayload)))
    }

    private fun box(type: String, payload: ByteArray): ByteArray {
        return ByteArrayOutputStream(8 + payload.size).apply {
            writeInt(8 + payload.size)
            write(type.toByteArray(Charsets.US_ASCII))
            write(payload)
        }.toByteArray()
    }

    private fun concat(vararg arrays: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        arrays.forEach { out.write(it) }
        return out.toByteArray()
    }

    private fun ByteArrayOutputStream.writeUInt24(value: Int) {
        write((value ushr 16) and 0xFF)
        write((value ushr 8) and 0xFF)
        write(value and 0xFF)
    }

    private fun ByteArrayOutputStream.writeInt(value: Int) {
        write((value ushr 24) and 0xFF)
        write((value ushr 16) and 0xFF)
        write((value ushr 8) and 0xFF)
        write(value and 0xFF)
    }

    private fun ByteArrayOutputStream.writeLong(value: Long) {
        writeInt((value ushr 32).toInt())
        writeInt((value and 0xFFFFFFFFL).toInt())
    }
}
