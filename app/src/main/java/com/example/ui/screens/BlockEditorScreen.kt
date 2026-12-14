package com.example.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.*
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.roundToInt

@Composable
fun BlockEditorScreen(
    project: BuilderProject,
    screen: AppScreen,
    selectedBlockIds: Set<String>,
    showGrid: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSelectBlock: (String, Boolean) -> Unit,
    onMoveBlock: (String, Float, Float) -> Unit,
    onAddBlock: (BlockDefinition, Float, Float, String?) -> Unit,
    onAddCustomBlockInstance: (CustomBlockDef) -> Unit,
    onUpdateBlockInput: (String, String, String) -> Unit,
    onConnectBlocks: (String, String, String) -> String?,
    onDisconnectBlockLink: (String, String) -> Unit,
    onDuplicateSelected: () -> Unit,
    onDeleteSelected: () -> Unit,
    onGroupSelected: () -> Unit,
    onAddVariable: (VariableDef) -> Unit,
    onDeleteVariable: (String) -> Unit,
    onAddCustomBlockDef: (CustomBlockDef) -> Unit,
    onShowMessage: (String) -> Unit
) {
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var multiSelectMode by remember { mutableStateOf(false) }
    var showPaletteSheet by remember { mutableStateOf(false) }
    var showVarManager by remember { mutableStateOf(false) }
    var showCustomBlockDialog by remember { mutableStateOf(false) }
    var pendingConnectSource by remember { mutableStateOf<Pair<String, String>?>(null) } // blockId to slot
    var editingBlockId by remember { mutableStateOf<String?>(null) }

    val blocks = screen.logicProgram.blocks
    val blockMap = remember(blocks) { blocks.associateBy { it.id } }
    val editingBlock = editingBlockId?.let { blockMap[it] } ?: selectedBlockIds.singleOrNull()?.let { blockMap[it] }

    Column(Modifier.fillMaxSize()) {
        // Studio Toolbar
        Surface(
            tonalElevation = 3.dp,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item {
                    FilledTonalButton(
                        onClick = { showPaletteSheet = true },
                        modifier = Modifier.testTag("open_block_palette_btn")
                    ) {
                        Icon(Icons.Default.Extension, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("افزودن بلوک")
                    }
                }
                item {
                    IconButton(onClick = onUndo, enabled = canUndo) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "بازگردانی")
                    }
                    IconButton(onClick = onRedo, enabled = canRedo) {
                        Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "تکرار")
                    }
                }
                item {
                    FilterChip(
                        selected = multiSelectMode,
                        onClick = { multiSelectMode = !multiSelectMode },
                        label = { Text("انتخاب چندتایی") },
                        leadingIcon = { Icon(Icons.Default.Checklist, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                }
                item {
                    OutlinedButton(onClick = { showVarManager = true }, modifier = Modifier.testTag("manage_vars_btn")) {
                        Icon(Icons.Default.DataObject, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("متغیرها (${project.variables.size})")
                    }
                }
                item {
                    OutlinedButton(onClick = { showCustomBlockDialog = true }) {
                        Icon(Icons.Default.Widgets, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("بلوک سفارشی")
                    }
                }
                if (selectedBlockIds.isNotEmpty()) {
                    item {
                        IconButton(onClick = onDuplicateSelected) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "کپی بلوک")
                        }
                        IconButton(onClick = onGroupSelected) {
                            Icon(Icons.Default.FolderZip, contentDescription = "گروه‌بندی")
                        }
                        IconButton(onClick = onDeleteSelected) {
                            Icon(Icons.Default.Delete, contentDescription = "حذف بلوک", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { zoomScale = (zoomScale - 0.15f).coerceAtLeast(0.55f) }) {
                            Icon(Icons.Default.ZoomOut, contentDescription = "کوچک‌نمایی")
                        }
                        Text("${(zoomScale * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                        IconButton(onClick = { zoomScale = (zoomScale + 0.15f).coerceAtMost(1.75f) }) {
                            Icon(Icons.Default.ZoomIn, contentDescription = "بزرگ‌نمایی")
                        }
                        IconButton(onClick = { zoomScale = 1f; panOffset = Offset.Zero }) {
                            Icon(Icons.Default.CenterFocusStrong, contentDescription = "بازنشانی نما")
                        }
                    }
                }
            }
        }

        // Pending Connect Banner
        pendingConnectSource?.let { (srcId, slot) ->
            Surface(color = MaterialTheme.colorScheme.tertiaryContainer, modifier = Modifier.fillMaxWidth()) {
                Row(
                    Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "حالت اتصال ($slot): روی بلوک مقصد ضربه بزنید تا متصل شود",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = { pendingConnectSource = null }) { Text("لغو") }
                }
            }
        }

        // Interactive Block Canvas
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        panOffset += pan
                        zoomScale = (zoomScale * zoom).coerceIn(0.55f, 1.8f)
                    }
                }
        ) {
            val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
            val wireNextColor = MaterialTheme.colorScheme.primary
            val wireYesColor = Color(0xFF22C55E)
            val wireNoColor = Color(0xFFEF4444)

            // Grid + Connector Wires Layer
            Canvas(Modifier.fillMaxSize()) {
                if (showGrid) {
                    val step = 36f * zoomScale
                    val startX = ((panOffset.x % step) + step) % step
                    val startY = ((panOffset.y % step) + step) % step
                    var x = startX
                    while (x < size.width) {
                        var y = startY
                        while (y < size.height) {
                            drawCircle(gridColor, radius = 1.6f, center = Offset(x, y))
                            y += step
                        }
                        x += step
                    }
                }

                // Draw connections between linked blocks
                blocks.forEach { b ->
                    val startCenter = Offset(
                        (b.x + 115f) * zoomScale + panOffset.x,
                        (b.y + 72f) * zoomScale + panOffset.y
                    )
                    listOf(
                        Triple(b.nextBlockId, wireNextColor, false),
                        Triple(b.branchYesBlockId, wireYesColor, true),
                        Triple(b.branchNoBlockId, wireNoColor, true)
                    ).forEach { (targetId, color, dashed) ->
                        val target = targetId?.let { blockMap[it] }
                        if (target != null) {
                            val endTop = Offset(
                                (target.x + 115f) * zoomScale + panOffset.x,
                                (target.y + 6f) * zoomScale + panOffset.y
                            )
                            val path = androidx.compose.ui.graphics.Path().apply {
                                moveTo(startCenter.x, startCenter.y)
                                val midY = (startCenter.y + endTop.y) / 2f
                                cubicTo(startCenter.x, midY, endTop.x, midY, endTop.x, endTop.y)
                            }
                            drawPath(
                                path = path,
                                color = color,
                                style = Stroke(
                                    width = 4f * zoomScale,
                                    cap = StrokeCap.Round,
                                    pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(14f, 8f)) else null
                                )
                            )
                            drawCircle(color, radius = 6f * zoomScale, center = endTop)
                        }
                    }
                }
            }

            if (blocks.isEmpty()) {
                Column(
                    Modifier.align(Alignment.Center).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.Extension, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
                    Text("فضای برنامه‌نویسی بلوکی خالی است", style = MaterialTheme.typography.titleMedium)
                    Text("با دکمه «افزودن بلوک» یک رویداد و دستور به بوم اضافه کنید.", style = MaterialTheme.typography.bodySmall)
                    Button(onClick = { showPaletteSheet = true }) { Text("باز کردن جعبه بلوک‌ها") }
                }
            }

            // Render Blocks
            blocks.forEach { block ->
                val def = BlockCatalog.find(block.typeId)
                val catColor = Color(block.category.colorHex)
                val isSelected = block.id in selectedBlockIds
                val px = (block.x * zoomScale + panOffset.x).roundToInt()
                val py = (block.y * zoomScale + panOffset.y).roundToInt()

                BlockPuzzleCard(
                    block = block,
                    def = def,
                    catColor = catColor,
                    isSelected = isSelected,
                    zoomScale = zoomScale,
                    modifier = Modifier
                        .offset { IntOffset(px, py) }
                        .pointerInput(block.id, zoomScale) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                onMoveBlock(block.id, dragAmount.x / zoomScale, dragAmount.y / zoomScale)
                            }
                        }
                        .clickable {
                            val pending = pendingConnectSource
                            if (pending != null) {
                                val err = onConnectBlocks(pending.first, block.id, pending.second)
                                if (err != null) onShowMessage(err)
                                pendingConnectSource = null
                            } else {
                                onSelectBlock(block.id, multiSelectMode)
                                editingBlockId = block.id
                            }
                        }
                )
            }
        }

        // Bottom Block Parameter Inspector
        if (editingBlock != null) {
            BlockInspectorPanel(
                block = editingBlock,
                def = BlockCatalog.find(editingBlock.typeId),
                variables = project.variables,
                components = screen.components,
                screens = project.screens,
                onUpdateInput = { key, value -> onUpdateBlockInput(editingBlock.id, key, value) },
                onStartConnect = { slot -> pendingConnectSource = editingBlock.id to slot },
                onDisconnect = { slot -> onDisconnectBlockLink(editingBlock.id, slot) },
                onClose = { editingBlockId = null }
            )
        }
    }

    if (showPaletteSheet) {
        BlockPaletteDialog(
            customBlocks = project.customBlocks,
            onDismiss = { showPaletteSheet = false },
            onSelectBlock = { def ->
                val anchorX = 80f + (blocks.size % 3) * 40f
                val anchorY = 60f + blocks.size * 95f
                onAddBlock(def, anchorX, anchorY, selectedBlockIds.singleOrNull())
                showPaletteSheet = false
            },
            onSelectCustomBlock = { cb ->
                onAddCustomBlockInstance(cb)
                showPaletteSheet = false
            }
        )
    }

    if (showVarManager) {
        VariableManagerDialog(
            variables = project.variables,
            onAdd = onAddVariable,
            onDelete = onDeleteVariable,
            onDismiss = { showVarManager = false }
        )
    }

    if (showCustomBlockDialog) {
        CustomBlockCreatorDialog(
            onCreate = { cb ->
                onAddCustomBlockDef(cb)
                showCustomBlockDialog = false
                onShowMessage("بلوک سفارشی «${cb.name}» ساخته شد و در جعبه ابزار قرار گرفت")
            },
            onDismiss = { showCustomBlockDialog = false }
        )
    }
}

@Composable
private fun BlockPuzzleCard(
    block: LogicBlock,
    def: BlockDefinition?,
    catColor: Color,
    isSelected: Boolean,
    zoomScale: Float,
    modifier: Modifier = Modifier
) {
    val widthDp = (232 * zoomScale).dp
    val isEvent = def?.socketType == SocketType.EVENT_HAT
    val shape = RoundedCornerShape(
        topStart = if (isEvent) 20.dp else 10.dp,
        topEnd = if (isEvent) 20.dp else 10.dp,
        bottomStart = 12.dp,
        bottomEnd = 12.dp
    )

    Card(
        modifier = modifier
            .width(widthDp)
            .border(
                width = if (isSelected) 2.5.dp else 1.dp,
                color = if (isSelected) Color.White else catColor.copy(alpha = 0.7f),
                shape = shape
            )
            .testTag("logic_block_${block.id}"),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 8.dp else 3.dp)
    ) {
        Column {
            // Colored Puzzle Header
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(catColor)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    def?.titleFa ?: block.typeId,
                    color = Color.White,
                    fontSize = (12 * zoomScale).coerceAtLeast(9f).sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (block.groupId != null) {
                    Icon(Icons.Default.Folder, contentDescription = null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(14.dp))
                }
            }

            // Inputs preview
            if (block.inputs.isNotEmpty()) {
                Column(
                    Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    block.inputs.entries.take(3).forEach { (k, v) ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                "$k:",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.surface
                            ) {
                                Text(
                                    v.ifBlank { "—" },
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            } else {
                Spacer(Modifier.height(6.dp))
            }

            // Connection Status Dots
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (block.nextBlockId != null) {
                    BadgeDot("بعدی", MaterialTheme.colorScheme.primary)
                }
                if (block.branchYesBlockId != null) {
                    BadgeDot(if (def?.isLoop == true) "بدنه" else "بله", Color(0xFF22C55E))
                }
                if (block.branchNoBlockId != null) {
                    BadgeDot(if (block.typeId == "err_try_catch") "خطا" else "خیر", Color(0xFFEF4444))
                }
            }
        }
    }
}

@Composable
private fun BadgeDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = color)
    }
}

@Composable
private fun BlockInspectorPanel(
    block: LogicBlock,
    def: BlockDefinition?,
    variables: List<VariableDef>,
    components: List<UiComponent>,
    screens: List<AppScreen>,
    onUpdateInput: (String, String) -> Unit,
    onStartConnect: (String) -> Unit,
    onDisconnect: (String) -> Unit,
    onClose: () -> Unit
) {
    Surface(
        tonalElevation = 8.dp,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 260.dp)
            .border(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(def?.titleFa ?: block.typeId, fontWeight = FontWeight.Bold)
                    if (def != null) {
                        Text(def.descriptionFa, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                IconButton(onClick = onClose) { Icon(Icons.Default.Close, contentDescription = "بستن") }
            }

            // Connection Action Buttons
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    AssistChip(
                        onClick = { onStartConnect("next") },
                        label = { Text(if (block.nextBlockId != null) "تغییر اتصال بعدی" else "+ اتصال بلوک بعدی") },
                        leadingIcon = { Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                }
                if (block.nextBlockId != null) {
                    item {
                        AssistChip(onClick = { onDisconnect("next") }, label = { Text("قطع بعدی") })
                    }
                }
                if (def?.hasBranchYes == true) {
                    item {
                        AssistChip(
                            onClick = { onStartConnect("yes") },
                            label = { Text(if (def.isLoop) "+ بدنه حلقه" else "+ شاخه بله/Try") }
                        )
                    }
                }
                if (def?.hasBranchNo == true) {
                    item {
                        AssistChip(
                            onClick = { onStartConnect("no") },
                            label = { Text(if (block.typeId == "err_try_catch") "+ شاخه Catch" else "+ شاخه خیر") }
                        )
                    }
                }
            }

            // Parameter Editors
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val params = def?.params ?: block.inputs.keys.map { BlockParamDef(it, it, it) }
                items(params) { p ->
                    val currentVal = block.inputs[p.key] ?: p.defaultValue
                    Column {
                        OutlinedTextField(
                            value = currentVal,
                            onValueChange = { onUpdateInput(p.key, it) },
                            label = { Text(p.labelFa) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        // Quick suggestions for viewId / screenName / $variables
                        if (p.key == "viewId" && components.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                                items(components) { c ->
                                    SuggestionChip(onClick = { onUpdateInput(p.key, c.viewId) }, label = { Text(c.viewId) })
                                }
                            }
                        } else if (p.key == "screenName" && screens.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                                items(screens) { s ->
                                    SuggestionChip(onClick = { onUpdateInput(p.key, s.name) }, label = { Text(s.name) })
                                }
                            }
                        } else if (variables.isNotEmpty() && (p.acceptedType == SocketType.ANY || p.acceptedType == SocketType.STRING || p.acceptedType == SocketType.NUMBER)) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                                items(variables) { v ->
                                    SuggestionChip(
                                        onClick = {
                                            val insert = if (p.key == "name" || p.key == "dest" || p.key == "responseVar") v.name else "\$${v.name}"
                                            onUpdateInput(p.key, insert)
                                        },
                                        label = { Text("\$${v.name}") }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BlockPaletteDialog(
    customBlocks: List<CustomBlockDef>,
    onDismiss: () -> Unit,
    onSelectBlock: (BlockDefinition) -> Unit,
    onSelectCustomBlock: (CustomBlockDef) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var activeCat by remember { mutableStateOf<BlockCategory?>(null) }

    val items = remember(search, activeCat) {
        val base = if (search.isNotBlank()) BlockCatalog.search(search) else BlockCatalog.allBlocks
        if (activeCat != null && search.isBlank()) base.filter { it.category == activeCat } else base
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("جعبه ابزار بلوک‌ها (${items.size})") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.heightIn(max = 460.dp)) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("جست‌وجوی بلوک (مثلاً شرط، HTTP، کلیک)...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("block_search_input")
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = activeCat == null,
                            onClick = { activeCat = null },
                            label = { Text("همه") }
                        )
                    }
                    items(BlockCategory.entries) { cat ->
                        val cColor = Color(cat.colorHex)
                        FilterChip(
                            selected = activeCat == cat,
                            onClick = { activeCat = if (activeCat == cat) null else cat },
                            leadingIcon = {
                                Box(Modifier.size(10.dp).clip(CircleShape).background(cColor))
                            },
                            label = { Text(cat.labelFa) }
                        )
                    }
                }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (customBlocks.isNotEmpty() && activeCat == null) {
                        items(customBlocks) { cb ->
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable { onSelectCustomBlock(cb) },
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f))
                            ) {
                                Column(Modifier.padding(10.dp)) {
                                    Text("★ ${cb.name}", fontWeight = FontWeight.Bold)
                                    Text(cb.description.ifBlank { "بلوک سفارشی" }, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                    items(items, key = { it.typeId }) { def ->
                        val catColor = Color(def.category.colorHex)
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectBlock(def) }
                                .testTag("palette_block_${def.typeId}"),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(
                                    Modifier
                                        .width(6.dp)
                                        .height(38.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(catColor)
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(def.titleFa, fontWeight = FontWeight.SemiBold)
                                    Text(def.descriptionFa, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                                }
                                Icon(Icons.Default.AddCircleOutline, contentDescription = null, tint = catColor)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("بستن") }
        }
    )
}

@Composable
private fun VariableManagerDialog(
    variables: List<VariableDef>,
    onAdd: (VariableDef) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var initVal by remember { mutableStateOf("") }
    var varType by remember { mutableStateOf(VarType.STRING) }
    var isConstant by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("مدیریت متغیرها و ثابت‌ها") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.heightIn(max = 420.dp)) {
                items(variables, key = { it.id }) { v ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Row(
                            Modifier.fillMaxWidth().padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("${v.name} (${if (v.isConstant) "ثابت" else v.type.labelFa})", fontWeight = FontWeight.Bold)
                                Text("مقدار اولیه: ${v.initialValue.ifBlank { "خالی" }}", style = MaterialTheme.typography.bodySmall)
                            }
                            IconButton(onClick = { onDelete(v.id) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "حذف", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
                item {
                    HorizontalDivider()
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("نام متغیر (انگلیسی)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = initVal,
                        onValueChange = { initVal = it },
                        label = { Text("مقدار اولیه") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(VarType.entries) { t ->
                            FilterChip(selected = varType == t, onClick = { varType = t }, label = { Text(t.labelFa) })
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isConstant, onCheckedChange = { isConstant = it })
                        Text("تعریف به‌عنوان ثابت (Constant)")
                    }
                    Button(
                        onClick = {
                            val clean = name.replace(Regex("[^a-zA-Z0-9_]"), "")
                            if (clean.isNotBlank()) {
                                onAdd(VariableDef(name = clean, type = varType, initialValue = initVal, isConstant = isConstant))
                                name = ""
                                initVal = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("افزودن متغیر") }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("بستن") } }
    )
}

@Composable
private fun CustomBlockCreatorDialog(
    onCreate: (CustomBlockDef) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var inputs by remember { mutableStateOf("param1") }
    var desc by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ساخت بلوک سفارشی جدید") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("نام بلوک") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = inputs, onValueChange = { inputs = it }, label = { Text("پارامترهای ورودی (با ویرگول)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("توضیح عملکرد") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(onClick = {
                if (name.isNotBlank()) {
                    onCreate(CustomBlockDef(name = name.trim(), inputsCsv = inputs.trim(), description = desc.trim()))
                }
            }) { Text("ساخت بلوک") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}
