package com.mokidown.novelaiv5.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.util.AtomicFile
import com.mokidown.novelaiv5.model.AppSettings
import com.mokidown.novelaiv5.model.FileRating
import com.mokidown.novelaiv5.model.LibrarySearch
import com.mokidown.novelaiv5.model.LibrarySelection
import com.mokidown.novelaiv5.model.Naiv5Document
import com.mokidown.novelaiv5.model.NewDocumentDraft
import com.mokidown.novelaiv5.model.PromptPack
import com.mokidown.novelaiv5.model.RatingLevel
import com.mokidown.novelaiv5.model.SearchMode
import com.mokidown.novelaiv5.model.SlideItem
import com.mokidown.novelaiv5.model.imageSelectionId
import com.mokidown.novelaiv5.parser.Naiv5Parser
import com.mokidown.novelaiv5.parser.NaturalSort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException

@Serializable
data class LibrarySnapshot(
    val packs: List<PromptPack> = emptyList(),
    val documents: List<Naiv5Document> = emptyList(),
)

class LibraryRepository(context: Context) {

    private val appContext = context.applicationContext
    private val packsDir = File(appContext.filesDir, "packs").apply { mkdirs() }
    private val libraryFile = File(appContext.filesDir, "library_v1.json")
    private val libraryStorage = AtomicFile(libraryFile)
    private val settingsFile = File(appContext.filesDir, "settings_v1.json")
    private val sampleSeedFile = File(appContext.filesDir, "sample_pack_version.txt")
    private val importer = BatchImporter(appContext)
    private val mutex = Mutex()

    private val json = Json {
        prettyPrint = false
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun loadInitialData(): Pair<LibrarySnapshot, AppSettings> = withContext(Dispatchers.IO) {
        mutex.withLock {
            val settings = readSettingsLocked()
            val snapshot = readLibraryLocked()
            val reseed = readSampleSeedVersion() != SamplePackSeeder.SEED_VERSION
            val reseeded = if (reseed) replaceDemoPackLocked(snapshot) else snapshot
            val healed = healSnapshotLocked(reseeded)
            if (reseed || healed != reseeded) writeLibraryLocked(healed)
            if (reseed) writeSampleSeedVersion()
            healed to settings
        }
    }

    /**
     * Self-heals previously imported packs where symlink mismatch (/data/user/0 vs /data/data)
     * caused images already referenced by .naiv5 documents to be duplicated as G-rated png-* or gallery-* docs.
     */
    private fun healSnapshotLocked(snapshot: LibrarySnapshot): LibrarySnapshot {
        val docsByPack = snapshot.documents.groupBy { it.packId }
        val cleanedDocs = mutableListOf<Naiv5Document>()

        for (doc in snapshot.documents) {
            val packDocs = docsByPack[doc.packId].orEmpty()
            val primaryDocs = packDocs.filterNot { it.id.startsWith("png-") || it.id.startsWith("gallery-") }
            if (primaryDocs.isNotEmpty() && (doc.id.startsWith("png-") || doc.id.startsWith("gallery-"))) {
                val usedNames = primaryDocs.flatMap { pd ->
                    pd.images.mapNotNull { img ->
                        img.localPath?.substringAfterLast('/')?.substringAfterLast('\\')?.lowercase()
                            ?: img.sourceRef.substringAfterLast('/').substringAfterLast('\\').lowercase()
                    }
                }.toSet()
                val remainingImages = doc.images.filterNot { img ->
                    val name = img.localPath?.substringAfterLast('/')?.substringAfterLast('\\')?.lowercase()
                        ?: img.sourceRef.substringAfterLast('/').substringAfterLast('\\').lowercase()
                    name in usedNames
                }
                if (remainingImages.isEmpty()) {
                    continue // Drop duplicate G-rated shadow document
                }
                cleanedDocs.add(doc.copy(images = remainingImages))
            } else {
                // Ensure images inside rated documents inherit the file's rating if not explicitly marked G
                val hasExplicitG = doc.rawContent.contains(Regex("""rating\s*:\s*G\b""", RegexOption.IGNORE_CASE))
                val fixedImages = doc.images.map { img ->
                    if (!hasExplicitG && img.rating == RatingLevel.G && doc.rating.level != RatingLevel.G) {
                        img.copy(rating = doc.rating.level)
                    } else {
                        img
                    }
                }
                cleanedDocs.add(doc.copy(images = fixedImages))
            }
        }

        val cleanedByPack = cleanedDocs.groupBy { it.packId }
        val updatedPacks = snapshot.packs.map { pack ->
            val pDocs = cleanedByPack[pack.id].orEmpty()
            pack.copy(
                documentCount = pDocs.size,
                imageCount = pDocs.sumOf { it.images.size },
            )
        }

        return snapshot.copy(packs = updatedPacks, documents = cleanedDocs)
    }

    suspend fun saveSettings(settings: AppSettings) = withContext(Dispatchers.IO) {
        mutex.withLock {
            settingsFile.writeText(json.encodeToString(settings))
        }
    }

    suspend fun importUris(
        uris: List<Uri>,
        onProgress: (String) -> Unit = {},
    ): Pair<LibrarySnapshot, ImportBatchResult> = persistImport {
        importer.importMultipleUris(uris, packsDir, onProgress)
    }

    suspend fun importFolderTree(
        treeUri: Uri,
        onProgress: (String) -> Unit = {},
    ): Pair<LibrarySnapshot, ImportBatchResult> = persistImport {
        importer.importFolderTree(treeUri, packsDir, onProgress)
    }

    suspend fun createDocument(
        draft: NewDocumentDraft,
        imageUris: List<Uri>,
    ): Pair<LibrarySnapshot, ImportBatchResult> = persistImport {
        importer.createDocument(draft, imageUris, packsDir)
    }

    // Finish writing an import even if the activity that received the file is closed.
    private suspend fun persistImport(
        import: suspend () -> ImportBatchResult,
    ): Pair<LibrarySnapshot, ImportBatchResult> = withContext(Dispatchers.IO + NonCancellable) {
        mutex.withLock {
            val current = readLibraryLocked()
            val result = import()
            val knownArchives = current.packs.mapNotNull { it.archiveSha256 }.toMutableSet()
            val newPacks = result.packs.filter { pack ->
                val hash = pack.archiveSha256
                hash == null || knownArchives.add(hash)
            }
            val newIds = newPacks.mapTo(mutableSetOf()) { it.id }
            val newDocs = result.documents.filter { it.packId in newIds }
            val next = current.copy(
                packs = newPacks + current.packs,
                documents = newDocs + current.documents,
            )
            try {
                if (newPacks.isNotEmpty()) writeLibraryLocked(next)
            } catch (error: Exception) {
                result.packs.forEach { File(packsDir, it.id).deleteRecursively() }
                throw error
            }
            val duplicates = result.packs.filterNot { it.id in newIds }
            duplicates.forEach { File(packsDir, it.id).deleteRecursively() }
            next to result.copy(packs = newPacks, documents = newDocs, duplicateArchives = duplicates.size)
        }
    }

    suspend fun toggleFavorite(documentId: String): LibrarySnapshot = withContext(Dispatchers.IO) {
        mutex.withLock {
            val current = readLibraryLocked()
            val next = current.copy(
                documents = current.documents.map { doc ->
                    if (doc.id == documentId) doc.copy(isFavorite = !doc.isFavorite) else doc
                },
            )
            writeLibraryLocked(next)
            next
        }
    }

    suspend fun updateNote(documentId: String, nextNote: String): LibrarySnapshot = withContext(Dispatchers.IO) {
        mutex.withLock {
            val current = readLibraryLocked()
            val next = current.copy(
                documents = current.documents.map { doc ->
                    if (doc.id == documentId) doc.copy(note = nextNote.trim()) else doc
                },
            )
            writeLibraryLocked(next)
            next
        }
    }

    suspend fun updateRawSource(documentId: String, nextRawContent: String): LibrarySnapshot =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val current = readLibraryLocked()
                var changedPackId: String? = null
                val nextDocuments = current.documents.map { doc ->
                    if (doc.id != documentId) {
                        doc
                    } else {
                        changedPackId = doc.packId
                        val reparsed = Naiv5Parser.parseDocument(
                            text = nextRawContent,
                            fileName = doc.fileName,
                            packId = doc.packId,
                            packName = doc.packName,
                            relativePath = doc.relativePath,
                            id = doc.id,
                        )
                        val packDir = File(packsDir, doc.packId)
                        val docDir = doc.relativePath
                            .takeIf { it.isNotBlank() && !doc.id.startsWith("png-") && !doc.id.startsWith("gallery-") }
                            ?.let { File(packDir, it).parentFile }
                            ?: packDir
                        val existingByRef = doc.images.associateBy { it.sourceRef.trim().lowercase() }
                        val existingByName = doc.images.associateBy {
                            it.sourceRef.substringAfterLast('/').substringAfterLast('\\').lowercase()
                        }
                        val resolvedImages = if (
                            reparsed.images.isEmpty() &&
                            (doc.id.startsWith("png-") || doc.id.startsWith("gallery-"))
                        ) {
                            doc.images
                        } else {
                            val parsedResolved = reparsed.images.map { img ->
                                val cleanRef = img.sourceRef.trim().removePrefix("./")
                                val existing = existingByRef[img.sourceRef.trim().lowercase()]
                                    ?: existingByName[cleanRef.substringAfterLast('/').substringAfterLast('\\').lowercase()]
                                val candidatePath = existing?.localPath
                                    ?: ownedFile(File(docDir, cleanRef).path)?.absolutePath
                                    ?: ownedFile(File(packDir, cleanRef).path)?.absolutePath
                                img.copy(localPath = candidatePath)
                            }
                            val parsedRefs = parsedResolved.mapTo(mutableSetOf()) { it.sourceRef.trim().lowercase() }
                            val companions = doc.images.filter {
                                it.id.startsWith("companion-") && it.sourceRef.trim().lowercase() !in parsedRefs
                            }
                            parsedResolved + companions
                        }
                        val updatedDoc = reparsed.copy(
                            images = resolvedImages,
                            importedAt = doc.importedAt,
                            isFavorite = doc.isFavorite,
                        )
                        persistDocumentSourceIfWritable(updatedDoc)
                        updatedDoc
                    }
                }
                val nextPacks = if (changedPackId == null) {
                    current.packs
                } else {
                    val byPack = nextDocuments.groupBy { it.packId }
                    current.packs.map { pack ->
                        if (pack.id != changedPackId) {
                            pack
                        } else {
                            val pDocs = byPack[pack.id].orEmpty()
                            pack.copy(
                                documentCount = pDocs.size,
                                imageCount = pDocs.sumOf { it.images.size },
                                archiveSha256 = null,
                            )
                        }
                    }
                }
                val next = current.copy(packs = nextPacks, documents = nextDocuments)
                writeLibraryLocked(next)
                next
            }
        }

    suspend fun updateImageRating(
        documentId: String,
        imageId: String,
        rating: RatingLevel,
    ): LibrarySnapshot = withContext(Dispatchers.IO) {
        mutex.withLock {
            val current = readLibraryLocked()
            val next = current.copy(
                documents = current.documents.map { doc ->
                    if (doc.id != documentId) {
                        doc
                    } else {
                        val updatedDoc = applyImageRating(doc, setOf(imageId), rating)
                        persistDocumentSourceIfWritable(updatedDoc)
                        updatedDoc
                    }
                },
            )
            writeLibraryLocked(next)
            next
        }
    }

    suspend fun updateDocumentRating(
        documentId: String,
        rating: FileRating,
        syncImages: Boolean = false,
    ): LibrarySnapshot = withContext(Dispatchers.IO) {
        mutex.withLock {
            val current = readLibraryLocked()
            val next = current.copy(
                documents = current.documents.map { doc ->
                    if (doc.id != documentId) {
                        doc
                    } else {
                        val updatedDoc = applyDocumentRating(doc, rating, syncImages)
                        persistDocumentSourceIfWritable(updatedDoc)
                        updatedDoc
                    }
                },
            )
            writeLibraryLocked(next)
            next
        }
    }

    suspend fun batchUpdateDocumentRatings(
        documentIds: Set<String>,
        rating: FileRating,
        syncImages: Boolean = true,
    ): LibrarySnapshot = withContext(Dispatchers.IO) {
        mutex.withLock {
            val current = readLibraryLocked()
            val next = current.copy(
                documents = current.documents.map { doc ->
                    if (doc.id !in documentIds) {
                        doc
                    } else {
                        val updatedDoc = applyDocumentRating(doc, rating, syncImages)
                        persistDocumentSourceIfWritable(updatedDoc)
                        updatedDoc
                    }
                },
            )
            writeLibraryLocked(next)
            next
        }
    }

    suspend fun batchUpdateImageRatings(
        imageSelectionIds: Set<String>,
        rating: RatingLevel,
    ): LibrarySnapshot = withContext(Dispatchers.IO) {
        mutex.withLock {
            val current = readLibraryLocked()
            val next = current.copy(
                documents = current.documents.map { doc ->
                    val matchingImageIds = doc.images
                        .filter { imageSelectionId(doc.id, it.id) in imageSelectionIds }
                        .mapTo(mutableSetOf()) { it.id }
                    if (matchingImageIds.isEmpty()) {
                        doc
                    } else {
                        val updatedDoc = applyImageRating(doc, matchingImageIds, rating)
                        persistDocumentSourceIfWritable(updatedDoc)
                        updatedDoc
                    }
                },
            )
            writeLibraryLocked(next)
            next
        }
    }

    private fun applyImageRating(
        doc: Naiv5Document,
        targetImageIds: Set<String>,
        rating: RatingLevel,
    ): Naiv5Document {
        var nextContent = doc.rawContent
        val nextImages = doc.images.map { img ->
            if (img.id !in targetImageIds) {
                img
            } else {
                if (nextContent.isNotBlank() && img.lineIndex >= 0) {
                    nextContent = Naiv5Parser.withUpdatedImageRating(nextContent, img.lineIndex, rating)
                }
                img.copy(rating = rating)
            }
        }
        return doc.copy(images = nextImages, rawContent = nextContent)
    }

    private fun applyDocumentRating(
        doc: Naiv5Document,
        rating: FileRating,
        syncImages: Boolean,
    ): Naiv5Document {
        val baseImages = if (syncImages) {
            doc.images.map { it.copy(rating = rating.level) }
        } else {
            doc.images
        }
        val (contentAfterDocRating, shiftedImages) = Naiv5Parser.withUpdatedDocumentRating(
            rawContent = doc.rawContent,
            rating = rating,
            images = baseImages,
        )
        var nextContent = contentAfterDocRating
        if (syncImages && nextContent.isNotBlank()) {
            for (img in shiftedImages) {
                if (img.lineIndex >= 0) {
                    nextContent = Naiv5Parser.withUpdatedImageRating(nextContent, img.lineIndex, rating.level)
                }
            }
        }
        return doc.copy(
            rating = rating,
            images = shiftedImages,
            rawContent = nextContent,
        )
    }

    private fun persistDocumentSourceIfWritable(doc: Naiv5Document) {
        if (doc.rawContent.isBlank()) return
        if (doc.id.startsWith("png-") || doc.id.startsWith("gallery-")) return
        val rel = doc.relativePath.takeIf { it.isNotBlank() } ?: return
        val ext = rel.substringAfterLast('.', "").lowercase()
        if (ext !in setOf("naiv5", "txt", "md")) return
        val file = ownedFile(File(File(packsDir, doc.packId), rel).path) ?: return
        runCatching { file.writeText(doc.rawContent) }
    }

    suspend fun deletePack(packId: String): LibrarySnapshot = withContext(Dispatchers.IO) {
        mutex.withLock {
            val current = readLibraryLocked()
            val next = current.copy(
                packs = current.packs.filterNot { it.id == packId },
                documents = current.documents.filterNot { it.packId == packId },
            )
            writeLibraryLocked(next)
            File(packsDir, packId).deleteRecursively()
            next
        }
    }

    suspend fun deleteSelection(selection: LibrarySelection): Pair<LibrarySnapshot, Int> =
        withContext(Dispatchers.IO + NonCancellable) {
            mutex.withLock {
                val current = readLibraryLocked()
                val changedPacks = mutableSetOf<String>()
                val removedFiles = mutableSetOf<File>()
                var removed = 0
                val documents = current.documents.mapNotNull { doc ->
                    if (!selection.imagesOnly && doc.id in selection.keys) {
                        removed++
                        changedPacks.add(doc.packId)
                        documentFiles(doc).forEach(removedFiles::add)
                        return@mapNotNull null
                    }
                    if (!selection.imagesOnly) return@mapNotNull doc
                    val deleted = doc.images.filter { imageSelectionId(doc.id, it.id) in selection.keys }
                    if (deleted.isEmpty()) return@mapNotNull doc
                    removed += deleted.size
                    changedPacks.add(doc.packId)
                    deleted.mapNotNullTo(removedFiles) { ownedFile(it.localPath) }
                    val kept = doc.images - deleted.toSet()
                    if (kept.isEmpty() && doc.prompts.isEmpty() && doc.rawContent.isBlank()) return@mapNotNull null
                    val deletedLines = deleted.mapNotNull { it.lineIndex.takeIf { index -> index >= 0 } }.toSet()
                    doc.copy(
                        images = kept.map { image ->
                            image.copy(lineIndex = image.lineIndex - deletedLines.count { it < image.lineIndex })
                        },
                        rawContent = doc.rawContent.lineSequence()
                            .filterIndexed { index, _ -> index !in deletedLines }
                            .joinToString("\n"),
                    )
                }
                if (removed == 0) return@withLock current to 0
                val byPack = documents.groupBy { it.packId }
                val emptiedPacks = changedPacks.filterNot(byPack::containsKey)
                val packs = current.packs.filterNot { it.id in emptiedPacks }.map { pack ->
                    if (pack.id !in changedPacks) return@map pack
                    val remaining = byPack.getValue(pack.id)
                    pack.copy(
                        documentCount = remaining.size,
                        imageCount = remaining.sumOf { it.images.size },
                        archiveSha256 = null,
                    )
                }
                val next = LibrarySnapshot(packs, documents)
                val retainedFiles = documents.flatMap { documentFiles(it) }.toSet()
                writeLibraryLocked(next)
                (removedFiles - retainedFiles).forEach { it.delete() }
                emptiedPacks.forEach { id ->
                    val dir = File(packsDir, id).canonicalFile
                    if (dir.parentFile == packsDir.canonicalFile) dir.deleteRecursively()
                }
                next to removed
            }
        }

    suspend fun exportSelection(selection: LibrarySelection, destination: Uri): LibraryExportResult =
        withContext(Dispatchers.IO) {
            val archive = File.createTempFile("moki-export-", ".zip", appContext.cacheDir)
            try {
                val result = mutex.withLock {
                    val current = readLibraryLocked()
                    archive.outputStream().use { output ->
                        LibraryExporter.write(output, current.documents, selection) { ownedFile(it.localPath) }
                    }
                }
                val destinationStream = appContext.contentResolver.openOutputStream(destination, "wt")
                    ?: throw IOException("Cannot open export destination")
                destinationStream.use { output -> archive.inputStream().use { it.copyTo(output) } }
                result
            } catch (error: Exception) {
                // CreateDocument supplies a new file. Remove that empty or partial export if supported.
                runCatching { DocumentsContract.deleteDocument(appContext.contentResolver, destination) }
                throw error
            } finally {
                archive.delete()
            }
        }

    suspend fun downloadImages(ids: List<String>, folderUri: Uri?): Int = withContext(Dispatchers.IO) {
        val selectedIds = ids.toSet()
        val images = mutex.withLock {
            readLibraryLocked().documents.flatMap { document ->
                document.images.mapNotNull { image ->
                    val id = imageSelectionId(document.id, image.id)
                    if (id in selectedIds) id to image else null
                }
            }.toMap()
        }
        ImageDownloads(appContext).save(ids.distinct().mapNotNull(images::get), folderUri) { ownedFile(it.localPath) }
    }

    private fun documentFiles(doc: Naiv5Document): List<File> = buildList {
        doc.images.mapNotNullTo(this) { ownedFile(it.localPath) }
        doc.relativePath.takeIf { it.isNotBlank() }?.let { path ->
            ownedFile(File(File(packsDir, doc.packId), path).path)?.let(::add)
        }
    }

    private fun ownedFile(path: String?): File? {
        val file = path?.let { File(it).canonicalFile } ?: return null
        return file.takeIf { it.isFile && it.path.startsWith(packsDir.canonicalPath + File.separator) }
    }

    suspend fun restoreDemoPack(): LibrarySnapshot = withContext(Dispatchers.IO) {
        mutex.withLock {
            val current = readLibraryLocked()
            val next = replaceDemoPackLocked(current)
            writeLibraryLocked(next)
            writeSampleSeedVersion()
            next
        }
    }

    /** Replaces the demo pack entries with a fresh copy of the samples bundled in the APK. */
    private fun replaceDemoPackLocked(snapshot: LibrarySnapshot): LibrarySnapshot {
        val (demoPack, demoDocs) = SamplePackSeeder.createDemoPack(appContext, packsDir)
        return snapshot.copy(
            packs = snapshot.packs.filterNot { it.id == SamplePackSeeder.DEMO_PACK_ID } + demoPack,
            documents = snapshot.documents.filterNot { it.packId == SamplePackSeeder.DEMO_PACK_ID } + demoDocs,
        )
    }

    fun buildSlides(
        documents: List<Naiv5Document>,
        settings: AppSettings,
        filterPackId: String? = null,
        onlyDocumentId: String? = null,
        onlyFavorites: Boolean = false,
        searchQuery: String = "",
    ): List<SlideItem> {
        val search = LibrarySearch(searchQuery)
        val slides = mutableListOf<SlideItem>()
        val orderedDocs = documents.sortedWith { a, b -> NaturalSort.compare(a.fileName, b.fileName) }

        for (doc in orderedDocs) {
            if (onlyDocumentId != null && doc.id != onlyDocumentId) continue
            if (filterPackId != null && doc.packId != filterPackId) continue
            if (onlyFavorites && !doc.isFavorite) continue

            val visibility = Naiv5Parser.resolveFileRatingVisibility(doc.rating, settings.maxRatingLevel)
            if (visibility.hidden && !settings.showRedactedPlaceholders) continue

            if (!search.matchesSlideDocument(doc)) continue

            val primaryPrompt = doc.prompts.firstOrNull()
            val (mergedPos, mergedNeg) = Naiv5Parser.mergePromptSections(primaryPrompt)
            val drawCmd = Naiv5Parser.buildDrawCommand(primaryPrompt)

            for (image in doc.images) {
                if (doc.search.mode == SearchMode.ALL && !search.matchesImage(image.rating)) continue
                val allowed = !visibility.hidden &&
                    Naiv5Parser.isRatingAllowed(image.rating, visibility.imageRatingLimit)
                if (!allowed && !settings.showRedactedPlaceholders) continue

                slides.add(
                    SlideItem(
                        id = imageSelectionId(doc.id, image.id),
                        documentId = doc.id,
                        documentTitle = doc.displayTitle,
                        packName = doc.packName,
                        fileRating = doc.rating,
                        image = image,
                        effectiveImageLimit = visibility.imageRatingLimit,
                        isAllowed = allowed,
                        primaryPrompt = primaryPrompt,
                        mergedPositive = mergedPos,
                        mergedNegative = mergedNeg,
                        drawCommand = drawCmd,
                        note = doc.note,
                    ),
                )
            }
        }
        return slides
    }

    private fun readLibraryLocked(): LibrarySnapshot {
        val stream = try {
            libraryStorage.openRead()
        } catch (error: FileNotFoundException) {
            if (libraryFile.exists()) throw error
            null
        }
        if (stream != null) return stream.bufferedReader().use { json.decodeFromString(it.readText()) }
        val (demoPack, demoDocs) = SamplePackSeeder.createDemoPack(appContext, packsDir)
        val snapshot = LibrarySnapshot(packs = listOf(demoPack), documents = demoDocs)
        writeLibraryLocked(snapshot)
        writeSampleSeedVersion()
        return snapshot
    }

    private fun readSampleSeedVersion(): Int =
        runCatching { sampleSeedFile.readText().trim().toInt() }.getOrDefault(0)

    private fun writeSampleSeedVersion() {
        runCatching { sampleSeedFile.writeText(SamplePackSeeder.SEED_VERSION.toString()) }
    }

    private fun writeLibraryLocked(snapshot: LibrarySnapshot) {
        val data = json.encodeToString(snapshot).toByteArray()
        val stream = libraryStorage.startWrite()
        try {
            stream.write(data)
            libraryStorage.finishWrite(stream)
        } catch (error: Exception) {
            libraryStorage.failWrite(stream)
            throw error
        }
    }

    private fun readSettingsLocked(): AppSettings {
        if (!settingsFile.exists()) return AppSettings()
        return runCatching {
            json.decodeFromString<AppSettings>(settingsFile.readText())
        }.getOrDefault(AppSettings())
    }
}
