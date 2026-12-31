package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.navigation.LesezeitRoutes
import com.example.services.sync.authStateFlow
import com.example.ui.flashcards.FlashcardsScreen
import com.example.ui.home.HomeScreen
import com.example.ui.library.LibraryScreen
import com.example.ui.profile.ProfileScreen
import com.example.ui.reader.ReaderScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.settings.VoiceSetupScreen
import com.example.ui.statistics.StatisticsScreen
import com.example.ui.theme.LesezeitTheme
import com.example.ui.vocabulary.VocabularyScreen
import com.example.viewmodel.HomeViewModel
import com.example.viewmodel.LibraryViewModel
import com.example.viewmodel.ProfileViewModel
import com.example.viewmodel.ReaderViewModel
import com.example.viewmodel.VocabularyViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

private data class BottomTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val primaryTabs = listOf(
    BottomTab(LesezeitRoutes.HOME, "Home", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    BottomTab(LesezeitRoutes.LIBRARY, "Library", Icons.Rounded.LibraryBooks, Icons.Outlined.LibraryBooks, "nav_library"),
    BottomTab(LesezeitRoutes.READ, "Read", Icons.Rounded.AutoStories, Icons.Outlined.AutoStories, "nav_read"),
    BottomTab(LesezeitRoutes.VOCABULARY, "Vocab", Icons.Rounded.Book, Icons.Outlined.Book, "nav_vocabulary"),
    BottomTab(LesezeitRoutes.PROFILE, "Profile", Icons.Rounded.Person, Icons.Outlined.Person, "nav_profile"),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as LesezeitApplication).container
        setContent {
            val prefs by container.preferencesDataStore.preferencesFlow.collectAsStateWithLifecycle(
                initialValue = com.example.data.preferences.UserPreferences()
            )
            LesezeitTheme(darkTheme = prefs.appDarkTheme) {
                LesezeitApp(container = container)
            }
        }
    }
}

@Composable
private fun LesezeitApp(container: com.example.data.AppContainer) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val firebaseAuth = remember {
        try { Firebase.auth } catch (_: Exception) { null }
    }
    val currentUser = if (firebaseAuth != null) {
        val userState by firebaseAuth.authStateFlow().collectAsStateWithLifecycle(initialValue = firebaseAuth.currentUser)
        userState
    } else null

    val homeViewModel: HomeViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                HomeViewModel(
                    bookRepository = container.bookRepository,
                    vocabularyRepository = container.vocabularyRepository,
                    readingRepository = container.readingRepository,
                    statisticsRepository = container.statisticsRepository,
                    preferencesDataStore = container.preferencesDataStore,
                )
            }
        }
    )
    val libraryViewModel: LibraryViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                LibraryViewModel(
                    bookRepository = container.bookRepository,
                    statisticsRepository = container.statisticsRepository,
                    bookImportManager = container.bookImportManager,
                )
            }
        }
    )
    val readerViewModel: ReaderViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                ReaderViewModel(
                    bookRepository = container.bookRepository,
                    vocabularyRepository = container.vocabularyRepository,
                    readingRepository = container.readingRepository,
                    statisticsRepository = container.statisticsRepository,
                    preferencesDataStore = container.preferencesDataStore,
                    translationManager = container.translationManager,
                    speechEngine = container.speechEngine,
                    speechQueueManager = container.speechQueueManager,
                )
            }
        }
    )
    val vocabularyViewModel: VocabularyViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                VocabularyViewModel(
                    vocabularyRepository = container.vocabularyRepository,
                    statisticsRepository = container.statisticsRepository,
                    speechEngine = container.speechEngine,
                )
            }
        }
    )
    val profileViewModel: ProfileViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                ProfileViewModel(
                    bookRepository = container.bookRepository,
                    vocabularyRepository = container.vocabularyRepository,
                    readingRepository = container.readingRepository,
                    statisticsRepository = container.statisticsRepository,
                    preferencesDataStore = container.preferencesDataStore,
                    ttsModelManager = container.ttsModelManager,
                    speechEngine = container.speechEngine,
                    translationManager = container.translationManager,
                    syncRepository = container.syncRepository,
                )
            }
        }
    )

    val showChrome = currentRoute in setOf(
        LesezeitRoutes.HOME,
        LesezeitRoutes.LIBRARY,
        LesezeitRoutes.VOCABULARY,
        LesezeitRoutes.PROFILE,
    )

    fun navigateTopTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail && showChrome) {
                NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                    primaryTabs.forEach { tab ->
                        val selected = currentRoute == tab.route ||
                            (tab.route == LesezeitRoutes.READ && currentRoute == LesezeitRoutes.READ_WITH_ID)
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateTopTab(tab.route) },
                            icon = { Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                            modifier = Modifier.testTag(tab.testTag),
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f).fillMaxSize(),
                contentWindowInsets = if (showChrome) WindowInsets.safeDrawing else WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    if (!useRail && showChrome) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            windowInsets = WindowInsets.navigationBars,
                        ) {
                            primaryTabs.forEach { tab ->
                                val selected = currentRoute == tab.route ||
                                    (tab.route == LesezeitRoutes.READ && currentRoute == LesezeitRoutes.READ_WITH_ID)
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTopTab(tab.route) },
                                    icon = { Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = tab.label) },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag(tab.testTag),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = LesezeitRoutes.HOME,
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                ) {
                    composable(LesezeitRoutes.HOME) {
                        val state by homeViewModel.uiState.collectAsStateWithLifecycle()
                        HomeScreen(
                            uiState = state,
                            onResumeBook = { id ->
                                readerViewModel.openBook(id)
                                navController.navigate(LesezeitRoutes.readBook(id))
                            },
                            onOpenLibrary = { navigateTopTab(LesezeitRoutes.LIBRARY) },
                            onOpenVocabulary = { navigateTopTab(LesezeitRoutes.VOCABULARY) },
                            onStartFlashcards = {
                                vocabularyViewModel.startFlashcardSession()
                                navController.navigate(LesezeitRoutes.FLASHCARDS)
                            },
                            onOpenStatistics = { navController.navigate(LesezeitRoutes.STATISTICS) },
                        )
                    }

                    composable(LesezeitRoutes.LIBRARY) {
                        val state by libraryViewModel.uiState.collectAsStateWithLifecycle()
                        LibraryScreen(
                            uiState = state,
                            onSearchChange = libraryViewModel::onSearchChange,
                            onSortChange = libraryViewModel::onSortChange,
                            onImportUri = { uri ->
                                libraryViewModel.importBook(uri)
                            },
                            onAddStarterBook = {
                                libraryViewModel.addStarterBook()
                            },
                            onOpenBook = { id ->
                                readerViewModel.openBook(id)
                                navController.navigate(LesezeitRoutes.readBook(id))
                            },
                            onToggleCompleted = libraryViewModel::toggleCompleted,
                            onDeleteBook = libraryViewModel::deleteBook,
                            onClearMessage = libraryViewModel::clearMessage,
                            onDismissOcrWarning = libraryViewModel::dismissOcrWarning,
                        )
                    }

                    composable(LesezeitRoutes.READ) {
                        LaunchedEffect(Unit) {
                            readerViewModel.ensureBookLoaded()
                        }
                        val state by readerViewModel.uiState.collectAsStateWithLifecycle()
                        ReaderScreen(
                            uiState = state,
                            onBack = { navController.popBackStack() },
                            onOpenLibrary = { navigateTopTab(LesezeitRoutes.LIBRARY) },
                            onOpenVoiceSetup = { navController.navigate(LesezeitRoutes.VOICE_SETUP) },
                            onNextChapter = readerViewModel::nextChapter,
                            onPreviousChapter = readerViewModel::previousChapter,
                            onSelectChapter = readerViewModel::goToChapter,
                            onToggleBookmark = readerViewModel::toggleBookmarkAtCurrentChapter,
                            onJumpToBookmark = readerViewModel::jumpToBookmark,
                            onDeleteBookmark = readerViewModel::deleteBookmark,
                            onScrollProgress = readerViewModel::onScrollProgressChanged,
                            onLookupText = readerViewModel::lookupText,
                            onDownloadTranslationModels = readerViewModel::downloadTranslationModelsAndRetry,
                            onSaveVocab = readerViewModel::saveLookupToVocabulary,
                            onDismissLookup = readerViewModel::dismissLookupSheet,
                            onTogglePlayPause = readerViewModel::togglePlayPause,
                            onPlaySentence = readerViewModel::playFromSentence,
                            onPronounceWord = readerViewModel::pronounceWord,
                            onNextSentence = readerViewModel::nextSentence,
                            onPreviousSentence = readerViewModel::previousSentence,
                            onSetReaderTheme = readerViewModel::setReaderTheme,
                            onSetFontSize = readerViewModel::setFontSize,
                            onSetLineSpacing = readerViewModel::setLineSpacing,
                            onSetParagraphSpacing = readerViewModel::setParagraphSpacing,
                            onSetTtsSpeed = readerViewModel::setTtsSpeed,
                            onSetSentenceHighlighting = readerViewModel::setSentenceHighlighting,
                            onSetContinuousReading = readerViewModel::setContinuousReading,
                            onPauseTimer = readerViewModel::pauseTimer,
                            onResumeTimer = readerViewModel::resumeTimer,
                            onClearSnack = readerViewModel::clearSnackMessage,
                        )
                    }

                    composable(
                        route = LesezeitRoutes.READ_WITH_ID,
                        arguments = listOf(navArgument("bookId") { type = NavType.StringType }),
                    ) { entry ->
                        val bookId = entry.arguments?.getString("bookId")
                        LaunchedEffect(bookId) {
                            if (bookId != null) readerViewModel.openBook(bookId)
                        }
                        val state by readerViewModel.uiState.collectAsStateWithLifecycle()
                        ReaderScreen(
                            uiState = state,
                            onBack = { navController.popBackStack() },
                            onOpenLibrary = { navigateTopTab(LesezeitRoutes.LIBRARY) },
                            onOpenVoiceSetup = { navController.navigate(LesezeitRoutes.VOICE_SETUP) },
                            onNextChapter = readerViewModel::nextChapter,
                            onPreviousChapter = readerViewModel::previousChapter,
                            onSelectChapter = readerViewModel::goToChapter,
                            onToggleBookmark = readerViewModel::toggleBookmarkAtCurrentChapter,
                            onJumpToBookmark = readerViewModel::jumpToBookmark,
                            onDeleteBookmark = readerViewModel::deleteBookmark,
                            onScrollProgress = readerViewModel::onScrollProgressChanged,
                            onLookupText = readerViewModel::lookupText,
                            onDownloadTranslationModels = readerViewModel::downloadTranslationModelsAndRetry,
                            onSaveVocab = readerViewModel::saveLookupToVocabulary,
                            onDismissLookup = readerViewModel::dismissLookupSheet,
                            onTogglePlayPause = readerViewModel::togglePlayPause,
                            onPlaySentence = readerViewModel::playFromSentence,
                            onPronounceWord = readerViewModel::pronounceWord,
                            onNextSentence = readerViewModel::nextSentence,
                            onPreviousSentence = readerViewModel::previousSentence,
                            onSetReaderTheme = readerViewModel::setReaderTheme,
                            onSetFontSize = readerViewModel::setFontSize,
                            onSetLineSpacing = readerViewModel::setLineSpacing,
                            onSetParagraphSpacing = readerViewModel::setParagraphSpacing,
                            onSetTtsSpeed = readerViewModel::setTtsSpeed,
                            onSetSentenceHighlighting = readerViewModel::setSentenceHighlighting,
                            onSetContinuousReading = readerViewModel::setContinuousReading,
                            onPauseTimer = readerViewModel::pauseTimer,
                            onResumeTimer = readerViewModel::resumeTimer,
                            onClearSnack = readerViewModel::clearSnackMessage,
                        )
                    }

                    composable(LesezeitRoutes.VOCABULARY) {
                        val state by vocabularyViewModel.uiState.collectAsStateWithLifecycle()
                        VocabularyScreen(
                            uiState = state,
                            onSearchChange = vocabularyViewModel::onSearchChange,
                            onFilterChange = vocabularyViewModel::onFilterChange,
                            onBookFilterChange = vocabularyViewModel::onBookFilterChange,
                            onSortChange = vocabularyViewModel::onSortChange,
                            onAddManualWord = vocabularyViewModel::addManualWord,
                            onUpdateNote = vocabularyViewModel::updateNote,
                            onMarkLearned = vocabularyViewModel::markLearned,
                            onDeleteWord = vocabularyViewModel::deleteWord,
                            onPronounce = vocabularyViewModel::pronounce,
                            onStartFlashcards = {
                                vocabularyViewModel.startFlashcardSession()
                                navController.navigate(LesezeitRoutes.FLASHCARDS)
                            },
                            onClearSnack = vocabularyViewModel::clearSnack,
                        )
                    }

                    composable(LesezeitRoutes.FLASHCARDS) {
                        val state by vocabularyViewModel.uiState.collectAsStateWithLifecycle()
                        FlashcardsScreen(
                            uiState = state,
                            onBack = { navController.popBackStack() },
                            onFlipCard = vocabularyViewModel::flipCard,
                            onRateCard = vocabularyViewModel::rateCurrentCard,
                            onPronounce = vocabularyViewModel::pronounce,
                        )
                    }

                    composable(LesezeitRoutes.PROFILE) {
                        val state by profileViewModel.uiState.collectAsStateWithLifecycle()
                        ProfileScreen(
                            uiState = state,
                            currentUser = currentUser,
                            onSetGermanLevel = profileViewModel::setGermanLevel,
                            onOpenStatistics = { navController.navigate(LesezeitRoutes.STATISTICS) },
                            onOpenVoiceSetup = { navController.navigate(LesezeitRoutes.VOICE_SETUP) },
                            onOpenSettings = { navController.navigate(LesezeitRoutes.SETTINGS) },
                            onSyncNow = profileViewModel::syncWithCloud,
                            onDownloadTranslationModels = profileViewModel::downloadTranslationModels,
                            onClearMessage = profileViewModel::clearMessage,
                        )
                    }

                    composable(LesezeitRoutes.STATISTICS) {
                        val state by profileViewModel.uiState.collectAsStateWithLifecycle()
                        StatisticsScreen(
                            stats = state.stats,
                            onBack = { navController.popBackStack() },
                        )
                    }

                    composable(LesezeitRoutes.VOICE_SETUP) {
                        val state by profileViewModel.uiState.collectAsStateWithLifecycle()
                        VoiceSetupScreen(
                            modelStatus = state.ttsModelStatus,
                            statusMessage = state.statusMessage,
                            onBack = { navController.popBackStack() },
                            onDownloadModels = profileViewModel::downloadNeuTtsModels,
                            onCancelDownload = profileViewModel::cancelNeuTtsDownload,
                            onImportLocalFile = profileViewModel::importLocalModel,
                            onTestVoice = profileViewModel::testNeuTtsVoice,
                            onDeleteModels = profileViewModel::deleteNeuTtsModels,
                            onClearMessage = profileViewModel::clearMessage,
                        )
                    }

                    composable(LesezeitRoutes.SETTINGS) {
                        val state by profileViewModel.uiState.collectAsStateWithLifecycle()
                        SettingsScreen(
                            uiState = state,
                            onBack = { navController.popBackStack() },
                            onSetAppDarkTheme = profileViewModel::setAppDarkTheme,
                            onSetReaderTheme = profileViewModel::setReaderTheme,
                            onSetFontSize = profileViewModel::setFontSize,
                            onSetLineSpacing = profileViewModel::setLineSpacing,
                            onSetDailyReadingGoal = profileViewModel::setDailyReadingGoal,
                            onSetDailyVocabGoal = profileViewModel::setDailyVocabGoal,
                            onSetTtsSpeed = profileViewModel::setTtsSpeed,
                            onSetContinuousReading = profileViewModel::setContinuousReading,
                            onSetSentenceHighlighting = profileViewModel::setSentenceHighlighting,
                            onOpenVoiceSetup = { navController.navigate(LesezeitRoutes.VOICE_SETUP) },
                            onDownloadTranslationModels = profileViewModel::downloadTranslationModels,
                            onDeleteTranslationModels = profileViewModel::deleteTranslationModels,
                            onExportVocabulary = profileViewModel::exportVocabulary,
                            onExportStatistics = profileViewModel::exportStatistics,
                            onResetAllData = profileViewModel::resetAllLearningData,
                            onClearMessage = profileViewModel::clearMessage,
                        )
                    }
                }
            }
        }
    }
}
