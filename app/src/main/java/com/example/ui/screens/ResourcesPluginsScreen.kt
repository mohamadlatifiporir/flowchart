package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.engine.AndroidCodeGenerator
import com.example.model.*
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun ResourcesPluginsScreen(
    project: BuilderProject,
    onAddPickedResource: (android.net.Uri, String, ResourceKind) -> Unit,
    onRemoveResource: (String) -> Unit,
    onTogglePlugin: (String) -> Unit
) {
    var activeSubTab by remember { mutableIntStateOf(0) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onAddPickedResource(uri, "image_${project.resources.size + 1}.jpg", ResourceKind.IMAGE)
        }
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onAddPickedResource(uri, "asset_${project.resources.size + 1}.ttf", ResourceKind.FONT)
        }
    }

    val detectedPermissions = remember(project) {
        AndroidCodeGenerator.collectUsedPermissions(project)
    }

    Column(Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = activeSubTab) {
            Tab(
                selected = activeSubTab == 0,
                onClick = { activeSubTab = 0 },
                text = { Text("فایل‌ها و منابع (${project.resources.size})") },
                icon = { Icon(Icons.Default.PermMedia, contentDescription = null) }
            )
            Tab(
                selected = activeSubTab == 1,
                onClick = { activeSubTab = 1 },
                text = { Text("افزونه‌ها و کتابخانه‌ها") },
                icon = { Icon(Icons.Default.Extension, contentDescription = null) }
            )
            Tab(
                selected = activeSubTab == 2,
                onClick = { activeSubTab = 2 },
                text = { Text("مجوزها (${detectedPermissions.size})") },
                icon = { Icon(Icons.Default.Security, contentDescription = null) }
            )
        }

        when (activeSubTab) {
            0 -> {
                LazyColumn(
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                modifier = Modifier.weight(1f).testTag("pick_image_resource_btn")
                            ) {
                                Icon(Icons.Default.AddPhotoAlternate, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("افزودن تصویر")
                            }
                            OutlinedButton(
                                onClick = { filePicker.launch(arrayOf("*/*")) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.FontDownload, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("افزودن فونت / فایل")
                            }
                        }
                    }

                    if (project.resources.isEmpty()) {
                        item {
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                                Column(
                                    Modifier.fillMaxWidth().padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(40.dp))
                                    Text("هنوز تصویری یا فونتی به پروژه اضافه نشده است")
                                    Text("با دکمه‌های بالا بدون نیاز به مجوز اضافه از گالری تصویر انتخاب کنید.", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    } else {
                        items(project.resources, key = { it.id }) { res ->
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                Row(
                                    Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(res.name, fontWeight = FontWeight.Bold)
                                        Text("${res.kind.labelFa} • ${res.sizeBytes / 1024} KB", style = MaterialTheme.typography.bodySmall)
                                    }
                                    IconButton(onClick = { onRemoveResource(res.id) }) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "حذف منبع", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            1 -> {
                LazyColumn(
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(PluginCatalog.allPlugins, key = { it.id }) { plugin ->
                        val installed = plugin.id in project.installedPluginIds
                        val compatible = project.buildConfig.minSdk >= plugin.compatibleMinSdk
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(
                                1.dp,
                                if (installed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            )
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text("${plugin.name} v${plugin.version}", fontWeight = FontWeight.Bold)
                                        Text("توسعه‌دهنده: ${plugin.author}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Switch(
                                        checked = installed,
                                        enabled = compatible,
                                        onCheckedChange = { onTogglePlugin(plugin.id) }
                                    )
                                }
                                Text(plugin.descriptionFa, style = MaterialTheme.typography.bodySmall)
                                if (plugin.gradleDependency.isNotBlank()) {
                                    Text(
                                        plugin.gradleDependency,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
            2 -> {
                LazyColumn(
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item {
                        Text(
                            "مجوزهای زیر به‌طور خودکار بر اساس بلوک‌ها و کامپوننت‌های استفاده‌شده در پروژه تشخیص داده شده‌اند و در AndroidManifest.xml خروجی ثبت می‌شوند:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (detectedPermissions.isEmpty()) {
                        item {
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                                Text("در حال حاضر این اپلیکیشن به هیچ مجوز حساسی نیاز ندارد.", Modifier.padding(16.dp))
                            }
                        }
                    } else {
                        items(detectedPermissions) { perm ->
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(Icons.Default.Verified, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text(perm, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
