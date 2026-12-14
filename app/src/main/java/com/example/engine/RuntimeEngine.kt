package com.example.engine

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.example.model.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.random.Random

enum class LogLevel(val tag: String) {
    INFO("INFO"),
    WARN("WARN"),
    ERROR("ERROR"),
    EXEC("EXEC")
}

data class ExecutionLogEntry(
    val id: String = UUID.randomUUID().toString().take(8),
    val timeText: String,
    val level: LogLevel,
    val message: String,
    val sourceBlockId: String? = null
)

data class RuntimeDialogState(
    val title: String,
    val message: String
)

data class RuntimeViewOverrides(
    val text: String? = null,
    val bgColorHex: String? = null,
    val textColorHex: String? = null,
    val textSizeSp: Float? = null,
    val progress: Int? = null,
    val visible: Boolean? = null,
    val checked: Boolean? = null,
    val imageUrl: String? = null
)

data class RuntimeState(
    val activeScreenId: String = "",
    val variables: Map<String, String> = emptyMap(),
    val lists: Map<String, List<String>> = emptyMap(),
    val viewOverrides: Map<String, RuntimeViewOverrides> = emptyMap(),
    val logs: List<ExecutionLogEntry> = emptyList(),
    val toastMessage: String? = null,
    val dialogState: RuntimeDialogState? = null,
    val activeBlockId: String? = null,
    val activeFlowNodeId: String? = null,
    val isRunning: Boolean = false
)

private class ProjectRuntimeDbHelper(context: Context, projectId: String) :
    SQLiteOpenHelper(context, "runtime_${projectId.replace(Regex("[^a-zA-Z0-9_]"), "_")}.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS kv_store (key_name TEXT PRIMARY KEY, val TEXT)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun putValue(key: String, value: String) {
        writableDatabase.execSQL(
            "INSERT OR REPLACE INTO kv_store (key_name, val) VALUES (?, ?)",
            arrayOf(key, value)
        )
    }

    fun getValue(key: String): String {
        readableDatabase.rawQuery("SELECT val FROM kv_store WHERE key_name = ?", arrayOf(key)).use { c ->
            return if (c.moveToFirst()) c.getString(0) ?: "" else ""
        }
    }

    fun deleteValue(key: String) {
        writableDatabase.execSQL("DELETE FROM kv_store WHERE key_name = ?", arrayOf(key))
    }

    fun runQuery(sql: String): String {
        val trimmed = sql.trim()
        return if (trimmed.lowercase().startsWith("select")) {
            val rows = mutableListOf<String>()
            readableDatabase.rawQuery(trimmed, null).use { c ->
                while (c.moveToNext()) {
                    val cols = (0 until c.columnCount).map { idx -> c.getString(idx) ?: "null" }
                    rows += cols.joinToString(" | ")
                }
            }
            rows.joinToString("\n")
        } else {
            writableDatabase.execSQL(trimmed)
            "OK"
        }
    }
}

class RuntimeEngine(private val context: Context) {

    private val _state = MutableStateFlow(RuntimeState())
    val state: StateFlow<RuntimeState> = _state.asStateFlow()

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private var dbHelper: ProjectRuntimeDbHelper? = null
    private var currentProject: BuilderProject? = null
    private var runtimeJob: Job? = null
    private val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.US)

    private class BreakLoopException : RuntimeException()
    private class ReturnFunctionException(val returnValue: String) : RuntimeException()

    fun startProject(project: BuilderProject, initialScreenId: String? = null, scope: CoroutineScope) {
        stop()
        currentProject = project
        dbHelper?.close()
        dbHelper = ProjectRuntimeDbHelper(context.applicationContext, project.id)

        val initVars = project.variables.associate { it.name to it.initialValue }
        val startId = initialScreenId ?: project.startScreenId

        _state.value = RuntimeState(
            activeScreenId = startId,
            variables = initVars,
            lists = emptyMap(),
            viewOverrides = emptyMap(),
            logs = emptyList(),
            isRunning = true
        )

        log(LogLevel.INFO, "راه‌اندازی موتور اجرای زنده برای «${project.name}»")

        runtimeJob = scope.launch {
            triggerEvent(startId, "evt_app_start")
            triggerEvent(startId, "evt_screen_open")
        }
    }

    fun stop() {
        runtimeJob?.cancel()
        runtimeJob = null
        _state.update { it.copy(isRunning = false, activeBlockId = null, activeFlowNodeId = null) }
    }

    fun dismissToast() {
        _state.update { it.copy(toastMessage = null) }
    }

    fun dismissDialog() {
        _state.update { it.copy(dialogState = null) }
    }

    fun updateInputValue(viewId: String, value: String, screenId: String, scope: CoroutineScope) {
        _state.update { st ->
            val prev = st.viewOverrides[viewId] ?: RuntimeViewOverrides()
            st.copy(viewOverrides = st.viewOverrides + (viewId to prev.copy(text = value)))
        }
        scope.launch {
            triggerEvent(screenId, "evt_value_change", viewId)
        }
    }

    fun updateToggleValue(viewId: String, checked: Boolean, screenId: String, scope: CoroutineScope) {
        _state.update { st ->
            val prev = st.viewOverrides[viewId] ?: RuntimeViewOverrides()
            st.copy(viewOverrides = st.viewOverrides + (viewId to prev.copy(checked = checked)))
        }
        scope.launch {
            triggerEvent(screenId, "evt_value_change", viewId)
        }
    }

    fun updateProgressValue(viewId: String, progress: Int, screenId: String, scope: CoroutineScope) {
        _state.update { st ->
            val prev = st.viewOverrides[viewId] ?: RuntimeViewOverrides()
            st.copy(viewOverrides = st.viewOverrides + (viewId to prev.copy(progress = progress)))
        }
        scope.launch {
            triggerEvent(screenId, "evt_value_change", viewId)
        }
    }

    fun onComponentClicked(screenId: String, viewId: String, scope: CoroutineScope) {
        log(LogLevel.EXEC, "رویداد کلیک: $viewId")
        scope.launch {
            triggerEvent(screenId, "evt_click", viewId)
        }
    }

    fun onComponentLongTouched(screenId: String, viewId: String, scope: CoroutineScope) {
        log(LogLevel.EXEC, "رویداد لمس طولانی: $viewId")
        scope.launch {
            triggerEvent(screenId, "evt_touch", viewId)
        }
    }

    fun navigateToScreen(screenId: String, scope: CoroutineScope) {
        val currentId = _state.value.activeScreenId
        scope.launch {
            if (currentId.isNotEmpty()) {
                triggerEvent(currentId, "evt_screen_close")
            }
            _state.update { it.copy(activeScreenId = screenId) }
            triggerEvent(screenId, "evt_screen_open")
        }
    }

    suspend fun triggerEvent(screenId: String, eventTypeId: String, targetViewId: String? = null) {
        val project = currentProject ?: return
        val screen = project.screens.firstOrNull { it.id == screenId } ?: return
        val blocks = screen.logicProgram.blocks
        val blockMap = blocks.associateBy { it.id }

        val matchingRoots = blocks.filter { b ->
            b.typeId == eventTypeId &&
                (targetViewId == null || b.inputs["viewId"].isNullOrBlank() || b.inputs["viewId"] == targetViewId)
        }

        for (root in matchingRoots) {
            try {
                executeChain(root.nextBlockId, blockMap, screen, depth = 0)
            } catch (_: BreakLoopException) {
                log(LogLevel.WARN, "توقف حلقه در خارج از بدنه حلقه", root.id)
            } catch (_: ReturnFunctionException) {
                // ignore top-level return
            } catch (e: Exception) {
                log(LogLevel.ERROR, "خطای اجرا: ${e.message ?: e.javaClass.simpleName}", root.id)
            }
        }
        _state.update { it.copy(activeBlockId = null, activeFlowNodeId = null) }
    }

    private suspend fun executeChain(
        startBlockId: String?,
        blockMap: Map<String, LogicBlock>,
        screen: AppScreen,
        depth: Int
    ) {
        if (depth > 24) error("حداکثر عمق بازگشت مجاز (۲۴) رد شد")
        var currentId = startBlockId
        var steps = 0
        while (currentId != null && steps < 2000) {
            currentCoroutineContext().ensureActive()
            val block = blockMap[currentId] ?: break
            steps++

            _state.update {
                it.copy(activeBlockId = block.id, activeFlowNodeId = block.customFlowNodeId)
            }

            when (block.typeId) {
                "ctrl_end" -> return
                "ctrl_break" -> throw BreakLoopException()
                "ctrl_delay" -> {
                    val ms = resolveString(block.inputs["ms"] ?: "500").toLongOrNull()?.coerceIn(10L, 10000L) ?: 500L
                    delay(ms)
                }
                "ctrl_if", "ctrl_else_if" -> {
                    val cond = evaluateCondition(
                        block.inputs["left"].orEmpty(),
                        block.inputs["op"] ?: "==",
                        block.inputs["right"].orEmpty()
                    )
                    if (cond) {
                        executeChain(block.branchYesBlockId, blockMap, screen, depth + 1)
                    } else {
                        executeChain(block.branchNoBlockId, blockMap, screen, depth + 1)
                    }
                }
                "ctrl_repeat" -> {
                    val count = resolveString(block.inputs["count"] ?: "1").toDoubleOrNull()?.toInt()?.coerceIn(0, 1000) ?: 1
                    for (i in 0 until count) {
                        try {
                            executeChain(block.branchYesBlockId, blockMap, screen, depth + 1)
                        } catch (_: BreakLoopException) {
                            break
                        }
                    }
                }
                "ctrl_while" -> {
                    var iter = 0
                    while (iter < 1000 && evaluateCondition(
                            block.inputs["left"].orEmpty(),
                            block.inputs["op"] ?: "<",
                            block.inputs["right"].orEmpty()
                        )
                    ) {
                        iter++
                        try {
                            executeChain(block.branchYesBlockId, blockMap, screen, depth + 1)
                        } catch (_: BreakLoopException) {
                            break
                        }
                    }
                }
                "ctrl_for_each" -> {
                    val listName = block.inputs["listVar"].orEmpty()
                    val itemVar = block.inputs["itemVar"] ?: "item"
                    val list = _state.value.lists[listName] ?: emptyList()
                    for (item in list) {
                        setVar(itemVar, item)
                        try {
                            executeChain(block.branchYesBlockId, blockMap, screen, depth + 1)
                        } catch (_: BreakLoopException) {
                            break
                        }
                    }
                }
                "ctrl_parallel" -> {
                    coroutineScope {
                        val j1 = async { executeChain(block.branchYesBlockId, blockMap, screen, depth + 1) }
                        val j2 = async { executeChain(block.branchNoBlockId, blockMap, screen, depth + 1) }
                        j1.await()
                        j2.await()
                    }
                }
                "var_declare", "var_set" -> {
                    val name = block.inputs["name"].orEmpty()
                    val value = resolveString(block.inputs["value"].orEmpty())
                    if (name.isNotBlank()) setVar(name, value)
                }
                "var_change" -> {
                    val name = block.inputs["name"].orEmpty()
                    val delta = resolveString(block.inputs["delta"] ?: "1").toDoubleOrNull() ?: 1.0
                    val prev = _state.value.variables[name]?.toDoubleOrNull() ?: 0.0
                    setVar(name, formatNumber(prev + delta))
                }
                "var_get" -> {
                    val src = block.inputs["source"].orEmpty()
                    val dest = block.inputs["dest"].orEmpty()
                    if (dest.isNotBlank()) setVar(dest, _state.value.variables[src].orEmpty())
                }
                "var_list_add" -> {
                    val listVar = block.inputs["listVar"].orEmpty()
                    val item = resolveString(block.inputs["item"].orEmpty())
                    _state.update { st ->
                        val curr = st.lists[listVar].orEmpty()
                        st.copy(lists = st.lists + (listVar to (curr + item)))
                    }
                }
                "var_list_get" -> {
                    val listVar = block.inputs["listVar"].orEmpty()
                    val idx = resolveString(block.inputs["index"] ?: "0").toIntOrNull() ?: 0
                    val dest = block.inputs["dest"].orEmpty()
                    val valItem = _state.value.lists[listVar]?.getOrNull(idx).orEmpty()
                    if (dest.isNotBlank()) setVar(dest, valItem)
                }
                "op_math" -> {
                    val a = resolveString(block.inputs["a"] ?: "0").toDoubleOrNull() ?: 0.0
                    val b = resolveString(block.inputs["b"] ?: "0").toDoubleOrNull() ?: 0.0
                    val op = block.inputs["op"] ?: "+"
                    val dest = block.inputs["dest"] ?: "result"
                    val res = when (op.trim()) {
                        "+" -> a + b
                        "-" -> a - b
                        "*" -> a * b
                        "/" -> if (b != 0.0) a / b else 0.0
                        "%" -> if (b != 0.0) a % b else 0.0
                        "pow" -> a.pow(b)
                        "sqrt" -> sqrt(a.coerceAtLeast(0.0))
                        "random" -> Random.nextInt(a.toInt().coerceAtMost(b.toInt()), b.toInt().coerceAtLeast(a.toInt()) + 1).toDouble()
                        else -> a + b
                    }
                    setVar(dest, formatNumber(res))
                }
                "op_compare" -> {
                    val res = evaluateCondition(
                        block.inputs["a"].orEmpty(),
                        block.inputs["op"] ?: "==",
                        block.inputs["b"].orEmpty()
                    )
                    val dest = block.inputs["dest"] ?: "isMatch"
                    setVar(dest, res.toString())
                }
                "op_logic" -> {
                    val a = resolveString(block.inputs["a"] ?: "false").toBooleanStrictOrNull() ?: false
                    val b = resolveString(block.inputs["b"] ?: "false").toBooleanStrictOrNull() ?: false
                    val op = block.inputs["op"]?.uppercase() ?: "AND"
                    val dest = block.inputs["dest"] ?: "logicResult"
                    val res = when (op) {
                        "AND" -> a && b
                        "OR" -> a || b
                        "NOT" -> !a
                        else -> a && b
                    }
                    setVar(dest, res.toString())
                }
                "op_string" -> {
                    val mode = block.inputs["mode"] ?: "concat"
                    val t1 = resolveString(block.inputs["text1"].orEmpty())
                    val t2 = resolveString(block.inputs["text2"].orEmpty())
                    val dest = block.inputs["dest"] ?: "fullText"
                    val res = when (mode.lowercase()) {
                        "concat" -> t1 + t2
                        "length" -> t1.length.toString()
                        "upper" -> t1.uppercase()
                        "lower" -> t1.lowercase()
                        "contains" -> t1.contains(t2, ignoreCase = true).toString()
                        "replace" -> t1.replace(t2, "")
                        else -> t1 + t2
                    }
                    setVar(dest, res)
                }
                "op_cast" -> {
                    val v = resolveString(block.inputs["value"].orEmpty())
                    val toType = block.inputs["toType"] ?: "string"
                    val dest = block.inputs["dest"] ?: "converted"
                    val res = when (toType.lowercase()) {
                        "number" -> formatNumber(v.toDoubleOrNull() ?: 0.0)
                        "boolean" -> (v.equals("true", true) || v == "1").toString()
                        else -> v
                    }
                    setVar(dest, res)
                }
                "ui_set_text" -> {
                    val viewId = block.inputs["viewId"].orEmpty()
                    val text = resolveString(block.inputs["text"].orEmpty())
                    updateOverride(viewId) { it.copy(text = text) }
                }
                "ui_get_input" -> {
                    val viewId = block.inputs["viewId"].orEmpty()
                    val dest = block.inputs["dest"].orEmpty()
                    val compDefault = screen.components.firstOrNull { it.viewId == viewId }?.text.orEmpty()
                    val currentVal = _state.value.viewOverrides[viewId]?.text ?: compDefault
                    if (dest.isNotBlank()) setVar(dest, currentVal)
                }
                "ui_toast" -> {
                    val msg = resolveString(block.inputs["message"].orEmpty())
                    _state.update { it.copy(toastMessage = msg) }
                    log(LogLevel.INFO, "پیام Toast: $msg", block.id)
                }
                "ui_dialog" -> {
                    val title = resolveString(block.inputs["title"].orEmpty())
                    val msg = resolveString(block.inputs["message"].orEmpty())
                    _state.update { it.copy(dialogState = RuntimeDialogState(title, msg)) }
                }
                "ui_open_screen" -> {
                    val targetName = block.inputs["screenName"].orEmpty()
                    val extraKey = block.inputs["extraKey"].orEmpty()
                    val extraVal = resolveString(block.inputs["extraValue"].orEmpty())
                    if (extraKey.isNotBlank()) {
                        setVar("param_$extraKey", extraVal)
                    }
                    val targetScreen = currentProject?.screens?.firstOrNull {
                        it.name.equals(targetName, ignoreCase = true) || it.id == targetName
                    }
                    if (targetScreen != null) {
                        triggerEvent(screen.id, "evt_screen_close")
                        _state.update { it.copy(activeScreenId = targetScreen.id) }
                        triggerEvent(targetScreen.id, "evt_screen_open")
                        return
                    } else {
                        log(LogLevel.WARN, "صفحه «$targetName» یافت نشد", block.id)
                    }
                }
                "ui_set_color" -> {
                    val viewId = block.inputs["viewId"].orEmpty()
                    val colorHex = resolveString(block.inputs["colorHex"] ?: "#6366F1")
                    val target = block.inputs["target"] ?: "bg"
                    updateOverride(viewId) {
                        if (target.equals("text", true)) it.copy(textColorHex = colorHex)
                        else it.copy(bgColorHex = colorHex)
                    }
                }
                "ui_set_size" -> {
                    val viewId = block.inputs["viewId"].orEmpty()
                    val prop = block.inputs["property"] ?: "progress"
                    val value = resolveString(block.inputs["value"] ?: "50")
                    updateOverride(viewId) {
                        when (prop.lowercase()) {
                            "textsize" -> it.copy(textSizeSp = value.toFloatOrNull() ?: 16f)
                            "progress" -> it.copy(progress = value.toIntOrNull()?.coerceIn(0, 100) ?: 50)
                            "visible" -> it.copy(visible = value.equals("true", true))
                            else -> it
                        }
                    }
                }
                "ui_show_image" -> {
                    val viewId = block.inputs["viewId"].orEmpty()
                    val url = resolveString(block.inputs["url"].orEmpty())
                    updateOverride(viewId) { it.copy(imageUrl = url) }
                }
                "net_http_get" -> {
                    val url = resolveString(block.inputs["url"].orEmpty())
                    val responseVar = block.inputs["responseVar"] ?: "apiResponse"
                    val timeout = block.inputs["timeoutSec"]?.toLongOrNull()?.coerceIn(2L, 30L) ?: 10L
                    val success = executeHttpGet(url, responseVar, timeout, block.id)
                    if (success) {
                        triggerEvent(screen.id, "evt_api_response")
                        executeChain(block.branchYesBlockId, blockMap, screen, depth + 1)
                    } else {
                        executeChain(block.branchNoBlockId, blockMap, screen, depth + 1)
                    }
                }
                "net_http_post" -> {
                    val url = resolveString(block.inputs["url"].orEmpty())
                    val body = resolveString(block.inputs["bodyJson"] ?: "{}")
                    val responseVar = block.inputs["responseVar"] ?: "postResponse"
                    val success = executeHttpPost(url, body, responseVar, block.id)
                    if (success) {
                        triggerEvent(screen.id, "evt_api_response")
                        executeChain(block.branchYesBlockId, blockMap, screen, depth + 1)
                    } else {
                        executeChain(block.branchNoBlockId, blockMap, screen, depth + 1)
                    }
                }
                "net_parse_json" -> {
                    val rawJson = resolveString(block.inputs["jsonVar"].orEmpty())
                    val key = block.inputs["key"].orEmpty()
                    val dest = block.inputs["dest"] ?: "parsed"
                    val value = runCatching {
                        val obj = JSONObject(rawJson)
                        obj.opt(key)?.toString() ?: ""
                    }.getOrDefault("")
                    setVar(dest, value)
                }
                "db_save" -> {
                    val key = resolveString(block.inputs["table"].orEmpty())
                    val valStr = resolveString(block.inputs["value"].orEmpty())
                    withContext(Dispatchers.IO) { dbHelper?.putValue(key, valStr) }
                    log(LogLevel.INFO, "SQLite ذخیره شد: $key = $valStr", block.id)
                }
                "db_load" -> {
                    val key = resolveString(block.inputs["table"].orEmpty())
                    val dest = block.inputs["dest"] ?: "loadedData"
                    val loaded = withContext(Dispatchers.IO) { dbHelper?.getValue(key).orEmpty() }
                    setVar(dest, loaded)
                }
                "db_delete" -> {
                    val key = resolveString(block.inputs["table"].orEmpty())
                    withContext(Dispatchers.IO) { dbHelper?.deleteValue(key) }
                    log(LogLevel.INFO, "SQLite حذف شد: $key", block.id)
                }
                "db_sqlite_query" -> {
                    val sql = resolveString(block.inputs["sql"].orEmpty())
                    val dest = block.inputs["dest"] ?: "queryResult"
                    val out = withContext(Dispatchers.IO) {
                        runCatching { dbHelper?.runQuery(sql).orEmpty() }.getOrElse { "SQL Error: ${it.message}" }
                    }
                    setVar(dest, out)
                }
                "dev_vibrate" -> {
                    val ms = resolveString(block.inputs["ms"] ?: "100").toLongOrNull()?.coerceIn(20L, 2000L) ?: 100L
                    performVibrate(ms)
                }
                "dev_notify" -> {
                    val title = resolveString(block.inputs["title"].orEmpty())
                    val body = resolveString(block.inputs["body"].orEmpty())
                    showLocalNotification(title, body, block.id)
                }
                "dev_share" -> {
                    val text = resolveString(block.inputs["text"].orEmpty())
                    shareTextIntent(text)
                }
                "dev_clipboard" -> {
                    val text = resolveString(block.inputs["text"].orEmpty())
                    copyToClipboard(text)
                    log(LogLevel.INFO, "در کلیپ‌بورد کپی شد", block.id)
                }
                "dev_location" -> {
                    val dest = block.inputs["dest"] ?: "locationText"
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        android.Manifest.permission.ACCESS_COARSE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED
                    setVar(dest, if (granted) "مجوز موقعیت مکانی فعال است" else "نیازمند مجوز موقعیت مکانی")
                }
                "dev_sensor" -> {
                    val dest = block.inputs["dest"] ?: "sensorData"
                    val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
                    val accel = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
                    val info = accel?.let { "${it.name} (${it.vendor})" } ?: "حسگر شتاب‌سنج در شبیه‌ساز در دسترس نیست"
                    setVar(dest, info)
                }
                "fn_call" -> {
                    val fnName = block.inputs["name"].orEmpty()
                    val dest = block.inputs["dest"].orEmpty()
                    val fnDefBlock = blockMap.values.firstOrNull {
                        it.typeId == "fn_define" && it.inputs["name"] == fnName
                    }
                    if (fnDefBlock != null) {
                        val paramNames = fnDefBlock.inputs["params"].orEmpty().split(",").map { it.trim() }.filter { it.isNotEmpty() }
                        val argValues = resolveString(block.inputs["args"].orEmpty()).split(",").map { it.trim() }
                        paramNames.forEachIndexed { idx, pName ->
                            setVar(pName, argValues.getOrNull(idx).orEmpty())
                        }
                        var retVal = ""
                        try {
                            executeChain(fnDefBlock.nextBlockId, blockMap, screen, depth + 1)
                        } catch (ret: ReturnFunctionException) {
                            retVal = ret.returnValue
                        }
                        if (dest.isNotBlank()) setVar(dest, retVal)
                    } else {
                        log(LogLevel.WARN, "تابع «$fnName» تعریف نشده است", block.id)
                    }
                }
                "fn_return" -> {
                    val value = resolveString(block.inputs["value"].orEmpty())
                    throw ReturnFunctionException(value)
                }
                "err_try_catch" -> {
                    val errVar = block.inputs["errorVar"] ?: "lastError"
                    try {
                        executeChain(block.branchYesBlockId, blockMap, screen, depth + 1)
                    } catch (e: Exception) {
                        if (e is CancellationException || e is BreakLoopException || e is ReturnFunctionException) throw e
                        setVar(errVar, e.message ?: "خطای ناشناخته")
                        log(LogLevel.WARN, "خطا مهار شد (Catch): ${e.message}", block.id)
                        executeChain(block.branchNoBlockId, blockMap, screen, depth + 1)
                    }
                }
                "err_throw" -> {
                    val msg = resolveString(block.inputs["message"] ?: "خطای کاربری")
                    throw IllegalStateException(msg)
                }
                "err_log" -> {
                    val lvl = when (block.inputs["level"]?.uppercase()) {
                        "WARN" -> LogLevel.WARN
                        "ERROR" -> LogLevel.ERROR
                        else -> LogLevel.INFO
                    }
                    val msg = resolveString(block.inputs["message"].orEmpty())
                    log(lvl, msg, block.id)
                }
            }

            currentId = block.nextBlockId
        }
    }

    private suspend fun executeHttpGet(url: String, responseVar: String, timeoutSec: Long, blockId: String): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                val client = httpClient.newBuilder().callTimeout(timeoutSec, TimeUnit.SECONDS).build()
                val req = Request.Builder().url(url).get().build()
                client.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    setVar(responseVar, body)
                    log(LogLevel.INFO, "HTTP GET (${resp.code}): ${body.take(80)}", blockId)
                    resp.isSuccessful
                }
            } catch (e: Exception) {
                setVar("lastError", e.message ?: "Network error")
                log(LogLevel.ERROR, "خطای شبکه GET: ${e.message}", blockId)
                false
            }
        }
    }

    private suspend fun executeHttpPost(url: String, jsonBody: String, responseVar: String, blockId: String): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                val body = jsonBody.toRequestBody("application/json; charset=utf-8".toMediaType())
                val req = Request.Builder().url(url).post(body).build()
                httpClient.newCall(req).execute().use { resp ->
                    val respText = resp.body?.string().orEmpty()
                    setVar(responseVar, respText)
                    log(LogLevel.INFO, "HTTP POST (${resp.code}): ${respText.take(80)}", blockId)
                    resp.isSuccessful
                }
            } catch (e: Exception) {
                setVar("lastError", e.message ?: "Network error")
                log(LogLevel.ERROR, "خطای شبکه POST: ${e.message}", blockId)
                false
            }
        }
    }

    private fun performVibrate(ms: Long) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                val v = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    v.vibrate(ms)
                }
            }
            log(LogLevel.INFO, "لرزش دستگاه: ${ms}ms")
        }
    }

    private fun copyToClipboard(text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("GerehSaz", text))
    }

    private fun shareTextIntent(text: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "اشتراک‌گذاری").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    private fun showLocalNotification(title: String, body: String, blockId: String) {
        runCatching {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channelId = "gerehsaz_runtime_alerts"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                nm.createNotificationChannel(
                    NotificationChannel(channelId, "اعلان‌های پیش‌نمایش", NotificationManager.IMPORTANCE_DEFAULT)
                )
            }
            val notif = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setAutoCancel(true)
                .build()
            nm.notify(System.currentTimeMillis().toInt(), notif)
            log(LogLevel.INFO, "اعلان ارسال شد: $title", blockId)
        }.onFailure {
            log(LogLevel.WARN, "ارسال اعلان نیازمند مجوز POST_NOTIFICATIONS است", blockId)
        }
    }

    private fun resolveString(template: String): String {
        val vars = _state.value.variables
        return Regex("""\$([a-zA-Z_][a-zA-Z0-9_]*)""").replace(template) { m ->
            val key = m.groupValues[1]
            vars[key] ?: "0"
        }
    }

    private fun evaluateCondition(leftRaw: String, op: String, rightRaw: String): Boolean {
        val l = resolveString(leftRaw)
        val r = resolveString(rightRaw)
        val ld = l.toDoubleOrNull()
        val rd = r.toDoubleOrNull()
        return when (op.trim().lowercase()) {
            "==" -> if (ld != null && rd != null) ld == rd else l == r
            "!=" -> if (ld != null && rd != null) ld != rd else l != r
            ">" -> (ld ?: 0.0) > (rd ?: 0.0)
            "<" -> (ld ?: 0.0) < (rd ?: 0.0)
            ">=" -> (ld ?: 0.0) >= (rd ?: 0.0)
            "<=" -> (ld ?: 0.0) <= (rd ?: 0.0)
            "contains" -> l.contains(r, ignoreCase = true)
            else -> l == r
        }
    }

    private fun setVar(name: String, value: String) {
        _state.update { it.copy(variables = it.variables + (name to value)) }
    }

    private fun updateOverride(viewId: String, transform: (RuntimeViewOverrides) -> RuntimeViewOverrides) {
        if (viewId.isBlank()) return
        _state.update { st ->
            val curr = st.viewOverrides[viewId] ?: RuntimeViewOverrides()
            st.copy(viewOverrides = st.viewOverrides + (viewId to transform(curr)))
        }
    }

    private fun formatNumber(d: Double): String =
        if (d % 1.0 == 0.0) d.toLong().toString() else String.format(Locale.US, "%.2f", d)

    private fun log(level: LogLevel, msg: String, blockId: String? = null) {
        val entry = ExecutionLogEntry(
            timeText = timeFmt.format(Date()),
            level = level,
            message = msg,
            sourceBlockId = blockId
        )
        _state.update { it.copy(logs = (it.logs + entry).takeLast(120)) }
    }
}
