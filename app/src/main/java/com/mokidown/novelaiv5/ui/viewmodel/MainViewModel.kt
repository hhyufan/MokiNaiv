package com.mokidown.novelaiv5.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mokidown.novelaiv5.NovelAiV5Application
import com.mokidown.novelaiv5.data.ImportBatchResult
import com.mokidown.novelaiv5.data.LibrarySnapshot
import com.mokidown.novelaiv5.model.AppSettings
import com.mokidown.novelaiv5.model.FileRating
import com.mokidown.novelaiv5.model.LibrarySearch
import com.mokidown.novelaiv5.model.LibrarySelection
import com.mokidown.novelaiv5.model.Naiv5Document
import com.mokidown.novelaiv5.model.NewDocumentDraft
import com.mokidown.novelaiv5.model.PromptPack
import com.mokidown.novelaiv5.model.RatingLevel
import com.mokidown.novelaiv5.model.SlideItem
import com.mokidown.novelaiv5.model.exportArchiveName
import com.mokidown.novelaiv5.parser.Naiv5Parser
import com.mokidown.novelaiv5.parser.NaturalSort
import com.mokidown.novelaiv5.ui.components.MessageTone
import com.mokidown.novelaiv5.ui.components.MokiMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class LibraryViewMode {
    PACK_CARDS,
    ALL_IMAGES,
}

data class MainUiState(
    val isLoading: Boolean = true,
    val isImporting: Boolean = false,
    val importStatusText: String = "",
    val packs: List<PromptPack> = emptyList(),
    val documents: List<Naiv5Document> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val selectedPackId: String? = null,
    val onlyFavorites: Boolean = false,
    val searchQuery: String = "",
    val viewMode: LibraryViewMode = LibraryViewMode.PACK_CARDS,
    val statusMessage: MokiMessage? = null,
    val isManagingSelection: Boolean = false,
    val isCreatingDocument: Boolean = false,
    val creationError: String? = null,
    val createdDocumentId: String? = null,
) {
    val categoryName: String
        get() = if (onlyFavorites) "收藏" else packs.firstOrNull { it.id == selectedPackId }?.name ?: "全部"

    val visibleDocuments: List<Naiv5Document>
        get() {
            val search = LibrarySearch(searchQuery)
            return documents.filter { doc ->
                if (selectedPackId != null && doc.packId != selectedPackId) return@filter false
                if (onlyFavorites && !doc.isFavorite) return@filter false
                val vis = Naiv5Parser.resolveFileRatingVisibility(doc.rating, settings.maxRatingLevel)
                if (vis.hidden && !settings.showRedactedPlaceholders) return@filter false
                search.matchesDocument(doc)
            }.sortedWith { a, b -> NaturalSort.compare(a.fileName, b.fileName) }
        }
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = (application as NovelAiV5Application).libraryRepository
    private val importMutex = Mutex()

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                val (snapshot, settings) = repository.loadInitialData()
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        packs = snapshot.packs,
                        documents = snapshot.documents,
                        settings = settings,
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.e("MokiNaiv", "Failed to read the library", error)
                _uiState.update {
                    it.copy(isLoading = false, statusMessage = MokiMessage("无法读取已保存的图包索引", MessageTone.ERROR))
                }
            }
        }
    }

    fun getSlides(
        onlyDocumentId: String? = null,
        shuffle: Boolean = false,
        ignoreSearch: Boolean = false,
    ): List<SlideItem> {
        val state = _uiState.value
        val list = repository.buildSlides(
            documents = state.documents,
            settings = state.settings,
            filterPackId = if (onlyDocumentId == null) state.selectedPackId else null,
            onlyDocumentId = onlyDocumentId,
            onlyFavorites = if (onlyDocumentId == null) state.onlyFavorites else false,
            searchQuery = if (onlyDocumentId == null && !ignoreSearch) state.searchQuery else "",
        )
        return if (shuffle) list.shuffled() else list
    }

    fun getDocument(documentId: String): Naiv5Document? =
        _uiState.value.documents.firstOrNull { it.id == documentId }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun selectPack(packId: String?) {
        _uiState.update { it.copy(selectedPackId = packId) }
    }

    fun exportName(selection: LibrarySelection): String {
        val state = _uiState.value
        val category = state.copy(searchQuery = "")
        val firstId = selection.ids.firstOrNull()
        val (ids, firstTitle) = if (selection.imagesOnly) {
            val slides = getSlides(ignoreSearch = true)
            val first = slides.firstOrNull { it.id == firstId }
            val title = first?.image?.caption?.ifBlank { first.documentTitle } ?: "图片"
            slides.mapTo(mutableSetOf()) { it.id } to title
        } else {
            category.visibleDocuments.mapTo(mutableSetOf()) { it.id } to
                (state.documents.firstOrNull { it.id == firstId }?.displayTitle ?: "提示词")
        }
        return exportArchiveName(selection, ids, category.categoryName, firstTitle)
    }

    fun exportSelection(selection: LibrarySelection, destination: Uri) {
        manageSelection("导出失败，请检查保存位置和剩余空间") {
            val result = repository.exportSelection(selection, destination)
            val skipped = if (result.skipped > 0) "，跳过 ${result.skipped} 个不可用文件" else ""
            showMessage("已导出 ${result.exported} 个文件$skipped")
        }
    }

    fun downloadImages(ids: List<String>, folder: Uri? = null, filteredCount: Int = 0) {
        if (ids.isEmpty()) return
        val errorMessage = "下载失败，请检查图片来源或保存空间"
        manageSelection(errorMessage) {
            val saved = repository.downloadImages(ids, folder)
            if (saved == 0) {
                showMessage(errorMessage, MessageTone.ERROR)
                return@manageSelection
            }
            val skipped = ids.size - saved + filteredCount
            val location = if (folder == null) "到「下载/MokiNaiv」" else ""
            val detail = if (skipped > 0) "，跳过 $skipped 张" else ""
            showMessage("已下载 $saved 张图片$location$detail")
        }
    }

    fun deleteSelection(selection: LibrarySelection, onDeleted: () -> Unit = {}) {
        manageSelection("删除失败，请重试") {
            val (snapshot, count) = repository.deleteSelection(selection)
            _uiState.update { state ->
                state.copy(
                    packs = snapshot.packs,
                    documents = snapshot.documents,
                    selectedPackId = state.selectedPackId?.takeIf { id -> snapshot.packs.any { it.id == id } },
                    statusMessage = MokiMessage(if (count > 0) "已删除 $count 个文件" else "所选文件已移除"),
                )
            }
            onDeleted()
        }
    }

    private fun manageSelection(errorMessage: String, action: suspend () -> Unit) {
        if (_uiState.value.isManagingSelection) return
        _uiState.update { it.copy(isManagingSelection = true) }
        viewModelScope.launch {
            try {
                action()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.e("MokiNaiv", errorMessage, error)
                showMessage(errorMessage, MessageTone.ERROR)
            } finally {
                _uiState.update { it.copy(isManagingSelection = false) }
            }
        }
    }

    fun toggleOnlyFavorites() {
        _uiState.update { it.copy(onlyFavorites = !it.onlyFavorites) }
    }

    fun setViewMode(mode: LibraryViewMode) {
        _uiState.update { it.copy(viewMode = mode) }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val next = transform(_uiState.value.settings)
        _uiState.update { it.copy(settings = next) }
        viewModelScope.launch {
            repository.saveSettings(next)
        }
    }

    fun importFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        launchImport("准备导入 ${uris.size} 个项目…") { onProgress ->
            repository.importUris(uris, onProgress)
        }
    }

    fun importFolder(treeUri: Uri?) {
        if (treeUri == null) return
        launchImport("正在读取文件夹…") { onProgress ->
            repository.importFolderTree(treeUri, onProgress)
        }
    }

    fun createDocument(draft: NewDocumentDraft, images: List<Uri>) {
        if (_uiState.value.isCreatingDocument) return
        _uiState.update { it.copy(isCreatingDocument = true, creationError = null, createdDocumentId = null) }
        viewModelScope.launch {
            try {
                val (snapshot, result) = repository.createDocument(draft, images)
                val document = result.documents.first()
                _uiState.update {
                    it.copy(
                        packs = snapshot.packs,
                        documents = snapshot.documents,
                        selectedPackId = document.packId,
                        searchQuery = "",
                        onlyFavorites = false,
                        viewMode = LibraryViewMode.PACK_CARDS,
                        createdDocumentId = document.id,
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: IllegalArgumentException) {
                _uiState.update { it.copy(creationError = error.message ?: "请检查文档内容") }
            } catch (error: Exception) {
                Log.e("MokiNaiv", "Failed to save a new document", error)
                _uiState.update { it.copy(creationError = "无法保存文档，请检查剩余存储空间后重试") }
            } finally {
                _uiState.update { it.copy(isCreatingDocument = false) }
            }
        }
    }

    fun clearCreationResult() {
        _uiState.update { it.copy(creationError = null, createdDocumentId = null) }
    }

    private fun launchImport(
        initialStatus: String,
        import: suspend ((String) -> Unit) -> Pair<LibrarySnapshot, ImportBatchResult>,
    ) {
        viewModelScope.launch {
            importMutex.withLock {
                _uiState.update { it.copy(isImporting = true, importStatusText = initialStatus) }
                try {
                    val (snapshot, result) = import { msg -> _uiState.update { it.copy(importStatusText = msg) } }
                    applyImport(snapshot, result)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    Log.e("MokiNaiv", "Failed to import into the library", error)
                    showMessage("图包导入失败，请检查文件访问权限和剩余存储空间", MessageTone.ERROR)
                } finally {
                    _uiState.update { it.copy(isImporting = false, importStatusText = "") }
                }
            }
        }
    }

    fun toggleFavorite(documentId: String) {
        viewModelScope.launch {
            val snapshot = repository.toggleFavorite(documentId)
            _uiState.update { it.copy(packs = snapshot.packs, documents = snapshot.documents) }
        }
    }

    fun updateNote(documentId: String, note: String) {
        viewModelScope.launch {
            val snapshot = repository.updateNote(documentId, note)
            _uiState.update {
                it.copy(
                    packs = snapshot.packs,
                    documents = snapshot.documents,
                    statusMessage = MokiMessage("备注已保存"),
                )
            }
        }
    }

    fun saveRawSource(documentId: String, rawContent: String) {
        viewModelScope.launch {
            val snapshot = repository.updateRawSource(documentId, rawContent)
            _uiState.update {
                it.copy(
                    packs = snapshot.packs,
                    documents = snapshot.documents,
                    statusMessage = MokiMessage("源码已保存并更新"),
                )
            }
        }
    }

    fun updateImageRating(documentId: String, imageId: String, rating: RatingLevel) {
        viewModelScope.launch {
            val snapshot = repository.updateImageRating(documentId, imageId, rating)
            _uiState.update {
                it.copy(
                    packs = snapshot.packs,
                    documents = snapshot.documents,
                    statusMessage = MokiMessage("图片分级已更新为 ${rating.code}"),
                )
            }
        }
    }

    fun updateDocumentRating(documentId: String, rating: FileRating, syncImages: Boolean = false) {
        viewModelScope.launch {
            val snapshot = repository.updateDocumentRating(documentId, rating, syncImages)
            val updatedDoc = snapshot.documents.firstOrNull { it.id == documentId }
            val syncedHint = if (syncImages && (updatedDoc?.images?.isNotEmpty() == true)) "（含图片）" else ""
            _uiState.update {
                it.copy(
                    packs = snapshot.packs,
                    documents = snapshot.documents,
                    statusMessage = MokiMessage("文件分级已更新为 ${rating.displayText}$syncedHint"),
                )
            }
        }
    }

    fun batchUpdateRatings(
        selection: LibrarySelection,
        rating: FileRating,
        syncImages: Boolean = true,
        onDone: () -> Unit = {},
    ) {
        if (selection.ids.isEmpty()) return
        manageSelection("批量更新分级失败，请重试") {
            val snapshot = if (selection.imagesOnly) {
                repository.batchUpdateImageRatings(selection.keys, rating.level)
            } else {
                repository.batchUpdateDocumentRatings(selection.keys, rating, syncImages)
            }
            val label = if (selection.imagesOnly) rating.level.code else rating.displayText
            val unit = if (selection.imagesOnly) "张图片" else "个文件"
            _uiState.update {
                it.copy(
                    packs = snapshot.packs,
                    documents = snapshot.documents,
                    statusMessage = MokiMessage("已将 ${selection.ids.size} $unit 分级设为 $label"),
                )
            }
            onDone()
        }
    }

    fun deletePack(packId: String) {
        viewModelScope.launch {
            val snapshot = repository.deletePack(packId)
            _uiState.update { state ->
                state.copy(
                    packs = snapshot.packs,
                    documents = snapshot.documents,
                    selectedPackId = if (state.selectedPackId == packId) null else state.selectedPackId,
                    statusMessage = MokiMessage("已移除图包"),
                )
            }
        }
    }

    fun restoreDemoPack() {
        viewModelScope.launch {
            val snapshot = repository.restoreDemoPack()
            _uiState.update {
                it.copy(
                    packs = snapshot.packs,
                    documents = snapshot.documents,
                    statusMessage = MokiMessage("已恢复示例合集"),
                )
            }
        }
    }

    fun showCopied(label: String) {
        showMessage("已复制$label")
    }

    private fun showMessage(text: String, tone: MessageTone = MessageTone.SUCCESS) {
        _uiState.update { it.copy(statusMessage = MokiMessage(text, tone)) }
    }

    fun consumeStatusMessage(message: MokiMessage) {
        _uiState.update { if (it.statusMessage === message) it.copy(statusMessage = null) else it }
    }

    private fun applyImport(snapshot: LibrarySnapshot, result: ImportBatchResult) {
        val message = buildImportSummary(result)
        val hasImports = result.packs.isNotEmpty()
        _uiState.update {
            it.copy(
                packs = snapshot.packs,
                documents = snapshot.documents,
                selectedPackId = if (hasImports) result.packs.singleOrNull()?.id else it.selectedPackId,
                onlyFavorites = if (hasImports) false else it.onlyFavorites,
                searchQuery = if (hasImports) "" else it.searchQuery,
                viewMode = if (hasImports && result.documents.all { doc -> doc.images.isEmpty() }) {
                    LibraryViewMode.PACK_CARDS
                } else {
                    it.viewMode
                },
                statusMessage = MokiMessage(message, if (hasImports || result.duplicateArchives > 0) MessageTone.SUCCESS else MessageTone.ERROR),
            )
        }
    }

    private fun buildImportSummary(result: ImportBatchResult): String {
        val docs = result.documents
        val images = docs.sumOf { it.images.size }
        val duplicateHint = if (result.duplicateArchives > 0) "，${result.duplicateArchives} 个 ZIP 已在图库中" else ""
        val skipHint = if (result.skippedFiles > 0) "，跳过 ${result.skippedFiles} 个无法读取或不受支持的项目" else ""
        if (docs.isEmpty()) {
            val message = if (result.duplicateArchives > 0) "所选 ZIP 已在图库中" else "未找到可导入的 ZIP、提示词或图片"
            return "$message$skipHint"
        }
        val maxRating = _uiState.value.settings.maxRatingLevel
        val filteredCount = docs.count { doc ->
            Naiv5Parser.resolveFileRatingVisibility(doc.rating, maxRating).hidden
        }
        val ratingHint = if (filteredCount > 0) {
            "，其中 $filteredCount 份高于当前分级 ${maxRating.code}（点右上角分级可切换）"
        } else {
            ""
        }
        return "已保存 ${result.packs.size} 个图包 · ${docs.size} 份文档 · $images 张图片$ratingHint$duplicateHint$skipHint"
    }
}
