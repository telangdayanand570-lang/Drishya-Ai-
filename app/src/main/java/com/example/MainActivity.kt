package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.drishya.i18n.DrishyaLocalization
import com.example.drishya.model.WorkflowType
import com.example.drishya.ui.components.DrishyaFloatingBottomBar
import com.example.drishya.ui.screens.*
import com.example.drishya.viewmodel.DrishyaViewModel
import com.example.ui.theme.DrishyaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DrishyaAppRoot()
        }
    }
}

@Composable
private fun DrishyaAppRoot(viewModel: DrishyaViewModel = viewModel()) {
    val prefs by viewModel.preferences.collectAsState()
    val toastMsg by viewModel.toastMessage.collectAsState()
    val strings = remember(prefs.uiLanguage) { DrishyaLocalization.get(prefs.uiLanguage) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(toastMsg) {
        toastMsg?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    var splashDone by remember { mutableStateOf(false) }

    DrishyaTheme(
        darkTheme = prefs.darkTheme,
        isDevanagari = prefs.uiLanguage.isDevanagari
    ) {
        if (!splashDone) {
            SplashScreen(strings = strings, onFinished = { splashDone = true })
            return@DrishyaTheme
        }

        if (!prefs.hasCompletedOnboarding) {
            FirstRunOnboardingScreen(
                strings = strings,
                currentLanguage = prefs.uiLanguage,
                initialName = prefs.userName,
                onSelectLanguage = { viewModel.setLanguage(it) },
                onComplete = { enteredName ->
                    viewModel.saveUserName(enteredName)
                    viewModel.completeOnboarding()
                }
            )
            return@DrishyaTheme
        }

        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route ?: "home"
        val showFloatingNav = currentRoute in setOf("home", "files", "playground", "profile")

        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .navigationBarsPadding()
                            .padding(bottom = if (showFloatingNav) 84.dp else 12.dp)
                    )
                }
            ) { _ ->
                NavHost(
                    navController = navController,
                    startDestination = "home",
                    modifier = Modifier.fillMaxSize()
                ) {
                    composable("home") {
                        HomeScreen(
                            prefs = prefs,
                            strings = strings,
                            onOpenScriptToVideo = { rawInput ->
                                if (!rawInput.isNullOrBlank()) {
                                    viewModel.startFromHomeInput(rawInput) {
                                        navController.navigate("script_to_video")
                                    }
                                } else {
                                    navController.navigate("script_to_video")
                                }
                            },
                            onOpenAudioToVideo = { navController.navigate("audio_to_video") },
                            onOpenTemplates = { navController.navigate("templates") },
                            onSelectTemplate = { tmpl ->
                                viewModel.applyTemplateToScriptDraft(tmpl)
                                navController.navigate("script_to_video")
                            },
                            onOpenDesign = { prompt ->
                                viewModel.createQuickDesignProject(prompt) {
                                    navController.navigate("thumbnail_studio")
                                }
                            },
                            onOpenSeriesMode = { navController.navigate("series_mode") },
                            onOpenProfile = { navController.navigate("profile") },
                            onSwitchLanguage = { viewModel.setLanguage(it) }
                        )
                    }

                    composable("files") {
                        FilesScreen(
                            viewModel = viewModel,
                            strings = strings,
                            onOpenProject = { proj ->
                                viewModel.openProject(proj.id) {
                                    if (proj.workflowType == WorkflowType.DESIGN) {
                                        navController.navigate("thumbnail_studio")
                                    } else {
                                        navController.navigate("editor")
                                    }
                                }
                            },
                            onNewScriptToVideo = { navController.navigate("script_to_video") },
                            onNewAudioToVideo = { navController.navigate("audio_to_video") },
                            onNewDesign = {
                                viewModel.createQuickDesignProject("New Thumbnail") {
                                    navController.navigate("thumbnail_studio")
                                }
                            }
                        )
                    }

                    composable("playground") {
                        PlaygroundScreen(viewModel = viewModel, strings = strings)
                    }

                    composable("profile") {
                        ProfileScreen(viewModel = viewModel, strings = strings)
                    }

                    composable("templates") {
                        TemplatesScreen(
                            language = prefs.uiLanguage,
                            strings = strings,
                            onBack = { navController.popBackStack() },
                            onSelectTemplate = { tmpl ->
                                viewModel.applyTemplateToScriptDraft(tmpl)
                                navController.navigate("script_to_video")
                            }
                        )
                    }

                    composable("script_to_video") {
                        ScriptToVideoScreen(
                            viewModel = viewModel,
                            strings = strings,
                            onBack = { navController.popBackStack() },
                            onGenerateStarted = { navController.navigate("progress") }
                        )
                    }

                    composable("audio_to_video") {
                        AudioToVideoScreen(
                            viewModel = viewModel,
                            strings = strings,
                            onBack = { navController.popBackStack() },
                            onGenerateStarted = { navController.navigate("progress") }
                        )
                    }

                    composable("progress") {
                        GenerationProgressScreen(
                            viewModel = viewModel,
                            strings = strings,
                            onReadyOpenEditor = {
                                navController.navigate("editor") {
                                    popUpTo("progress") { inclusive = true }
                                }
                            },
                            onOpenProfileForKey = {
                                navController.navigate("profile") {
                                    popUpTo("home") { inclusive = false }
                                }
                            },
                            onCancelled = { navController.popBackStack() }
                        )
                    }

                    composable("editor") {
                        VideoEditorScreen(
                            viewModel = viewModel,
                            strings = strings,
                            onBack = { navController.popBackStack() },
                            onOpenExport = { navController.navigate("export") },
                            onOpenYouTubeAndThumbnail = { navController.navigate("youtube_tools") }
                        )
                    }

                    composable("youtube_tools") {
                        YouTubeAndThumbnailScreen(
                            viewModel = viewModel,
                            strings = strings,
                            initialTab = 0,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable("thumbnail_studio") {
                        YouTubeAndThumbnailScreen(
                            viewModel = viewModel,
                            strings = strings,
                            initialTab = 1,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable("export") {
                        ExportScreen(
                            viewModel = viewModel,
                            strings = strings,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable("series_mode") {
                        SeriesModeScreen(
                            viewModel = viewModel,
                            strings = strings,
                            onBack = { navController.popBackStack() },
                            onOpenEpisodeInScript = { epScript, tmpl ->
                                viewModel.applyTemplateToScriptDraft(tmpl)
                                viewModel.updateScriptDraft { it.copy(script = epScript) }
                                navController.navigate("script_to_video")
                            }
                        )
                    }
                }
            }

            // Floating Bottom Pill Navigation Bar (Home, Files, Playground, Profile)
            if (showFloatingNav) {
                Box(modifier = Modifier.align(Alignment.BottomCenter)) {
                    DrishyaFloatingBottomBar(
                        currentRoute = currentRoute,
                        strings = strings,
                        onSelectTab = { route ->
                            if (route != currentRoute) {
                                navController.navigate(route) {
                                    popUpTo("home") { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}
