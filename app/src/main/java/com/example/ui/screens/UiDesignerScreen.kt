package com.example.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.model.*
import com.example.ui.components.ColorSwatchRow
import com.example.ui.components.parseColorHex
import com.example.ui.theme.JetBrainsMonoFontFamily

enum class PreviewDeviceSize(val labelFa: String, val widthDp: Int) {
    PHONE("گوشی (340dp)", 340),
    FOLDABLE("تاشو (460dp)", 460),
    TABLET("تبلت (580dp)", 580)
}

@Composable
fun UiDesignerScreen(
    project: BuilderProject,
    screen: AppScreen,
    selectedComponentIds: Set<String>,
    onAddComponent: (ComponentType) -> Unit,
    onSelectComponent: (String, Boolean) -> Unit,
    onClearSelection: () -> Unit,
    onUpdateComponent: (UiComponent) -> Unit,
    onDuplicateSelected: () -> Unit,
    onDeleteSelected: () -> Unit,
    onMoveLayer: (String, Boolean) -> Unit,
    onUpdateScreenProps: (String, String?, Boolean?, ScreenOrientation?, Boolean?, Boolean?) -> Unit
) {
    var showPaletteDialog by remember { mutableStateOf(false) }
    var showLayersDialog by remember { mutableStateOf(false) }
    var multiSelectMode by remember { mutableStateOf(false) }
    var deviceSize by remember { mutableStateOf(PreviewDeviceSize.PHONE) }
    var previewRtl by remember(project.rtlDefault) { mutableStateOf(project.rtlDefault) }

    val selectedComp = selectedComponentIds.singleOrNull()?.let { id ->
        screen.components.firstOrNull { it.id == id }
    }

    Column(Modifier.fillMaxSize()) {
        // Designer Top Toolbar
        Surface(tonalElevation = 3.dp, color = MaterialTheme.colorScheme.surface) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item {
                    FilledTonalButton(
                        onClick = { showPaletteDialog = true },
                        modifier = Modifier.testTag("add_ui_component_btn")
                    ) {
                        Icon(Icons.Default.AddBox, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("افزودن کامپوننت (20)")
                    }
                }
                item {
                    OutlinedButton(onClick = { showLayersDialog = true }) {
                        Icon(Icons.Default.Layers, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("لایه‌ها (${screen.components.size})")
                    }
                }
                item {
                    FilterChip(
                        selected = multiSelectMode,
                        onClick = { multiSelectMode = !multiSelectMode },
                        label = { Text("چندتایی") }
                    )
                }
                item {
                    FilterChip(
                        selected = previewRtl,
                        onClick = { previewRtl = !previewRtl },
                        label = { Text(if (previewRtl) "RTL فارسی" else "LTR") }
                    )
                }
                item {
                    val isLandscape = screen.orientation == ScreenOrientation.LANDSCAPE
                    FilterChip(
                        selected = isLandscape,
                        onClick = {
                            onUpdateScreenProps(
                                screen.id,
                                null,
                                null,
                                if (isLandscape) ScreenOrientation.PORTRAIT else ScreenOrientation.LANDSCAPE,
                                null,
                                null
                            )
                        },
                        label = { Text(if (isLandscape) "افقی" else "عمودی") },
                        leadingIcon = { Icon(Icons.Default.ScreenRotation, contentDescription = null, modifier = Modifier.size(15.dp)) }
                    )
                }
                item {
                    FilterChip(
                        selected = false,
                        onClick = {
                            val entries = PreviewDeviceSize.entries
                            deviceSize = entries[(entries.indexOf(deviceSize) + 1) % entries.size]
                        },
                        label = { Text(deviceSize.labelFa) }
                    )
                }
                if (selectedComponentIds.isNotEmpty()) {
                    item {
                        IconButton(onClick = onDuplicateSelected) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "کپی المان")
                        }
                        IconButton(onClick = onDeleteSelected) {
                            Icon(Icons.Default.Delete, contentDescription = "حذف المان", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        // Quick Component Strip for fast 1-tap drop
        LazyRow(
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
        ) {
            items(
                listOf(
                    ComponentType.TEXT_VIEW,
                    ComponentType.BUTTON,
                    ComponentType.EDIT_TEXT,
                    ComponentType.CARD_VIEW,
                    ComponentType.IMAGE_VIEW,
                    ComponentType.SWITCH,
                    ComponentType.CHECK_BOX,
                    ComponentType.PROGRESS_BAR,
                    ComponentType.RECYCLER_VIEW
                )
            ) { cType ->
                AssistChip(
                    onClick = { onAddComponent(cType) },
                    label = { Text(cType.xmlTag, style = MaterialTheme.typography.labelSmall) },
                    leadingIcon = { Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp)) }
                )
            }
        }

        // Phone Frame Canvas
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .clickable(onClick = onClearSelection)
                .horizontalScroll(rememberScrollState()),
            contentAlignment = Alignment.Center
        ) {
            val frameWidth = if (screen.orientation == ScreenOrientation.LANDSCAPE) {
                (deviceSize.widthDp * 1.35f).dp
            } else {
                deviceSize.widthDp.dp
            }
            val screenBg = parseColorHex(screen.backgroundColorHex, Color(0xFFF8FAFC))

            CompositionLocalProvider(
                LocalLayoutDirection provides if (previewRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
            ) {
                Surface(
                    modifier = Modifier
                        .padding(14.dp)
                        .width(frameWidth)
                        .fillMaxHeight()
                        .border(4.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(28.dp)),
                    shape = RoundedCornerShape(28.dp),
                    color = screenBg,
                    tonalElevation = 4.dp,
                    shadowElevation = 8.dp
                ) {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (screen.components.isEmpty()) {
                            Column(
                                Modifier.fillMaxWidth().padding(vertical = 80.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Widgets, contentDescription = null, tint = Color(0xFF64748B), modifier = Modifier.size(40.dp))
                                Text("صفحه خالی است", color = Color(0xFF334155), fontWeight = FontWeight.Bold)
                                Text("از نوار بالا یا دکمه افزودن، المان‌ها را اضافه کنید.", color = Color(0xFF64748B), style = MaterialTheme.typography.bodySmall)
                            }
                        }

                        screen.components.forEach { comp ->
                            val isSelected = comp.id in selectedComponentIds
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        width = if (isSelected) 2.dp else 0.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable { onSelectComponent(comp.id, multiSelectMode) }
                                    .testTag("designer_comp_${comp.viewId}")
                            ) {
                                RenderDesignerComponent(comp)
                            }
                        }
                    }
                }
            }
        }

        // Properties Inspector Panel
        if (selectedComp != null) {
            ComponentPropertiesPanel(
                component = selectedComp,
                onUpdate = onUpdateComponent,
                onMoveUp = { onMoveLayer(selectedComp.id, true) },
                onMoveDown = { onMoveLayer(selectedComp.id, false) },
                onClose = onClearSelection
            )
        }
    }

    if (showPaletteDialog) {
        AlertDialog(
            onDismissRequest = { showPaletteDialog = false },
            title = { Text("همه کامپوننت‌های رابط کاربری (20)") },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.heightIn(max = 420.dp)) {
                    items(ComponentType.entries) { cType ->
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable {
                                onAddComponent(cType)
                                showPaletteDialog = false
                            },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column {
                                    Text(cType.labelFa, fontWeight = FontWeight.Bold)
                                    Text(cType.xmlTag, style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily)
                                }
                                Icon(Icons.Default.AddCircleOutline, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showPaletteDialog = false }) { Text("بستن") } }
        )
    }

    if (showLayersDialog) {
        AlertDialog(
            onDismissRequest = { showLayersDialog = false },
            title = { Text("ساختار و لایه‌های صفحه (${screen.name})") },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.heightIn(max = 400.dp)) {
                    items(screen.components, key = { it.id }) { comp ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable {
                                    onSelectComponent(comp.id, false)
                                    showLayersDialog = false
                                }
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(comp.viewId, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold)
                                Text(comp.type.labelFa, style = MaterialTheme.typography.bodySmall)
                            }
                            Row {
                                IconButton(onClick = { onMoveLayer(comp.id, true) }) {
                                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = "بالا")
                                }
                                IconButton(onClick = { onMoveLayer(comp.id, false) }) {
                                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = "پایین")
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showLayersDialog = false }) { Text("بستن") } }
        )
    }
}

@Composable
fun RenderDesignerComponent(
    comp: UiComponent,
    overrideText: String? = null,
    overrideBgHex: String? = null,
    overrideTextColorHex: String? = null,
    overrideProgress: Int? = null,
    overrideChecked: Boolean? = null,
    overrideImageUrl: String? = null,
    interactive: Boolean = false,
    onClick: () -> Unit = {},
    onLongClick: () -> Unit = {},
    onTextChange: (String) -> Unit = {},
    onCheckedChange: (Boolean) -> Unit = {},
    onProgressChange: (Int) -> Unit = {}
) {
    val text = overrideText ?: comp.text
    val bgColor = parseColorHex(overrideBgHex ?: comp.bgColorHex, Color.Transparent)
    val textColor = parseColorHex(overrideTextColorHex ?: comp.textColorHex, Color(0xFF0F172A))
    val progress = overrideProgress ?: comp.progress
    val checked = overrideChecked ?: comp.checked
    val textAlign = when (comp.alignment) {
        TextAlignMode.CENTER -> TextAlign.Center
        TextAlignMode.END -> TextAlign.End
        TextAlignMode.START -> TextAlign.Start
    }
    val boxMod = Modifier
        .padding(comp.marginDp.dp)
        .then(if (comp.widthMode == SizeMode.MATCH_PARENT) Modifier.fillMaxWidth() else Modifier.width(comp.widthDp.dp))
        .clip(RoundedCornerShape(comp.cornerRadiusDp.dp))

    when (comp.type) {
        ComponentType.TOOLBAR -> {
            Surface(color = parseColorHex(overrideBgHex ?: comp.bgColorHex, Color(0xFF4F46E5)), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Menu, contentDescription = null, tint = Color.White)
                    Spacer(Modifier.width(12.dp))
                    Text(text.ifBlank { comp.viewId }, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                }
            }
        }
        ComponentType.TEXT_VIEW -> {
            Text(
                text = text,
                color = textColor,
                fontSize = comp.textSizeSp.sp,
                textAlign = textAlign,
                modifier = boxMod
                    .background(bgColor)
                    .padding(comp.paddingDp.dp)
                    .then(if (interactive) Modifier.clickable(onClick = onClick) else Modifier)
            )
        }
        ComponentType.BUTTON -> {
            Button(
                onClick = { if (interactive) onClick() },
                shape = RoundedCornerShape(comp.cornerRadiusDp.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = parseColorHex(overrideBgHex ?: comp.bgColorHex, Color(0xFF6366F1)),
                    contentColor = Color.White
                ),
                modifier = boxMod.minimumInteractiveComponentSize()
            ) {
                Text(text.ifBlank { "دکمه" }, fontSize = comp.textSizeSp.sp)
            }
        }
        ComponentType.EDIT_TEXT -> {
            OutlinedTextField(
                value = text,
                onValueChange = { if (interactive) onTextChange(it) },
                placeholder = { Text(comp.hint) },
                readOnly = !interactive,
                singleLine = true,
                modifier = boxMod
            )
        }
        ComponentType.IMAGE_VIEW -> {
            val url = (overrideImageUrl ?: comp.imageUrl).ifBlank { null }
            Box(
                modifier = Modifier
                    .padding(comp.marginDp.dp)
                    .fillMaxWidth()
                    .height(comp.heightDp.coerceAtLeast(96).dp)
                    .clip(RoundedCornerShape(comp.cornerRadiusDp.dp))
                    .background(Color(0xFFE2E8F0)),
                contentAlignment = Alignment.Center
            ) {
                if (url != null) {
                    AsyncImage(model = url, contentDescription = comp.viewId, modifier = Modifier.fillMaxSize())
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.Image, contentDescription = null, tint = Color(0xFF64748B), modifier = Modifier.size(32.dp))
                        Text("ImageView", style = MaterialTheme.typography.labelSmall, color = Color(0xFF64748B))
                    }
                }
            }
        }
        ComponentType.CHECK_BOX -> {
            Row(
                boxMod.clickable { if (interactive) onCheckedChange(!checked) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(checked = checked, onCheckedChange = { if (interactive) onCheckedChange(it) })
                Text(text, color = textColor)
            }
        }
        ComponentType.RADIO_BUTTON -> {
            Row(
                boxMod.clickable { if (interactive) onCheckedChange(!checked) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(selected = checked, onClick = { if (interactive) onCheckedChange(!checked) })
                Text(text, color = textColor)
            }
        }
        ComponentType.SWITCH -> {
            Row(
                boxMod.padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text, color = textColor)
                Switch(checked = checked, onCheckedChange = { if (interactive) onCheckedChange(it) })
            }
        }
        ComponentType.SLIDER -> {
            Slider(
                value = progress / 100f,
                onValueChange = { if (interactive) onProgressChange((it * 100).toInt()) },
                modifier = boxMod
            )
        }
        ComponentType.PROGRESS_BAR -> {
            LinearProgressIndicator(
                progress = { (progress / 100f).coerceIn(0f, 1f) },
                modifier = boxMod.height(10.dp)
            )
        }
        ComponentType.CARD_VIEW -> {
            Card(
                modifier = boxMod.then(if (interactive) Modifier.clickable(onClick = onClick) else Modifier),
                shape = RoundedCornerShape(comp.cornerRadiusDp.dp),
                colors = CardDefaults.cardColors(containerColor = parseColorHex(overrideBgHex ?: comp.bgColorHex, Color.White)),
                elevation = CardDefaults.cardElevation(defaultElevation = comp.elevationDp.dp)
            ) {
                Column(Modifier.padding(comp.paddingDp.dp)) {
                    Text(text.ifBlank { "محتوای کارت" }, color = Color(0xFF0F172A), fontWeight = FontWeight.Medium)
                }
            }
        }
        ComponentType.RECYCLER_VIEW -> {
            val listItems = comp.itemsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty {
                listOf("ردیف ۱", "ردیف ۲", "ردیف ۳")
            }
            Column(
                boxMod.border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(10.dp)).padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("RecyclerView", style = MaterialTheme.typography.labelSmall, color = Color(0xFF64748B))
                listItems.forEach { rowTxt ->
                    Surface(color = Color(0xFFF1F5F9), shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(rowTxt, modifier = Modifier.padding(10.dp), color = Color(0xFF0F172A))
                    }
                }
            }
        }
        ComponentType.LINEAR_LAYOUT, ComponentType.CONSTRAINT_LAYOUT, ComponentType.SCROLL_VIEW -> {
            Box(
                boxMod
                    .height(84.dp)
                    .border(1.dp, Color(0xFF94A3B8), RoundedCornerShape(10.dp))
                    .background(Color(0xFFF1F5F9).copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center
            ) {
                Text("${comp.type.xmlTag} (${comp.viewId})", style = MaterialTheme.typography.labelSmall, color = Color(0xFF475569))
            }
        }
        ComponentType.WEB_VIEW -> {
            Box(
                boxMod.height(120.dp).border(1.dp, Color(0xFF94A3B8), RoundedCornerShape(10.dp)).background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Language, contentDescription = null, tint = Color(0xFF0284C7))
                    Text("WebView: ${text.ifBlank { "https://..." }}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF334155))
                }
            }
        }
        ComponentType.BOTTOM_NAV -> {
            val navItems = comp.itemsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf("خانه", "تنظیمات") }
            Surface(color = Color(0xFFF1F5F9), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                    navItems.take(4).forEach { lbl ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.Circle, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color(0xFF6366F1))
                            Text(lbl, style = MaterialTheme.typography.labelSmall, color = Color(0xFF1E293B))
                        }
                    }
                }
            }
        }
        ComponentType.DRAWER_NAV -> {
            Surface(color = Color(0xFFE2E8F0), shape = RoundedCornerShape(10.dp), modifier = boxMod) {
                Column(Modifier.padding(10.dp)) {
                    Text("منوی کشویی (Drawer)", fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
                    Text(comp.itemsCsv, style = MaterialTheme.typography.bodySmall, color = Color(0xFF475569))
                }
            }
        }
        ComponentType.DIALOG -> {
            Card(colors = CardDefaults.cardColors(containerColor = Color.White), modifier = boxMod) {
                Column(Modifier.padding(12.dp)) {
                    Text("پیش‌نمایش Dialog", fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
                    Text(text, color = Color(0xFF475569), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        ComponentType.SNACKBAR -> {
            Surface(color = Color(0xFF1E293B), shape = RoundedCornerShape(8.dp), modifier = boxMod) {
                Text(text.ifBlank { "پیام اسنک‌بار" }, color = Color.White, modifier = Modifier.padding(12.dp))
            }
        }
    }
}

@Composable
private fun ComponentPropertiesPanel(
    component: UiComponent,
    onUpdate: (UiComponent) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onClose: () -> Unit
) {
    Surface(
        tonalElevation = 8.dp,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 270.dp)
            .border(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("ویژگی‌های ${component.type.xmlTag}", fontWeight = FontWeight.Bold)
                    Row {
                        IconButton(onClick = onMoveUp) { Icon(Icons.Default.ArrowUpward, contentDescription = "بالا") }
                        IconButton(onClick = onMoveDown) { Icon(Icons.Default.ArrowDownward, contentDescription = "پایین") }
                        IconButton(onClick = onClose) { Icon(Icons.Default.Close, contentDescription = "بستن") }
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = component.viewId,
                        onValueChange = { onUpdate(component.copy(viewId = it.replace(" ", "_"))) },
                        label = { Text("شناسه (viewId)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = component.text,
                        onValueChange = { onUpdate(component.copy(text = it)) },
                        label = { Text("متن (Text)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = component.textSizeSp.toInt().toString(),
                        onValueChange = {
                            val sz = it.toFloatOrNull()?.coerceIn(8f, 48f) ?: component.textSizeSp
                            onUpdate(component.copy(textSizeSp = sz))
                        },
                        label = { Text("اندازه فونت (sp)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = component.paddingDp.toString(),
                        onValueChange = {
                            val pad = it.toIntOrNull()?.coerceIn(0, 64) ?: component.paddingDp
                            onUpdate(component.copy(paddingDp = pad))
                        },
                        label = { Text("Padding (dp)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = component.cornerRadiusDp.toString(),
                        onValueChange = {
                            val rad = it.toIntOrNull()?.coerceIn(0, 48) ?: component.cornerRadiusDp
                            onUpdate(component.copy(cornerRadiusDp = rad))
                        },
                        label = { Text("گردی گوشه") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            item {
                Text("رنگ پس‌زمینه المان:", style = MaterialTheme.typography.labelMedium)
                ColorSwatchRow(
                    selectedHex = component.bgColorHex,
                    onSelect = { onUpdate(component.copy(bgColorHex = it)) }
                )
            }
            item {
                Text("رنگ متن:", style = MaterialTheme.typography.labelMedium)
                ColorSwatchRow(
                    selectedHex = component.textColorHex,
                    onSelect = { onUpdate(component.copy(textColorHex = it)) }
                )
            }
        }
    }
}
