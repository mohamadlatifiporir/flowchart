package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.engine.*
import com.example.model.*
import com.example.storage.ProjectRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

enum class WorkspaceTab(val labelFa: String, val labelEn: String) {
    UI_DESIGNER("طراح UI", "UI Designer"),
    BLOCK_EDITOR("بلوک‌ها", "Blocks"),
    FLOWCHART_EDITOR("فلوچارت", "Flowchart"),
    BUILD_AND_CODE("ساخت و کد", "Build & Code"),
    RESOURCES_PLUGINS("منابع و افزونه‌ها", "Assets & Plugins")
}

data class IdeUiState(
    val projects: List<BuilderProject> = emptyList(),
    val activeProject: BuilderProject? = null,
    val activeScreenId: String = "",
    val activeTab: WorkspaceTab = WorkspaceTab.UI_DESIGNER,
    val settings: IdeSettings = IdeSettings(),
    val selectedComponentIds: Set<String> = emptySet(),
    val selectedBlockIds: Set<String> = emptySet(),
    val selectedFlowNodeId: String? = null,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val isLiveRunnerOpen: Boolean = false,
    val isSettingsOpen: Boolean = false,
    val isScreenManagerOpen: Boolean = false,
    val statusMessage: String? = null,
    val lastSaveText: String = "ذخیره شده"
)

class IdeViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ProjectRepository(application)
    val runtimeEngine = RuntimeEngine(application)
    val buildManager = BuildManager(application)

    private val _uiState = MutableStateFlow(IdeUiState())
    val uiState: StateFlow<IdeUiState> = _uiState.asStateFlow()

    val runtimeState: StateFlow<RuntimeState> = runtimeEngine.state
    val buildState: StateFlow<BuildPipelineState> = buildManager.state

    private val undoStack = ArrayDeque<BuilderProject>()
    private val redoStack = ArrayDeque<BuilderProject>()

    init {
        viewModelScope.launch {
            repository.settingsFlow.collect { s ->
                _uiState.update { it.copy(settings = s) }
            }
        }
        reloadProjects()
    }

    fun reloadProjects() {
        viewModelScope.launch {
            val loaded = repository.loadAllProjects()
            _uiState.update { st ->
                val active = st.activeProject?.let { cur -> loaded.firstOrNull { it.id == cur.id } }
                st.copy(projects = loaded, activeProject = active)
            }
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun showStatus(msg: String) {
        _uiState.update { it.copy(statusMessage = msg) }
    }

    // --- Project Hub Operations ---
    fun createProject(name: String, template: ProjectTemplates.TemplateKind) {
        viewModelScope.launch {
            val created = LogicSyncEngine.let { sync ->
                val base = ProjectTemplates.createFromTemplate(template, name.ifBlank { template.titleFa })
                base.copy(screens = base.screens.map { s ->
                    s.copy(logicProgram = sync.syncBlocksToFlowchart(s.logicProgram))
                })
            }
            val saved = repository.saveProject(created)
            val all = repository.loadAllProjects()
            undoStack.clear()
            redoStack.clear()
            _uiState.update {
                it.copy(
                    projects = all,
                    activeProject = saved,
                    activeScreenId = saved.startScreenId,
                    activeTab = WorkspaceTab.UI_DESIGNER,
                    selectedComponentIds = emptySet(),
                    selectedBlockIds = emptySet(),
                    selectedFlowNodeId = null,
                    canUndo = false,
                    canRedo = false,
                    statusMessage = "پروژه «${saved.name}» ساخته شد"
                )
            }
        }
    }

    fun openProject(project: BuilderProject) {
        undoStack.clear()
        redoStack.clear()
        _uiState.update {
            it.copy(
                activeProject = project,
                activeScreenId = project.startScreenId.ifBlank { project.screens.firstOrNull()?.id.orEmpty() },
                activeTab = WorkspaceTab.UI_DESIGNER,
                selectedComponentIds = emptySet(),
                selectedBlockIds = emptySet(),
                selectedFlowNodeId = null,
                canUndo = false,
                canRedo = false
            )
        }
    }

    fun closeProjectToHub() {
        runtimeEngine.stop()
        _uiState.update {
            it.copy(
                activeProject = null,
                isLiveRunnerOpen = false,
                selectedComponentIds = emptySet(),
                selectedBlockIds = emptySet(),
                selectedFlowNodeId = null
            )
        }
    }

    fun renameProject(project: BuilderProject, newName: String) {
        if (newName.isBlank()) return
        viewModelScope.launch {
            val updated = repository.saveProject(project.copy(name = newName.trim()))
            val all = repository.loadAllProjects()
            _uiState.update { st ->
                st.copy(
                    projects = all,
                    activeProject = if (st.activeProject?.id == updated.id) updated else st.activeProject,
                    statusMessage = "نام پروژه تغییر کرد"
                )
            }
        }
    }

    fun duplicateProject(project: BuilderProject) {
        viewModelScope.launch {
            repository.duplicateProject(project)
            val all = repository.loadAllProjects()
            _uiState.update { it.copy(projects = all, statusMessage = "پروژه تکثیر شد") }
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            repository.deleteProject(projectId)
            val all = repository.loadAllProjects()
            _uiState.update { st ->
                st.copy(
                    projects = all,
                    activeProject = if (st.activeProject?.id == projectId) null else st.activeProject,
                    statusMessage = "پروژه حذف شد"
                )
            }
        }
    }

    fun exportProjectBundle(project: BuilderProject, uri: Uri) {
        viewModelScope.launch {
            val res = repository.exportProjectBundleToUri(project, uri)
            showStatus(if (res.isSuccess) "فایل پروژه با موفقیت ذخیره شد" else "خطا در خروجی گرفتن: ${res.exceptionOrNull()?.message}")
        }
    }

    fun importProjectFromUri(uri: Uri) {
        viewModelScope.launch {
            val res = repository.importProjectFromUri(uri)
            if (res.isSuccess) {
                val all = repository.loadAllProjects()
                _uiState.update { it.copy(projects = all, statusMessage = "پروژه وارد شد: ${res.getOrNull()?.name}") }
            } else {
                showStatus("خطا در وارد کردن پروژه: ${res.exceptionOrNull()?.message}")
            }
        }
    }

    fun createFullBackup(onDone: (File) -> Unit) {
        viewModelScope.launch {
            val f = repository.createBackupFile()
            showStatus("نسخه پشتیبان ذخیره شد (${f.name})")
            onDone(f)
        }
    }

    // --- Workspace Navigation & Settings ---
    fun selectTab(tab: WorkspaceTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun toggleSettingsDialog(open: Boolean) {
        _uiState.update { it.copy(isSettingsOpen = open) }
    }

    fun toggleScreenManager(open: Boolean) {
        _uiState.update { it.copy(isScreenManagerOpen = open) }
    }

    fun updateSettings(newSettings: IdeSettings) {
        viewModelScope.launch {
            repository.updateSettings(newSettings)
        }
    }

    // --- Undo / Redo & Project Mutation ---
    private fun mutateProject(recordHistory: Boolean = true, transform: (BuilderProject) -> BuilderProject) {
        val current = _uiState.value.activeProject ?: return
        if (recordHistory) {
            undoStack.addLast(current)
            if (undoStack.size > 30) undoStack.removeFirst()
            redoStack.clear()
        }
        val next = transform(current).copy(updatedAtMs = System.currentTimeMillis())
        _uiState.update {
            it.copy(
                activeProject = next,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                lastSaveText = if (it.settings.autoSave) "ذخیره خودکار ✔" else "ذخیره نشده"
            )
        }
        if (_uiState.value.settings.autoSave) {
            viewModelScope.launch {
                val saved = repository.saveProject(next)
                _uiState.update { st ->
                    st.copy(projects = st.projects.map { if (it.id == saved.id) saved else it })
                }
            }
        }
    }

    fun manualSave() {
        val current = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            val saved = repository.saveProject(current)
            val all = repository.loadAllProjects()
            _uiState.update {
                it.copy(projects = all, activeProject = saved, lastSaveText = "ذخیره شد ✔", statusMessage = "پروژه ذخیره شد")
            }
        }
    }

    fun undo() {
        val current = _uiState.value.activeProject ?: return
        val prev = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(current)
        _uiState.update {
            it.copy(activeProject = prev, canUndo = undoStack.isNotEmpty(), canRedo = redoStack.isNotEmpty())
        }
    }

    fun redo() {
        val current = _uiState.value.activeProject ?: return
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(current)
        _uiState.update {
            it.copy(activeProject = next, canUndo = undoStack.isNotEmpty(), canRedo = redoStack.isNotEmpty())
        }
    }

    private fun mutateActiveScreen(recordHistory: Boolean = true, transform: (AppScreen) -> AppScreen) {
        val scrId = _uiState.value.activeScreenId
        mutateProject(recordHistory) { proj ->
            proj.copy(screens = proj.screens.map { if (it.id == scrId) transform(it) else it })
        }
    }

    // --- Screen Management ---
    fun selectScreen(screenId: String) {
        _uiState.update {
            it.copy(
                activeScreenId = screenId,
                selectedComponentIds = emptySet(),
                selectedBlockIds = emptySet(),
                selectedFlowNodeId = null
            )
        }
    }

    fun addScreen(name: String, title: String) {
        val cleanName = name.replace(Regex("[^a-zA-Z0-9_]"), "").ifBlank { "Screen${(_uiState.value.activeProject?.screens?.size ?: 1) + 1}" }
        val newScreen = AppScreen(
            id = "scr_${UUID.randomUUID().toString().take(8)}",
            name = cleanName,
            title = title.ifBlank { cleanName },
            components = listOf(
                UiComponent(
                    type = ComponentType.TOOLBAR,
                    viewId = "toolbar_${cleanName.lowercase()}",
                    text = title.ifBlank { cleanName },
                    textColorHex = "#FFFFFF",
                    bgColorHex = "#6366F1"
                )
            )
        )
        mutateProject { proj -> proj.copy(screens = proj.screens + newScreen) }
        selectScreen(newScreen.id)
    }

    fun renameScreen(screenId: String, newName: String, newTitle: String) {
        mutateProject { proj ->
            proj.copy(screens = proj.screens.map {
                if (it.id == screenId) it.copy(
                    name = newName.replace(Regex("[^a-zA-Z0-9_]"), "").ifBlank { it.name },
                    title = newTitle.ifBlank { it.title }
                ) else it
            })
        }
    }

    fun deleteScreen(screenId: String) {
        val proj = _uiState.value.activeProject ?: return
        if (proj.screens.size <= 1) {
            showStatus("حداقل یک صفحه باید در پروژه باقی بماند")
            return
        }
        val remaining = proj.screens.filterNot { it.id == screenId }
        val nextStart = if (proj.startScreenId == screenId) remaining.first().id else proj.startScreenId
        mutateProject { it.copy(screens = remaining, startScreenId = nextStart) }
        if (_uiState.value.activeScreenId == screenId) {
            selectScreen(remaining.first().id)
        }
    }

    fun setStartScreen(screenId: String) {
        mutateProject { it.copy(startScreenId = screenId) }
        showStatus("صفحه شروع تغییر کرد")
    }

    fun updateScreenProperties(
        screenId: String,
        bgColorHex: String? = null,
        isScrollable: Boolean? = null,
        orientation: ScreenOrientation? = null,
        showToolbar: Boolean? = null,
        showBottomNav: Boolean? = null
    ) {
        mutateProject { proj ->
            proj.copy(screens = proj.screens.map { s ->
                if (s.id == screenId) s.copy(
                    backgroundColorHex = bgColorHex ?: s.backgroundColorHex,
                    isScrollable = isScrollable ?: s.isScrollable,
                    orientation = orientation ?: s.orientation,
                    showToolbar = showToolbar ?: s.showToolbar,
                    showBottomNav = showBottomNav ?: s.showBottomNav
                ) else s
            })
        }
    }

    // --- UI Designer Operations ---
    fun addUiComponent(type: ComponentType) {
        val scr = activeScreen() ?: return
        val count = scr.components.count { it.type == type } + 1
        val prefix = when (type) {
            ComponentType.TEXT_VIEW -> "txt"
            ComponentType.BUTTON -> "btn"
            ComponentType.EDIT_TEXT -> "edt"
            ComponentType.IMAGE_VIEW -> "img"
            ComponentType.CHECK_BOX -> "chk"
            ComponentType.SWITCH -> "sw"
            ComponentType.PROGRESS_BAR -> "prg"
            ComponentType.SLIDER -> "sld"
            ComponentType.CARD_VIEW -> "crd"
            ComponentType.TOOLBAR -> "tb"
            else -> type.name.lowercase().take(4)
        }
        val comp = UiComponent(
            type = type,
            viewId = "${prefix}_$count"
        )
        mutateActiveScreen { s -> s.copy(components = s.components + comp) }
        _uiState.update { it.copy(selectedComponentIds = setOf(comp.id)) }
    }

    fun selectComponent(componentId: String, multiSelect: Boolean = false) {
        _uiState.update { st ->
            val next = if (multiSelect) {
                if (componentId in st.selectedComponentIds) st.selectedComponentIds - componentId
                else st.selectedComponentIds + componentId
            } else {
                setOf(componentId)
            }
            st.copy(selectedComponentIds = next)
        }
    }

    fun clearComponentSelection() {
        _uiState.update { it.copy(selectedComponentIds = emptySet()) }
    }

    fun updateComponent(updated: UiComponent) {
        mutateActiveScreen { s ->
            s.copy(components = s.components.map { if (it.id == updated.id) updated else it })
        }
    }

    fun duplicateSelectedComponents() {
        val selected = _uiState.value.selectedComponentIds
        if (selected.isEmpty()) return
        mutateActiveScreen { s ->
            val clones = s.components.filter { it.id in selected }.map { c ->
                c.copy(
                    id = "comp_${UUID.randomUUID().toString().take(8)}",
                    viewId = "${c.viewId}_copy"
                )
            }
            s.copy(components = s.components + clones)
        }
    }

    fun deleteSelectedComponents() {
        val selected = _uiState.value.selectedComponentIds
        if (selected.isEmpty()) return
        mutateActiveScreen { s ->
            s.copy(components = s.components.filterNot { it.id in selected })
        }
        clearComponentSelection()
    }

    fun moveComponentLayer(componentId: String, moveUp: Boolean) {
        mutateActiveScreen { s ->
            val list = s.components.toMutableList()
            val idx = list.indexOfFirst { it.id == componentId }
            if (idx == -1) return@mutateActiveScreen s
            val targetIdx = if (moveUp) (idx - 1).coerceAtLeast(0) else (idx + 1).coerceAtMost(list.lastIndex)
            if (idx != targetIdx) {
                val item = list.removeAt(idx)
                list.add(targetIdx, item)
            }
            s.copy(components = list)
        }
    }

    // --- Block Editor Operations (with real Sync to Flowchart) ---
    fun addBlock(def: BlockDefinition, x: Float = 90f, y: Float = 90f, attachToSelectedId: String? = null) {
        val inputs = def.params.associate { it.key to it.defaultValue }
        val newBlock = LogicBlock(
            typeId = def.typeId,
            category = def.category,
            x = x,
            y = y,
            inputs = inputs
        )
        mutateActiveScreen { s ->
            val updatedBlocks = s.logicProgram.blocks.map { b ->
                if (attachToSelectedId != null && b.id == attachToSelectedId && def.socketType != SocketType.EVENT_HAT && b.nextBlockId == null) {
                    b.copy(nextBlockId = newBlock.id)
                } else b
            } + newBlock
            val synced = LogicSyncEngine.syncBlocksToFlowchart(s.logicProgram.copy(blocks = updatedBlocks))
            s.copy(logicProgram = synced)
        }
        _uiState.update { it.copy(selectedBlockIds = setOf(newBlock.id)) }
    }

    fun addCustomBlockInstance(custom: CustomBlockDef, x: Float = 100f, y: Float = 100f) {
        val newBlock = LogicBlock(
            typeId = "ui_toast",
            category = custom.category,
            x = x,
            y = y,
            inputs = mapOf("message" to "بلوک سفارشی ${custom.name}: ${custom.inputsCsv}")
        )
        mutateActiveScreen { s ->
            val synced = LogicSyncEngine.syncBlocksToFlowchart(
                s.logicProgram.copy(blocks = s.logicProgram.blocks + newBlock)
            )
            s.copy(logicProgram = synced)
        }
    }

    fun selectBlock(blockId: String, multiSelect: Boolean = false) {
        _uiState.update { st ->
            val next = if (multiSelect) {
                if (blockId in st.selectedBlockIds) st.selectedBlockIds - blockId else st.selectedBlockIds + blockId
            } else setOf(blockId)
            st.copy(selectedBlockIds = next)
        }
    }

    fun moveBlock(blockId: String, dx: Float, dy: Float) {
        mutateActiveScreen(recordHistory = false) { s ->
            val updated = s.logicProgram.blocks.map {
                if (it.id == blockId) it.copy(x = (it.x + dx).coerceAtLeast(10f), y = (it.y + dy).coerceAtLeast(10f)) else it
            }
            s.copy(logicProgram = s.logicProgram.copy(blocks = updated))
        }
    }

    fun updateBlockInput(blockId: String, key: String, value: String) {
        mutateActiveScreen { s ->
            val updated = s.logicProgram.blocks.map { b ->
                if (b.id == blockId) b.copy(inputs = b.inputs + (key to value)) else b
            }
            val synced = LogicSyncEngine.syncBlocksToFlowchart(s.logicProgram.copy(blocks = updated))
            s.copy(logicProgram = synced)
        }
    }

    fun connectBlocks(fromBlockId: String, toBlockId: String, slot: String = "next"): String? {
        if (fromBlockId == toBlockId) return "اتصال بلوک به خودش مجاز نیست"
        val scr = activeScreen() ?: return "صفحه فعال یافت نشد"
        val toBlock = scr.logicProgram.blocks.firstOrNull { it.id == toBlockId } ?: return "بلوک مقصد یافت نشد"
        val toDef = BlockCatalog.find(toBlock.typeId)
        if (toDef?.socketType == SocketType.EVENT_HAT) {
            return "اتصال نامعتبر: بلوک رویداد (Event Hat) فقط می‌تواند سر زنجیره باشد"
        }

        mutateActiveScreen { s ->
            val updated = s.logicProgram.blocks.map { b ->
                if (b.id == fromBlockId) {
                    when (slot) {
                        "yes" -> b.copy(branchYesBlockId = toBlockId)
                        "no" -> b.copy(branchNoBlockId = toBlockId)
                        else -> b.copy(nextBlockId = toBlockId)
                    }
                } else b
            }
            val synced = LogicSyncEngine.syncBlocksToFlowchart(s.logicProgram.copy(blocks = updated))
            s.copy(logicProgram = synced)
        }
        return null
    }

    fun disconnectBlockLink(blockId: String, slot: String) {
        mutateActiveScreen { s ->
            val updated = s.logicProgram.blocks.map { b ->
                if (b.id == blockId) {
                    when (slot) {
                        "yes" -> b.copy(branchYesBlockId = null)
                        "no" -> b.copy(branchNoBlockId = null)
                        else -> b.copy(nextBlockId = null)
                    }
                } else b
            }
            val synced = LogicSyncEngine.syncBlocksToFlowchart(s.logicProgram.copy(blocks = updated))
            s.copy(logicProgram = synced)
        }
    }

    fun duplicateSelectedBlocks() {
        val sel = _uiState.value.selectedBlockIds
        if (sel.isEmpty()) return
        mutateActiveScreen { s ->
            val clones = s.logicProgram.blocks.filter { it.id in sel }.map { b ->
                b.copy(
                    id = "blk_${UUID.randomUUID().toString().take(8)}",
                    x = b.x + 36f,
                    y = b.y + 36f,
                    nextBlockId = null,
                    branchYesBlockId = null,
                    branchNoBlockId = null,
                    customFlowNodeId = null
                )
            }
            val synced = LogicSyncEngine.syncBlocksToFlowchart(
                s.logicProgram.copy(blocks = s.logicProgram.blocks + clones)
            )
            s.copy(logicProgram = synced)
        }
    }

    fun deleteSelectedBlocks() {
        val sel = _uiState.value.selectedBlockIds
        if (sel.isEmpty()) return
        mutateActiveScreen { s ->
            val remaining = s.logicProgram.blocks.filterNot { it.id in sel }.map { b ->
                b.copy(
                    nextBlockId = b.nextBlockId?.takeIf { it !in sel },
                    branchYesBlockId = b.branchYesBlockId?.takeIf { it !in sel },
                    branchNoBlockId = b.branchNoBlockId?.takeIf { it !in sel }
                )
            }
            val synced = LogicSyncEngine.syncBlocksToFlowchart(s.logicProgram.copy(blocks = remaining))
            s.copy(logicProgram = synced)
        }
        _uiState.update { it.copy(selectedBlockIds = emptySet()) }
    }

    fun groupSelectedBlocks() {
        val sel = _uiState.value.selectedBlockIds
        if (sel.size < 2) {
            showStatus("برای گروه‌بندی حداقل ۲ بلوک انتخاب کنید")
            return
        }
        val gId = "grp_${UUID.randomUUID().toString().take(6)}"
        mutateActiveScreen { s ->
            val updated = s.logicProgram.blocks.map { if (it.id in sel) it.copy(groupId = gId) else it }
            s.copy(logicProgram = s.logicProgram.copy(blocks = updated))
        }
        showStatus("بلوک‌ها در گروه $gId دسته‌بندی شدند")
    }

    // --- Variables & Custom Blocks ---
    fun addVariable(variable: VariableDef) {
        mutateProject { proj ->
            proj.copy(variables = proj.variables.filterNot { it.name == variable.name } + variable)
        }
    }

    fun deleteVariable(varId: String) {
        mutateProject { proj -> proj.copy(variables = proj.variables.filterNot { it.id == varId }) }
    }

    fun addCustomBlockDef(custom: CustomBlockDef) {
        mutateProject { proj -> proj.copy(customBlocks = proj.customBlocks + custom) }
    }

    fun deleteCustomBlockDef(id: String) {
        mutateProject { proj -> proj.copy(customBlocks = proj.customBlocks.filterNot { it.id == id }) }
    }

    // --- Flowchart Editor Operations (with real Sync to Blocks) ---
    fun addFlowNode(type: FlowNodeType, x: Float = 140f, y: Float = 140f) {
        val node = FlowNode(
            type = type,
            title = type.labelFa,
            subtitle = if (type == FlowNodeType.DECISION) "شرط بله/خیر" else "",
            x = x,
            y = y
        )
        mutateActiveScreen { s ->
            val withNode = s.logicProgram.copy(flowNodes = s.logicProgram.flowNodes + node)
            val synced = LogicSyncEngine.syncFlowchartToBlocks(withNode)
            s.copy(logicProgram = synced)
        }
        _uiState.update { it.copy(selectedFlowNodeId = node.id) }
    }

    fun selectFlowNode(nodeId: String?) {
        _uiState.update { it.copy(selectedFlowNodeId = nodeId) }
    }

    fun moveFlowNode(nodeId: String, dx: Float, dy: Float) {
        mutateActiveScreen(recordHistory = false) { s ->
            val updatedNodes = s.logicProgram.flowNodes.map { n ->
                if (n.id == nodeId) n.copy(x = (n.x + dx).coerceAtLeast(12f), y = (n.y + dy).coerceAtLeast(12f)) else n
            }
            s.copy(logicProgram = s.logicProgram.copy(flowNodes = updatedNodes))
        }
    }

    fun updateFlowNode(updated: FlowNode) {
        mutateActiveScreen { s ->
            val withNode = s.logicProgram.copy(
                flowNodes = s.logicProgram.flowNodes.map { if (it.id == updated.id) updated else it }
            )
            val synced = LogicSyncEngine.syncFlowchartToBlocks(withNode)
            s.copy(logicProgram = synced)
        }
    }

    fun connectFlowNodes(fromId: String, toId: String, branchType: FlowBranchType) {
        if (fromId == toId) return
        mutateActiveScreen { s ->
            val filtered = s.logicProgram.flowEdges.filterNot {
                it.fromNodeId == fromId && it.branchType == branchType
            }
            val nextEdges = filtered + FlowEdge(fromNodeId = fromId, toNodeId = toId, branchType = branchType)
            val synced = LogicSyncEngine.syncFlowchartToBlocks(
                s.logicProgram.copy(flowEdges = nextEdges)
            )
            s.copy(logicProgram = synced)
        }
    }

    fun deleteFlowNode(nodeId: String) {
        mutateActiveScreen { s ->
            val nextNodes = s.logicProgram.flowNodes.filterNot { it.id == nodeId }
            val nextEdges = s.logicProgram.flowEdges.filterNot { it.fromNodeId == nodeId || it.toNodeId == nodeId }
            val synced = LogicSyncEngine.syncFlowchartToBlocks(
                s.logicProgram.copy(flowNodes = nextNodes, flowEdges = nextEdges)
            )
            s.copy(logicProgram = synced)
        }
        _uiState.update { it.copy(selectedFlowNodeId = null) }
    }

    fun autoLayoutFlowchart() {
        mutateActiveScreen { s ->
            s.copy(logicProgram = LogicSyncEngine.autoLayoutFlowchart(s.logicProgram))
        }
    }

    fun forceSyncBlocksToFlowchart() {
        mutateActiveScreen { s ->
            s.copy(logicProgram = LogicSyncEngine.syncBlocksToFlowchart(s.logicProgram))
        }
        showStatus("بلوک‌ها و فلوچارت هماهنگ‌سازی شدند")
    }

    // --- Resources & Plugins ---
    fun togglePlugin(pluginId: String) {
        mutateProject { proj ->
            val next = if (pluginId in proj.installedPluginIds) {
                proj.installedPluginIds - pluginId
            } else {
                proj.installedPluginIds + pluginId
            }
            proj.copy(installedPluginIds = next)
        }
    }

    fun addPickedResource(uri: Uri, displayName: String, kind: ResourceKind) {
        val projId = _uiState.value.activeProject?.id ?: return
        viewModelScope.launch {
            val res = repository.copyPickedResource(projId, uri, displayName, kind)
            mutateProject { proj -> proj.copy(resources = proj.resources + res) }
            showStatus("فایل «${res.name}» به منابع پروژه اضافه شد")
        }
    }

    fun removeResource(resId: String) {
        mutateProject { proj -> proj.copy(resources = proj.resources.filterNot { it.id == resId }) }
    }

    // --- Build Config & Execution ---
    fun updateBuildConfig(config: AndroidBuildConfig) {
        mutateProject { proj -> proj.copy(buildConfig = config) }
    }

    fun startBuildPipeline() {
        val proj = _uiState.value.activeProject ?: return
        val settings = _uiState.value.settings
        buildManager.startBuild(
            project = proj,
            remoteServerUrl = settings.remoteBuildServerUrl,
            githubRepository = settings.githubRepository,
            githubPersonalAccessToken = settings.githubPersonalAccessToken,
            scope = viewModelScope
        ) { record ->
            mutateProject(recordHistory = false) { p ->
                p.copy(buildHistory = (listOf(record) + p.buildHistory).take(20))
            }
        }
    }

    fun cancelBuildPipeline() {
        buildManager.cancelBuild()
    }

    fun exportBuildZip(destUri: Uri) {
        val zip = buildState.value.generatedZipFile ?: return
        val res = buildManager.exportZipToUri(zip, destUri)
        showStatus(if (res.isSuccess) "فایل پروژه Gradle با موفقیت ذخیره شد" else "خطا در ذخیره فایل")
    }

    fun exportBuildApk(destUri: Uri) {
        val apk = buildState.value.downloadedApkFile ?: return
        val res = buildManager.exportApkToUri(apk, destUri)
        showStatus(if (res.isSuccess) "فایل APK واقعی با موفقیت ذخیره شد" else "خطا در ذخیره APK: ${res.exceptionOrNull()?.message}")
    }

    // --- Live Test Runner ---
    fun openLiveRunner(startFromCurrentScreen: Boolean = false) {
        val proj = _uiState.value.activeProject ?: return
        val initial = if (startFromCurrentScreen) _uiState.value.activeScreenId else proj.startScreenId
        _uiState.update { it.copy(isLiveRunnerOpen = true) }
        runtimeEngine.startProject(proj, initial, viewModelScope)
    }

    fun closeLiveRunner() {
        runtimeEngine.stop()
        _uiState.update { it.copy(isLiveRunnerOpen = false) }
    }

    fun activeScreen(): AppScreen? {
        val proj = _uiState.value.activeProject ?: return null
        return proj.screens.firstOrNull { it.id == _uiState.value.activeScreenId } ?: proj.screens.firstOrNull()
    }
}
