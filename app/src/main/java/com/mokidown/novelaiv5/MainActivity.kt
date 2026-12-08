package com.mokidown.novelaiv5

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.content.IntentCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.mokidown.novelaiv5.model.LibrarySelection
import com.mokidown.novelaiv5.ui.components.LocalPromptTranslations
import com.mokidown.novelaiv5.ui.components.MokiToast
import com.mokidown.novelaiv5.ui.screens.CreateDocumentScreen
import com.mokidown.novelaiv5.ui.screens.DocumentDetailScreen
import com.mokidown.novelaiv5.ui.screens.LibraryScreen
import com.mokidown.novelaiv5.ui.screens.SettingsSheet
import com.mokidown.novelaiv5.ui.screens.SlideshowScreen
import com.mokidown.novelaiv5.ui.theme.NovelAiV5Theme
import com.mokidown.novelaiv5.ui.viewmodel.LibraryViewMode
import com.mokidown.novelaiv5.ui.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handleIncomingIntent(intent)

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val translations = (application as NovelAiV5Application).promptTranslations
            LaunchedEffect(translations) { translations.load() }
            CompositionLocalProvider(LocalPromptTranslations provides translations) {
                NovelAiV5Theme(themeMode = uiState.settings.themeMode) {
                    NovelAiV5App(viewModel = viewModel)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val incoming = intent ?: return
        if (incoming.action !in setOf(Intent.ACTION_VIEW, Intent.ACTION_SEND, Intent.ACTION_SEND_MULTIPLE)) return
        val uris = buildSet {
            incoming.data?.let(::add)
            incoming.clipData?.let { clip ->
                for (i in 0 until clip.itemCount) clip.getItemAt(i).uri?.let(::add)
            }
            if (incoming.action == Intent.ACTION_SEND_MULTIPLE) {
                IntentCompat.getParcelableArrayListExtra(incoming, Intent.EXTRA_STREAM, Uri::class.java)?.let(::addAll)
            } else {
                IntentCompat.getParcelableExtra(incoming, Intent.EXTRA_STREAM, Uri::class.java)?.let(::add)
            }
        }
        viewModel.importFiles(uris.filter { it.scheme == "content" || it.scheme == "file" })
    }
}

@Composable
private fun NovelAiV5App(viewModel: MainViewModel) {
    val navController = rememberNavController()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showSettings by remember { mutableStateOf(false) }
    var exportIds by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var exportImagesOnly by rememberSaveable { mutableStateOf(false) }
    var pendingDownloadIds by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var pendingFilteredDownloads by rememberSaveable { mutableStateOf(0) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
    ) { destination ->
        val selection = LibrarySelection(exportIds, exportImagesOnly)
        exportIds = arrayListOf()
        if (destination != null && selection.ids.isNotEmpty()) viewModel.exportSelection(selection, destination)
    }

    val multiFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importFiles(uris)
        }
    }

    val folderTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { treeUri ->
        if (treeUri != null) {
            viewModel.importFolder(treeUri)
        }
    }

    val downloadFolderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { folder ->
        val ids = pendingDownloadIds
        val filtered = pendingFilteredDownloads
        pendingDownloadIds = arrayListOf()
        pendingFilteredDownloads = 0
        if (folder != null) viewModel.downloadImages(ids, folder, filtered)
    }

    fun downloadImages(ids: List<String>, filtered: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            viewModel.downloadImages(ids, filteredCount = filtered)
        } else {
            pendingDownloadIds = ArrayList(ids)
            pendingFilteredDownloads = filtered
            downloadFolderLauncher.launch(null)
        }
    }

    val allSlides = remember(
        uiState.documents,
        uiState.settings,
        uiState.selectedPackId,
        uiState.onlyFavorites,
        uiState.searchQuery,
    ) {
        viewModel.getSlides()
    }

    val documentsById = remember(uiState.documents) {
        uiState.documents.associateBy { it.id }
    }

    NavHost(
        navController = navController,
        startDestination = "library",
    ) {
        composable("library") {
            LibraryScreen(
                uiState = uiState,
                allSlides = allSlides,
                onSearchChange = viewModel::setSearchQuery,
                onSelectPack = viewModel::selectPack,
                onToggleFavorites = viewModel::toggleOnlyFavorites,
                onChangeViewMode = viewModel::setViewMode,
                onUpdateMaxRating = { rating ->
                    viewModel.updateSettings { it.copy(maxRatingLevel = rating) }
                },
                onUpdateDocumentRating = viewModel::updateDocumentRating,
                onUpdateImageRating = viewModel::updateImageRating,
                onBatchUpdateRating = viewModel::batchUpdateRatings,
                onImportZipOrFiles = { multiFileLauncher.launch(arrayOf("*/*")) },
                onImportFolder = { folderTreeLauncher.launch(null) },
                onCreateDocument = {
                    viewModel.clearCreationResult()
                    navController.navigate("create")
                },
                onOpenSlideshow = { startIndex, shuffle, autoPlay, docId ->
                    val encodedDoc = docId ?: "ALL"
                    navController.navigate("slideshow/$encodedDoc/$startIndex/$shuffle/$autoPlay")
                },
                onOpenDocument = { docId ->
                    navController.navigate("document/$docId")
                },
                onOpenSettings = { showSettings = true },
                onExportSelection = { selection ->
                    exportIds = ArrayList(selection.ids)
                    exportImagesOnly = selection.imagesOnly
                    exportLauncher.launch(viewModel.exportName(selection))
                },
                onDeleteSelection = viewModel::deleteSelection,
                onDownloadImages = ::downloadImages,
            )
        }

        composable("create") {
            val createdId = uiState.createdDocumentId
            LaunchedEffect(createdId) {
                if (createdId != null) {
                    viewModel.clearCreationResult()
                    navController.navigate("document/$createdId") {
                        popUpTo("create") { inclusive = true }
                    }
                }
            }
            CreateDocumentScreen(
                isSaving = uiState.isCreatingDocument,
                error = uiState.creationError,
                onBack = { navController.popBackStack() },
                onSave = viewModel::createDocument,
                onCopied = viewModel::showCopied,
            )
        }

        composable(
            route = "slideshow/{docId}/{startIndex}/{shuffle}/{autoPlay}",
            arguments = listOf(
                navArgument("docId") { type = NavType.StringType },
                navArgument("startIndex") { type = NavType.IntType },
                navArgument("shuffle") { type = NavType.BoolType },
                navArgument("autoPlay") { type = NavType.BoolType },
            ),
        ) { backStackEntry ->
            if (uiState.isLoading) return@composable
            val docIdArg = backStackEntry.arguments?.getString("docId") ?: "ALL"
            val startIndex = backStackEntry.arguments?.getInt("startIndex") ?: 0
            val shuffle = backStackEntry.arguments?.getBoolean("shuffle") ?: false
            val autoPlay = backStackEntry.arguments?.getBoolean("autoPlay") ?: false
            val onlyDocId = if (docIdArg == "ALL") null else docIdArg

            // Freeze shuffle order per slideshow session so rating/favorite edits don't scramble slides
            val stableOrderIds = remember(backStackEntry.id) {
                viewModel.getSlides(onlyDocumentId = onlyDocId, shuffle = shuffle).map { it.id }
            }
            val sessionSlides = remember(stableOrderIds, uiState.documents, uiState.settings) {
                val freshMap = viewModel.getSlides(onlyDocumentId = onlyDocId, shuffle = false).associateBy { it.id }
                stableOrderIds.mapNotNull { freshMap[it] }
            }

            SlideshowScreen(
                slides = sessionSlides,
                documentsById = documentsById,
                initialIndex = startIndex,
                autoPlayOnStart = autoPlay,
                pureImageMode = onlyDocId == null && uiState.viewMode == LibraryViewMode.ALL_IMAGES,
                settings = uiState.settings,
                onBack = { navController.popBackStack() },
                onToggleFavorite = viewModel::toggleFavorite,
                onUpdateImageRating = viewModel::updateImageRating,
                onCopied = viewModel::showCopied,
                isDownloading = uiState.isManagingSelection,
                onDownloadImage = { id -> downloadImages(listOf(id), 0) },
            )
        }

        composable(
            route = "document/{docId}",
            arguments = listOf(navArgument("docId") { type = NavType.StringType }),
        ) { backStackEntry ->
            val docId = backStackEntry.arguments?.getString("docId").orEmpty()
            val document = documentsById[docId]
            DocumentDetailScreen(
                document = document,
                settings = uiState.settings,
                onBack = { navController.popBackStack() },
                onPlaySlideshow = { imageIndex ->
                    navController.navigate("slideshow/$docId/$imageIndex/false/false")
                },
                onToggleFavorite = { viewModel.toggleFavorite(docId) },
                onSaveNote = { nextNote -> viewModel.updateNote(docId, nextNote) },
                onSaveRawSource = { nextRaw -> viewModel.saveRawSource(docId, nextRaw) },
                onCopied = viewModel::showCopied,
                isDeleting = uiState.isManagingSelection,
                onDeleteDocument = {
                    viewModel.deleteSelection(LibrarySelection(listOf(docId))) {
                        if (navController.currentBackStackEntry?.id == backStackEntry.id) navController.popBackStack()
                    }
                },
                onUpdateDocumentRating = { rating, syncImages ->
                    viewModel.updateDocumentRating(docId, rating, syncImages)
                },
                onUpdateImageRating = { imgId, rating ->
                    viewModel.updateImageRating(docId, imgId, rating)
                },
            )
        }
    }

    if (showSettings) {
        SettingsSheet(
            settings = uiState.settings,
            packs = uiState.packs,
            onUpdateSettings = viewModel::updateSettings,
            onDeletePack = viewModel::deletePack,
            onRestoreDemo = viewModel::restoreDemoPack,
            onDismiss = { showSettings = false },
        )
    }
    MokiToast(uiState.statusMessage, viewModel::consumeStatusMessage)
}
