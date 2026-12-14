package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.AppLanguage
import com.example.model.ThemeMode
import com.example.ui.components.IdeSettingsDialog
import com.example.ui.components.ScreenManagerDialog
import com.example.ui.screens.IdeWorkspaceScreen
import com.example.ui.screens.ProjectHubScreen
import com.example.ui.theme.AccentPreset
import com.example.ui.theme.GerehSazTheme
import com.example.viewmodel.IdeViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: IdeViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val settings = uiState.settings

            val darkTheme = when (settings.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            val accentPreset = AccentPreset.entries.firstOrNull { it.key == settings.accentKey }
                ?: AccentPreset.INDIGO
            val layoutDir = if (settings.language == AppLanguage.FA) LayoutDirection.Rtl else LayoutDirection.Ltr

            val snackbarHostState = remember { SnackbarHostState() }
            LaunchedEffect(uiState.statusMessage) {
                val msg = uiState.statusMessage
                if (msg != null) {
                    snackbarHostState.showSnackbar(msg)
                    viewModel.clearStatusMessage()
                }
            }

            CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
                GerehSazTheme(darkTheme = darkTheme, accentPreset = accentPreset) {
                    Scaffold(
                        snackbarHost = { SnackbarHost(snackbarHostState) }
                    ) { innerPadding ->
                        Box(Modifier.fillMaxSize().padding(innerPadding)) {
                            if (uiState.activeProject == null) {
                                ProjectHubScreen(
                                    projects = uiState.projects,
                                    onOpenProject = { viewModel.openProject(it) },
                                    onCreateProject = { name, tpl -> viewModel.createProject(name, tpl) },
                                    onRenameProject = { p, n -> viewModel.renameProject(p, n) },
                                    onDuplicateProject = { viewModel.duplicateProject(it) },
                                    onDeleteProject = { viewModel.deleteProject(it) },
                                    onImportUri = { viewModel.importProjectFromUri(it) },
                                    onExportUri = { p, uri -> viewModel.exportProjectBundle(p, uri) },
                                    onBackupAll = { viewModel.createFullBackup {} },
                                    onOpenSettings = { viewModel.toggleSettingsDialog(true) }
                                )
                            } else {
                                IdeWorkspaceScreen(
                                    uiState = uiState,
                                    viewModel = viewModel
                                )
                            }
                        }

                        if (uiState.isSettingsOpen) {
                            IdeSettingsDialog(
                                settings = settings,
                                onDismiss = { viewModel.toggleSettingsDialog(false) },
                                onSave = { viewModel.updateSettings(it) }
                            )
                        }

                        val activeProj = uiState.activeProject
                        if (uiState.isScreenManagerOpen && activeProj != null) {
                            ScreenManagerDialog(
                                project = activeProj,
                                activeScreenId = uiState.activeScreenId,
                                onSelectScreen = { viewModel.selectScreen(it) },
                                onAddScreen = { name, title -> viewModel.addScreen(name, title) },
                                onDeleteScreen = { viewModel.deleteScreen(it) },
                                onSetStartScreen = { viewModel.setStartScreen(it) },
                                onUpdateScreenProps = { sid, bg, scr, ori, tb, bn ->
                                    viewModel.updateScreenProperties(sid, bg, scr, ori, tb, bn)
                                },
                                onDismiss = { viewModel.toggleScreenManager(false) }
                            )
                        }
                    }
                }
            }
        }
    }
}
