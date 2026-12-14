package com.example.engine

import com.example.model.*
import java.util.UUID

/**
 * Bidirectional synchronization engine between the Block Editor AST (LogicBlock)
 * and the Flowchart Graph (FlowNode / FlowEdge) on the shared LogicProgram model.
 */
object LogicSyncEngine {

    fun syncBlocksToFlowchart(program: LogicProgram): LogicProgram {
        if (program.blocks.isEmpty()) {
            return program.copy(flowNodes = emptyList(), flowEdges = emptyList())
        }

        val blockMap = program.blocks.associateBy { it.id }
        val referencedIds = mutableSetOf<String>()
        program.blocks.forEach { b ->
            b.nextBlockId?.let { referencedIds.add(it) }
            b.branchYesBlockId?.let { referencedIds.add(it) }
            b.branchNoBlockId?.let { referencedIds.add(it) }
        }

        val roots = program.blocks.filter {
            val def = BlockCatalog.find(it.typeId)
            def?.socketType == SocketType.EVENT_HAT || it.id !in referencedIds
        }

        val nodes = mutableListOf<FlowNode>()
        val edges = mutableListOf<FlowEdge>()
        val visited = mutableMapOf<String, String>() // blockId -> nodeId

        var columnX = 120f

        fun buildSubgraph(blockId: String?, x: Float, y: Float): String? {
            if (blockId == null) return null
            val existingNodeId = visited[blockId]
            if (existingNodeId != null) return existingNodeId

            val block = blockMap[blockId] ?: return null
            val def = BlockCatalog.find(block.typeId)
            val nodeType = mapBlockToFlowNodeType(block.typeId, block.category)
            val nodeId = block.customFlowNodeId ?: "node_${block.id.removePrefix("blk_")}"

            val subtitle = when {
                block.inputs.containsKey("viewId") -> block.inputs["viewId"].orEmpty()
                block.inputs.containsKey("message") -> block.inputs["message"].orEmpty().take(24)
                block.inputs.containsKey("left") -> "${block.inputs["left"]} ${block.inputs["op"]} ${block.inputs["right"]}"
                block.inputs.containsKey("url") -> block.inputs["url"].orEmpty().take(24)
                block.inputs.isNotEmpty() -> block.inputs.values.firstOrNull().orEmpty().take(24)
                else -> ""
            }

            nodes += FlowNode(
                id = nodeId,
                type = nodeType,
                title = def?.titleFa ?: block.typeId,
                subtitle = subtitle,
                x = x,
                y = y,
                colorHex = nodeType.defaultColorHex,
                linkedBlockId = block.id,
                config = block.inputs
            )
            visited[blockId] = nodeId

            // Branch YES / Loop body
            if (block.branchYesBlockId != null) {
                val yesTarget = buildSubgraph(block.branchYesBlockId, x + 220f, y + 140f)
                if (yesTarget != null) {
                    edges += FlowEdge(
                        fromNodeId = nodeId,
                        toNodeId = yesTarget,
                        branchType = if (def?.isLoop == true) FlowBranchType.LOOP_BODY else FlowBranchType.YES
                    )
                }
            }

            // Branch NO / Catch
            if (block.branchNoBlockId != null) {
                val noTarget = buildSubgraph(block.branchNoBlockId, x - 180f, y + 140f)
                if (noTarget != null) {
                    edges += FlowEdge(
                        fromNodeId = nodeId,
                        toNodeId = noTarget,
                        branchType = if (block.typeId == "err_try_catch") FlowBranchType.CATCH else FlowBranchType.NO
                    )
                }
            }

            // Sequential NEXT
            if (block.nextBlockId != null) {
                val nextTarget = buildSubgraph(block.nextBlockId, x, y + 145f)
                if (nextTarget != null) {
                    edges += FlowEdge(
                        fromNodeId = nodeId,
                        toNodeId = nextTarget,
                        branchType = FlowBranchType.NEXT
                    )
                }
            }
            return nodeId
        }

        roots.forEach { root ->
            buildSubgraph(root.id, columnX, 60f)
            columnX += 340f
        }

        // Catch any disconnected orphans
        program.blocks.filter { it.id !in visited }.forEach { orphan ->
            buildSubgraph(orphan.id, columnX, 60f)
            columnX += 260f
        }

        val updatedBlocks = program.blocks.map { blk ->
            blk.copy(customFlowNodeId = visited[blk.id] ?: blk.customFlowNodeId)
        }

        return program.copy(
            blocks = updatedBlocks,
            flowNodes = nodes,
            flowEdges = edges
        )
    }

    fun syncFlowchartToBlocks(program: LogicProgram): LogicProgram {
        if (program.flowNodes.isEmpty()) {
            return program.copy(blocks = emptyList())
        }

        val existingBlockMap = program.blocks.associateBy { it.id }
        val nodeToBlockId = mutableMapOf<String, String>()
        program.flowNodes.forEach { node ->
            nodeToBlockId[node.id] = node.linkedBlockId ?: "blk_${node.id.removePrefix("node_")}"
        }

        val edgesByFrom = program.flowEdges.groupBy { it.fromNodeId }

        val updatedBlocks = program.flowNodes.map { node ->
            val blkId = nodeToBlockId[node.id]!!
            val existing = existingBlockMap[blkId]
            val typeId = existing?.typeId ?: mapFlowNodeToDefaultBlockType(node.type)
            val def = BlockCatalog.find(typeId)
            val category = existing?.category ?: def?.category ?: BlockCategory.CONTROL
            val outgoing = edgesByFrom[node.id].orEmpty()

            val nextEdge = outgoing.firstOrNull { it.branchType == FlowBranchType.NEXT }
            val yesEdge = outgoing.firstOrNull {
                it.branchType == FlowBranchType.YES || it.branchType == FlowBranchType.LOOP_BODY
            }
            val noEdge = outgoing.firstOrNull {
                it.branchType == FlowBranchType.NO || it.branchType == FlowBranchType.CATCH
            }

            val mergedInputs = (def?.params?.associate { it.key to it.defaultValue } ?: emptyMap()) +
                (existing?.inputs ?: emptyMap()) +
                node.config

            LogicBlock(
                id = blkId,
                typeId = typeId,
                category = category,
                x = existing?.x ?: (node.x * 0.85f),
                y = existing?.y ?: (node.y * 0.9f),
                inputs = mergedInputs,
                targetComponentId = existing?.targetComponentId ?: "",
                nextBlockId = nextEdge?.let { nodeToBlockId[it.toNodeId] },
                branchYesBlockId = yesEdge?.let { nodeToBlockId[it.toNodeId] },
                branchNoBlockId = noEdge?.let { nodeToBlockId[it.toNodeId] },
                customFlowNodeId = node.id
            )
        }

        val updatedNodes = program.flowNodes.map { node ->
            node.copy(linkedBlockId = nodeToBlockId[node.id])
        }

        return program.copy(
            blocks = updatedBlocks,
            flowNodes = updatedNodes
        )
    }

    fun autoLayoutFlowchart(program: LogicProgram): LogicProgram {
        if (program.flowNodes.isEmpty()) return program
        val nodeMap = program.flowNodes.associateBy { it.id }
        val inDegree = mutableMapOf<String, Int>()
        program.flowNodes.forEach { inDegree[it.id] = 0 }
        program.flowEdges.forEach { e ->
            inDegree[e.toNodeId] = (inDegree[e.toNodeId] ?: 0) + 1
        }

        val roots = program.flowNodes.filter { (inDegree[it.id] ?: 0) == 0 }
            .ifEmpty { listOf(program.flowNodes.first()) }
        val adj = program.flowEdges.groupBy { it.fromNodeId }
        val placed = mutableMapOf<String, Pair<Float, Float>>()

        var rootColX = 120f
        fun place(nodeId: String, x: Float, y: Float, visitedPath: Set<String>) {
            if (nodeId in placed || nodeId in visitedPath) return
            placed[nodeId] = x to y
            val nextPath = visitedPath + nodeId
            val out = adj[nodeId].orEmpty()
            out.forEachIndexed { idx, edge ->
                val dx = when (edge.branchType) {
                    FlowBranchType.YES, FlowBranchType.LOOP_BODY -> 220f
                    FlowBranchType.NO, FlowBranchType.CATCH -> -200f
                    FlowBranchType.NEXT -> if (out.size > 1) (idx - 0.5f) * 200f else 0f
                }
                place(edge.toNodeId, x + dx, y + 150f, nextPath)
            }
        }

        roots.forEach { r ->
            place(r.id, rootColX, 70f, emptySet())
            rootColX += 360f
        }
        program.flowNodes.filter { it.id !in placed }.forEach { orphan ->
            place(orphan.id, rootColX, 70f, emptySet())
            rootColX += 260f
        }

        val layoutedNodes = program.flowNodes.map { node ->
            val pos = placed[node.id]
            if (pos != null && nodeMap.containsKey(node.id)) {
                node.copy(x = pos.first.coerceAtLeast(40f), y = pos.second.coerceAtLeast(40f))
            } else node
        }
        return program.copy(flowNodes = layoutedNodes)
    }

    fun validateFlowchart(program: LogicProgram): List<FlowValidationIssue> {
        val issues = mutableListOf<FlowValidationIssue>()
        if (program.flowNodes.isEmpty()) {
            issues += FlowValidationIssue(null, false, "نمودار فلوچارت خالی است.", "Flowchart is empty.")
            return issues
        }

        val hasEntry = program.flowNodes.any { it.type == FlowNodeType.START || it.type == FlowNodeType.EVENT }
        if (!hasEntry) {
            issues += FlowValidationIssue(
                null,
                true,
                "حداقل یک گره «شروع» یا «رویداد» برای اجرای فلوچارت لازم است.",
                "At least one Start or Event node is required."
            )
        }

        val incoming = program.flowEdges.groupBy { it.toNodeId }
        val outgoing = program.flowEdges.groupBy { it.fromNodeId }

        program.flowNodes.forEach { node ->
            val inCount = incoming[node.id]?.size ?: 0
            val outEdges = outgoing[node.id].orEmpty()

            if (node.type != FlowNodeType.START && node.type != FlowNodeType.EVENT && inCount == 0) {
                issues += FlowValidationIssue(
                    node.id,
                    false,
                    "گره «${node.title}» به هیچ مسیر ورودی متصل نیست.",
                    "Node '${node.title}' is unreachable."
                )
            }
            if (node.type == FlowNodeType.DECISION) {
                val hasYes = outEdges.any { it.branchType == FlowBranchType.YES }
                val hasNo = outEdges.any { it.branchType == FlowBranchType.NO }
                if (!hasYes || !hasNo) {
                    issues += FlowValidationIssue(
                        node.id,
                        false,
                        "گره شرطی «${node.title}» بهتر است هر دو خروجی «بله» و «خیر» را داشته باشد.",
                        "Decision node '${node.title}' should have both Yes and No branches."
                    )
                }
            }
        }
        return issues
    }

    private fun mapBlockToFlowNodeType(typeId: String, category: BlockCategory): FlowNodeType {
        return when {
            typeId == "ctrl_start" -> FlowNodeType.START
            typeId == "ctrl_end" -> FlowNodeType.END
            typeId == "ctrl_if" || typeId == "ctrl_else_if" || typeId == "err_try_catch" -> FlowNodeType.DECISION
            typeId == "ctrl_repeat" || typeId == "ctrl_while" || typeId == "ctrl_for_each" -> FlowNodeType.LOOP
            typeId == "ctrl_delay" -> FlowNodeType.DELAY
            typeId == "ui_get_input" -> FlowNodeType.INPUT
            typeId == "ui_set_text" || typeId == "ui_toast" || typeId == "ui_dialog" -> FlowNodeType.OUTPUT
            typeId.startsWith("evt_") -> FlowNodeType.EVENT
            typeId.startsWith("net_") -> FlowNodeType.API_REQUEST
            typeId.startsWith("db_") -> FlowNodeType.DATABASE
            typeId.startsWith("fn_") -> FlowNodeType.FUNCTION
            category == BlockCategory.EVENTS -> FlowNodeType.EVENT
            category == BlockCategory.DATABASE -> FlowNodeType.DATABASE
            category == BlockCategory.NETWORK -> FlowNodeType.API_REQUEST
            else -> FlowNodeType.PROCESS
        }
    }

    private fun mapFlowNodeToDefaultBlockType(nodeType: FlowNodeType): String {
        return when (nodeType) {
            FlowNodeType.START -> "evt_screen_open"
            FlowNodeType.END -> "ctrl_end"
            FlowNodeType.PROCESS -> "var_set"
            FlowNodeType.DECISION -> "ctrl_if"
            FlowNodeType.INPUT -> "ui_get_input"
            FlowNodeType.OUTPUT -> "ui_toast"
            FlowNodeType.EVENT -> "evt_click"
            FlowNodeType.FUNCTION -> "fn_call"
            FlowNodeType.DATABASE -> "db_save"
            FlowNodeType.API_REQUEST -> "net_http_get"
            FlowNodeType.LOOP -> "ctrl_repeat"
            FlowNodeType.DELAY -> "ctrl_delay"
        }
    }
}
