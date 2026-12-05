package com.mokidown.novelaiv5

import com.mokidown.novelaiv5.data.LibraryExporter
import com.mokidown.novelaiv5.model.LibrarySelection
import com.mokidown.novelaiv5.model.Naiv5Image
import com.mokidown.novelaiv5.model.RatingLevel
import com.mokidown.novelaiv5.model.exportArchiveName
import com.mokidown.novelaiv5.model.imageSelectionId
import com.mokidown.novelaiv5.parser.Naiv5Parser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

class LibraryExporterTest {
    @get:Rule val folder = TemporaryFolder()

    @Test
    fun fullCategoryAndPartialSelectionUseDifferentDefaultNames() {
        val category = setOf("first", "second", "third")
        assertEquals("夜景.zip", exportArchiveName(LibrarySelection(listOf("second", "first", "third")), category, "夜景", "远灯"))
        assertEquals("远灯 等 2 个文件.zip", exportArchiveName(LibrarySelection(listOf("second", "first")), category, "夜景", "远灯"))
    }

    @Test
    fun exportsDistinctFilesWithEditedMetadataAndPortableImagePaths() {
        val imageFile = folder.newFile("场景+A.png").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val original = """
            @title: Night
            @rating: R-12
            @note: stale note
            novelaiv5 draw a quiet café
            ![Window](old.png)
        """.trimIndent()
        val first = Naiv5Parser.parseDocument(original, "Scene.naiv5", id = "first").let { doc ->
            doc.copy(note = "edited note", images = doc.images.map { it.copy(rating = RatingLevel.R_15) })
        }
        val second = Naiv5Parser.parseDocument("novelaiv5 draw colored lanterns", "scene.naiv5", id = "second")
        val buffer = ByteArrayOutputStream()
        val result = LibraryExporter.write(buffer, listOf(first, second), LibrarySelection(listOf("first", "second"))) { imageFile }
        val entries = entries(buffer)
        assertEquals(2, result.exported)
        assertEquals(setOf("Scene.naiv5", "scene (2).naiv5", "images/Scene/场景_A.png"), entries.keys)
        val doc = Naiv5Parser.parseDocument(entries.getValue("Scene.naiv5").decodeToString(), "Scene.naiv5")
        assertEquals("edited note", doc.note)
        assertEquals("a quiet café", doc.prompts.single().positive)
        assertEquals(RatingLevel.R_15, doc.images.single().rating)
        assertTrue(doc.images.single().sourceRef in entries)
    }

    @Test
    fun pureImageSelectionExportsOnlyChosenLocalImages() {
        val file = folder.newFile("one.png").apply { writeBytes(byteArrayOf(42)) }
        val doc = Naiv5Parser.parseDocument("novelaiv5 draw blossoms", "flowers.naiv5", id = "doc").copy(
            images = listOf(Naiv5Image("one", sourceRef = "one.png"), Naiv5Image("two", sourceRef = "two.png")),
        )
        val buffer = ByteArrayOutputStream()
        val selection = LibrarySelection(listOf(imageSelectionId("doc", "one"), "missing"), imagesOnly = true)
        val result = LibraryExporter.write(buffer, listOf(doc), selection) { file }
        assertEquals(1, result.exported)
        assertEquals(1, result.skipped)
        assertEquals(setOf("one.png"), entries(buffer).keys)
    }

    private fun entries(buffer: ByteArrayOutputStream): Map<String, ByteArray> =
        ZipInputStream(buffer.toByteArray().inputStream()).use { zip ->
            buildMap {
                while (true) {
                    val entry = zip.nextEntry ?: break
                    put(entry.name, zip.readBytes())
                    zip.closeEntry()
                }
            }
        }
}
