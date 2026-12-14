package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.engine.LogLevel
import com.example.engine.RuntimeEngine
import com.example.engine.RuntimeState
import com.example.model.BuilderProject
import com.example.ui.components.parseColorHex
import com.example.ui.theme.JetBrainsMonoFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveRunnerScreen(
    project: BuilderProject,
    runtimeState: RuntimeState,
    runtimeEngine: RuntimeEngine,
    onClose: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showConsole by remember { mutableStateOf(true) }
    var showVarsTab by remember { mutableStateOf(false) }

    val activeScreen = project.screens.firstOrNull { it.id == runtimeState.activeScreenId }
        ?: project.screens.firstOrNull()

    LaunchedEffect(runtimeState.toastMessage) {
        val msg = runtimeState.toastMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            runtimeEngine.dismissToast()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("اجرای زنده: ${project.name}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "صفحه فعال: ${activeScreen?.title ?: "—"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onClose, modifier = Modifier.testTag("close_live_runner_btn")) {
                        Icon(Icons.Default.Close, contentDescription = "بستن اجرای زنده")
                    }
                },
                actions = {
                    IconButton(onClick = { showConsole = !showConsole }) {
                        Icon(
                            if (showConsole) Icons.Default.Terminal else Icons.Default.DeveloperMode,
                            contentDescription = "نمایش کنسول"
                        )
                    }
                    IconButton(onClick = { runtimeEngine.startProject(project, project.startScreenId, scope) }) {
                        Icon(Icons.Default.Refresh, contentDescription = "اجرای مجدد")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Quick Screen Switcher Bar in Test Mode
            if (project.screens.size > 1) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(project.screens) { scr ->
                        FilterChip(
                            selected = scr.id == activeScreen?.id,
                            onClick = { runtimeEngine.navigateToScreen(scr.id, scope) },
                            label = { Text(scr.title) }
                        )
                    }
                }
            }

            // Live Rendered User App Viewport
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(10.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                if (activeScreen != null) {
                    val screenBg = parseColorHex(activeScreen.backgroundColorHex, Color(0xFFF8FAFC))
                    CompositionLocalProvider(
                        LocalLayoutDirection provides if (project.rtlDefault) LayoutDirection.Rtl else LayoutDirection.Ltr
                    ) {
                        Surface(
                            modifier = Modifier
                                .widthIn(max = 460.dp)
                                .fillMaxSize()
                                .border(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), RoundedCornerShape(22.dp)),
                            shape = RoundedCornerShape(22.dp),
                            color = screenBg,
                            shadowElevation = 6.dp
                        ) {
                            Column(
                                Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                activeScreen.components.forEach { comp ->
                                    val ov = runtimeState.viewOverrides[comp.viewId]
                                    if (ov?.visible != false && comp.visible) {
                                        RenderDesignerComponent(
                                            comp = comp,
                                            overrideText = ov?.text,
                                            overrideBgHex = ov?.bgColorHex,
                                            overrideTextColorHex = ov?.textColorHex,
                                            overrideProgress = ov?.progress,
                                            overrideChecked = ov?.checked,
                                            overrideImageUrl = ov?.imageUrl,
                                            interactive = true,
                                            onClick = { runtimeEngine.onComponentClicked(activeScreen.id, comp.viewId, scope) },
                                            onLongClick = { runtimeEngine.onComponentLongTouched(activeScreen.id, comp.viewId, scope) },
                                            onTextChange = { newText ->
                                                runtimeEngine.updateInputValue(comp.viewId, newText, activeScreen.id, scope)
                                            },
                                            onCheckedChange = { newChecked ->
                                                runtimeEngine.updateToggleValue(comp.viewId, newChecked, activeScreen.id, scope)
                                            },
                                            onProgressChange = { newProg ->
                                                runtimeEngine.updateProgressValue(comp.viewId, newProg, activeScreen.id, scope)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Collapsible Live Logcat & Variable Inspector
            if (showConsole) {
                Surface(
                    color = Color(0xFF0F172A),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .border(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(Modifier.fillMaxSize()) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF1E293B))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = !showVarsTab,
                                    onClick = { showVarsTab = false },
                                    label = { Text("گزارش اجرا (Log ${runtimeState.logs.size})") }
                                )
                                FilterChip(
                                    selected = showVarsTab,
                                    onClick = { showVarsTab = true },
                                    label = { Text("متغیرها (${runtimeState.variables.size})") }
                                )
                            }
                            if (runtimeState.activeBlockId != null) {
                                Text(
                                    "▶ ${runtimeState.activeBlockId}",
                                    color = Color(0xFF22C55E),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }

                        if (!showVarsTab) {
                            LazyColumn(
                                contentPadding = PaddingValues(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                items(runtimeState.logs.asReversed(), key = { it.id }) { entry ->
                                    val color = when (entry.level) {
                                        LogLevel.ERROR -> Color(0xFFF87171)
                                        LogLevel.WARN -> Color(0xFFFBBF24)
                                        LogLevel.EXEC -> Color(0xFF38BDF8)
                                        LogLevel.INFO -> Color(0xFF86EFAC)
                                    }
                                    Text(
                                        "[${entry.timeText}] ${entry.level.tag}: ${entry.message}",
                                        color = color,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                items(runtimeState.variables.entries.toList()) { (k, v) ->
                                    Text(
                                        "$k = \"$v\"",
                                        color = Color(0xFFE2E8F0),
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    runtimeState.dialogState?.let { dlg ->
        AlertDialog(
            onDismissRequest = { runtimeEngine.dismissDialog() },
            title = { Text(dlg.title) },
            text = { Text(dlg.message) },
            confirmButton = {
                Button(onClick = { runtimeEngine.dismissDialog() }) { Text("تایید") }
            }
        )
    }
}
