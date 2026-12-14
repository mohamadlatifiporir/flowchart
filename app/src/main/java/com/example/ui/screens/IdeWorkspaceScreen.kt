package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.viewmodel.IdeUiState
import com.example.viewmodel.IdeViewModel
import com.example.viewmodel.WorkspaceTab

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IdeWorkspaceScreen(
    uiState: IdeUiState,
    viewModel: IdeViewModel
) {
    val project = uiState.activeProject ?: return
    val activeScreen = viewModel.activeScreen() ?: project.screens.first()
    val runtimeState by viewModel.runtimeState.collectAsState()
    val buildState by viewModel.buildState.collectAsState()

    BackHandler(enabled = !uiState.isLiveRunnerOpen) {
        viewModel.closeProjectToHub()
    }

    if (uiState.isLiveRunnerOpen) {
        BackHandler { viewModel.closeLiveRunner() }
        LiveRunnerScreen(
            project = project,
            runtimeState = runtimeState,
            runtimeEngine = viewModel.runtimeEngine,
            onClose = { viewModel.closeLiveRunner() }
        )
        return
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 720.dp

        Scaffold(
            topBar = {
                TopAppBar(
                    navigationIcon = {
                        IconButton(
                            onClick = { viewModel.closeProjectToHub() },
                            modifier = Modifier.testTag("back_to_hub_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "بازگشت به پروژه‌ها")
                        }
                    },
                    title = {
                        Column {
                            Text(
                                project.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${activeScreen.title} • ${uiState.lastSaveText}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    },
                    actions = {
                        AssistChip(
                            onClick = { viewModel.toggleScreenManager(true) },
                            label = { Text("صفحات (${project.screens.size})") },
                            leadingIcon = { Icon(Icons.Default.Layers, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("open_screen_manager_btn")
                        )
                        Spacer(Modifier.width(4.dp))
                        FilledIconButton(
                            onClick = { viewModel.openLiveRunner(startFromCurrentScreen = false) },
                            colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color(0xFF16A34A), contentColor = Color.White),
                            modifier = Modifier.testTag("run_live_app_btn")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = "اجرای زنده")
                        }
                        IconButton(onClick = { viewModel.manualSave() }, modifier = Modifier.testTag("save_project_btn")) {
                            Icon(Icons.Default.Save, contentDescription = "ذخیره")
                        }
                        IconButton(onClick = { viewModel.toggleSettingsDialog(true) }) {
                            Icon(Icons.Outlined.Settings, contentDescription = "تنظیمات")
                        }
                    }
                )
            },
            bottomBar = {
                if (!isWideScreen) {
                    NavigationBar {
                        WorkspaceTab.entries.forEach { tab ->
                            val selected = uiState.activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.labelFa
                                    )
                                },
                                label = { Text(tab.labelFa, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.testTag("tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isWideScreen) {
                    NavigationRail {
                        WorkspaceTab.entries.forEach { tab ->
                            val selected = uiState.activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = { Icon(tabIcon(tab, selected), contentDescription = tab.labelFa) },
                                label = { Text(tab.labelFa) },
                                modifier = Modifier.testTag("rail_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(Modifier.weight(1f).fillMaxHeight()) {
                    when (uiState.activeTab) {
                        WorkspaceTab.UI_DESIGNER -> UiDesignerScreen(
                            project = project,
                            screen = activeScreen,
                            selectedComponentIds = uiState.selectedComponentIds,
                            onAddComponent = { viewModel.addUiComponent(it) },
                            onSelectComponent = { id, multi -> viewModel.selectComponent(id, multi) },
                            onClearSelection = { viewModel.clearComponentSelection() },
                            onUpdateComponent = { viewModel.updateComponent(it) },
                            onDuplicateSelected = { viewModel.duplicateSelectedComponents() },
                            onDeleteSelected = { viewModel.deleteSelectedComponents() },
                            onMoveLayer = { id, up -> viewModel.moveComponentLayer(id, up) },
                            onUpdateScreenProps = { sid, bg, scr, ori, tb, bn ->
                                viewModel.updateScreenProperties(sid, bg, scr, ori, tb, bn)
                            }
                        )
                        WorkspaceTab.BLOCK_EDITOR -> BlockEditorScreen(
                            project = project,
                            screen = activeScreen,
                            selectedBlockIds = uiState.selectedBlockIds,
                            showGrid = uiState.settings.showGrid,
                            canUndo = uiState.canUndo,
                            canRedo = uiState.canRedo,
                            onUndo = { viewModel.undo() },
                            onRedo = { viewModel.redo() },
                            onSelectBlock = { id, multi -> viewModel.selectBlock(id, multi) },
                            onMoveBlock = { id, dx, dy -> viewModel.moveBlock(id, dx, dy) },
                            onAddBlock = { def, x, y, attach -> viewModel.addBlock(def, x, y, attach) },
                            onAddCustomBlockInstance = { cb -> viewModel.addCustomBlockInstance(cb) },
                            onUpdateBlockInput = { bid, k, v -> viewModel.updateBlockInput(bid, k, v) },
                            onConnectBlocks = { from, to, slot -> viewModel.connectBlocks(from, to, slot) },
                            onDisconnectBlockLink = { bid, slot -> viewModel.disconnectBlockLink(bid, slot) },
                            onDuplicateSelected = { viewModel.duplicateSelectedBlocks() },
                            onDeleteSelected = { viewModel.deleteSelectedBlocks() },
                            onGroupSelected = { viewModel.groupSelectedBlocks() },
                            onAddVariable = { viewModel.addVariable(it) },
                            onDeleteVariable = { viewModel.deleteVariable(it) },
                            onAddCustomBlockDef = { viewModel.addCustomBlockDef(it) },
                            onShowMessage = { viewModel.showStatus(it) }
                        )
                        WorkspaceTab.FLOWCHART_EDITOR -> FlowchartEditorScreen(
                            screen = activeScreen,
                            selectedNodeId = uiState.selectedFlowNodeId,
                            activeRuntimeNodeId = runtimeState.activeFlowNodeId,
                            showGrid = uiState.settings.showGrid,
                            onSelectNode = { viewModel.selectFlowNode(it) },
                            onAddNode = { t, x, y -> viewModel.addFlowNode(t, x, y) },
                            onMoveNode = { id, dx, dy -> viewModel.moveFlowNode(id, dx, dy) },
                            onUpdateNode = { viewModel.updateFlowNode(it) },
                            onConnectNodes = { f, t, b -> viewModel.connectFlowNodes(f, t, b) },
                            onDeleteNode = { viewModel.deleteFlowNode(it) },
                            onAutoLayout = { viewModel.autoLayoutFlowchart() },
                            onForceSync = { viewModel.forceSyncBlocksToFlowchart() },
                            onShowMessage = { viewModel.showStatus(it) }
                        )
                        WorkspaceTab.BUILD_AND_CODE -> BuildCenterScreen(
                            project = project,
                            buildState = buildState,
                            remoteServerUrl = uiState.settings.remoteBuildServerUrl,
                            githubRepository = uiState.settings.githubRepository,
                            githubConfigured = uiState.settings.githubRepository.isNotBlank() &&
                                uiState.settings.githubPersonalAccessToken.isNotBlank(),
                            onUpdateBuildConfig = { viewModel.updateBuildConfig(it) },
                            onStartBuild = { viewModel.startBuildPipeline() },
                            onCancelBuild = { viewModel.cancelBuildPipeline() },
                            onExportZipUri = { viewModel.exportBuildZip(it) },
                            onExportApkUri = { viewModel.exportBuildApk(it) },
                            onOpenSettings = { viewModel.toggleSettingsDialog(true) }
                        )
                        WorkspaceTab.RESOURCES_PLUGINS -> ResourcesPluginsScreen(
                            project = project,
                            onAddPickedResource = { uri, name, kind -> viewModel.addPickedResource(uri, name, kind) },
                            onRemoveResource = { viewModel.removeResource(it) },
                            onTogglePlugin = { viewModel.togglePlugin(it) }
                        )
                    }
                }
            }
        }
    }
}

private fun tabIcon(tab: WorkspaceTab, selected: Boolean) = when (tab) {
    WorkspaceTab.UI_DESIGNER -> if (selected) Icons.Filled.DesignServices else Icons.Outlined.DesignServices
    WorkspaceTab.BLOCK_EDITOR -> if (selected) Icons.Filled.Extension else Icons.Outlined.Extension
    WorkspaceTab.FLOWCHART_EDITOR -> if (selected) Icons.Filled.AccountTree else Icons.Outlined.AccountTree
    WorkspaceTab.BUILD_AND_CODE -> if (selected) Icons.Filled.Build else Icons.Outlined.Build
    WorkspaceTab.RESOURCES_PLUGINS -> if (selected) Icons.Filled.Widgets else Icons.Outlined.Widgets
}
