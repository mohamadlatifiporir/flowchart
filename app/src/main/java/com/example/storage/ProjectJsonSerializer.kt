package com.example.storage

import com.example.model.*
import org.json.JSONArray
import org.json.JSONObject

object ProjectJsonSerializer {

    fun toJsonString(project: BuilderProject): String = toJson(project).toString(2)

    fun fromJsonString(json: String): BuilderProject {
        val obj = JSONObject(json)
        return fromJson(obj)
    }

    fun toJson(p: BuilderProject): JSONObject {
        val root = JSONObject()
        root.put("schemaVersion", 1)
        root.put("id", p.id)
        root.put("name", p.name)
        root.put("description", p.description)
        root.put("themeColorHex", p.themeColorHex)
        root.put("darkThemeApp", p.darkThemeApp)
        root.put("rtlDefault", p.rtlDefault)
        root.put("startScreenId", p.startScreenId)
        root.put("createdAtMs", p.createdAtMs)
        root.put("updatedAtMs", p.updatedAtMs)

        root.put("screens", JSONArray().apply { p.screens.forEach { put(screenToJson(it)) } })
        root.put("variables", JSONArray().apply { p.variables.forEach { put(varToJson(it)) } })
        root.put("customBlocks", JSONArray().apply { p.customBlocks.forEach { put(customBlockToJson(it)) } })
        root.put("installedPluginIds", JSONArray(p.installedPluginIds))
        root.put("resources", JSONArray().apply { p.resources.forEach { put(resourceToJson(it)) } })
        root.put("buildConfig", buildConfigToJson(p.buildConfig))
        root.put("buildHistory", JSONArray().apply { p.buildHistory.forEach { put(buildRecordToJson(it)) } })
        return root
    }

    fun fromJson(obj: JSONObject): BuilderProject {
        val screensArr = obj.optJSONArray("screens") ?: JSONArray()
        val screens = (0 until screensArr.length()).map { jsonToScreen(screensArr.getJSONObject(it)) }
        val safeScreens = screens.ifEmpty {
            listOf(AppScreen(id = "scr_main", name = "MainScreen", title = obj.optString("name", "App")))
        }
        val varsArr = obj.optJSONArray("variables") ?: JSONArray()
        val variables = (0 until varsArr.length()).map { jsonToVar(varsArr.getJSONObject(it)) }
        val cbArr = obj.optJSONArray("customBlocks") ?: JSONArray()
        val customBlocks = (0 until cbArr.length()).map { jsonToCustomBlock(cbArr.getJSONObject(it)) }
        val pluginsArr = obj.optJSONArray("installedPluginIds") ?: JSONArray()
        val plugins = (0 until pluginsArr.length()).map { pluginsArr.getString(it) }
        val resArr = obj.optJSONArray("resources") ?: JSONArray()
        val resources = (0 until resArr.length()).map { jsonToResource(resArr.getJSONObject(it)) }
        val histArr = obj.optJSONArray("buildHistory") ?: JSONArray()
        val history = (0 until histArr.length()).map { jsonToBuildRecord(histArr.getJSONObject(it)) }

        return BuilderProject(
            id = obj.optString("id", "proj_imported"),
            name = obj.optString("name", "Imported App"),
            description = obj.optString("description", ""),
            themeColorHex = obj.optString("themeColorHex", "#6366F1"),
            darkThemeApp = obj.optBoolean("darkThemeApp", false),
            rtlDefault = obj.optBoolean("rtlDefault", true),
            startScreenId = obj.optString("startScreenId", safeScreens.first().id),
            screens = safeScreens,
            variables = variables,
            customBlocks = customBlocks,
            installedPluginIds = plugins,
            resources = resources,
            buildConfig = obj.optJSONObject("buildConfig")?.let { jsonToBuildConfig(it) } ?: AndroidBuildConfig(),
            buildHistory = history,
            createdAtMs = obj.optLong("createdAtMs", System.currentTimeMillis()),
            updatedAtMs = obj.optLong("updatedAtMs", System.currentTimeMillis())
        )
    }

    private fun screenToJson(s: AppScreen) = JSONObject().apply {
        put("id", s.id)
        put("name", s.name)
        put("title", s.title)
        put("backgroundColorHex", s.backgroundColorHex)
        put("isScrollable", s.isScrollable)
        put("orientation", s.orientation.name)
        put("showToolbar", s.showToolbar)
        put("showBottomNav", s.showBottomNav)
        put("components", JSONArray().apply { s.components.forEach { put(componentToJson(it)) } })
        put("logicProgram", logicToJson(s.logicProgram))
    }

    private fun jsonToScreen(obj: JSONObject): AppScreen {
        val compsArr = obj.optJSONArray("components") ?: JSONArray()
        val comps = (0 until compsArr.length()).map { jsonToComponent(compsArr.getJSONObject(it)) }
        val logic = obj.optJSONObject("logicProgram")?.let { jsonToLogic(it) } ?: LogicProgram()
        return AppScreen(
            id = obj.optString("id"),
            name = obj.optString("name", "Screen"),
            title = obj.optString("title", "Screen"),
            backgroundColorHex = obj.optString("backgroundColorHex", "#F8FAFC"),
            isScrollable = obj.optBoolean("isScrollable", true),
            orientation = runCatching { ScreenOrientation.valueOf(obj.optString("orientation")) }
                .getOrDefault(ScreenOrientation.PORTRAIT),
            showToolbar = obj.optBoolean("showToolbar", true),
            showBottomNav = obj.optBoolean("showBottomNav", false),
            components = comps,
            logicProgram = logic
        )
    }

    private fun componentToJson(c: UiComponent) = JSONObject().apply {
        put("id", c.id)
        put("type", c.type.name)
        put("viewId", c.viewId)
        put("text", c.text)
        put("hint", c.hint)
        put("textSizeSp", c.textSizeSp.toDouble())
        put("textColorHex", c.textColorHex)
        put("bgColorHex", c.bgColorHex)
        put("widthMode", c.widthMode.name)
        put("heightMode", c.heightMode.name)
        put("widthDp", c.widthDp)
        put("heightDp", c.heightDp)
        put("paddingDp", c.paddingDp)
        put("marginDp", c.marginDp)
        put("cornerRadiusDp", c.cornerRadiusDp)
        put("elevationDp", c.elevationDp)
        put("checked", c.checked)
        put("progress", c.progress)
        put("imageUrl", c.imageUrl)
        put("itemsCsv", c.itemsCsv)
        put("fontFamily", c.fontFamily)
        put("alignment", c.alignment.name)
        put("visible", c.visible)
        put("xOffsetDp", c.xOffsetDp.toDouble())
        put("yOffsetDp", c.yOffsetDp.toDouble())
        put("orientationHorizontal", c.orientationHorizontal)
        put("childrenIds", JSONArray(c.childrenIds))
    }

    private fun jsonToComponent(obj: JSONObject): UiComponent {
        val type = runCatching { ComponentType.valueOf(obj.optString("type")) }.getOrDefault(ComponentType.TEXT_VIEW)
        val chArr = obj.optJSONArray("childrenIds") ?: JSONArray()
        return UiComponent(
            id = obj.optString("id"),
            type = type,
            viewId = obj.optString("viewId", "view_${type.name.lowercase()}"),
            text = obj.optString("text", type.defaultText),
            hint = obj.optString("hint", ""),
            textSizeSp = obj.optDouble("textSizeSp", 15.0).toFloat(),
            textColorHex = obj.optString("textColorHex", "#0F172A"),
            bgColorHex = obj.optString("bgColorHex", "#00000000"),
            widthMode = runCatching { SizeMode.valueOf(obj.optString("widthMode")) }.getOrDefault(SizeMode.MATCH_PARENT),
            heightMode = runCatching { SizeMode.valueOf(obj.optString("heightMode")) }.getOrDefault(SizeMode.WRAP_CONTENT),
            widthDp = obj.optInt("widthDp", 140),
            heightDp = obj.optInt("heightDp", 48),
            paddingDp = obj.optInt("paddingDp", 10),
            marginDp = obj.optInt("marginDp", 6),
            cornerRadiusDp = obj.optInt("cornerRadiusDp", 8),
            elevationDp = obj.optInt("elevationDp", 0),
            checked = obj.optBoolean("checked", false),
            progress = obj.optInt("progress", 50),
            imageUrl = obj.optString("imageUrl", ""),
            itemsCsv = obj.optString("itemsCsv", ""),
            fontFamily = obj.optString("fontFamily", "Vazirmatn"),
            alignment = runCatching { TextAlignMode.valueOf(obj.optString("alignment")) }.getOrDefault(TextAlignMode.START),
            visible = obj.optBoolean("visible", true),
            xOffsetDp = obj.optDouble("xOffsetDp", 0.0).toFloat(),
            yOffsetDp = obj.optDouble("yOffsetDp", 0.0).toFloat(),
            orientationHorizontal = obj.optBoolean("orientationHorizontal", false),
            childrenIds = (0 until chArr.length()).map { chArr.getString(it) }
        )
    }

    private fun logicToJson(lp: LogicProgram) = JSONObject().apply {
        put("blocks", JSONArray().apply { lp.blocks.forEach { put(blockToJson(it)) } })
        put("flowNodes", JSONArray().apply { lp.flowNodes.forEach { put(nodeToJson(it)) } })
        put("flowEdges", JSONArray().apply { lp.flowEdges.forEach { put(edgeToJson(it)) } })
        put("customFunctions", JSONArray().apply { lp.customFunctions.forEach { put(fnToJson(it)) } })
    }

    private fun jsonToLogic(obj: JSONObject): LogicProgram {
        val bArr = obj.optJSONArray("blocks") ?: JSONArray()
        val nArr = obj.optJSONArray("flowNodes") ?: JSONArray()
        val eArr = obj.optJSONArray("flowEdges") ?: JSONArray()
        val fArr = obj.optJSONArray("customFunctions") ?: JSONArray()
        return LogicProgram(
            blocks = (0 until bArr.length()).map { jsonToBlock(bArr.getJSONObject(it)) },
            flowNodes = (0 until nArr.length()).map { jsonToNode(nArr.getJSONObject(it)) },
            flowEdges = (0 until eArr.length()).map { jsonToEdge(eArr.getJSONObject(it)) },
            customFunctions = (0 until fArr.length()).map { jsonToFn(fArr.getJSONObject(it)) }
        )
    }

    private fun blockToJson(b: LogicBlock) = JSONObject().apply {
        put("id", b.id)
        put("typeId", b.typeId)
        put("category", b.category.name)
        put("x", b.x.toDouble())
        put("y", b.y.toDouble())
        put("inputs", JSONObject().apply { b.inputs.forEach { (k, v) -> put(k, v) } })
        put("targetComponentId", b.targetComponentId)
        put("nextBlockId", b.nextBlockId ?: JSONObject.NULL)
        put("branchYesBlockId", b.branchYesBlockId ?: JSONObject.NULL)
        put("branchNoBlockId", b.branchNoBlockId ?: JSONObject.NULL)
        put("groupId", b.groupId ?: JSONObject.NULL)
        put("isCollapsed", b.isCollapsed)
        put("customFlowNodeId", b.customFlowNodeId ?: JSONObject.NULL)
    }

    private fun jsonToBlock(obj: JSONObject): LogicBlock {
        val inpObj = obj.optJSONObject("inputs") ?: JSONObject()
        val inputs = mutableMapOf<String, String>()
        inpObj.keys().forEach { k -> inputs[k] = inpObj.optString(k) }
        return LogicBlock(
            id = obj.optString("id"),
            typeId = obj.optString("typeId"),
            category = runCatching { BlockCategory.valueOf(obj.optString("category")) }.getOrDefault(BlockCategory.CONTROL),
            x = obj.optDouble("x", 80.0).toFloat(),
            y = obj.optDouble("y", 80.0).toFloat(),
            inputs = inputs,
            targetComponentId = obj.optString("targetComponentId", ""),
            nextBlockId = obj.optString("nextBlockId", "").ifEmpty { null }.takeIf { it != "null" },
            branchYesBlockId = obj.optString("branchYesBlockId", "").ifEmpty { null }.takeIf { it != "null" },
            branchNoBlockId = obj.optString("branchNoBlockId", "").ifEmpty { null }.takeIf { it != "null" },
            groupId = obj.optString("groupId", "").ifEmpty { null }.takeIf { it != "null" },
            isCollapsed = obj.optBoolean("isCollapsed", false),
            customFlowNodeId = obj.optString("customFlowNodeId", "").ifEmpty { null }.takeIf { it != "null" }
        )
    }

    private fun nodeToJson(n: FlowNode) = JSONObject().apply {
        put("id", n.id)
        put("type", n.type.name)
        put("title", n.title)
        put("subtitle", n.subtitle)
        put("x", n.x.toDouble())
        put("y", n.y.toDouble())
        put("colorHex", n.colorHex)
        put("linkedBlockId", n.linkedBlockId ?: JSONObject.NULL)
        put("config", JSONObject().apply { n.config.forEach { (k, v) -> put(k, v) } })
    }

    private fun jsonToNode(obj: JSONObject): FlowNode {
        val type = runCatching { FlowNodeType.valueOf(obj.optString("type")) }.getOrDefault(FlowNodeType.PROCESS)
        val cfgObj = obj.optJSONObject("config") ?: JSONObject()
        val cfg = mutableMapOf<String, String>()
        cfgObj.keys().forEach { k -> cfg[k] = cfgObj.optString(k) }
        return FlowNode(
            id = obj.optString("id"),
            type = type,
            title = obj.optString("title", type.labelFa),
            subtitle = obj.optString("subtitle", ""),
            x = obj.optDouble("x", 120.0).toFloat(),
            y = obj.optDouble("y", 100.0).toFloat(),
            colorHex = obj.optString("colorHex", type.defaultColorHex),
            linkedBlockId = obj.optString("linkedBlockId", "").ifEmpty { null }.takeIf { it != "null" },
            config = cfg
        )
    }

    private fun edgeToJson(e: FlowEdge) = JSONObject().apply {
        put("id", e.id)
        put("fromNodeId", e.fromNodeId)
        put("toNodeId", e.toNodeId)
        put("branchType", e.branchType.name)
    }

    private fun jsonToEdge(obj: JSONObject) = FlowEdge(
        id = obj.optString("id"),
        fromNodeId = obj.optString("fromNodeId"),
        toNodeId = obj.optString("toNodeId"),
        branchType = runCatching { FlowBranchType.valueOf(obj.optString("branchType")) }.getOrDefault(FlowBranchType.NEXT)
    )

    private fun fnToJson(f: CustomFunctionDef) = JSONObject().apply {
        put("id", f.id)
        put("name", f.name)
        put("paramsCsv", f.paramsCsv)
        put("returnType", f.returnType.name)
        put("bodyBlockId", f.bodyBlockId ?: JSONObject.NULL)
    }

    private fun jsonToFn(obj: JSONObject) = CustomFunctionDef(
        id = obj.optString("id"),
        name = obj.optString("name", "myFunc"),
        paramsCsv = obj.optString("paramsCsv", ""),
        returnType = runCatching { VarType.valueOf(obj.optString("returnType")) }.getOrDefault(VarType.STRING),
        bodyBlockId = obj.optString("bodyBlockId", "").ifEmpty { null }.takeIf { it != "null" }
    )

    private fun varToJson(v: VariableDef) = JSONObject().apply {
        put("id", v.id)
        put("name", v.name)
        put("type", v.type.name)
        put("initialValue", v.initialValue)
        put("isConstant", v.isConstant)
        put("isGlobal", v.isGlobal)
    }

    private fun jsonToVar(obj: JSONObject) = VariableDef(
        id = obj.optString("id"),
        name = obj.optString("name", "var1"),
        type = runCatching { VarType.valueOf(obj.optString("type")) }.getOrDefault(VarType.STRING),
        initialValue = obj.optString("initialValue", ""),
        isConstant = obj.optBoolean("isConstant", false),
        isGlobal = obj.optBoolean("isGlobal", true)
    )

    private fun customBlockToJson(c: CustomBlockDef) = JSONObject().apply {
        put("id", c.id)
        put("name", c.name)
        put("category", c.category.name)
        put("inputsCsv", c.inputsCsv)
        put("outputType", c.outputType.name)
        put("description", c.description)
        put("actionTemplate", c.actionTemplate)
    }

    private fun jsonToCustomBlock(obj: JSONObject) = CustomBlockDef(
        id = obj.optString("id"),
        name = obj.optString("name", "CustomBlock"),
        category = runCatching { BlockCategory.valueOf(obj.optString("category")) }.getOrDefault(BlockCategory.FUNCTIONS),
        inputsCsv = obj.optString("inputsCsv", "value"),
        outputType = runCatching { SocketType.valueOf(obj.optString("outputType")) }.getOrDefault(SocketType.STATEMENT),
        description = obj.optString("description", ""),
        actionTemplate = obj.optString("actionTemplate", "toast")
    )

    private fun resourceToJson(r: ProjectResource) = JSONObject().apply {
        put("id", r.id)
        put("name", r.name)
        put("kind", r.kind.name)
        put("uriOrPath", r.uriOrPath)
        put("sizeBytes", r.sizeBytes)
    }

    private fun jsonToResource(obj: JSONObject) = ProjectResource(
        id = obj.optString("id"),
        name = obj.optString("name", "asset"),
        kind = runCatching { ResourceKind.valueOf(obj.optString("kind")) }.getOrDefault(ResourceKind.IMAGE),
        uriOrPath = obj.optString("uriOrPath", ""),
        sizeBytes = obj.optLong("sizeBytes", 0L)
    )

    private fun buildConfigToJson(b: AndroidBuildConfig) = JSONObject().apply {
        put("applicationId", b.applicationId)
        put("versionCode", b.versionCode)
        put("versionName", b.versionName)
        put("minSdk", b.minSdk)
        put("targetSdk", b.targetSdk)
        put("releaseMode", b.releaseMode)
        put("keystoreAlias", b.keystoreAlias)
        put("keystoreConfigured", b.keystoreConfigured)
        put("generateAab", b.generateAab)
        put("extraPermissions", JSONArray(b.extraPermissions))
    }

    private fun jsonToBuildConfig(obj: JSONObject): AndroidBuildConfig {
        val permsArr = obj.optJSONArray("extraPermissions") ?: JSONArray()
        return AndroidBuildConfig(
            applicationId = obj.optString("applicationId", "com.userapp.gerehsaz"),
            versionCode = obj.optInt("versionCode", 1),
            versionName = obj.optString("versionName", "1.0.0"),
            minSdk = obj.optInt("minSdk", 24),
            targetSdk = obj.optInt("targetSdk", 35),
            releaseMode = obj.optBoolean("releaseMode", false),
            keystoreAlias = obj.optString("keystoreAlias", "gerehsaz_release"),
            keystoreConfigured = obj.optBoolean("keystoreConfigured", false),
            generateAab = obj.optBoolean("generateAab", false),
            extraPermissions = (0 until permsArr.length()).map { permsArr.getString(it) }
        )
    }

    private fun buildRecordToJson(r: BuildRecord) = JSONObject().apply {
        put("id", r.id)
        put("timestampMs", r.timestampMs)
        put("versionName", r.versionName)
        put("versionCode", r.versionCode)
        put("isRelease", r.isRelease)
        put("status", r.status.name)
        put("outputZipPath", r.outputZipPath)
        put("outputApkPath", r.outputApkPath)
        put("durationMs", r.durationMs)
        put("summaryMessage", r.summaryMessage)
    }

    private fun jsonToBuildRecord(obj: JSONObject) = BuildRecord(
        id = obj.optString("id"),
        timestampMs = obj.optLong("timestampMs", System.currentTimeMillis()),
        versionName = obj.optString("versionName", "1.0.0"),
        versionCode = obj.optInt("versionCode", 1),
        isRelease = obj.optBoolean("isRelease", false),
        status = runCatching { BuildStatus.valueOf(obj.optString("status")) }.getOrDefault(BuildStatus.SUCCESS),
        outputZipPath = obj.optString("outputZipPath", ""),
        outputApkPath = obj.optString("outputApkPath", ""),
        durationMs = obj.optLong("durationMs", 0L),
        summaryMessage = obj.optString("summaryMessage", "")
    )
}
