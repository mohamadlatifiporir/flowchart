package com.example.model

import java.util.UUID

enum class AppLanguage(val code: String, val label: String) {
    FA("fa", "فارسی (RTL)"),
    EN("en", "English (LTR)")
}

enum class ThemeMode(val key: String, val labelFa: String, val labelEn: String) {
    DARK("dark", "تیره استودیو", "Studio Dark"),
    LIGHT("light", "روشن کلاسیک", "Classic Light"),
    SYSTEM("system", "هماهنگ با سیستم", "System Default")
}

data class IdeSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accentKey: String = "indigo",
    val language: AppLanguage = AppLanguage.FA,
    val showGrid: Boolean = true,
    val autoSave: Boolean = true,
    val snapToGrid: Boolean = true,
    val remoteBuildServerUrl: String = "",
    val githubRepository: String = "mohamadlatifiporir/flowchart",
    val githubPersonalAccessToken: String = "",
    val canvasScaleDefault: Float = 1.0f
)

enum class ComponentType(
    val xmlTag: String,
    val labelFa: String,
    val labelEn: String,
    val isContainer: Boolean = false,
    val defaultText: String = "",
    val defaultWidthMode: SizeMode = SizeMode.MATCH_PARENT,
    val defaultHeightMode: SizeMode = SizeMode.WRAP_CONTENT
) {
    TEXT_VIEW("TextView", "متن (TextView)", "TextView", false, "متن نمونه", SizeMode.WRAP_CONTENT, SizeMode.WRAP_CONTENT),
    BUTTON("Button", "دکمه (Button)", "Button", false, "کلیک کنید", SizeMode.MATCH_PARENT, SizeMode.WRAP_CONTENT),
    IMAGE_VIEW("ImageView", "تصویر (ImageView)", "ImageView", false, "", SizeMode.FIXED, SizeMode.FIXED),
    EDIT_TEXT("EditText", "ورودی متن (EditText)", "EditText", false, "", SizeMode.MATCH_PARENT, SizeMode.WRAP_CONTENT),
    CHECK_BOX("CheckBox", "چک‌باکس (CheckBox)", "CheckBox", false, "تایید قوانین", SizeMode.WRAP_CONTENT, SizeMode.WRAP_CONTENT),
    RADIO_BUTTON("RadioButton", "دکمه رادیویی", "RadioButton", false, "گزینه اول", SizeMode.WRAP_CONTENT, SizeMode.WRAP_CONTENT),
    SWITCH("SwitchMaterial", "کلید (Switch)", "Switch", false, "فعال‌سازی", SizeMode.MATCH_PARENT, SizeMode.WRAP_CONTENT),
    SLIDER("SeekBar", "اسلایدر (Slider)", "Slider", false, "", SizeMode.MATCH_PARENT, SizeMode.WRAP_CONTENT),
    PROGRESS_BAR("ProgressBar", "نوار پیشرفت", "ProgressBar", false, "", SizeMode.MATCH_PARENT, SizeMode.WRAP_CONTENT),
    RECYCLER_VIEW("RecyclerView", "لیست پویا (RecyclerView)", "RecyclerView", true, "آیتم ۱,آیتم ۲,آیتم ۳", SizeMode.MATCH_PARENT, SizeMode.FIXED),
    CARD_VIEW("MaterialCardView", "کارت (CardView)", "CardView", true, "عنوان کارت", SizeMode.MATCH_PARENT, SizeMode.WRAP_CONTENT),
    LINEAR_LAYOUT("LinearLayout", "چیدمان خطی (LinearLayout)", "LinearLayout", true, "", SizeMode.MATCH_PARENT, SizeMode.WRAP_CONTENT),
    CONSTRAINT_LAYOUT("ConstraintLayout", "چیدمان قیدی (ConstraintLayout)", "ConstraintLayout", true, "", SizeMode.MATCH_PARENT, SizeMode.FIXED),
    SCROLL_VIEW("ScrollView", "اسکرول (ScrollView)", "ScrollView", true, "", SizeMode.MATCH_PARENT, SizeMode.FIXED),
    WEB_VIEW("WebView", "نمایشگر وب (WebView)", "WebView", false, "https://developer.android.com", SizeMode.MATCH_PARENT, SizeMode.FIXED),
    TOOLBAR("MaterialToolbar", "نوار بالا (Toolbar)", "Toolbar", false, "صفحه اصلی", SizeMode.MATCH_PARENT, SizeMode.WRAP_CONTENT),
    BOTTOM_NAV("BottomNavigationView", "ناوبری پایین", "BottomNavigation", false, "خانه,جستجو,تنظیمات", SizeMode.MATCH_PARENT, SizeMode.WRAP_CONTENT),
    DRAWER_NAV("NavigationView", "منوی کشویی (Drawer)", "DrawerNavigation", false, "صفحه اصلی,پروفایل,درباره ما", SizeMode.MATCH_PARENT, SizeMode.WRAP_CONTENT),
    DIALOG("AlertDialog", "پنجره گفتگو (Dialog)", "Dialog", false, "پیام سیستم", SizeMode.WRAP_CONTENT, SizeMode.WRAP_CONTENT),
    SNACKBAR("Snackbar", "اسنک‌بار (Snackbar)", "Snackbar", false, "عملیات انجام شد", SizeMode.MATCH_PARENT, SizeMode.WRAP_CONTENT)
}

enum class SizeMode(val labelFa: String, val xmlValue: String) {
    MATCH_PARENT("پر کردن عرض/ارتفاع", "match_parent"),
    WRAP_CONTENT("متناسب با محتوا", "wrap_content"),
    FIXED("اندازه ثابت (dp)", "dp")
}

enum class TextAlignMode(val labelFa: String) {
    START("ابتدا (راست در فارسی)"),
    CENTER("وسط"),
    END("انتها")
}

data class UiComponent(
    val id: String = "comp_${UUID.randomUUID().toString().take(8)}",
    val type: ComponentType,
    val viewId: String,
    val text: String = type.defaultText,
    val hint: String = "اینجا بنویسید...",
    val textSizeSp: Float = 15f,
    val textColorHex: String = "#0F172A",
    val bgColorHex: String = when (type) {
        ComponentType.BUTTON -> "#6366F1"
        ComponentType.CARD_VIEW -> "#FFFFFF"
        ComponentType.TOOLBAR -> "#4F46E5"
        ComponentType.BOTTOM_NAV -> "#F8FAFC"
        ComponentType.SNACKBAR -> "#1E293B"
        else -> "#00000000"
    },
    val widthMode: SizeMode = type.defaultWidthMode,
    val heightMode: SizeMode = type.defaultHeightMode,
    val widthDp: Int = 140,
    val heightDp: Int = if (type == ComponentType.RECYCLER_VIEW || type == ComponentType.WEB_VIEW || type == ComponentType.CONSTRAINT_LAYOUT) 180 else 48,
    val paddingDp: Int = 10,
    val marginDp: Int = 6,
    val cornerRadiusDp: Int = if (type == ComponentType.BUTTON || type == ComponentType.CARD_VIEW) 12 else 6,
    val elevationDp: Int = if (type == ComponentType.CARD_VIEW || type == ComponentType.TOOLBAR) 4 else 0,
    val checked: Boolean = false,
    val progress: Int = 55,
    val imageUrl: String = "",
    val itemsCsv: String = type.defaultText,
    val fontFamily: String = "Vazirmatn",
    val alignment: TextAlignMode = TextAlignMode.START,
    val visible: Boolean = true,
    val xOffsetDp: Float = 0f,
    val yOffsetDp: Float = 0f,
    val orientationHorizontal: Boolean = false,
    val childrenIds: List<String> = emptyList()
)

enum class BlockCategory(
    val id: String,
    val labelFa: String,
    val labelEn: String,
    val colorHex: Long
) {
    CONTROL("control", "کنترل جریان", "Control Flow", 0xFFF59E0B),
    VARIABLES("variables", "متغیرها", "Variables", 0xFFEF4444),
    OPERATIONS("operations", "عملیات و ریاضی", "Operations", 0xFF10B981),
    EVENTS("events", "رویدادها", "Events", 0xFFF97316),
    UI("ui", "رابط کاربری", "UI Actions", 0xFF6366F1),
    NETWORK("network", "شبکه و اینترنت", "Network & HTTP", 0xFF06B6D4),
    DATABASE("database", "پایگاه داده", "Database", 0xFF8B5CF6),
    DEVICE("device", "ابزارهای گوشی", "Device Tools", 0xFFEC4899),
    FUNCTIONS("functions", "توابع", "Functions", 0xFF3B82F6),
    ERROR_HANDLING("error", "مدیریت خطا", "Error Handling", 0xFFE11D48)
}

enum class SocketType(val labelFa: String) {
    STATEMENT("دستور اجرایی"),
    EVENT_HAT("شروع رویداد"),
    ANY("همه مقادیر"),
    STRING("رشته"),
    NUMBER("عدد"),
    BOOLEAN("منطقی (درست/نادرست)"),
    LIST("لیست/آرایه")
}

data class BlockParamDef(
    val key: String,
    val labelFa: String,
    val labelEn: String,
    val acceptedType: SocketType = SocketType.ANY,
    val defaultValue: String = ""
)

data class BlockDefinition(
    val typeId: String,
    val category: BlockCategory,
    val titleFa: String,
    val titleEn: String,
    val descriptionFa: String,
    val socketType: SocketType = SocketType.STATEMENT,
    val hasBranchYes: Boolean = false,
    val hasBranchNo: Boolean = false,
    val isLoop: Boolean = false,
    val params: List<BlockParamDef> = emptyList(),
    val requiredPermission: String? = null
)

data class LogicBlock(
    val id: String = "blk_${UUID.randomUUID().toString().take(8)}",
    val typeId: String,
    val category: BlockCategory,
    val x: Float = 80f,
    val y: Float = 80f,
    val inputs: Map<String, String> = emptyMap(),
    val targetComponentId: String = "",
    val nextBlockId: String? = null,
    val branchYesBlockId: String? = null,
    val branchNoBlockId: String? = null,
    val groupId: String? = null,
    val isCollapsed: Boolean = false,
    val customFlowNodeId: String? = null
)

enum class FlowNodeType(
    val labelFa: String,
    val labelEn: String,
    val defaultColorHex: String
) {
    START("شروع", "Start", "#22C55E"),
    END("پایان", "End", "#EF4444"),
    PROCESS("پردازش", "Process", "#6366F1"),
    DECISION("تصمیم / شرط", "Decision", "#F59E0B"),
    INPUT("ورودی", "Input", "#0EA5E9"),
    OUTPUT("خروجی", "Output", "#8B5CF6"),
    EVENT("رویداد", "Event", "#F97316"),
    FUNCTION("تابع", "Function", "#3B82F6"),
    DATABASE("پایگاه داده", "Database", "#7C3AED"),
    API_REQUEST("درخواست API", "API Request", "#06B6D4"),
    LOOP("حلقه تکرار", "Loop", "#D97706"),
    DELAY("تأخیر زمانی", "Delay", "#EC4899")
}

enum class FlowBranchType(val labelFa: String, val labelEn: String) {
    NEXT("بعدی", "Next"),
    YES("بله (صحیح)", "Yes"),
    NO("خیر (غلط)", "No"),
    LOOP_BODY("بدنه حلقه", "Loop"),
    CATCH("در صورت خطا", "Catch")
}

data class FlowNode(
    val id: String = "node_${UUID.randomUUID().toString().take(8)}",
    val type: FlowNodeType,
    val title: String,
    val subtitle: String = "",
    val x: Float = 120f,
    val y: Float = 100f,
    val colorHex: String = type.defaultColorHex,
    val linkedBlockId: String? = null,
    val config: Map<String, String> = emptyMap()
)

data class FlowEdge(
    val id: String = "edge_${UUID.randomUUID().toString().take(8)}",
    val fromNodeId: String,
    val toNodeId: String,
    val branchType: FlowBranchType = FlowBranchType.NEXT
)

data class FlowValidationIssue(
    val nodeId: String?,
    val severityError: Boolean,
    val messageFa: String,
    val messageEn: String
)

enum class VarType(val labelFa: String, val kotlinType: String) {
    STRING("متن (String)", "String"),
    NUMBER("عدد (Double)", "Double"),
    BOOLEAN("منطقی (Boolean)", "Boolean"),
    LIST("لیست (MutableList)", "MutableList<String>"),
    MAP("دیکشنری (Map)", "MutableMap<String, String>")
}

data class VariableDef(
    val id: String = "var_${UUID.randomUUID().toString().take(8)}",
    val name: String,
    val type: VarType = VarType.STRING,
    val initialValue: String = "",
    val isConstant: Boolean = false,
    val isGlobal: Boolean = true
)

data class CustomFunctionDef(
    val id: String = "fn_${UUID.randomUUID().toString().take(8)}",
    val name: String,
    val paramsCsv: String = "",
    val returnType: VarType = VarType.STRING,
    val bodyBlockId: String? = null
)

data class LogicProgram(
    val blocks: List<LogicBlock> = emptyList(),
    val flowNodes: List<FlowNode> = emptyList(),
    val flowEdges: List<FlowEdge> = emptyList(),
    val customFunctions: List<CustomFunctionDef> = emptyList()
)

enum class ScreenOrientation(val labelFa: String) {
    PORTRAIT("عمودی (Portrait)"),
    LANDSCAPE("افقی (Landscape)")
}

data class AppScreen(
    val id: String = "scr_${UUID.randomUUID().toString().take(8)}",
    val name: String,
    val title: String,
    val backgroundColorHex: String = "#F8FAFC",
    val isScrollable: Boolean = true,
    val orientation: ScreenOrientation = ScreenOrientation.PORTRAIT,
    val showToolbar: Boolean = true,
    val showBottomNav: Boolean = false,
    val components: List<UiComponent> = emptyList(),
    val logicProgram: LogicProgram = LogicProgram()
)

enum class ResourceKind(val labelFa: String) {
    IMAGE("تصویر"),
    FONT("فونت"),
    DATA("فایل داده")
}

data class ProjectResource(
    val id: String = "res_${UUID.randomUUID().toString().take(8)}",
    val name: String,
    val kind: ResourceKind,
    val uriOrPath: String,
    val sizeBytes: Long = 0L
)

data class CustomBlockDef(
    val id: String = "cblk_${UUID.randomUUID().toString().take(8)}",
    val name: String,
    val category: BlockCategory = BlockCategory.FUNCTIONS,
    val inputsCsv: String = "value",
    val outputType: SocketType = SocketType.STATEMENT,
    val description: String = "",
    val actionTemplate: String = "toast"
)

data class PluginDef(
    val id: String,
    val name: String,
    val version: String,
    val author: String,
    val descriptionFa: String,
    val gradleDependency: String,
    val permissions: List<String> = emptyList(),
    val installed: Boolean = false,
    val compatibleMinSdk: Int = 24
)

data class AndroidBuildConfig(
    val applicationId: String = "com.userapp.gerehsaz",
    val versionCode: Int = 1,
    val versionName: String = "1.0.0",
    val minSdk: Int = 24,
    val targetSdk: Int = 35,
    val releaseMode: Boolean = false,
    val keystoreAlias: String = "gerehsaz_release",
    val keystoreConfigured: Boolean = false,
    val generateAab: Boolean = false,
    val extraPermissions: List<String> = emptyList()
)

enum class BuildStatus(val labelFa: String) {
    SUCCESS("موفق (APK واقعی دریافت شد)"),
    REMOTE_QUEUED("آماده بیلد سرور"),
    FAILED("خطای اعتبارسنجی"),
    CANCELLED("لغو شده")
}

data class BuildRecord(
    val id: String = "bld_${UUID.randomUUID().toString().take(8)}",
    val timestampMs: Long = System.currentTimeMillis(),
    val versionName: String,
    val versionCode: Int,
    val isRelease: Boolean,
    val status: BuildStatus,
    val outputZipPath: String = "",
    val outputApkPath: String = "",
    val durationMs: Long = 0L,
    val summaryMessage: String = ""
)

data class BuilderProject(
    val id: String = "proj_${UUID.randomUUID().toString().take(8)}",
    val name: String,
    val description: String = "",
    val themeColorHex: String = "#6366F1",
    val darkThemeApp: Boolean = false,
    val rtlDefault: Boolean = true,
    val startScreenId: String,
    val screens: List<AppScreen>,
    val variables: List<VariableDef> = emptyList(),
    val customBlocks: List<CustomBlockDef> = emptyList(),
    val installedPluginIds: List<String> = listOf("plugin_okhttp", "plugin_sqlite"),
    val resources: List<ProjectResource> = emptyList(),
    val buildConfig: AndroidBuildConfig = AndroidBuildConfig(),
    val buildHistory: List<BuildRecord> = emptyList(),
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)
