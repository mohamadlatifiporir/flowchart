package com.example.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.LogicSyncEngine
import com.example.model.*
import com.example.ui.components.ColorSwatchRow
import com.example.ui.components.parseColorHex
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun FlowchartEditorScreen(
    screen: AppScreen,
    selectedNodeId: String?,
    activeRuntimeNodeId: String?,
    showGrid: Boolean,
    onSelectNode: (String?) -> Unit,
    onAddNode: (FlowNodeType, Float, Float) -> Unit,
    onMoveNode: (String, Float, Float) -> Unit,
    onUpdateNode: (FlowNode) -> Unit,
    onConnectNodes: (String, String, FlowBranchType) -> Unit,
    onDeleteNode: (String) -> Unit,
    onAutoLayout: () -> Unit,
    onForceSync: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var showAddNodeDialog by remember { mutableStateOf(false) }
    var pendingConnectFrom by remember { mutableStateOf<Pair<String, FlowBranchType>?>(null) }
    var validationIssues by remember { mutableStateOf<List<FlowValidationIssue>>(emptyList()) }
    var showValidationDialog by remember { mutableStateOf(false) }

    val nodes = screen.logicProgram.flowNodes
    val edges = screen.logicProgram.flowEdges
    val nodeMap = remember(nodes) { nodes.associateBy { it.id } }
    val selectedNode = selectedNodeId?.let { nodeMap[it] }

    Column(Modifier.fillMaxSize()) {
        // Flowchart Top Control Bar
        Surface(tonalElevation = 3.dp, color = MaterialTheme.colorScheme.surface) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item {
                    FilledTonalButton(
                        onClick = { showAddNodeDialog = true },
                        modifier = Modifier.testTag("add_flow_node_btn")
                    ) {
                        Icon(Icons.Default.AddCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("افزودن گره")
                    }
                }
                item {
                    OutlinedButton(onClick = onAutoLayout, modifier = Modifier.testTag("auto_layout_flow_btn")) {
                        Icon(Icons.Default.AccountTree, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("مرتب‌سازی خودکار")
                    }
                }
                item {
                    OutlinedButton(onClick = {
                        validationIssues = LogicSyncEngine.validateFlowchart(screen.logicProgram)
                        showValidationDialog = true
                    }) {
                        Icon(Icons.Default.Verified, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("اعتبارسنجی")
                    }
                }
                item {
                    OutlinedButton(onClick = onForceSync, modifier = Modifier.testTag("sync_flow_blocks_btn")) {
                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("همگام‌سازی با بلوک‌ها")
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
                    }
                }
            }
        }

        // Pending Wiring Banner
        pendingConnectFrom?.let { (_, branch) ->
            Surface(color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
                Row(
                    Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("اتصال مسیر (${branch.labelFa}): روی گره مقصد ضربه بزنید", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { pendingConnectFrom = null }) { Text("لغو") }
                }
            }
        }

        // Graph Canvas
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

            Canvas(Modifier.fillMaxSize()) {
                if (showGrid) {
                    val step = 36f * zoomScale
                    var x = ((panOffset.x % step) + step) % step
                    while (x < size.width) {
                        var y = ((panOffset.y % step) + step) % step
                        while (y < size.height) {
                            drawCircle(gridColor, 1.5f, Offset(x, y))
                            y += step
                        }
                        x += step
                    }
                }

                // Draw Bezier Arrows for Edges
                edges.forEach { edge ->
                    val from = nodeMap[edge.fromNodeId]
                    val to = nodeMap[edge.toNodeId]
                    if (from != null && to != null) {
                        val p1 = Offset(
                            (from.x + 95f) * zoomScale + panOffset.x,
                            (from.y + 72f) * zoomScale + panOffset.y
                        )
                        val p2 = Offset(
                            (to.x + 95f) * zoomScale + panOffset.x,
                            (to.y + 4f) * zoomScale + panOffset.y
                        )
                        val edgeColor = when (edge.branchType) {
                            FlowBranchType.YES, FlowBranchType.LOOP_BODY -> Color(0xFF22C55E)
                            FlowBranchType.NO, FlowBranchType.CATCH -> Color(0xFFEF4444)
                            FlowBranchType.NEXT -> Color(0xFF38BDF8)
                        }
                        val midY = (p1.y + p2.y) / 2f
                        val path = Path().apply {
                            moveTo(p1.x, p1.y)
                            cubicTo(p1.x, midY, p2.x, midY, p2.x, p2.y)
                        }
                        drawPath(path, edgeColor, style = Stroke(width = 3.5f * zoomScale, cap = StrokeCap.Round))

                        // Arrowhead
                        val angle = atan2(p2.y - midY, p2.x - p2.x) // pointing down near p2
                        val arrowLen = 11f * zoomScale
                        val a1 = Offset(
                            p2.x - arrowLen * cos(angle - 0.45f),
                            p2.y - arrowLen * sin(angle - 0.45f)
                        )
                        val a2 = Offset(
                            p2.x - arrowLen * cos(angle + 0.45f),
                            p2.y - arrowLen * sin(angle + 0.45f)
                        )
                        drawLine(edgeColor, p2, a1, strokeWidth = 3f * zoomScale, cap = StrokeCap.Round)
                        drawLine(edgeColor, p2, a2, strokeWidth = 3f * zoomScale, cap = StrokeCap.Round)
                    }
                }
            }

            // Edge Branch Pills (Yes / No / Loop)
            edges.forEach { edge ->
                val from = nodeMap[edge.fromNodeId]
                val to = nodeMap[edge.toNodeId]
                if (from != null && to != null && edge.branchType != FlowBranchType.NEXT) {
                    val mx = (((from.x + to.x) / 2f + 78f) * zoomScale + panOffset.x).roundToInt()
                    val my = (((from.y + to.y) / 2f + 28f) * zoomScale + panOffset.y).roundToInt()
                    val pillColor = when (edge.branchType) {
                        FlowBranchType.YES, FlowBranchType.LOOP_BODY -> Color(0xFF16A34A)
                        FlowBranchType.NO, FlowBranchType.CATCH -> Color(0xFFDC2626)
                        else -> Color(0xFF0284C7)
                    }
                    Surface(
                        color = pillColor,
                        shape = CircleShape,
                        modifier = Modifier.offset { IntOffset(mx, my) }
                    ) {
                        Text(
                            edge.branchType.labelFa,
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            if (nodes.isEmpty()) {
                Column(
                    Modifier.align(Alignment.Center).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.AccountTree, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.secondary)
                    Text("نمودار فلوچارت این صفحه خالی است", style = MaterialTheme.typography.titleMedium)
                    Button(onClick = { showAddNodeDialog = true }) { Text("افزودن اولین گره") }
                }
            }

            // Render Flowchart Nodes
            nodes.forEach { node ->
                val isSelected = node.id == selectedNodeId
                val isExecuting = node.id == activeRuntimeNodeId
                val nodeColor = parseColorHex(node.colorHex)
                val px = (node.x * zoomScale + panOffset.x).roundToInt()
                val py = (node.y * zoomScale + panOffset.y).roundToInt()

                val nodeShape = when (node.type) {
                    FlowNodeType.START, FlowNodeType.END -> RoundedCornerShape(50)
                    FlowNodeType.DECISION -> RoundedCornerShape(topStart = 20.dp, bottomEnd = 20.dp, topEnd = 4.dp, bottomStart = 4.dp)
                    else -> RoundedCornerShape(14.dp)
                }

                Card(
                    modifier = Modifier
                        .offset { IntOffset(px, py) }
                        .width((190 * zoomScale).dp)
                        .border(
                            width = if (isExecuting || isSelected) 2.5.dp else 1.2.dp,
                            color = when {
                                isExecuting -> Color(0xFF22C55E)
                                isSelected -> Color.White
                                else -> nodeColor
                            },
                            shape = nodeShape
                        )
                        .pointerInput(node.id, zoomScale) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                onMoveNode(node.id, dragAmount.x / zoomScale, dragAmount.y / zoomScale)
                            }
                        }
                        .clickable {
                            val pending = pendingConnectFrom
                            if (pending != null) {
                                onConnectNodes(pending.first, node.id, pending.second)
                                pendingConnectFrom = null
                                onShowMessage("گره‌ها متصل و با بلوک‌ها همگام‌سازی شدند")
                            } else {
                                onSelectNode(node.id)
                            }
                        }
                        .testTag("flow_node_${node.id}"),
                    shape = nodeShape,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 8.dp else 3.dp)
                ) {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(Modifier.size(10.dp).clip(CircleShape).background(nodeColor))
                            Text(
                                node.title,
                                fontWeight = FontWeight.Bold,
                                fontSize = (12 * zoomScale).coerceAtLeast(9f).sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (node.subtitle.isNotBlank()) {
                            Text(
                                node.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Selected Node Inspector
        if (selectedNode != null) {
            Surface(
                tonalElevation = 8.dp,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("ویرایش گره (${selectedNode.type.labelFa})", fontWeight = FontWeight.Bold)
                        Row {
                            IconButton(onClick = { onDeleteNode(selectedNode.id) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "حذف گره", tint = MaterialTheme.colorScheme.error)
                            }
                            IconButton(onClick = { onSelectNode(null) }) {
                                Icon(Icons.Default.Close, contentDescription = "بستن")
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = selectedNode.title,
                            onValueChange = { onUpdateNode(selectedNode.copy(title = it)) },
                            label = { Text("عنوان گره") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = selectedNode.subtitle,
                            onValueChange = { onUpdateNode(selectedNode.copy(subtitle = it)) },
                            label = { Text("توضیح / شرط") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    ColorSwatchRow(
                        selectedHex = selectedNode.colorHex,
                        onSelect = { hex -> onUpdateNode(selectedNode.copy(colorHex = hex)) }
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            AssistChip(
                                onClick = { pendingConnectFrom = selectedNode.id to FlowBranchType.NEXT },
                                label = { Text("+ اتصال بعدی") }
                            )
                        }
                        if (selectedNode.type == FlowNodeType.DECISION) {
                            item {
                                AssistChip(
                                    onClick = { pendingConnectFrom = selectedNode.id to FlowBranchType.YES },
                                    label = { Text("+ مسیر بله (Yes)") }
                                )
                            }
                            item {
                                AssistChip(
                                    onClick = { pendingConnectFrom = selectedNode.id to FlowBranchType.NO },
                                    label = { Text("+ مسیر خیر (No)") }
                                )
                            }
                        }
                        if (selectedNode.type == FlowNodeType.LOOP) {
                            item {
                                AssistChip(
                                    onClick = { pendingConnectFrom = selectedNode.id to FlowBranchType.LOOP_BODY },
                                    label = { Text("+ بدنه حلقه") }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddNodeDialog) {
        AlertDialog(
            onDismissRequest = { showAddNodeDialog = false },
            title = { Text("انتخاب نوع گره فلوچارت") },
            text = {
                Column(
                    Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FlowNodeType.entries.forEach { nType ->
                        val c = parseColorHex(nType.defaultColorHex)
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable {
                                onAddNode(nType, 120f + (nodes.size % 3) * 60f, 80f + nodes.size * 90f)
                                showAddNodeDialog = false
                            },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(Modifier.size(14.dp).clip(CircleShape).background(c))
                                Column {
                                    Text("${nType.labelFa} (${nType.labelEn})", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAddNodeDialog = false }) { Text("بستن") } }
        )
    }

    if (showValidationDialog) {
        AlertDialog(
            onDismissRequest = { showValidationDialog = false },
            title = { Text("نتیجه اعتبارسنجی ساختار فلوچارت") },
            text = {
                if (validationIssues.isEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF22C55E))
                        Text("ساختار فلوچارت کاملاً معتبر است و هیچ گره سرگردانی ندارد.")
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        validationIssues.forEach { issue ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(
                                    if (issue.severityError) Icons.Default.Error else Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = if (issue.severityError) MaterialTheme.colorScheme.error else Color(0xFFF59E0B)
                                )
                                Text(issue.messageFa, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showValidationDialog = false }) { Text("تایید") } }
        )
    }
}
