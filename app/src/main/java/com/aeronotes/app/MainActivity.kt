package com.aeronotes.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.aeronotes.app.ui.editor.EditorScreen
import com.aeronotes.app.ui.editor.EditorViewModel
import com.aeronotes.app.ui.library.LibraryScreen
import com.aeronotes.app.ui.library.LibraryViewModel
import com.aeronotes.app.ui.settings.SettingsScreen
import com.aeronotes.app.ui.settings.SettingsViewModel
import com.aeronotes.app.ui.theme.AeroNotesTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as AeroNotesApp).container

        setContent {
            AeroNotesTheme {
                val navController = rememberNavController()
                NavHost(navController = navController, startDestination = "library") {
                    composable("library") {
                        val vm: LibraryViewModel = viewModel(
                            factory = LibraryViewModel.factory(
                                repo = container.notesRepository,
                                prefs = container.preferencesRepository,
                                appUpdater = container.appUpdater
                            )
                        )
                        LibraryScreen(
                            viewModel = vm,
                            onOpenNotebook = { notebookId ->
                                navController.navigate("editor/$notebookId")
                            },
                            onOpenSettings = {
                                navController.navigate("settings")
                            }
                        )
                    }

                    composable(
                        route = "editor/{notebookId}",
                        arguments = listOf(navArgument("notebookId") { type = NavType.StringType })
                    ) { backStackEntry ->
                        val notebookId = backStackEntry.arguments?.getString("notebookId") ?: return@composable
                        val vm: EditorViewModel = viewModel(
                            key = "editor-$notebookId",
                            factory = EditorViewModel.factory(
                                notebookId = notebookId,
                                repo = container.notesRepository,
                                pdfManager = container.pdfStorageManager,
                                prefs = container.preferencesRepository,
                                geminiClient = container.geminiClient
                            )
                        )
                        EditorScreen(
                            viewModel = vm,
                            pdfManager = container.pdfStorageManager,
                            onBack = { navController.popBackStack() },
                            onOpenSettings = { navController.navigate("settings") }
                        )
                    }

                    composable("settings") {
                        val vm: SettingsViewModel = viewModel(
                            factory = SettingsViewModel.factory(
                                prefs = container.preferencesRepository,
                                geminiClient = container.geminiClient,
                                appUpdater = container.appUpdater
                            )
                        )
                        SettingsScreen(
                            viewModel = vm,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}
