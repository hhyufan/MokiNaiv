package com.mokidown.novelaiv5.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mokidown.novelaiv5.data.LibraryRepository
import com.mokidown.novelaiv5.data.LibrarySnapshot
import com.mokidown.novelaiv5.model.AppSettings
import com.mokidown.novelaiv5.model.Naiv5Document
import com.mokidown.novelaiv5.model.PromptPack
import com.mokidown.novelaiv5.model.RatingLevel
import com.mokidown.novelaiv5.model.SlideItem
import com.mokidown.novelaiv5.parser.Naiv5Parser
import com.mokidown.novelaiv5.parser.NaturalSort
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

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
    val statusMessage: String? = null,
) {
    val visibleDocuments: List<Naiv5Document>
        get() {
            val q = searchQuery.trim().lowercase()
            return documents.filter { doc ->
                if (selectedPackId != null && doc.packId != selectedPackId) return@filter false
                if (onlyFavorites && !doc.isFavorite) return@filter false
                val vis = Naiv5Parser.resolveFileRatingVisibility(doc.rating, settings.maxRatingLevel)
                if (vis.hidden && !settings.showRedactedPlaceholders) return@filter false
                if (q.isNotEmpty()) {
                    val match = doc.displayTitle.lowercase().contains(q) ||
                        doc.packName.lowercase().contains(q) ||
                        doc.note.lowercase().contains(q) ||
                        doc.prompts.any {
                            it.positive.lowercase().contains(q) || it.negative.lowercase().contains(q)
                        } ||
                        doc.images.any { it.caption.lowercase().contains(q) }
                    if (!match) return@filter false
                }
                true
            }.sortedWith { a, b -> NaturalSort.compare(a.fileName, b.fileName) }
        }
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = LibraryRepository(application)

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val (snapshot, settings) = repository.loadInitialData()
            _uiState.update {
                it.copy(
                    isLoading = false,
                    packs = snapshot.packs,
                    documents = snapshot.documents,
                    settings = settings,
                )
            }
        }
    }

    fun getSlides(
        onlyDocumentId: String? = null,
        shuffle: Boolean = false,
    ): List<SlideItem> {
        val state = _uiState.value
        val list = repository.buildSlides(
            documents = state.documents,
            settings = state.settings,
            filterPackId = if (onlyDocumentId == null) state.selectedPackId else null,
            onlyDocumentId = onlyDocumentId,
            onlyFavorites = if (onlyDocumentId == null) state.onlyFavorites else false,
            searchQuery = if (onlyDocumentId == null) state.searchQuery else "",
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
        viewModelScope.launch {
            _uiState.update { it.copy(isImporting = true, importStatusText = "准备导入 ${uris.size} 个项目…") }
            val (snapshot, result) = repository.importUris(uris) { msg ->
                _uiState.update { it.copy(importStatusText = msg) }
            }
            applySnapshot(
                snapshot = snapshot,
                message = buildImportSummary(
                    packs = result.packs.size,
                    docs = result.documents,
                    skipped = result.skippedFiles,
                ),
            )
        }
    }

    fun importFolder(treeUri: Uri?) {
        if (treeUri == null) return
        viewModelScope.launch {
            _uiState.update { it.copy(isImporting = true, importStatusText = "正在读取文件夹…") }
            val (snapshot, result) = repository.importFolderTree(treeUri) { msg ->
                _uiState.update { it.copy(importStatusText = msg) }
            }
            applySnapshot(
                snapshot = snapshot,
                message = buildImportSummary(
                    packs = result.packs.size,
                    docs = result.documents,
                    skipped = result.skippedFiles,
                ),
            )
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
                    statusMessage = "备注已保存",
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
                    statusMessage = "图片分级已更新为 ${rating.code}",
                )
            }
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
                    statusMessage = "已移除图包",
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
                    statusMessage = "已恢复示例合集",
                )
            }
        }
    }

    fun consumeStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    private fun applySnapshot(snapshot: LibrarySnapshot, message: String) {
        _uiState.update {
            it.copy(
                isImporting = false,
                importStatusText = "",
                packs = snapshot.packs,
                documents = snapshot.documents,
                statusMessage = message,
            )
        }
    }

    private fun buildImportSummary(packs: Int, docs: List<Naiv5Document>, skipped: Int): String {
        val images = docs.sumOf { it.images.size }
        if (docs.isEmpty() && images == 0) {
            return "未在所选内容中找到 .naiv5 提示词或图片"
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
        val skipText = if (skipped > 0) "（跳过 $skipped 项）" else ""
        return "导入完成：$packs 个图包 · ${docs.size} 份提示词 · $images 张图片$ratingHint$skipText"
    }
}
