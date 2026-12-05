package com.mokidown.novelaiv5

import com.mokidown.novelaiv5.parser.PngMetadataReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.zip.CRC32

class PngMetadataReaderTest {

    @Test
    fun readsNovelAiCommentJsonFromPngTextChunk() {
        val temp = File.createTempFile("nai_test_", ".png")
        try {
            val out = ByteArrayOutputStream()
            val data = DataOutputStream(out)
            // PNG signature
            data.write(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A))
            writeChunk(data, "Software", "NovelAI")
            writeChunk(
                data,
                "Comment",
                """{"prompt":"1.2::starlight::, girl","uc":"lowres, blurry","steps":28,"scale":6.0,"sampler":"k_euler_ancestral","width":832,"height":1216}""",
            )
            // IEND
            data.writeInt(0)
            data.write("IEND".toByteArray(StandardCharsets.US_ASCII))
            data.writeInt(0)
            temp.writeBytes(out.toByteArray())

            val parsed = PngMetadataReader.readFromFile(temp)
            assertNotNull(parsed)
            assertEquals("1.2::starlight::, girl", parsed!!.positive)
            assertEquals("lowres, blurry", parsed.negative)
            assertEquals("28", parsed.params["steps"])
            assertEquals("832x1216", parsed.params["size"])
            assertEquals("NovelAI", parsed.software)
        } finally {
            temp.delete()
        }
    }

    private fun writeChunk(data: DataOutputStream, key: String, value: String) {
        val payload = (key.toByteArray(StandardCharsets.ISO_8859_1) + byteArrayOf(0) + value.toByteArray(StandardCharsets.ISO_8859_1))
        val type = "tEXt".toByteArray(StandardCharsets.US_ASCII)
        val crc = CRC32().apply {
            update(type)
            update(payload)
        }.value.toInt()
        data.writeInt(payload.size)
        data.write(type)
        data.write(payload)
        data.writeInt(crc)
    }
}
