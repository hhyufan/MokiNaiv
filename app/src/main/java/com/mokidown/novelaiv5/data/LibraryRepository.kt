package com.mokidown.novelaiv5.data

import android.content.Context
import android.net.Uri
import com.mokidown.novelaiv5.model.AppSettings
import com.mokidown.novelaiv5.model.Naiv5Document
import com.mokidown.novelaiv5.model.PromptPack
import com.mokidown.novelaiv5.model.RatingLevel
import com.mokidown.novelaiv5.model.SlideItem
import com.mokidown.novelaiv5.parser.Naiv5Parser
import com.mokidown.novelaiv5.parser.NaturalSort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class LibrarySnapshot(
    val packs: List<PromptPack> = emptyList(),
    val documents: List<Naiv5Document> = emptyList(),
)

class LibraryRepository(context: Context) {

    private val appContext = context.applicationContext
    private val packsDir = File(appContext.filesDir, "packs").apply { mkdirs() }
    private val libraryFile = File(appContext.filesDir, "library_v1.json")
    private val settingsFile = File(appContext.filesDir, "settings_v1.json")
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
            var snapshot = readLibraryLocked()
            if (snapshot.packs.isEmpty() && snapshot.documents.isEmpty() && !libraryFile.exists()) {
                val (demoPack, demoDocs) = SamplePackSeeder.createDemoPack(packsDir)
                snapshot = LibrarySnapshot(packs = listOf(demoPack), documents = demoDocs)
                writeLibraryLocked(snapshot)
            } else {
                val healed = healSnapshotLocked(snapshot)
                if (healed != snapshot) {
                    snapshot = healed
                    writeLibraryLocked(snapshot)
                }
            }
            snapshot to settings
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
    ): Pair<LibrarySnapshot, ImportBatchResult> {
        val result = importer.importMultipleUris(uris, packsDir, onProgress)
        val snapshot = mutex.withLock {
            val current = readLibraryLocked()
            val incomingNames = result.packs.map { it.name }.toSet()
            val replacedPacks = current.packs.filter { it.name in incomingNames }
            replacedPacks.forEach { File(packsDir, it.id).deleteRecursively() }
            val replacedIds = replacedPacks.map { it.id }.toSet()
            val next = current.copy(
                packs = result.packs + current.packs.filterNot { it.id in replacedIds },
                documents = result.documents + current.documents.filterNot { it.packId in replacedIds },
            )
            writeLibraryLocked(next)
            next
        }
        return snapshot to result
    }

    suspend fun importFolderTree(
        treeUri: Uri,
        onProgress: (String) -> Unit = {},
    ): Pair<LibrarySnapshot, ImportBatchResult> {
        val result = importer.importFolderTree(treeUri, packsDir, onProgress)
        val snapshot = mutex.withLock {
            val current = readLibraryLocked()
            val incomingNames = result.packs.map { it.name }.toSet()
            val replacedPacks = current.packs.filter { it.name in incomingNames }
            replacedPacks.forEach { File(packsDir, it.id).deleteRecursively() }
            val replacedIds = replacedPacks.map { it.id }.toSet()
            val next = current.copy(
                packs = result.packs + current.packs.filterNot { it.id in replacedIds },
                documents = result.documents + current.documents.filterNot { it.packId in replacedIds },
            )
            writeLibraryLocked(next)
            next
        }
        return snapshot to result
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

    suspend fun updateImageRating(
        documentId: String,
        imageId: String,
        rating: RatingLevel,
    ): LibrarySnapshot = withContext(Dispatchers.IO) {
        mutex.withLock {
            val current = readLibraryLocked()
            val next = current.copy(
                documents = current.documents.map { doc ->
                    if (doc.id != documentId) doc
                    else doc.copy(
                        images = doc.images.map { img ->
                            if (img.id == imageId) img.copy(rating = rating) else img
                        },
                    )
                },
            )
            writeLibraryLocked(next)
            next
        }
    }

    suspend fun deletePack(packId: String): LibrarySnapshot = withContext(Dispatchers.IO) {
        mutex.withLock {
            val current = readLibraryLocked()
            File(packsDir, packId).deleteRecursively()
            val next = current.copy(
                packs = current.packs.filterNot { it.id == packId },
                documents = current.documents.filterNot { it.packId == packId },
            )
            writeLibraryLocked(next)
            next
        }
    }

    suspend fun restoreDemoPack(): LibrarySnapshot = withContext(Dispatchers.IO) {
        mutex.withLock {
            val current = readLibraryLocked()
            val (demoPack, demoDocs) = SamplePackSeeder.createDemoPack(packsDir)
            val filteredPacks = current.packs.filterNot { it.id == SamplePackSeeder.DEMO_PACK_ID }
            val filteredDocs = current.documents.filterNot { it.packId == SamplePackSeeder.DEMO_PACK_ID }
            val next = current.copy(
                packs = filteredPacks + demoPack,
                documents = filteredDocs + demoDocs,
            )
            writeLibraryLocked(next)
            next
        }
    }

    fun buildSlides(
        documents: List<Naiv5Document>,
        settings: AppSettings,
        filterPackId: String? = null,
        onlyDocumentId: String? = null,
        onlyFavorites: Boolean = false,
        searchQuery: String = "",
    ): List<SlideItem> {
        val query = searchQuery.trim().lowercase()
        val slides = mutableListOf<SlideItem>()
        val orderedDocs = documents.sortedWith { a, b -> NaturalSort.compare(a.fileName, b.fileName) }

        for (doc in orderedDocs) {
            if (onlyDocumentId != null && doc.id != onlyDocumentId) continue
            if (filterPackId != null && doc.packId != filterPackId) continue
            if (onlyFavorites && !doc.isFavorite) continue

            val visibility = Naiv5Parser.resolveFileRatingVisibility(doc.rating, settings.maxRatingLevel)
            if (visibility.hidden && !settings.showRedactedPlaceholders) continue

            if (query.isNotEmpty()) {
                val hay = buildString {
                    append(doc.displayTitle).append(' ')
                    append(doc.packName).append(' ')
                    append(doc.note).append(' ')
                    doc.prompts.forEach { p ->
                        append(p.positive).append(' ').append(p.negative).append(' ')
                    }
                    doc.images.forEach { append(it.caption).append(' ') }
                }.lowercase()
                if (!hay.contains(query)) continue
            }

            val primaryPrompt = doc.prompts.firstOrNull()
            val (mergedPos, mergedNeg) = Naiv5Parser.mergePromptSections(primaryPrompt)
            val drawCmd = Naiv5Parser.buildDrawCommand(primaryPrompt)

            for (image in doc.images) {
                val allowed = !visibility.hidden &&
                    Naiv5Parser.isRatingAllowed(image.rating, visibility.imageRatingLimit)
                if (!allowed && !settings.showRedactedPlaceholders) continue

                slides.add(
                    SlideItem(
                        id = "${doc.id}::${image.id}",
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
        if (!libraryFile.exists()) return LibrarySnapshot()
        return runCatching {
            json.decodeFromString<LibrarySnapshot>(libraryFile.readText())
        }.getOrDefault(LibrarySnapshot())
    }

    private fun writeLibraryLocked(snapshot: LibrarySnapshot) {
        libraryFile.writeText(json.encodeToString(snapshot))
    }

    private fun readSettingsLocked(): AppSettings {
        if (!settingsFile.exists()) return AppSettings()
        return runCatching {
            json.decodeFromString<AppSettings>(settingsFile.readText())
        }.getOrDefault(AppSettings())
    }
}
