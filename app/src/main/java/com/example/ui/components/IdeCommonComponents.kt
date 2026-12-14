package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.model.*
import com.example.ui.theme.AccentPreset
import com.example.ui.theme.JetBrainsMonoFontFamily

fun parseColorHex(hex: String, fallback: Color = Color(0xFF6366F1)): Color {
    return runCatching {
        val clean = hex.trim()
        if (clean == "#00000000") Color.Transparent
        else Color(android.graphics.Color.parseColor(clean))
    }.getOrDefault(fallback)
}

val PresetPaletteHex = listOf(
    "#6366F1", "#4F46E5", "#06B6D4", "#0891B2",
    "#10B981", "#F59E0B", "#EF4444", "#EC4899",
    "#8B5CF6", "#0F172A", "#FFFFFF", "#F8FAFC"
)

@Composable
fun ColorSwatchRow(
    selectedHex: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(vertical = 4.dp)
    ) {
        items(PresetPaletteHex) { hex ->
            val color = parseColorHex(hex)
            val isSelected = selectedHex.equals(hex, ignoreCase = true)
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(color)
                    .border(
                        width = if (isSelected) 3.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        shape = CircleShape
                    )
                    .clickable { onSelect(hex) },
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = if (hex.equals("#FFFFFF", true) || hex.equals("#F8FAFC", true)) Color.Black else Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun IdeSettingsDialog(
    settings: IdeSettings,
    onDismiss: () -> Unit,
    onSave: (IdeSettings) -> Unit
) {
    var draft by remember(settings) { mutableStateOf(settings) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("تنظیمات محیط توسعه (IDE)", style = MaterialTheme.typography.titleLarge)
            }
        },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                item {
                    Text("حالت نمایش (Theme)", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = draft.themeMode == mode,
                                onClick = { draft = draft.copy(themeMode = mode) },
                                label = { Text(mode.labelFa, style = MaterialTheme.typography.bodySmall) }
                            )
                        }
                    }
                }
                item {
                    Text("رنگ تاکیدی (Accent)", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(AccentPreset.entries) { preset ->
                            val selected = draft.accentKey == preset.key
                            FilterChip(
                                selected = selected,
                                onClick = { draft = draft.copy(accentKey = preset.key) },
                                leadingIcon = {
                                    Box(
                                        Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(preset.color)
                                    )
                                },
                                label = { Text(preset.labelFa, style = MaterialTheme.typography.bodySmall) }
                            )
                        }
                    }
                }
                item {
                    Text("زبان و جهت محیط (Language)", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = draft.language == lang,
                                onClick = { draft = draft.copy(language = lang) },
                                label = { Text(lang.label) }
                            )
                        }
                    }
                }
                item {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("ذخیره خودکار تغییرات")
                        Switch(checked = draft.autoSave, onCheckedChange = { draft = draft.copy(autoSave = it) })
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("نمایش شبکه نقطه‌ای بوم")
                        Switch(checked = draft.showGrid, onCheckedChange = { draft = draft.copy(showGrid = it) })
                    }
                }
                item {
                    Text("اتصال بیلد ابری GitHub Actions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = draft.githubRepository,
                        onValueChange = { draft = draft.copy(githubRepository = it.trim()) },
                        label = { Text("مخزن GitHub") },
                        placeholder = { Text("mohamadlatifiporir/flowchart") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = draft.githubPersonalAccessToken,
                        onValueChange = { draft = draft.copy(githubPersonalAccessToken = it.trim()) },
                        label = { Text("GitHub Fine-grained Personal Access Token") },
                        placeholder = { Text("github_pat_...") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "دسترسی لازم: Contents و Actions هر دو Read and write و Metadata روی Read-only. توکن با Android Keystore رمزگذاری و در فضای خصوصی اپ ذخیره می‌شود؛ آن را در سورس یا مخزن قرار ندهید.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                item {
                    OutlinedTextField(
                        value = draft.remoteBuildServerUrl,
                        onValueChange = { draft = draft.copy(remoteBuildServerUrl = it) },
                        label = { Text("آدرس سرور بیلد Gradle (اختیاری)") },
                        placeholder = { Text("https://build.myserver.dev") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "با تنظیم GitHub، سورس پروژه به شاخهٔ موقت ارسال می‌شود، Gradle در GitHub Actions اجرا می‌شود و APK واقعی به گوشی برمی‌گردد.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(draft)
                    onDismiss()
                },
                modifier = Modifier.testTag("save_settings_button")
            ) { Text("ذخیره تنظیمات") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}

@Composable
fun ScreenManagerDialog(
    project: BuilderProject,
    activeScreenId: String,
    onSelectScreen: (String) -> Unit,
    onAddScreen: (String, String) -> Unit,
    onDeleteScreen: (String) -> Unit,
    onSetStartScreen: (String) -> Unit,
    onUpdateScreenProps: (String, String?, Boolean?, ScreenOrientation?, Boolean?, Boolean?) -> Unit,
    onDismiss: () -> Unit
) {
    var newName by remember { mutableStateOf("") }
    var newTitle by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Layers, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("مدیریت صفحات اپلیکیشن (${project.screens.size})")
            }
        },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.heightIn(max = 420.dp)) {
                items(project.screens, key = { it.id }) { scr ->
                    val isStart = scr.id == project.startScreenId
                    val isActive = scr.id == activeScreenId
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                            else MaterialTheme.colorScheme.surfaceVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelectScreen(scr.id)
                                onDismiss()
                            }
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(scr.title, fontWeight = FontWeight.Bold)
                                    Text(
                                        "${scr.name} • ${scr.components.size} المان • ${scr.logicProgram.blocks.size} بلوک",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isStart) {
                                    AssistChip(onClick = {}, label = { Text("شروع", style = MaterialTheme.typography.labelSmall) })
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (!isStart) {
                                    TextButton(onClick = { onSetStartScreen(scr.id) }) {
                                        Text("تنظیم به‌عنوان شروع")
                                    }
                                }
                                TextButton(onClick = {
                                    val nextOrient = if (scr.orientation == ScreenOrientation.PORTRAIT)
                                        ScreenOrientation.LANDSCAPE else ScreenOrientation.PORTRAIT
                                    onUpdateScreenProps(scr.id, null, null, nextOrient, null, null)
                                }) {
                                    Text(if (scr.orientation == ScreenOrientation.PORTRAIT) "عمودی" else "افقی")
                                }
                                if (project.screens.size > 1) {
                                    IconButton(onClick = { onDeleteScreen(scr.id) }) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "حذف صفحه", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
                item {
                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    Text("افزودن صفحه جدید", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("نام انگلیسی کلاس (مثل ProfileScreen)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = newTitle,
                        onValueChange = { newTitle = it },
                        label = { Text("عنوان فارسی صفحه") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            if (newName.isNotBlank() || newTitle.isNotBlank()) {
                                onAddScreen(newName.ifBlank { "Page${project.screens.size + 1}" }, newTitle)
                                newName = ""
                                newTitle = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("add_screen_confirm_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("ساخت صفحه جدید")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("بستن") }
        }
    )
}
