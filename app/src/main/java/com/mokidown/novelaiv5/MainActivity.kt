package com.mokidown.novelaiv5

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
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
        handleIncomingIntent(intent)

        setContent {
            NovelAiV5Theme {
                NovelAiV5App(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val uris = mutableListOf<Uri>()
        intent.data?.let { uris.add(it) }
        intent.clipData?.let { clip ->
            for (i in 0 until clip.itemCount) {
                clip.getItemAt(i).uri?.let { uris.add(it) }
            }
        }
        if (uris.isNotEmpty() && intent.action in setOf(Intent.ACTION_VIEW, Intent.ACTION_SEND, Intent.ACTION_SEND_MULTIPLE)) {
            viewModel.importFiles(uris.distinct())
        }
    }
}

@Composable
private fun NovelAiV5App(viewModel: MainViewModel) {
    val navController = rememberNavController()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showSettings by remember { mutableStateOf(false) }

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
                onImportZipOrFiles = {
                    multiFileLauncher.launch(
                        arrayOf(
                            "application/zip",
                            "application/x-zip-compressed",
                            "application/octet-stream",
                            "text/*",
                            "image/*",
                        ),
                    )
                },
                onImportFolder = { folderTreeLauncher.launch(null) },
                onOpenSlideshow = { startIndex, shuffle, autoPlay, docId ->
                    val encodedDoc = docId ?: "ALL"
                    navController.navigate("slideshow/$encodedDoc/$startIndex/$shuffle/$autoPlay")
                },
                onOpenDocument = { docId ->
                    navController.navigate("document/$docId")
                },
                onOpenSettings = { showSettings = true },
                onConsumeMessage = viewModel::consumeStatusMessage,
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
                pureImageMode = uiState.viewMode == LibraryViewMode.ALL_IMAGES,
                settings = uiState.settings,
                onBack = { navController.popBackStack() },
                onOpenDocument = { targetDocId ->
                    navController.navigate("document/$targetDocId")
                },
                onToggleFavorite = viewModel::toggleFavorite,
                onUpdateImageRating = viewModel::updateImageRating,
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
}
