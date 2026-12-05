package com.mokidown.novelaiv5.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import android.webkit.MimeTypeMap
import androidx.documentfile.provider.DocumentFile
import com.mokidown.novelaiv5.model.Naiv5Document
import com.mokidown.novelaiv5.model.Naiv5Image
import com.mokidown.novelaiv5.model.Naiv5Prompt
import com.mokidown.novelaiv5.model.NewDocumentDraft
import com.mokidown.novelaiv5.model.PromptPack
import com.mokidown.novelaiv5.model.RatingLevel
import com.mokidown.novelaiv5.parser.Naiv5Parser
import com.mokidown.novelaiv5.parser.NaturalSort
import com.mokidown.novelaiv5.parser.PngMetadataReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.URLDecoder
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets
import java.security.DigestInputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream

data class ImportBatchResult(
    val packs: List<PromptPack>,
    val documents: List<Naiv5Document>,
    val skippedFiles: Int,
    val duplicateArchives: Int = 0,
)

class BatchImporter(private val context: Context) {

    private val imageExtensions = setOf("png", "jpg", "jpeg", "webp", "gif", "avif", "bmp")
    private val promptExtensions = setOf("naiv5")
    private val fallbackTextExtensions = setOf("txt", "md")

    fun createDocument(draft: NewDocumentDraft, imageUris: List<Uri>, packsRootDir: File): ImportBatchResult {
        val title = draft.title.trim().replace(Regex("""(?i)\.naiv5$"""), "").trim()
        require(title.isNotEmpty()) { "请输入文档名称" }
        require(draft.botSource.isNotBlank() || imageUris.isNotEmpty()) { "请粘贴 Bot 源码或选择示例图" }
        val fileStem = title.replace(Regex("""[\x00-\x1f<>:"/\\|?*]"""), "_")
            .take(60).trim(' ', '.').ifBlank { "提示词" }
        val fileName = "$fileStem.naiv5"
        val packId = "pack-${UUID.randomUUID()}"
        val packDir = File(packsRootDir, packId)
        if (!packDir.mkdirs()) throw IOException("Could not create a document directory")

        try {
            val imageFiles = imageUris.distinct().mapIndexed { index, uri ->
                val originalName = resolveDisplayName(uri)
                val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty()
                val extension = originalName.substringAfterLast('.', "").lowercase()
                val imageExtension = when {
                    extension in imageExtensions -> extension
                    mime.startsWith("image/") -> MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: "img"
                    else -> throw IllegalArgumentException("无法识别示例图 $originalName")
                }
                val relativePath = "images/${index + 1}.$imageExtension"
                val dest = File(packDir, relativePath)
                dest.parentFile?.mkdirs()
                if (!copyUriToFile(uri, dest) || dest.length() == 0L) {
                    throw IllegalArgumentException("无法读取示例图 $originalName，请重新选择")
                }
                originalName.substringBeforeLast('.') to ImportedDiskFile(relativePath, dest)
            }
            val source = Naiv5Parser.buildDocumentSource(
                draft.copy(title = title),
                imageFiles.map { (caption, image) -> caption to image.relativePath },
            )
            val sourceFile = File(packDir, fileName).apply { writeText(source) }
            val documents = assembleDocumentsFromFiles(
                packId = packId,
                packName = title,
                promptFiles = listOf(ImportedDiskFile(fileName, sourceFile)),
                imageFiles = imageFiles.map { it.second },
                packDir = packDir,
            )
            require(documents.any { it.prompts.isNotEmpty() || it.images.isNotEmpty() }) {
                "没有可保存的提示词或示例图"
            }
            val pack = PromptPack(
                id = packId,
                name = title,
                sourceType = "created",
                documentCount = documents.size,
                imageCount = documents.sumOf { it.images.size },
            )
            return ImportBatchResult(listOf(pack), documents, skippedFiles = 0)
        } catch (error: Exception) {
            packDir.deleteRecursively()
            throw error
        }
    }

    suspend fun importMultipleUris(
        uris: List<Uri>,
        packsRootDir: File,
        onProgress: (String) -> Unit = {},
    ): ImportBatchResult = withContext(Dispatchers.IO) {
        val importedPacks = mutableListOf<PromptPack>()
        val importedDocs = mutableListOf<Naiv5Document>()
        var skipped = 0

        val loosePromptFiles = mutableListOf<ImportedDiskFile>()
        val looseImageFiles = mutableListOf<ImportedDiskFile>()
        val looseBatchId = "pack-${UUID.randomUUID().toString().take(8)}"
        val looseDir = File(packsRootDir, looseBatchId)

        for (uri in uris) {
            val name = resolveDisplayName(uri)
            val ext = name.substringAfterLast('.', "").lowercase()
            val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty().lowercase()
            val imported = readUri(uri) { stream ->
                when {
                    stream.hasZipSignature() -> {
                        val (pack, docs) = importZip(stream, name, packsRootDir, onProgress) ?: return@readUri null
                        importedPacks.add(pack)
                        importedDocs.addAll(docs)
                    }
                    ext in imageExtensions || ext in promptExtensions || ext in fallbackTextExtensions ||
                        mime.startsWith("image/") || mime.startsWith("text/") || mime == "application/x-naiv5" -> {
                        val fileName = when {
                            mime.endsWith("/x-naiv5") && ext !in promptExtensions -> "$name.naiv5"
                            ext.isEmpty() && mime.startsWith("text/") -> "$name.txt"
                            else -> name
                        }
                        looseDir.mkdirs()
                        val dest = uniqueFile(looseDir, fileName)
                        try {
                            dest.outputStream().use { output -> stream.copyTo(output) }
                        } catch (error: IOException) {
                            dest.delete()
                            throw error
                        }
                        val record = ImportedDiskFile(relativePath = fileName, file = dest)
                        if (ext in imageExtensions || mime.startsWith("image/")) {
                            looseImageFiles.add(record)
                        } else {
                            loosePromptFiles.add(record)
                        }
                    }
                    else -> return@readUri null
                }
                true
            }
            if (imported == null) skipped++
        }

        if (loosePromptFiles.isNotEmpty() || looseImageFiles.isNotEmpty()) {
            onProgress("正在解析导入的提示词与图片…")
            val packName = when {
                loosePromptFiles.size == 1 -> loosePromptFiles.first().file.nameWithoutExtension
                else -> "批量文件 (${loosePromptFiles.size} 提示词 · ${looseImageFiles.size} 图片)"
            }
            val docs = assembleDocumentsFromFiles(
                packId = looseBatchId,
                packName = packName,
                promptFiles = loosePromptFiles,
                imageFiles = looseImageFiles,
                packDir = looseDir,
            )
            if (docs.isNotEmpty()) {
                importedPacks.add(
                    PromptPack(
                        id = looseBatchId,
                        name = packName,
                        sourceType = "files",
                        documentCount = docs.size,
                        imageCount = docs.sumOf { it.images.size },
                    ),
                )
                importedDocs.addAll(docs)
            } else {
                skipped += loosePromptFiles.size + looseImageFiles.size
                looseDir.deleteRecursively()
            }
        } else if (looseDir.exists()) {
            looseDir.deleteRecursively()
        }

        ImportBatchResult(importedPacks, importedDocs, skipped)
    }

    suspend fun importFolderTree(
        treeUri: Uri,
        packsRootDir: File,
        onProgress: (String) -> Unit = {},
    ): ImportBatchResult = withContext(Dispatchers.IO) {
        val rootDoc = DocumentFile.fromTreeUri(context, treeUri)
            ?: return@withContext ImportBatchResult(emptyList(), emptyList(), 1)
        val packId = "pack-${UUID.randomUUID().toString().take(8)}"
        val packName = rootDoc.name ?: "文件夹导入"
        val packDir = File(packsRootDir, packId).apply { mkdirs() }

        val promptFiles = mutableListOf<ImportedDiskFile>()
        val imageFiles = mutableListOf<ImportedDiskFile>()
        val nestedZips = mutableListOf<Pair<String, Uri>>()

        fun walk(doc: DocumentFile, prefix: String) {
            for (child in doc.listFiles()) {
                val childName = child.name ?: continue
                if (childName.startsWith(".") || childName == "__MACOSX") continue
                val rel = if (prefix.isEmpty()) childName else "$prefix/$childName"
                if (child.isDirectory) {
                    walk(child, rel)
                } else if (child.isFile) {
                    val ext = childName.substringAfterLast('.', "").lowercase()
                    when {
                        ext == "zip" -> nestedZips.add(childName to child.uri)
                        ext in promptExtensions || ext in fallbackTextExtensions -> {
                            val dest = File(packDir, sanitizeRelativePath(rel))
                            dest.parentFile?.mkdirs()
                            if (copyUriToFile(child.uri, dest)) {
                                promptFiles.add(ImportedDiskFile(rel, dest))
                            }
                        }
                        ext in imageExtensions -> {
                            val dest = File(packDir, sanitizeRelativePath(rel))
                            dest.parentFile?.mkdirs()
                            if (copyUriToFile(child.uri, dest)) {
                                imageFiles.add(ImportedDiskFile(rel, dest))
                            }
                        }
                    }
                }
            }
        }

        onProgress("正在扫描文件夹 $packName …")
        walk(rootDoc, "")

        val packs = mutableListOf<PromptPack>()
        val docs = mutableListOf<Naiv5Document>()

        if (promptFiles.isNotEmpty() || imageFiles.isNotEmpty()) {
            val assembled = assembleDocumentsFromFiles(packId, packName, promptFiles, imageFiles, packDir)
            if (assembled.isNotEmpty()) {
                packs.add(
                    PromptPack(
                        id = packId,
                        name = packName,
                        sourceType = "folder",
                        documentCount = assembled.size,
                        imageCount = assembled.sumOf { it.images.size },
                    ),
                )
                docs.addAll(assembled)
            } else {
                packDir.deleteRecursively()
            }
        } else {
            packDir.deleteRecursively()
        }

        var skipped = 0
        for ((zipName, zipUri) in nestedZips) {
            val result = readUri(zipUri) { stream -> importZip(stream, zipName, packsRootDir, onProgress) }
            if (result == null) {
                skipped++
            } else {
                val (pack, zipDocs) = result
                packs.add(pack)
                docs.addAll(zipDocs)
            }
        }

        ImportBatchResult(packs, docs, skipped)
    }

    private fun importZip(
        stream: InputStream,
        displayName: String,
        packsRootDir: File,
        onProgress: (String) -> Unit = {},
    ): Pair<PromptPack, List<Naiv5Document>>? {
        onProgress("正在读取 $displayName …")
        // Some providers expose a one-shot stream. Both filename encodings use the same local copy.
        val archive = File.createTempFile("archive-", ".zip", context.cacheDir)
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            archive.outputStream().use { output -> DigestInputStream(stream, digest).copyTo(output) }
            val hash = digest.digest().joinToString("") { "%02x".format(it) }
            onProgress("正在解压 $displayName …")
            return importLocalZip(archive, displayName, hash, packsRootDir, onProgress)
        } finally {
            archive.delete()
        }
    }

    private fun importLocalZip(
        archive: File,
        displayName: String,
        archiveSha256: String,
        packsRootDir: File,
        onProgress: (String) -> Unit,
    ): Pair<PromptPack, List<Naiv5Document>>? {
        val packId = "pack-${UUID.randomUUID().toString().take(8)}"
        val packName = displayName.let { if (it.endsWith(".zip", ignoreCase = true)) it.dropLast(4) else it }
            .ifBlank { "压缩包合集" }
        val packDir = File(packsRootDir, packId).apply { mkdirs() }

        val extracted = extractZipWithCharsetFallback(archive, packDir, onProgress)
        if (!extracted) {
            packDir.deleteRecursively()
            return null
        }

        val promptFiles = mutableListOf<ImportedDiskFile>()
        val imageFiles = mutableListOf<ImportedDiskFile>()

        onProgress("正在索引 $packName 中的提示词与图片…")
        packDir.walkTopDown().filter { it.isFile }.forEach { file ->
            val rel = file.relativeTo(packDir).invariantSeparatorsPath
            if (rel.startsWith("__MACOSX/") || rel.startsWith("_backup/") || file.name.startsWith("._")) return@forEach
            val ext = file.extension.lowercase()
            when {
                ext in promptExtensions || ext in fallbackTextExtensions -> promptFiles.add(ImportedDiskFile(rel, file))
                ext in imageExtensions -> imageFiles.add(ImportedDiskFile(rel, file))
            }
        }

        val docs = assembleDocumentsFromFiles(packId, packName, promptFiles, imageFiles, packDir)
        if (docs.isEmpty()) {
            packDir.deleteRecursively()
            return null
        }

        val pack = PromptPack(
            id = packId,
            name = packName,
            sourceType = "zip",
            documentCount = docs.size,
            imageCount = docs.sumOf { it.images.size },
            archiveSha256 = archiveSha256,
        )
        return pack to docs
    }

    private fun extractZipWithCharsetFallback(
        archive: File,
        destDir: File,
        onProgress: (String) -> Unit = {},
    ): Boolean {
        val utf8Ok = runCatching {
            archive.inputStream().use { stream ->
                extractZipStream(stream, destDir, StandardCharsets.UTF_8, onProgress)
            }
        }.getOrDefault(false)
        if (utf8Ok) return true

        // Clean partial files before retrying with GBK (common on Chinese Windows archives)
        destDir.listFiles()?.forEach { it.deleteRecursively() }
        return runCatching {
            archive.inputStream().use { stream ->
                extractZipStream(stream, destDir, Charset.forName("GBK"), onProgress)
            }
        }.getOrDefault(false)
    }

    private fun extractZipStream(
        rawStream: InputStream,
        destDir: File,
        charset: Charset,
        onProgress: (String) -> Unit = {},
    ): Boolean {
        val canonicalRoot = destDir.canonicalPath + File.separator
        var extractedCount = 0
        ZipInputStream(BufferedInputStream(rawStream, 64 * 1024), charset).use { zis ->
            var entry: ZipEntry? = zis.nextEntry
            val buffer = ByteArray(64 * 1024)
            while (entry != null) {
                val entryName = entry.name.replace('\\', '/')
                if (charset == StandardCharsets.UTF_8 && entryName.contains('�')) {
                    throw IllegalArgumentException("Non-UTF8 ZIP entry name detected, fallback to GBK")
                }
                if (!entry.isDirectory && !entryName.startsWith("__MACOSX/") && !entryName.substringAfterLast('/').startsWith("._")) {
                    val cleanRel = sanitizeRelativePath(entryName)
                    if (cleanRel.isNotBlank()) {
                        val outFile = File(destDir, cleanRel)
                        if (outFile.canonicalPath.startsWith(canonicalRoot)) {
                            outFile.parentFile?.mkdirs()
                            outFile.outputStream().use { out ->
                                while (true) {
                                    val count = zis.read(buffer)
                                    if (count <= 0) break
                                    out.write(buffer, 0, count)
                                }
                            }
                            extractedCount++
                            if (extractedCount == 1 || extractedCount % 25 == 0) {
                                onProgress("正在解压第 $extractedCount 个文件…")
                            }
                        }
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return extractedCount > 0
    }

    private fun assembleDocumentsFromFiles(
        packId: String,
        packName: String,
        promptFiles: List<ImportedDiskFile>,
        imageFiles: List<ImportedDiskFile>,
        packDir: File,
    ): List<Naiv5Document> {
        val imageByNormalizedRel = imageFiles.associateBy { it.relativePath.lowercase() }
        val imageByFileName = imageFiles.groupBy { it.file.name.lowercase() }
        val imageByStem = imageFiles.groupBy { it.file.nameWithoutExtension.lowercase() }
        val usedCanonicalPaths = mutableSetOf<String>()
        val usedFileNames = mutableSetOf<String>()

        fun markImageUsed(path: String) {
            val f = File(path)
            usedCanonicalPaths.add(runCatching { f.canonicalPath }.getOrDefault(f.absolutePath))
            usedCanonicalPaths.add(f.absolutePath)
            usedFileNames.add(f.name.lowercase())
        }

        fun isImageUsed(file: File): Boolean {
            val canonical = runCatching { file.canonicalPath }.getOrDefault(file.absolutePath)
            return canonical in usedCanonicalPaths ||
                file.absolutePath in usedCanonicalPaths ||
                file.name.lowercase() in usedFileNames
        }

        val validPrompts = promptFiles
            .filter { pf ->
                val ext = pf.file.extension.lowercase()
                if (ext in promptExtensions) return@filter true
                val content = runCatching { pf.file.readText(StandardCharsets.UTF_8) }.getOrDefault("")
                Naiv5Parser.isLikelyPromptText(content) || imageByStem.containsKey(pf.file.nameWithoutExtension.lowercase())
            }
            .sortedWith { a, b -> NaturalSort.compare(a.relativePath, b.relativePath) }

        val docs = mutableListOf<Naiv5Document>()

        for (pf in validPrompts) {
            val content = runCatching { pf.file.readText(StandardCharsets.UTF_8) }.getOrNull() ?: continue
            val parsed = Naiv5Parser.parseDocument(
                text = content,
                fileName = pf.file.name,
                packId = packId,
                packName = packName,
                relativePath = pf.relativePath,
            )
            val docDir = pf.file.parentFile ?: packDir
            val resolvedImages = mutableListOf<Naiv5Image>()

            for ((idx, img) in parsed.images.withIndex()) {
                val resolvedPath = resolveImageSource(
                    src = img.sourceRef,
                    docDir = docDir,
                    packDir = packDir,
                    imageByRel = imageByNormalizedRel,
                    imageByName = imageByFileName,
                    cacheIndex = idx,
                    docId = parsed.id,
                )
                if (resolvedPath != null) {
                    markImageUsed(resolvedPath)
                }
                resolvedImages.add(img.copy(localPath = resolvedPath))
            }

            // Companion image matching when a .naiv5 has no explicit image links (or alongside same-stem files)
            val stem = pf.file.nameWithoutExtension.lowercase()
            val stemMatches = imageFiles.filter { imgFile ->
                val imgStem = imgFile.file.nameWithoutExtension.lowercase()
                (imgStem == stem || imgStem.startsWith("${stem}_") || imgStem.startsWith("${stem}-")) &&
                    !isImageUsed(imgFile.file)
            }
            for ((extraIdx, companion) in stemMatches.withIndex()) {
                markImageUsed(companion.file.absolutePath)
                resolvedImages.add(
                    Naiv5Image(
                        id = "companion-${parsed.id}-$extraIdx",
                        caption = companion.file.nameWithoutExtension,
                        rating = parsed.rating.level,
                        sourceRef = companion.relativePath,
                        localPath = companion.file.absolutePath,
                    ),
                )
            }

            docs.add(parsed.copy(images = resolvedImages))
        }

        // Handle remaining unreferenced images (including reading NovelAI PNG metadata!)
        val unreferenced = imageFiles.filter { !isImageUsed(it.file) }
        if (unreferenced.isNotEmpty()) {
            val embeddedPromptDocs = mutableListOf<Naiv5Document>()
            val plainImages = mutableListOf<ImportedDiskFile>()

            for (img in unreferenced) {
                val pngMeta = PngMetadataReader.readFromFile(img.file)
                if (pngMeta != null && (pngMeta.positive.isNotBlank() || pngMeta.negative.isNotBlank())) {
                    val prompt = Naiv5Prompt(
                        params = pngMeta.params,
                        positive = pngMeta.positive,
                        negative = pngMeta.negative,
                    )
                    val docId = "png-${UUID.randomUUID().toString().take(8)}"
                    embeddedPromptDocs.add(
                        Naiv5Document(
                            id = docId,
                            packId = packId,
                            packName = packName,
                            fileName = "${img.file.nameWithoutExtension}.naiv5",
                            relativePath = img.relativePath,
                            title = img.file.nameWithoutExtension,
                            note = if (pngMeta.software.isNotBlank()) "从 PNG 元数据提取 (${pngMeta.software})" else "从 PNG 元数据提取",
                            prompts = listOf(prompt),
                            images = listOf(
                                Naiv5Image(
                                    id = "img-$docId-0",
                                    caption = img.file.name,
                                    rating = RatingLevel.G,
                                    sourceRef = img.relativePath,
                                    localPath = img.file.absolutePath,
                                ),
                            ),
                            rawContent = Naiv5Parser.buildDrawCommand(prompt),
                        ),
                    )
                } else {
                    plainImages.add(img)
                }
            }

            docs.addAll(embeddedPromptDocs)

            if (plainImages.isNotEmpty()) {
                val galleryId = "gallery-${UUID.randomUUID().toString().take(8)}"
                docs.add(
                    Naiv5Document(
                        id = galleryId,
                        packId = packId,
                        packName = packName,
                        fileName = "$packName.naiv5",
                        relativePath = packName,
                        title = "$packName · 图库",
                        note = "共导入 ${plainImages.size} 张未绑定 .naiv5 的图片文件",
                        prompts = emptyList(),
                        images = plainImages.mapIndexed { idx, img ->
                            Naiv5Image(
                                id = "img-$galleryId-$idx",
                                caption = img.file.nameWithoutExtension,
                                rating = RatingLevel.G,
                                sourceRef = img.relativePath,
                                localPath = img.file.absolutePath,
                            )
                        },
                        rawContent = "",
                    ),
                )
            }
        }

        return docs
    }

    private fun resolveImageSource(
        src: String,
        docDir: File,
        packDir: File,
        imageByRel: Map<String, ImportedDiskFile>,
        imageByName: Map<String, List<ImportedDiskFile>>,
        cacheIndex: Int,
        docId: String,
    ): String? {
        val trimmed = src.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
            return null // Coil loads remote URLs directly from sourceRef
        }
        if (trimmed.startsWith("data:image/", ignoreCase = true)) {
            return decodeDataUrlToFile(trimmed, packDir, docId, cacheIndex)?.absolutePath
        }

        val decoded = runCatching { URLDecoder.decode(trimmed, "UTF-8") }.getOrDefault(trimmed)
        val normalized = decoded
            .removePrefix("file:///")
            .removePrefix("file://")
            .replace('\\', '/')
            .removePrefix("./")

        // 1. Direct relative path against the .naiv5 document's directory (canonical relative resolution)
        val canonicalPackRoot = packDir.canonicalPath + File.separator
        if (!Regex("""^[A-Za-z]:/""").containsMatchIn(normalized) && !normalized.startsWith("/")) {
            val rawCandidate = File(docDir, normalized)
            val canonicalCandidate = runCatching { rawCandidate.canonicalFile }.getOrNull()
            if (canonicalCandidate != null &&
                canonicalCandidate.path.startsWith(canonicalPackRoot) &&
                rawCandidate.exists() &&
                rawCandidate.isFile
            ) {
                return rawCandidate.absolutePath
            }
            val packCandidate = File(packDir, normalized)
            if (packCandidate.isFile && packCandidate.canonicalPath.startsWith(canonicalPackRoot)) {
                return packCandidate.absolutePath
            }
        }

        // 2. Match exact relative path or progressively shorter trailing path suffixes
        //    (handles both `assets/foo.png` and legacy Windows paths like `C:/.../converted/assets/foo.png`)
        val segments = normalized.split('/').filter { it.isNotBlank() && it != "." && it != ".." }
        for (start in segments.indices) {
            val suffix = segments.subList(start, segments.size).joinToString("/")
            val suffixLower = suffix.lowercase()
            imageByRel[suffixLower]?.let { return it.file.absolutePath }
            val bySuffixInPack = File(packDir, suffix)
            if (bySuffixInPack.exists() && bySuffixInPack.isFile) {
                return bySuffixInPack.absolutePath
            }
        }

        // 3. Filename fallback
        val fileNameOnly = segments.lastOrNull()?.lowercase().orEmpty()
        if (fileNameOnly.isNotEmpty()) {
            imageByName[fileNameOnly]?.firstOrNull()?.let { return it.file.absolutePath }
        }

        return null
    }

    private fun decodeDataUrlToFile(
        dataUrl: String,
        packDir: File,
        docId: String,
        index: Int,
    ): File? {
        val comma = dataUrl.indexOf(',')
        if (comma <= 0) return null
        val header = dataUrl.substring(5, comma).lowercase()
        if (!header.contains("base64")) return null
        val ext = when {
            header.contains("png") -> "png"
            header.contains("webp") -> "webp"
            header.contains("gif") -> "gif"
            else -> "jpg"
        }
        val bytes = runCatching { Base64.decode(dataUrl.substring(comma + 1), Base64.DEFAULT) }.getOrNull()
            ?: return null
        val cacheDir = File(packDir, "_embedded").apply { mkdirs() }
        val out = File(cacheDir, "${docId.take(8)}_$index.$ext")
        out.writeBytes(bytes)
        return out
    }

    private fun resolveDisplayName(uri: Uri): String {
        val displayName = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
            }
        }.getOrNull()
        return sanitizeRelativePath(displayName ?: uri.lastPathSegment.orEmpty()).substringAfterLast('/')
            .ifBlank { "导入文件" }
    }

    private fun <T> readUri(uri: Uri, read: (BufferedInputStream) -> T?): T? {
        return try {
            context.contentResolver.openInputStream(uri)?.buffered()?.use(read)
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private fun copyUriToFile(uri: Uri, dest: File): Boolean {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            } ?: return false
            true
        }.getOrDefault(false)
    }

    private fun sanitizeRelativePath(raw: String): String {
        return raw.replace('\\', '/')
            .split('/')
            .filter { it.isNotBlank() && it != "." && it != ".." }
            .joinToString("/")
    }

    private fun uniqueFile(dir: File, name: String): File {
        val base = File(dir, name)
        if (!base.exists()) return base
        val stem = base.nameWithoutExtension
        val ext = base.extension
        var counter = 1
        while (true) {
            val candidate = File(dir, if (ext.isNotEmpty()) "${stem}_$counter.$ext" else "${stem}_$counter")
            if (!candidate.exists()) return candidate
            counter++
        }
    }

    private data class ImportedDiskFile(
        val relativePath: String,
        val file: File,
    )
}

internal fun BufferedInputStream.hasZipSignature(): Boolean {
    mark(4)
    val prefix = read() == 0x50 && read() == 0x4B
    val third = read()
    val fourth = read()
    reset()
    return prefix && ((third == 3 && fourth == 4) || (third == 5 && fourth == 6) || (third == 7 && fourth == 8))
}
