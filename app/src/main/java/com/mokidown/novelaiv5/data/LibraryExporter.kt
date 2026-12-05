package com.mokidown.novelaiv5.data

import com.mokidown.novelaiv5.model.ArchiveFileNames
import com.mokidown.novelaiv5.model.LibrarySelection
import com.mokidown.novelaiv5.model.Naiv5Document
import com.mokidown.novelaiv5.model.Naiv5Image
import com.mokidown.novelaiv5.model.imageSelectionId
import com.mokidown.novelaiv5.parser.Naiv5Parser
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class LibraryExportResult(val exported: Int, val skipped: Int)

internal object LibraryExporter {
    fun write(
        output: OutputStream,
        documents: List<Naiv5Document>,
        selection: LibrarySelection,
        localFile: (Naiv5Image) -> File?,
    ): LibraryExportResult = ZipOutputStream(output.buffered()).use { zip ->
        val names = ArchiveFileNames()
        var exported = 0
        var skipped = 0
        if (selection.imagesOnly) {
            val images = documents.flatMap { doc -> doc.images.map { imageSelectionId(doc.id, it.id) to it } }.toMap()
            selection.ids.distinct().forEach { id ->
                val image = images[id]
                val file = image?.let(localFile)
                if (file == null) {
                    skipped++
                } else {
                    val entry = names.allocate(file.nameWithoutExtension, imageExtension(file))
                    zip.writeFile(entry, file)
                    exported++
                }
            }
        } else {
            val byId = documents.associateBy { it.id }
            selection.ids.distinct().forEach { id ->
                val doc = byId[id]
                if (doc == null) {
                    skipped++
                } else {
                    val name = names.allocate(doc.fileName.substringBeforeLast('.'), "naiv5")
                    val stem = name.removeSuffix(".naiv5")
                    val assetNames = ArchiveFileNames()
                    val sources = doc.images.map { image ->
                        val file = localFile(image)
                        if (file == null) {
                            image.sourceRef
                        } else {
                            val asset = assetNames.allocate(file.nameWithoutExtension, imageExtension(file))
                            val path = "images/$stem/$asset"
                            zip.writeFile(path, file)
                            path
                        }
                    }
                    zip.putNextEntry(ZipEntry(name))
                    zip.write(Naiv5Parser.buildExportSource(doc, sources).toByteArray())
                    zip.closeEntry()
                    exported++
                }
            }
        }
        if (exported == 0) throw IOException("No files to export")
        LibraryExportResult(exported, skipped)
    }

    private fun ZipOutputStream.writeFile(path: String, file: File) {
        putNextEntry(ZipEntry(path))
        file.inputStream().buffered().use { it.copyTo(this) }
        closeEntry()
    }

    private fun imageExtension(file: File): String =
        file.extension.takeIf { it.matches(Regex("[A-Za-z0-9]{1,10}")) } ?: "img"
}
