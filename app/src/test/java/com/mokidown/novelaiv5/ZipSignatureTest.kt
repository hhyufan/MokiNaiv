package com.mokidown.novelaiv5

import com.mokidown.novelaiv5.data.hasZipSignature
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ZipSignatureTest {
    @Test
    fun detectsZipByContentWithoutConsumingProviderStream() {
        val buffer = ByteArrayOutputStream()
        ZipOutputStream(buffer).use { zip ->
            zip.putNextEntry(ZipEntry("prompt.naiv5"))
            zip.write("novelaiv5 draw tree".toByteArray())
            zip.closeEntry()
        }
        val bytes = buffer.toByteArray()
        bytes.inputStream().buffered().use { stream ->
            assertTrue(stream.hasZipSignature())
            assertArrayEquals(bytes, stream.readBytes())
        }
        assertFalse("PK".byteInputStream().buffered().hasZipSignature())
        assertFalse("ordinary text".byteInputStream().buffered().hasZipSignature())
    }
}
