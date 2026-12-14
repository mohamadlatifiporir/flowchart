package com.example.model

object ProjectTemplates {

    enum class TemplateKind(
        val id: String,
        val titleFa: String,
        val titleEn: String,
        val descriptionFa: String
    ) {
        COUNTER("counter", "شمارنده هوشمند و محاسبه", "Smart Counter", "شامل دو صفحه، شرط‌های منطقی، ذخیره محلی و ویبره"),
        NOTES_DB("notes", "دفترچه یادداشت (SQLite)", "Notes & Local DB", "ذخیره و بازیابی یادداشت‌ها با پایگاه داده محلی و کپی"),
        API_CLIENT("api", "دریافت داده زنده از API", "Live API Client", "درخواست واقعی HTTP GET، پارس JSON و مدیریت خطا"),
        BLANK("blank", "پروژه خالی", "Blank App", "یک صفحه تمیز برای شروع طراحی از صفر")
    }

    fun createFromTemplate(kind: TemplateKind, customName: String? = null): BuilderProject {
        return when (kind) {
            TemplateKind.COUNTER -> createSmartCounterProject(customName ?: "شمارنده هوشمند")
            TemplateKind.NOTES_DB -> createNotesProject(customName ?: "یادداشت‌ساز")
            TemplateKind.API_CLIENT -> createApiClientProject(customName ?: "کلاینت API")
            TemplateKind.BLANK -> createBlankProject(customName ?: "پروژه جدید")
        }
    }

    private fun createBlankProject(name: String): BuilderProject {
        val screenId = "scr_main"
        val startNode = FlowNode(
            id = "node_start",
            type = FlowNodeType.START,
            title = "شروع صفحه",
            subtitle = "هنگام باز شدن صفحه",
            x = 120f,
            y = 60f,
            linkedBlockId = "blk_open"
        )
        val openBlock = LogicBlock(
            id = "blk_open",
            typeId = "evt_screen_open",
            category = BlockCategory.EVENTS,
            x = 60f,
            y = 60f,
            customFlowNodeId = "node_start"
        )
        return BuilderProject(
            name = name,
            description = "اپلیکیشن اندرویدی ساخته‌شده با گره‌ساز",
            startScreenId = screenId,
            screens = listOf(
                AppScreen(
                    id = screenId,
                    name = "MainScreen",
                    title = name,
                    components = listOf(
                        UiComponent(
                            id = "c_toolbar",
                            type = ComponentType.TOOLBAR,
                            viewId = "toolbar_main",
                            text = name,
                            textColorHex = "#FFFFFF",
                            bgColorHex = "#6366F1"
                        ),
                        UiComponent(
                            id = "c_title",
                            type = ComponentType.TEXT_VIEW,
                            viewId = "txt_welcome",
                            text = "به اپلیکیشن من خوش آمدید",
                            textSizeSp = 18f,
                            paddingDp = 16
                        )
                    ),
                    logicProgram = LogicProgram(
                        blocks = listOf(openBlock),
                        flowNodes = listOf(startNode),
                        flowEdges = emptyList()
                    )
                )
            ),
            buildConfig = AndroidBuildConfig(applicationId = "com.userapp.blankapp")
        )
    }

    private fun createSmartCounterProject(name: String): BuilderProject {
        val mainId = "scr_main"
        val detailId = "scr_detail"

        // Blocks for MainScreen: On btn_inc click -> change count +1 -> if count >= 5 -> toast & vibrate else update text
        val bClick = LogicBlock(
            id = "blk_evt_inc",
            typeId = "evt_click",
            category = BlockCategory.EVENTS,
            x = 60f,
            y = 40f,
            inputs = mapOf("viewId" to "btn_inc"),
            nextBlockId = "blk_var_inc"
        )
        val bInc = LogicBlock(
            id = "blk_var_inc",
            typeId = "var_change",
            category = BlockCategory.VARIABLES,
            x = 60f,
            y = 140f,
            inputs = mapOf("name" to "count", "delta" to "1"),
            nextBlockId = "blk_ui_txt"
        )
        val bSetText = LogicBlock(
            id = "blk_ui_txt",
            typeId = "ui_set_text",
            category = BlockCategory.UI,
            x = 60f,
            y = 240f,
            inputs = mapOf("viewId" to "txt_counter", "text" to "شمارش فعلی: \$count"),
            nextBlockId = "blk_if_goal"
        )
        val bIf = LogicBlock(
            id = "blk_if_goal",
            typeId = "ctrl_if",
            category = BlockCategory.CONTROL,
            x = 60f,
            y = 350f,
            inputs = mapOf("left" to "\$count", "op" to ">=", "right" to "5"),
            branchYesBlockId = "blk_vibrate",
            branchNoBlockId = "blk_log_step"
        )
        val bVibrate = LogicBlock(
            id = "blk_vibrate",
            typeId = "dev_vibrate",
            category = BlockCategory.DEVICE,
            x = 300f,
            y = 460f,
            inputs = mapOf("ms" to "120"),
            nextBlockId = "blk_toast_goal"
        )
        val bToast = LogicBlock(
            id = "blk_toast_goal",
            typeId = "ui_toast",
            category = BlockCategory.UI,
            x = 300f,
            y = 560f,
            inputs = mapOf("message" to "تبریک! به عدد \$count رسیدید")
        )
        val bLog = LogicBlock(
            id = "blk_log_step",
            typeId = "err_log",
            category = BlockCategory.ERROR_HANDLING,
            x = 60f,
            y = 480f,
            inputs = mapOf("level" to "INFO", "message" to "گام ثبت شد: \$count")
        )

        // Second event: btn_next -> open DetailScreen
        val bOpenEvt = LogicBlock(
            id = "blk_evt_next",
            typeId = "evt_click",
            category = BlockCategory.EVENTS,
            x = 420f,
            y = 40f,
            inputs = mapOf("viewId" to "btn_next"),
            nextBlockId = "blk_open_detail"
        )
        val bOpenScreen = LogicBlock(
            id = "blk_open_detail",
            typeId = "ui_open_screen",
            category = BlockCategory.UI,
            x = 420f,
            y = 140f,
            inputs = mapOf("screenName" to "DetailScreen", "extraKey" to "score", "extraValue" to "\$count")
        )

        val blocks = listOf(bClick, bInc, bSetText, bIf, bVibrate, bToast, bLog, bOpenEvt, bOpenScreen)

        val mainScreen = AppScreen(
            id = mainId,
            name = "MainScreen",
            title = "شمارنده هوشمند",
            components = listOf(
                UiComponent(
                    id = "c_tb",
                    type = ComponentType.TOOLBAR,
                    viewId = "toolbar_main",
                    text = "شمارنده هوشمند",
                    textColorHex = "#FFFFFF",
                    bgColorHex = "#4F46E5"
                ),
                UiComponent(
                    id = "c_card",
                    type = ComponentType.CARD_VIEW,
                    viewId = "card_score",
                    text = "تعداد فعلی را با دکمه زیر افزایش دهید",
                    bgColorHex = "#FFFFFF",
                    paddingDp = 16
                ),
                UiComponent(
                    id = "c_txt",
                    type = ComponentType.TEXT_VIEW,
                    viewId = "txt_counter",
                    text = "شمارش فعلی: 0",
                    textSizeSp = 22f,
                    textColorHex = "#1E1B4B",
                    alignment = TextAlignMode.CENTER,
                    paddingDp = 16
                ),
                UiComponent(
                    id = "c_btn_inc",
                    type = ComponentType.BUTTON,
                    viewId = "btn_inc",
                    text = "افزایش شمارنده (+1)",
                    textColorHex = "#FFFFFF",
                    bgColorHex = "#6366F1"
                ),
                UiComponent(
                    id = "c_btn_next",
                    type = ComponentType.BUTTON,
                    viewId = "btn_next",
                    text = "مشاهده صفحه جزئیات",
                    textColorHex = "#FFFFFF",
                    bgColorHex = "#0891B2"
                )
            ),
            logicProgram = LogicProgram(blocks = blocks)
        )

        val detailOpen = LogicBlock(
            id = "blk_d_open",
            typeId = "evt_screen_open",
            category = BlockCategory.EVENTS,
            x = 60f,
            y = 60f,
            nextBlockId = "blk_d_txt"
        )
        val detailTxt = LogicBlock(
            id = "blk_d_txt",
            typeId = "ui_set_text",
            category = BlockCategory.UI,
            x = 60f,
            y = 170f,
            inputs = mapOf("viewId" to "txt_detail_score", "text" to "امتیاز دریافتی از صفحه قبل: \$param_score")
        )

        val detailScreen = AppScreen(
            id = detailId,
            name = "DetailScreen",
            title = "جزئیات امتیاز",
            components = listOf(
                UiComponent(
                    id = "c_d_tb",
                    type = ComponentType.TOOLBAR,
                    viewId = "toolbar_detail",
                    text = "جزئیات",
                    textColorHex = "#FFFFFF",
                    bgColorHex = "#0891B2"
                ),
                UiComponent(
                    id = "c_d_txt",
                    type = ComponentType.TEXT_VIEW,
                    viewId = "txt_detail_score",
                    text = "امتیاز دریافتی: 0",
                    textSizeSp = 18f,
                    paddingDp = 16
                )
            ),
            logicProgram = LogicProgram(blocks = listOf(detailOpen, detailTxt))
        )

        return BuilderProject(
            name = name,
            description = "نمونه آماده با منطق شرطی، متغیر سراسری، ویبره و ناوبری بین صفحات",
            startScreenId = mainId,
            screens = listOf(mainScreen, detailScreen),
            variables = listOf(
                VariableDef(id = "v_count", name = "count", type = VarType.NUMBER, initialValue = "0", isGlobal = true)
            ),
            buildConfig = AndroidBuildConfig(applicationId = "com.userapp.smartcounter")
        )
    }

    private fun createNotesProject(name: String): BuilderProject {
        val mainId = "scr_notes"
        val bSaveEvt = LogicBlock(
            id = "blk_n_save_evt",
            typeId = "evt_click",
            category = BlockCategory.EVENTS,
            x = 60f,
            y = 40f,
            inputs = mapOf("viewId" to "btn_save_note"),
            nextBlockId = "blk_n_read_inp"
        )
        val bReadInp = LogicBlock(
            id = "blk_n_read_inp",
            typeId = "ui_get_input",
            category = BlockCategory.UI,
            x = 60f,
            y = 140f,
            inputs = mapOf("viewId" to "edt_note", "dest" to "noteText"),
            nextBlockId = "blk_n_db_save"
        )
        val bDbSave = LogicBlock(
            id = "blk_n_db_save",
            typeId = "db_save",
            category = BlockCategory.DATABASE,
            x = 60f,
            y = 240f,
            inputs = mapOf("table" to "my_note", "value" to "\$noteText"),
            nextBlockId = "blk_n_show"
        )
        val bShow = LogicBlock(
            id = "blk_n_show",
            typeId = "ui_set_text",
            category = BlockCategory.UI,
            x = 60f,
            y = 340f,
            inputs = mapOf("viewId" to "txt_saved_note", "text" to "ذخیره شد: \$noteText"),
            nextBlockId = "blk_n_toast"
        )
        val bToast = LogicBlock(
            id = "blk_n_toast",
            typeId = "ui_toast",
            category = BlockCategory.UI,
            x = 60f,
            y = 440f,
            inputs = mapOf("message" to "یادداشت در SQLite ذخیره شد")
        )

        val bLoadEvt = LogicBlock(
            id = "blk_n_load_evt",
            typeId = "evt_screen_open",
            category = BlockCategory.EVENTS,
            x = 380f,
            y = 40f,
            nextBlockId = "blk_n_db_load"
        )
        val bDbLoad = LogicBlock(
            id = "blk_n_db_load",
            typeId = "db_load",
            category = BlockCategory.DATABASE,
            x = 380f,
            y = 140f,
            inputs = mapOf("table" to "my_note", "dest" to "noteText"),
            nextBlockId = "blk_n_show_init"
        )
        val bShowInit = LogicBlock(
            id = "blk_n_show_init",
            typeId = "ui_set_text",
            category = BlockCategory.UI,
            x = 380f,
            y = 240f,
            inputs = mapOf("viewId" to "txt_saved_note", "text" to "آخرین یادداشت: \$noteText")
        )

        return BuilderProject(
            name = name,
            description = "دفترچه یادداشت با ذخیره‌سازی واقعی در پایگاه داده SQLite",
            startScreenId = mainId,
            screens = listOf(
                AppScreen(
                    id = mainId,
                    name = "NotesScreen",
                    title = "یادداشت‌های من",
                    components = listOf(
                        UiComponent(id = "c_tb", type = ComponentType.TOOLBAR, viewId = "toolbar_notes", text = "یادداشت‌ساز SQLite", textColorHex = "#FFFFFF", bgColorHex = "#7C3AED"),
                        UiComponent(id = "c_edt", type = ComponentType.EDIT_TEXT, viewId = "edt_note", text = "", hint = "متن یادداشت خود را بنویسید..."),
                        UiComponent(id = "c_btn", type = ComponentType.BUTTON, viewId = "btn_save_note", text = "ذخیره یادداشت", textColorHex = "#FFFFFF", bgColorHex = "#7C3AED"),
                        UiComponent(id = "c_txt", type = ComponentType.TEXT_VIEW, viewId = "txt_saved_note", text = "هنوز یادداشتی ثبت نشده", textSizeSp = 16f, paddingDp = 14)
                    ),
                    logicProgram = LogicProgram(
                        blocks = listOf(bSaveEvt, bReadInp, bDbSave, bShow, bToast, bLoadEvt, bDbLoad, bShowInit)
                    )
                )
            ),
            variables = listOf(
                VariableDef(id = "v_note", name = "noteText", type = VarType.STRING, initialValue = "", isGlobal = true)
            ),
            buildConfig = AndroidBuildConfig(applicationId = "com.userapp.notesdb")
        )
    }

    private fun createApiClientProject(name: String): BuilderProject {
        val mainId = "scr_api"
        val bClick = LogicBlock(
            id = "blk_api_click",
            typeId = "evt_click",
            category = BlockCategory.EVENTS,
            x = 60f,
            y = 40f,
            inputs = mapOf("viewId" to "btn_fetch"),
            nextBlockId = "blk_api_get"
        )
        val bGet = LogicBlock(
            id = "blk_api_get",
            typeId = "net_http_get",
            category = BlockCategory.NETWORK,
            x = 60f,
            y = 140f,
            inputs = mapOf(
                "url" to "https://jsonplaceholder.typicode.com/todos/1",
                "responseVar" to "apiResponse",
                "timeoutSec" to "10"
            ),
            branchYesBlockId = "blk_api_parse",
            branchNoBlockId = "blk_api_err"
        )
        val bParse = LogicBlock(
            id = "blk_api_parse",
            typeId = "net_parse_json",
            category = BlockCategory.NETWORK,
            x = 280f,
            y = 260f,
            inputs = mapOf("jsonVar" to "\$apiResponse", "key" to "title", "dest" to "parsedTitle"),
            nextBlockId = "blk_api_ui"
        )
        val bUi = LogicBlock(
            id = "blk_api_ui",
            typeId = "ui_set_text",
            category = BlockCategory.UI,
            x = 280f,
            y = 360f,
            inputs = mapOf("viewId" to "txt_api_result", "text" to "عنوان دریافتی از سرور:\n\$parsedTitle")
        )
        val bErr = LogicBlock(
            id = "blk_api_err",
            typeId = "ui_toast",
            category = BlockCategory.UI,
            x = 40f,
            y = 260f,
            inputs = mapOf("message" to "خطا در ارتباط با سرور")
        )

        return BuilderProject(
            name = name,
            description = "درخواست واقعی HTTP GET و استخراج داده از JSON",
            startScreenId = mainId,
            screens = listOf(
                AppScreen(
                    id = mainId,
                    name = "ApiScreen",
                    title = "کلاینت API",
                    components = listOf(
                        UiComponent(id = "c_tb", type = ComponentType.TOOLBAR, viewId = "toolbar_api", text = "ارتباط با سرور (HTTP)", textColorHex = "#FFFFFF", bgColorHex = "#0891B2"),
                        UiComponent(id = "c_btn", type = ComponentType.BUTTON, viewId = "btn_fetch", text = "دریافت داده از سرور", textColorHex = "#FFFFFF", bgColorHex = "#0891B2"),
                        UiComponent(id = "c_txt", type = ComponentType.TEXT_VIEW, viewId = "txt_api_result", text = "برای دریافت داده دکمه بالا را بزنید", textSizeSp = 15f, paddingDp = 16)
                    ),
                    logicProgram = LogicProgram(blocks = listOf(bClick, bGet, bParse, bUi, bErr))
                )
            ),
            variables = listOf(
                VariableDef(id = "v_resp", name = "apiResponse", type = VarType.STRING, initialValue = ""),
                VariableDef(id = "v_title", name = "parsedTitle", type = VarType.STRING, initialValue = "")
            ),
            buildConfig = AndroidBuildConfig(applicationId = "com.userapp.apiclient")
        )
    }
}
