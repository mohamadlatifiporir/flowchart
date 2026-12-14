package com.example.model

object BlockCatalog {

    val allBlocks: List<BlockDefinition> = listOf(
        // 1. Control Flow
        BlockDefinition(
            typeId = "ctrl_start",
            category = BlockCategory.CONTROL,
            titleFa = "شروع جریان",
            titleEn = "Start Flow",
            descriptionFa = "نقطه آغاز اجرای یک زنجیره منطقی",
            socketType = SocketType.EVENT_HAT
        ),
        BlockDefinition(
            typeId = "ctrl_end",
            category = BlockCategory.CONTROL,
            titleFa = "پایان جریان",
            titleEn = "End Flow",
            descriptionFa = "پایان دادن به اجرای زنجیره فعلی"
        ),
        BlockDefinition(
            typeId = "ctrl_if",
            category = BlockCategory.CONTROL,
            titleFa = "اگر (If)",
            titleEn = "If Condition",
            descriptionFa = "اجرای شاخه صحیح در صورت برقرار بودن شرط",
            hasBranchYes = true,
            hasBranchNo = true,
            params = listOf(
                BlockParamDef("left", "مقدار اول", "Left", SocketType.ANY, "\$count"),
                BlockParamDef("op", "عملگر (==, !=, >, <, >=, <=, contains)", "Operator", SocketType.STRING, ">"),
                BlockParamDef("right", "مقدار دوم", "Right", SocketType.ANY, "0")
            )
        ),
        BlockDefinition(
            typeId = "ctrl_else_if",
            category = BlockCategory.CONTROL,
            titleFa = "در غیر این صورت اگر (Else If)",
            titleEn = "Else If",
            descriptionFa = "شرط جایگزین در صورت نادرست بودن شرط قبلی",
            hasBranchYes = true,
            hasBranchNo = true,
            params = listOf(
                BlockParamDef("left", "مقدار اول", "Left", SocketType.ANY, "\$status"),
                BlockParamDef("op", "عملگر", "Operator", SocketType.STRING, "=="),
                BlockParamDef("right", "مقدار دوم", "Right", SocketType.ANY, "ok")
            )
        ),
        BlockDefinition(
            typeId = "ctrl_repeat",
            category = BlockCategory.CONTROL,
            titleFa = "تکرار به تعداد (Repeat)",
            titleEn = "Repeat N Times",
            descriptionFa = "تکرار بلوک‌های داخلی به تعداد مشخص",
            hasBranchYes = true,
            isLoop = true,
            params = listOf(
                BlockParamDef("count", "تعداد تکرار", "Count", SocketType.NUMBER, "5")
            )
        ),
        BlockDefinition(
            typeId = "ctrl_while",
            category = BlockCategory.CONTROL,
            titleFa = "حلقه تا زمانی که (While)",
            titleEn = "While Loop",
            descriptionFa = "تکرار تا زمانی که شرط برقرار است (دارای سقف ایمنی ۱۰۰۰ تکرار)",
            hasBranchYes = true,
            isLoop = true,
            params = listOf(
                BlockParamDef("left", "متغیر", "Left", SocketType.ANY, "\$i"),
                BlockParamDef("op", "شرط", "Operator", SocketType.STRING, "<"),
                BlockParamDef("right", "حد بالا", "Right", SocketType.NUMBER, "10")
            )
        ),
        BlockDefinition(
            typeId = "ctrl_for_each",
            category = BlockCategory.CONTROL,
            titleFa = "برای هر عضو (For Each)",
            titleEn = "For Each Item",
            descriptionFa = "پیمایش روی تمام اعضای یک لیست یا متن با جداکننده",
            hasBranchYes = true,
            isLoop = true,
            params = listOf(
                BlockParamDef("listVar", "نام لیست", "List", SocketType.LIST, "items"),
                BlockParamDef("itemVar", "متغیر عضو فعلی", "Item Var", SocketType.STRING, "item")
            )
        ),
        BlockDefinition(
            typeId = "ctrl_break",
            category = BlockCategory.CONTROL,
            titleFa = "توقف حلقه (Break)",
            titleEn = "Break Loop",
            descriptionFa = "خروج فوری از حلقه در حال اجرا"
        ),
        BlockDefinition(
            typeId = "ctrl_delay",
            category = BlockCategory.CONTROL,
            titleFa = "تأخیر زمانی (Delay)",
            titleEn = "Delay (ms)",
            descriptionFa = "مکث غیرمسدودکننده بر حسب میلی‌ثانیه",
            params = listOf(
                BlockParamDef("ms", "مدت (میلی‌ثانیه)", "Milliseconds", SocketType.NUMBER, "500")
            )
        ),
        BlockDefinition(
            typeId = "ctrl_parallel",
            category = BlockCategory.CONTROL,
            titleFa = "اجرای موازی (Async)",
            titleEn = "Run Parallel",
            descriptionFa = "اجرای هم‌زمان دو شاخه در پس‌زمینه با Coroutines",
            hasBranchYes = true,
            hasBranchNo = true
        ),

        // 2. Variables
        BlockDefinition(
            typeId = "var_declare",
            category = BlockCategory.VARIABLES,
            titleFa = "تعریف متغیر جدید",
            titleEn = "Declare Variable",
            descriptionFa = "ایجاد متغیر محلی یا سراسری با مقدار اولیه",
            params = listOf(
                BlockParamDef("name", "نام متغیر", "Name", SocketType.STRING, "score"),
                BlockParamDef("value", "مقدار اولیه", "Value", SocketType.ANY, "0"),
                BlockParamDef("scope", "محدوده (global/local)", "Scope", SocketType.STRING, "global")
            )
        ),
        BlockDefinition(
            typeId = "var_set",
            category = BlockCategory.VARIABLES,
            titleFa = "مقداردهی متغیر",
            titleEn = "Set Variable",
            descriptionFa = "تنظیم مقدار جدید برای متغیر موجود",
            params = listOf(
                BlockParamDef("name", "نام متغیر", "Name", SocketType.STRING, "count"),
                BlockParamDef("value", "مقدار جدید", "Value", SocketType.ANY, "1")
            )
        ),
        BlockDefinition(
            typeId = "var_change",
            category = BlockCategory.VARIABLES,
            titleFa = "تغییر عددی متغیر (+/-)",
            titleEn = "Increment Variable",
            descriptionFa = "افزودن یا کاستن از مقدار عددی یک متغیر",
            params = listOf(
                BlockParamDef("name", "نام متغیر", "Name", SocketType.STRING, "count"),
                BlockParamDef("delta", "میزان تغییر", "Delta", SocketType.NUMBER, "1")
            )
        ),
        BlockDefinition(
            typeId = "var_get",
            category = BlockCategory.VARIABLES,
            titleFa = "دریافت مقدار متغیر",
            titleEn = "Get Variable",
            descriptionFa = "خواندن مقدار متغیر و ذخیره در متغیر مقصد",
            params = listOf(
                BlockParamDef("source", "متغیر مبدا", "Source", SocketType.STRING, "count"),
                BlockParamDef("dest", "ذخیره در", "Target", SocketType.STRING, "result")
            )
        ),
        BlockDefinition(
            typeId = "var_list_add",
            category = BlockCategory.VARIABLES,
            titleFa = "افزودن به آرایه / لیست",
            titleEn = "Add to List",
            descriptionFa = "افزودن یک عضو جدید به انتهای لیست",
            params = listOf(
                BlockParamDef("listVar", "نام لیست", "List", SocketType.LIST, "items"),
                BlockParamDef("item", "مقدار عضو", "Item", SocketType.ANY, "مورد جدید")
            )
        ),
        BlockDefinition(
            typeId = "var_list_get",
            category = BlockCategory.VARIABLES,
            titleFa = "دریافت عضو از لیست",
            titleEn = "Get List Item",
            descriptionFa = "خواندن عضو شماره index از لیست",
            params = listOf(
                BlockParamDef("listVar", "نام لیست", "List", SocketType.LIST, "items"),
                BlockParamDef("index", "شماره ایندکس (0..n)", "Index", SocketType.NUMBER, "0"),
                BlockParamDef("dest", "ذخیره در متغیر", "Target", SocketType.STRING, "selectedItem")
            )
        ),

        // 3. Operations
        BlockDefinition(
            typeId = "op_math",
            category = BlockCategory.OPERATIONS,
            titleFa = "عملیات ریاضی (+ - × ÷ %)",
            titleEn = "Math Operation",
            descriptionFa = "انجام محاسبه ریاضی و ذخیره نتیجه در متغیر",
            params = listOf(
                BlockParamDef("a", "عدد اول", "A", SocketType.NUMBER, "\$a"),
                BlockParamDef("op", "عملگر (+, -, *, /, %, pow, sqrt, random)", "Op", SocketType.STRING, "+"),
                BlockParamDef("b", "عدد دوم", "B", SocketType.NUMBER, "\$b"),
                BlockParamDef("dest", "ذخیره در متغیر", "Result Var", SocketType.STRING, "result")
            )
        ),
        BlockDefinition(
            typeId = "op_compare",
            category = BlockCategory.OPERATIONS,
            titleFa = "مقایسه دو مقدار",
            titleEn = "Compare Values",
            descriptionFa = "مقایسه و ذخیره نتیجه منطقی (true/false)",
            params = listOf(
                BlockParamDef("a", "مقدار اول", "A", SocketType.ANY, "\$a"),
                BlockParamDef("op", "عملگر (==, !=, >, <, >=, <=)", "Op", SocketType.STRING, "=="),
                BlockParamDef("b", "مقدار دوم", "B", SocketType.ANY, "\$b"),
                BlockParamDef("dest", "ذخیره در متغیر", "Result Var", SocketType.STRING, "isMatch")
            )
        ),
        BlockDefinition(
            typeId = "op_logic",
            category = BlockCategory.OPERATIONS,
            titleFa = "عملگر منطقی (AND / OR / NOT)",
            titleEn = "Logical Operator",
            descriptionFa = "ترکیب شرط‌های منطقی",
            params = listOf(
                BlockParamDef("a", "شرط اول", "A", SocketType.BOOLEAN, "true"),
                BlockParamDef("op", "عملگر (AND, OR, NOT)", "Op", SocketType.STRING, "AND"),
                BlockParamDef("b", "شرط دوم", "B", SocketType.BOOLEAN, "true"),
                BlockParamDef("dest", "ذخیره در متغیر", "Result Var", SocketType.STRING, "logicResult")
            )
        ),
        BlockDefinition(
            typeId = "op_string",
            category = BlockCategory.OPERATIONS,
            titleFa = "عملیات رشته (اتصال / طول / جایگزینی)",
            titleEn = "String Operation",
            descriptionFa = "الحاق، بررسی طول، برش یا جستجو در متن",
            params = listOf(
                BlockParamDef("mode", "حالت (concat, length, upper, lower, contains, replace)", "Mode", SocketType.STRING, "concat"),
                BlockParamDef("text1", "متن اول", "Text 1", SocketType.STRING, "سلام "),
                BlockParamDef("text2", "متن دوم / الگو", "Text 2", SocketType.STRING, "\$name"),
                BlockParamDef("dest", "ذخیره در متغیر", "Result Var", SocketType.STRING, "fullText")
            )
        ),
        BlockDefinition(
            typeId = "op_cast",
            category = BlockCategory.OPERATIONS,
            titleFa = "تبدیل نوع داده",
            titleEn = "Cast Type",
            descriptionFa = "تبدیل متن به عدد، عدد به متن یا بولین",
            params = listOf(
                BlockParamDef("value", "مقدار ورودی", "Value", SocketType.ANY, "\$input"),
                BlockParamDef("toType", "نوع مقصد (number, string, boolean)", "Target Type", SocketType.STRING, "number"),
                BlockParamDef("dest", "ذخیره در متغیر", "Result Var", SocketType.STRING, "converted")
            )
        ),

        // 4. Events
        BlockDefinition(
            typeId = "evt_app_start",
            category = BlockCategory.EVENTS,
            titleFa = "هنگام اجرای برنامه (On App Start)",
            titleEn = "On App Start",
            descriptionFa = "اجرا بلافاصله پس از راه‌اندازی اپلیکیشن",
            socketType = SocketType.EVENT_HAT
        ),
        BlockDefinition(
            typeId = "evt_screen_open",
            category = BlockCategory.EVENTS,
            titleFa = "هنگام باز شدن صفحه",
            titleEn = "On Screen Open",
            descriptionFa = "اجرا هنگام نمایش صفحه فعلی",
            socketType = SocketType.EVENT_HAT
        ),
        BlockDefinition(
            typeId = "evt_screen_close",
            category = BlockCategory.EVENTS,
            titleFa = "هنگام بسته شدن صفحه",
            titleEn = "On Screen Close",
            descriptionFa = "اجرا پیش از خروج از صفحه فعلی",
            socketType = SocketType.EVENT_HAT
        ),
        BlockDefinition(
            typeId = "evt_click",
            category = BlockCategory.EVENTS,
            titleFa = "هنگام کلیک روی المان",
            titleEn = "On Click",
            descriptionFa = "اجرا وقتی کاربر روی دکمه یا کارت مشخص ضربه بزند",
            socketType = SocketType.EVENT_HAT,
            params = listOf(
                BlockParamDef("viewId", "شناسه المان (View ID)", "View ID", SocketType.STRING, "btn_action")
            )
        ),
        BlockDefinition(
            typeId = "evt_touch",
            category = BlockCategory.EVENTS,
            titleFa = "هنگام لمس طولانی (Long Touch)",
            titleEn = "On Touch",
            descriptionFa = "اجرا هنگام لمس یا نگه داشتن روی المان",
            socketType = SocketType.EVENT_HAT,
            params = listOf(
                BlockParamDef("viewId", "شناسه المان", "View ID", SocketType.STRING, "card_main")
            )
        ),
        BlockDefinition(
            typeId = "evt_value_change",
            category = BlockCategory.EVENTS,
            titleFa = "هنگام تغییر مقدار ورودی / کلید",
            titleEn = "On Value Change",
            descriptionFa = "اجرا هنگام تغییر متن EditText، اسلایدر یا Switch",
            socketType = SocketType.EVENT_HAT,
            params = listOf(
                BlockParamDef("viewId", "شناسه المان", "View ID", SocketType.STRING, "switch_mode")
            )
        ),
        BlockDefinition(
            typeId = "evt_api_response",
            category = BlockCategory.EVENTS,
            titleFa = "هنگام دریافت پاسخ شبکه",
            titleEn = "On API Response",
            descriptionFa = "اجرا پس از دریافت پاسخ از سرور",
            socketType = SocketType.EVENT_HAT
        ),
        BlockDefinition(
            typeId = "evt_system",
            category = BlockCategory.EVENTS,
            titleFa = "رویداد سیستمی (بازگشت / تغییر شبکه)",
            titleEn = "On System Event",
            descriptionFa = "واکنش به دکمه بازگشت یا تغییر وضعیت اتصال",
            socketType = SocketType.EVENT_HAT,
            params = listOf(
                BlockParamDef("eventName", "نوع رویداد (back_pressed, network_change)", "Event", SocketType.STRING, "back_pressed")
            )
        ),

        // 5. UI Actions
        BlockDefinition(
            typeId = "ui_set_text",
            category = BlockCategory.UI,
            titleFa = "تغییر متن المان",
            titleEn = "Set View Text",
            descriptionFa = "تنظیم متن جدید برای TextView یا Button",
            params = listOf(
                BlockParamDef("viewId", "شناسه المان", "View ID", SocketType.STRING, "txt_result"),
                BlockParamDef("text", "متن جدید (پشتیبانی از \$متغیر)", "Text", SocketType.STRING, "مقدار: \$count")
            )
        ),
        BlockDefinition(
            typeId = "ui_get_input",
            category = BlockCategory.UI,
            titleFa = "دریافت متن ورودی کاربر",
            titleEn = "Get Input Text",
            descriptionFa = "خواندن مقدار واردشده در EditText و ذخیره در متغیر",
            params = listOf(
                BlockParamDef("viewId", "شناسه EditText", "View ID", SocketType.STRING, "edt_input"),
                BlockParamDef("dest", "ذخیره در متغیر", "Target Var", SocketType.STRING, "userInput")
            )
        ),
        BlockDefinition(
            typeId = "ui_toast",
            category = BlockCategory.UI,
            titleFa = "نمایش پیام کوتاه (Toast / Snackbar)",
            titleEn = "Show Message",
            descriptionFa = "نمایش اعلان پیام در پایین صفحه",
            params = listOf(
                BlockParamDef("message", "متن پیام", "Message", SocketType.STRING, "عملیات انجام شد!")
            )
        ),
        BlockDefinition(
            typeId = "ui_dialog",
            category = BlockCategory.UI,
            titleFa = "نمایش پنجره گفتگو (Dialog)",
            titleEn = "Show Dialog",
            descriptionFa = "باز کردن دیالوگ پیام با عنوان و متن",
            params = listOf(
                BlockParamDef("title", "عنوان", "Title", SocketType.STRING, "توجه"),
                BlockParamDef("message", "متن", "Message", SocketType.STRING, "آیا مطمئن هستید؟")
            )
        ),
        BlockDefinition(
            typeId = "ui_open_screen",
            category = BlockCategory.UI,
            titleFa = "باز کردن صفحه دیگر",
            titleEn = "Open Screen",
            descriptionFa = "انتقال کاربر به صفحه انتخابی با امکان ارسال داده",
            params = listOf(
                BlockParamDef("screenName", "نام صفحه مقصد", "Screen Name", SocketType.STRING, "SecondScreen"),
                BlockParamDef("extraKey", "کلید داده ارسالی", "Extra Key", SocketType.STRING, "param"),
                BlockParamDef("extraValue", "مقدار داده ارسالی", "Extra Value", SocketType.ANY, "\$count")
            )
        ),
        BlockDefinition(
            typeId = "ui_set_color",
            category = BlockCategory.UI,
            titleFa = "تغییر رنگ المان",
            titleEn = "Set View Color",
            descriptionFa = "تغییر رنگ پس‌زمینه یا متن المان با کد هگز",
            params = listOf(
                BlockParamDef("viewId", "شناسه المان", "View ID", SocketType.STRING, "txt_result"),
                BlockParamDef("colorHex", "کد رنگ (مثلاً #10B981)", "Color Hex", SocketType.STRING, "#10B981"),
                BlockParamDef("target", "بخش (bg / text)", "Target", SocketType.STRING, "bg")
            )
        ),
        BlockDefinition(
            typeId = "ui_set_size",
            category = BlockCategory.UI,
            titleFa = "تغییر اندازه / نمایش المان",
            titleEn = "Set Size or Visibility",
            descriptionFa = "تغییر اندازه متن، پیشرفت ProgressBar یا نمایش/مخفی کردن",
            params = listOf(
                BlockParamDef("viewId", "شناسه المان", "View ID", SocketType.STRING, "progress_main"),
                BlockParamDef("property", "ویژگی (textSize, progress, visible)", "Property", SocketType.STRING, "progress"),
                BlockParamDef("value", "مقدار", "Value", SocketType.ANY, "80")
            )
        ),
        BlockDefinition(
            typeId = "ui_show_image",
            category = BlockCategory.UI,
            titleFa = "نمایش تصویر در ImageView",
            titleEn = "Load Image",
            descriptionFa = "بارگذاری تصویر از آدرس اینترنتی یا منبع پروژه",
            params = listOf(
                BlockParamDef("viewId", "شناسه ImageView", "View ID", SocketType.STRING, "img_preview"),
                BlockParamDef("url", "آدرس تصویر", "URL", SocketType.STRING, "https://picsum.photos/300")
            )
        ),

        // 6. Network & HTTP
        BlockDefinition(
            typeId = "net_http_get",
            category = BlockCategory.NETWORK,
            titleFa = "درخواست HTTP GET",
            titleEn = "HTTP GET Request",
            descriptionFa = "ارسال درخواست GET واقعی به API و ذخیره پاسخ در متغیر",
            hasBranchYes = true,
            hasBranchNo = true,
            params = listOf(
                BlockParamDef("url", "آدرس URL", "URL", SocketType.STRING, "https://jsonplaceholder.typicode.com/todos/1"),
                BlockParamDef("responseVar", "متغیر پاسخ", "Response Var", SocketType.STRING, "apiResponse"),
                BlockParamDef("timeoutSec", "مهلت زمانی (ثانیه)", "Timeout (s)", SocketType.NUMBER, "10")
            ),
            requiredPermission = "android.permission.INTERNET"
        ),
        BlockDefinition(
            typeId = "net_http_post",
            category = BlockCategory.NETWORK,
            titleFa = "ارسال داده با HTTP POST",
            titleEn = "HTTP POST Request",
            descriptionFa = "ارسال بدنه JSON به سرور با متد POST",
            hasBranchYes = true,
            hasBranchNo = true,
            params = listOf(
                BlockParamDef("url", "آدرس URL", "URL", SocketType.STRING, "https://jsonplaceholder.typicode.com/posts"),
                BlockParamDef("bodyJson", "بدنه JSON", "JSON Body", SocketType.STRING, "{\"title\":\"GerehSaz\"}"),
                BlockParamDef("responseVar", "متغیر پاسخ", "Response Var", SocketType.STRING, "postResponse")
            ),
            requiredPermission = "android.permission.INTERNET"
        ),
        BlockDefinition(
            typeId = "net_parse_json",
            category = BlockCategory.NETWORK,
            titleFa = "استخراج کلید از JSON",
            titleEn = "Parse JSON Key",
            descriptionFa = "خواندن مقدار یک فیلد از رشته JSON پاسخ سرور",
            params = listOf(
                BlockParamDef("jsonVar", "متغیر JSON", "JSON", SocketType.STRING, "\$apiResponse"),
                BlockParamDef("key", "نام کلید (مثلاً title)", "Key", SocketType.STRING, "title"),
                BlockParamDef("dest", "ذخیره در متغیر", "Target Var", SocketType.STRING, "parsedTitle")
            )
        ),

        // 7. Database
        BlockDefinition(
            typeId = "db_save",
            category = BlockCategory.DATABASE,
            titleFa = "ذخیره در پایگاه داده محلی",
            titleEn = "Save to Local DB",
            descriptionFa = "ذخیره کلید و مقدار به‌صورت پایدار در SQLite پروژه",
            params = listOf(
                BlockParamDef("table", "جدول / کلید", "Key", SocketType.STRING, "notes"),
                BlockParamDef("value", "داده برای ذخیره", "Value", SocketType.ANY, "\$userInput")
            )
        ),
        BlockDefinition(
            typeId = "db_load",
            category = BlockCategory.DATABASE,
            titleFa = "خواندن از پایگاه داده",
            titleEn = "Load from Local DB",
            descriptionFa = "بازیابی مقدار ذخیره‌شده از SQLite پروژه",
            params = listOf(
                BlockParamDef("table", "کلید", "Key", SocketType.STRING, "notes"),
                BlockParamDef("dest", "ذخیره در متغیر", "Target Var", SocketType.STRING, "loadedData")
            )
        ),
        BlockDefinition(
            typeId = "db_delete",
            category = BlockCategory.DATABASE,
            titleFa = "حذف از پایگاه داده",
            titleEn = "Delete from DB",
            descriptionFa = "حذف رکورد مشخص از پایگاه داده محلی",
            params = listOf(
                BlockParamDef("table", "کلید", "Key", SocketType.STRING, "notes")
            )
        ),
        BlockDefinition(
            typeId = "db_sqlite_query",
            category = BlockCategory.DATABASE,
            titleFa = "کوئری سفارشی SQLite",
            titleEn = "SQLite Query",
            descriptionFa = "اجرای دستور SQL روی پایگاه داده محلی پروژه",
            params = listOf(
                BlockParamDef("sql", "دستور SQL", "SQL", SocketType.STRING, "SELECT key_name, val FROM kv_store"),
                BlockParamDef("dest", "ذخیره خروجی در متغیر", "Result Var", SocketType.STRING, "queryResult")
            )
        ),

        // 8. Device Tools
        BlockDefinition(
            typeId = "dev_vibrate",
            category = BlockCategory.DEVICE,
            titleFa = "لرزش گوشی (Vibrate)",
            titleEn = "Vibrate Device",
            descriptionFa = "فعال‌سازی موتور ویبره گوشی به مدت مشخص",
            params = listOf(
                BlockParamDef("ms", "مدت (میلی‌ثانیه)", "Duration (ms)", SocketType.NUMBER, "120")
            ),
            requiredPermission = "android.permission.VIBRATE"
        ),
        BlockDefinition(
            typeId = "dev_notify",
            category = BlockCategory.DEVICE,
            titleFa = "ارسال اعلان سیستم (Notification)",
            titleEn = "Show Notification",
            descriptionFa = "نمایش نوتیفیکیشن محلی در نوار وضعیت اندروید",
            params = listOf(
                BlockParamDef("title", "عنوان اعلان", "Title", SocketType.STRING, "یادآور"),
                BlockParamDef("body", "متن اعلان", "Body", SocketType.STRING, "پیام از برنامه ساخته‌شده")
            ),
            requiredPermission = "android.permission.POST_NOTIFICATIONS"
        ),
        BlockDefinition(
            typeId = "dev_share",
            category = BlockCategory.DEVICE,
            titleFa = "اشتراک‌گذاری متن (Share)",
            titleEn = "Share Text",
            descriptionFa = "باز کردن منوی اشتراک‌گذاری استاندارد اندروید",
            params = listOf(
                BlockParamDef("text", "متن اشتراک‌گذاری", "Text", SocketType.STRING, "\$result")
            )
        ),
        BlockDefinition(
            typeId = "dev_clipboard",
            category = BlockCategory.DEVICE,
            titleFa = "کپی در کلیپ‌بورد (Clipboard)",
            titleEn = "Copy to Clipboard",
            descriptionFa = "ذخیره متن در حافظه کلیپ‌بورد سیستم",
            params = listOf(
                BlockParamDef("text", "متن برای کپی", "Text", SocketType.STRING, "\$result")
            )
        ),
        BlockDefinition(
            typeId = "dev_location",
            category = BlockCategory.DEVICE,
            titleFa = "دریافت وضعیت مجوز موقعیت مکانی",
            titleEn = "Check Location",
            descriptionFa = "دریافت آخرین موقعیت تقریبی با مجوز کاربر",
            params = listOf(
                BlockParamDef("dest", "ذخیره در متغیر", "Target Var", SocketType.STRING, "locationText")
            ),
            requiredPermission = "android.permission.ACCESS_COARSE_LOCATION"
        ),
        BlockDefinition(
            typeId = "dev_sensor",
            category = BlockCategory.DEVICE,
            titleFa = "خواندن حسگر شتاب‌سنج",
            titleEn = "Read Accelerometer",
            descriptionFa = "دریافت وضعیت حسگر یا مشخصات سخت‌افزاری دستگاه",
            params = listOf(
                BlockParamDef("dest", "ذخیره در متغیر", "Target Var", SocketType.STRING, "sensorData")
            )
        ),
        BlockDefinition(
            typeId = "dev_gallery",
            category = BlockCategory.DEVICE,
            titleFa = "انتخاب تصویر از گالری (Photo Picker)",
            titleEn = "Pick Image",
            descriptionFa = "انتخاب ایمن تصویر بدون نیاز به مجوز حافظه",
            params = listOf(
                BlockParamDef("viewId", "شناسه ImageView مقصد", "Target View", SocketType.STRING, "img_preview")
            )
        ),

        // 9. Functions
        BlockDefinition(
            typeId = "fn_define",
            category = BlockCategory.FUNCTIONS,
            titleFa = "تعریف تابع / زیرروال",
            titleEn = "Define Function",
            descriptionFa = "تعریف تابع قابل استفاده مجدد با پارامترهای ورودی",
            socketType = SocketType.EVENT_HAT,
            params = listOf(
                BlockParamDef("name", "نام تابع", "Name", SocketType.STRING, "calculateTotal"),
                BlockParamDef("params", "پارامترها (با ویرگول)", "Params", SocketType.STRING, "price,tax")
            )
        ),
        BlockDefinition(
            typeId = "fn_call",
            category = BlockCategory.FUNCTIONS,
            titleFa = "فراخوانی تابع",
            titleEn = "Call Function",
            descriptionFa = "اجرای تابع تعریف‌شده با پشتیبانی از بازگشت ایمن",
            params = listOf(
                BlockParamDef("name", "نام تابع", "Function Name", SocketType.STRING, "calculateTotal"),
                BlockParamDef("args", "آرگومان‌ها", "Args", SocketType.STRING, "100,9"),
                BlockParamDef("dest", "ذخیره خروجی در متغیر", "Return Var", SocketType.STRING, "fnResult")
            )
        ),
        BlockDefinition(
            typeId = "fn_return",
            category = BlockCategory.FUNCTIONS,
            titleFa = "بازگرداندن خروجی تابع (Return)",
            titleEn = "Return Value",
            descriptionFa = "تعیین مقدار خروجی تابع فعلی",
            params = listOf(
                BlockParamDef("value", "مقدار خروجی", "Value", SocketType.ANY, "\$result")
            )
        ),

        // 10. Error Handling
        BlockDefinition(
            typeId = "err_try_catch",
            category = BlockCategory.ERROR_HANDLING,
            titleFa = "مدیریت خطا (Try / Catch)",
            titleEn = "Try / Catch",
            descriptionFa = "اجرای ایمن دستورات در شاخه Try و مدیریت استثنا در شاخه Catch",
            hasBranchYes = true,
            hasBranchNo = true,
            params = listOf(
                BlockParamDef("errorVar", "متغیر پیام خطا", "Error Var", SocketType.STRING, "lastError")
            )
        ),
        BlockDefinition(
            typeId = "err_throw",
            category = BlockCategory.ERROR_HANDLING,
            titleFa = "ایجاد خطای کنترل‌شده (Throw)",
            titleEn = "Throw Error",
            descriptionFa = "پرتاب استثنا برای تست یا اعتبارسنجی ورودی",
            params = listOf(
                BlockParamDef("message", "پیام خطا", "Message", SocketType.STRING, "ورودی نامعتبر است")
            )
        ),
        BlockDefinition(
            typeId = "err_log",
            category = BlockCategory.ERROR_HANDLING,
            titleFa = "ثبت گزارش در کنسول (Log)",
            titleEn = "Log Message",
            descriptionFa = "چاپ پیام یا مقدار متغیر در کنسول دیباگ",
            params = listOf(
                BlockParamDef("level", "سطح (INFO, WARN, ERROR)", "Level", SocketType.STRING, "INFO"),
                BlockParamDef("message", "متن گزارش", "Message", SocketType.STRING, "مقدار فعلی: \$count")
            )
        )
    )

    private val mapById: Map<String, BlockDefinition> = allBlocks.associateBy { it.typeId }

    fun find(typeId: String): BlockDefinition? = mapById[typeId]

    fun byCategory(category: BlockCategory): List<BlockDefinition> =
        allBlocks.filter { it.category == category }

    fun search(query: String): List<BlockDefinition> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return allBlocks
        return allBlocks.filter {
            it.titleFa.lowercase().contains(q) ||
                it.titleEn.lowercase().contains(q) ||
                it.descriptionFa.lowercase().contains(q) ||
                it.typeId.lowercase().contains(q)
        }
    }
}
