package com.example.engine

import com.example.model.*

data class GeneratedFile(
    val path: String,
    val content: String,
    val language: String
)

object AndroidCodeGenerator {

    fun generateProjectFiles(project: BuilderProject): List<GeneratedFile> {
        val files = mutableListOf<GeneratedFile>()
        val pkg = project.buildConfig.applicationId.ifBlank { "com.userapp.gerehsaz" }
        val pkgPath = pkg.replace('.', '/')

        val usedPermissions = collectUsedPermissions(project)
        val extraDeps = collectDependencies(project)

        files += GeneratedFile(
            path = "settings.gradle.kts",
            language = "kotlin",
            content = """
                pluginManagement {
                    repositories {
                        google()
                        mavenCentral()
                        gradlePluginPortal()
                    }
                }
                dependencyResolutionManagement {
                    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
                    repositories {
                        google()
                        mavenCentral()
                    }
                }
                rootProject.name = "${sanitizeIdentifier(project.name, "GerehSazApp")}"
                include(":app")
            """.trimIndent()
        )

        files += GeneratedFile(
            path = "build.gradle.kts",
            language = "kotlin",
            content = """
                plugins {
                    id("com.android.application") version "8.7.3" apply false
                    id("org.jetbrains.kotlin.android") version "2.0.21" apply false
                }
            """.trimIndent()
        )

        files += GeneratedFile(
            path = "gradle.properties",
            language = "properties",
            content = """
                org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
                android.useAndroidX=true
                kotlin.code.style=official
                android.nonTransitiveRClass=true
            """.trimIndent()
        )

        val signingBlock = if (project.buildConfig.releaseMode) {
            """
                signingConfigs {
                    create("release") {
                        storeFile = file(System.getenv("KEYSTORE_PATH") ?: "release-key.jks")
                        storePassword = System.getenv("STORE_PASSWORD") ?: ""
                        keyAlias = "${project.buildConfig.keystoreAlias}"
                        keyPassword = System.getenv("KEY_PASSWORD") ?: ""
                    }
                }
            """.trimIndent()
        } else ""

        files += GeneratedFile(
            path = "app/build.gradle.kts",
            language = "kotlin",
            content = buildString {
                appendLine("plugins {")
                appendLine("    id(\"com.android.application\")")
                appendLine("    id(\"org.jetbrains.kotlin.android\")")
                appendLine("}")
                appendLine()
                appendLine("android {")
                appendLine("    namespace = \"$pkg\"")
                appendLine("    compileSdk = ${project.buildConfig.targetSdk}")
                appendLine()
                appendLine("    defaultConfig {")
                appendLine("        applicationId = \"$pkg\"")
                appendLine("        minSdk = ${project.buildConfig.minSdk}")
                appendLine("        targetSdk = ${project.buildConfig.targetSdk}")
                appendLine("        versionCode = ${project.buildConfig.versionCode}")
                appendLine("        versionName = \"${project.buildConfig.versionName}\"")
                appendLine("    }")
                if (signingBlock.isNotEmpty()) {
                    appendLine()
                    appendLine(signingBlock.prependIndent("    "))
                }
                appendLine("    buildTypes {")
                appendLine("        release {")
                appendLine("            isMinifyEnabled = false")
                if (project.buildConfig.releaseMode) {
                    appendLine("            signingConfig = signingConfigs.getByName(\"release\")")
                }
                appendLine("        }")
                appendLine("    }")
                appendLine("    compileOptions {")
                appendLine("        sourceCompatibility = JavaVersion.VERSION_17")
                appendLine("        targetCompatibility = JavaVersion.VERSION_17")
                appendLine("    }")
                appendLine("    kotlinOptions { jvmTarget = \"17\" }")
                appendLine("}")
                appendLine()
                appendLine("dependencies {")
                appendLine("    implementation(\"androidx.core:core-ktx:1.15.0\")")
                appendLine("    implementation(\"androidx.appcompat:appcompat:1.7.0\")")
                appendLine("    implementation(\"com.google.android.material:material:1.12.0\")")
                appendLine("    implementation(\"androidx.constraintlayout:constraintlayout:2.2.0\")")
                appendLine("    implementation(\"org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0\")")
                extraDeps.forEach { dep ->
                    appendLine("    implementation(\"$dep\")")
                }
                appendLine("}")
            }
        )

        files += GeneratedFile(
            path = "app/src/main/AndroidManifest.xml",
            language = "xml",
            content = generateManifestXml(project, pkg, usedPermissions)
        )

        files += GeneratedFile(
            path = "app/src/main/res/values/strings.xml",
            language = "xml",
            content = """
                <resources>
                    <string name="app_name">${escapeXml(project.name)}</string>
                </resources>
            """.trimIndent()
        )

        files += GeneratedFile(
            path = "app/src/main/res/values/themes.xml",
            language = "xml",
            content = """
                <resources>
                    <style name="Theme.GeneratedApp" parent="Theme.Material3.DayNight.NoActionBar">
                        <item name="colorPrimary">${project.themeColorHex}</item>
                    </style>
                </resources>
            """.trimIndent()
        )

        // Generate Global State & SQLite Helper
        files += GeneratedFile(
            path = "app/src/main/java/$pkgPath/AppRuntimeStore.kt",
            language = "kotlin",
            content = generateGlobalStoreKt(pkg, project)
        )

        // Generate each Screen's XML Layout and Kotlin Activity
        project.screens.forEach { screen ->
            val xmlName = "activity_${sanitizeFileName(screen.name)}.xml"
            val className = "${sanitizeClassName(screen.name)}Activity"
            files += GeneratedFile(
                path = "app/src/main/res/layout/$xmlName",
                language = "xml",
                content = generateLayoutXml(screen, project.rtlDefault)
            )
            files += GeneratedFile(
                path = "app/src/main/java/$pkgPath/$className.kt",
                language = "kotlin",
                content = generateActivityKt(pkg, project, screen, className, xmlName.removeSuffix(".xml"))
            )
        }

        // GitHub Actions CI Workflow for one-click cloud APK build
        files += GeneratedFile(
            path = ".github/workflows/build-apk.yml",
            language = "yaml",
            content = """
                name: Build Android APK
                on:
                  workflow_dispatch:
                  push:
                    branches: [ main ]
                jobs:
                  build:
                    runs-on: ubuntu-latest
                    steps:
                      - uses: actions/checkout@v4
                      - uses: actions/setup-java@v4
                        with:
                          distribution: 'temurin'
                          java-version: '17'
                      - uses: gradle/actions/setup-gradle@v4
                        with:
                          gradle-version: '8.9'
                      - name: Build ${if (project.buildConfig.releaseMode) "Release" else "Debug"} APK
                        run: gradle ${if (project.buildConfig.releaseMode) "assembleRelease" else "assembleDebug"}
                      - uses: actions/upload-artifact@v4
                        with:
                          name: app-apk
                          path: app/build/outputs/apk/**/*.apk
            """.trimIndent()
        )

        return files
    }

    fun collectUsedPermissions(project: BuilderProject): List<String> {
        val perms = linkedSetOf<String>()
        perms.addAll(project.buildConfig.extraPermissions)
        project.screens.forEach { s ->
            s.logicProgram.blocks.forEach { b ->
                BlockCatalog.find(b.typeId)?.requiredPermission?.let { perms.add(it) }
            }
            if (s.components.any { it.type == ComponentType.WEB_VIEW }) {
                perms.add("android.permission.INTERNET")
            }
        }
        return perms.toList()
    }

    private fun collectDependencies(project: BuilderProject): List<String> {
        val deps = linkedSetOf("com.squareup.okhttp3:okhttp:4.12.0")
        PluginCatalog.allPlugins.filter { it.id in project.installedPluginIds }.forEach {
            if (it.gradleDependency.isNotBlank()) deps.add(it.gradleDependency)
        }
        return deps.toList()
    }

    private fun generateManifestXml(project: BuilderProject, pkg: String, permissions: List<String>): String {
        return buildString {
            appendLine("<?xml version=\"1.0\" encoding=\"utf-8\"?>")
            appendLine("<manifest xmlns:android=\"http://schemas.android.com/apk/res/android\">")
            permissions.forEach { perm ->
                appendLine("    <uses-permission android:name=\"$perm\" />")
            }
            appendLine("    <application")
            appendLine("        android:allowBackup=\"true\"")
            appendLine("        android:label=\"@string/app_name\"")
            appendLine("        android:supportsRtl=\"${project.rtlDefault}\"")
            appendLine("        android:theme=\"@style/Theme.GeneratedApp\">")

            project.screens.forEach { screen ->
                val cls = ".${sanitizeClassName(screen.name)}Activity"
                val isStart = screen.id == project.startScreenId
                val orientationAttr = if (screen.orientation == ScreenOrientation.LANDSCAPE) {
                    "\n            android:screenOrientation=\"landscape\""
                } else ""
                appendLine("        <activity")
                appendLine("            android:name=\"$cls\"")
                appendLine("            android:exported=\"$isStart\"$orientationAttr>")
                if (isStart) {
                    appendLine("            <intent-filter>")
                    appendLine("                <action android:name=\"android.intent.action.MAIN\" />")
                    appendLine("                <category android:name=\"android.intent.category.LAUNCHER\" />")
                    appendLine("            </intent-filter>")
                }
                appendLine("        </activity>")
            }

            appendLine("    </application>")
            appendLine("</manifest>")
        }
    }

    private fun generateLayoutXml(screen: AppScreen, rtl: Boolean): String {
        val rootTag = if (screen.isScrollable) "ScrollView" else "LinearLayout"
        return buildString {
            appendLine("<?xml version=\"1.0\" encoding=\"utf-8\"?>")
            appendLine("<$rootTag xmlns:android=\"http://schemas.android.com/apk/res/android\"")
            appendLine("    xmlns:app=\"http://schemas.android.com/apk/res-auto\"")
            appendLine("    android:layout_width=\"match_parent\"")
            appendLine("    android:layout_height=\"match_parent\"")
            if (!screen.isScrollable) {
                appendLine("    android:orientation=\"vertical\"")
            }
            appendLine("    android:layoutDirection=\"${if (rtl) "rtl" else "ltr"}\"")
            appendLine("    android:background=\"${normalizeColorHex(screen.backgroundColorHex, "#F8FAFC")}\">")

            if (screen.isScrollable) {
                appendLine("    <LinearLayout")
                appendLine("        android:layout_width=\"match_parent\"")
                appendLine("        android:layout_height=\"wrap_content\"")
                appendLine("        android:orientation=\"vertical\"")
                appendLine("        android:padding=\"12dp\">")
            }

            val indent = if (screen.isScrollable) "        " else "    "
            screen.components.forEach { c ->
                append(generateComponentXml(c, indent))
            }

            if (screen.isScrollable) {
                appendLine("    </LinearLayout>")
            }
            appendLine("</$rootTag>")
        }
    }

    private fun generateComponentXml(c: UiComponent, indent: String): String {
        val w = when (c.widthMode) {
            SizeMode.MATCH_PARENT -> "match_parent"
            SizeMode.WRAP_CONTENT -> "wrap_content"
            SizeMode.FIXED -> "${c.widthDp}dp"
        }
        val h = when (c.heightMode) {
            SizeMode.MATCH_PARENT -> "match_parent"
            SizeMode.WRAP_CONTENT -> "wrap_content"
            SizeMode.FIXED -> "${c.heightDp}dp"
        }
        val tag = when (c.type) {
            ComponentType.TOOLBAR -> "com.google.android.material.appbar.MaterialToolbar"
            ComponentType.CARD_VIEW -> "com.google.android.material.card.MaterialCardView"
            ComponentType.SWITCH -> "com.google.android.material.switchmaterial.SwitchMaterial"
            ComponentType.BOTTOM_NAV -> "com.google.android.material.bottomnavigation.BottomNavigationView"
            ComponentType.DRAWER_NAV -> "com.google.android.material.navigation.NavigationView"
            ComponentType.RECYCLER_VIEW -> "androidx.recyclerview.widget.RecyclerView"
            ComponentType.CONSTRAINT_LAYOUT -> "androidx.constraintlayout.widget.ConstraintLayout"
            ComponentType.PROGRESS_BAR -> "ProgressBar"
            else -> c.type.xmlTag
        }

        return buildString {
            appendLine("$indent<$tag")
            appendLine("$indent    android:id=\"@+id/${sanitizeIdentifier(c.viewId, c.id)}\"")
            appendLine("$indent    android:layout_width=\"$w\"")
            appendLine("$indent    android:layout_height=\"$h\"")
            appendLine("$indent    android:layout_margin=\"${c.marginDp}dp\"")
            appendLine("$indent    android:padding=\"${c.paddingDp}dp\"")
            if (!c.visible) appendLine("$indent    android:visibility=\"gone\"")
            if (c.bgColorHex != "#00000000") {
                appendLine("$indent    android:background=\"${normalizeColorHex(c.bgColorHex, "#FFFFFF")}\"")
            }
            when (c.type) {
                ComponentType.TEXT_VIEW, ComponentType.BUTTON, ComponentType.CHECK_BOX, ComponentType.RADIO_BUTTON, ComponentType.SWITCH -> {
                    appendLine("$indent    android:text=\"${escapeXml(c.text)}\"")
                    appendLine("$indent    android:textSize=\"${c.textSizeSp.toInt()}sp\"")
                    appendLine("$indent    android:textColor=\"${normalizeColorHex(c.textColorHex, "#0F172A")}\"")
                }
                ComponentType.EDIT_TEXT -> {
                    appendLine("$indent    android:text=\"${escapeXml(c.text)}\"")
                    appendLine("$indent    android:hint=\"${escapeXml(c.hint)}\"")
                    appendLine("$indent    android:textSize=\"${c.textSizeSp.toInt()}sp\"")
                }
                ComponentType.TOOLBAR -> {
                    appendLine("$indent    app:title=\"${escapeXml(c.text)}\"")
                    appendLine("$indent    app:titleTextColor=\"${normalizeColorHex(c.textColorHex, "#FFFFFF")}\"")
                }
                ComponentType.PROGRESS_BAR -> {
                    appendLine("$indent    style=\"?android:attr/progressBarStyleHorizontal\"")
                    appendLine("$indent    android:progress=\"${c.progress}\"")
                }
                ComponentType.SLIDER -> {
                    appendLine("$indent    android:max=\"100\"")
                    appendLine("$indent    android:progress=\"${c.progress}\"")
                }
                else -> Unit
            }
            appendLine("$indent    />")
        }
    }

    private fun generateGlobalStoreKt(pkg: String, project: BuilderProject): String = buildString {
        appendLine("package $pkg")
        appendLine()
        appendLine("import android.content.Context")
        appendLine("import android.database.sqlite.SQLiteDatabase")
        appendLine("import android.database.sqlite.SQLiteOpenHelper")
        appendLine()
        appendLine("object AppRuntimeStore {")
        appendLine("    val vars: MutableMap<String, String> = mutableMapOf(")
        project.variables.forEachIndexed { i, v ->
            val comma = if (i < project.variables.lastIndex) "," else ""
            appendLine("        \"${v.name}\" to \"${escapeKt(v.initialValue)}\"$comma")
        }
        appendLine("    )")
        appendLine("    val lists: MutableMap<String, MutableList<String>> = mutableMapOf()")
        appendLine()
        appendLine("    fun interpolate(template: String): String =")
        appendLine("        Regex(\"\\\\$([a-zA-Z_][a-zA-Z0-9_]*)\").replace(template) { m ->")
        appendLine("            vars[m.groupValues[1]] ?: \"0\"")
        appendLine("        }")
        appendLine("}")
        appendLine()
        appendLine("class LocalDbHelper(context: Context) : SQLiteOpenHelper(context, \"app_data.db\", null, 1) {")
        appendLine("    override fun onCreate(db: SQLiteDatabase) {")
        appendLine("        db.execSQL(\"CREATE TABLE IF NOT EXISTS kv_store (key_name TEXT PRIMARY KEY, val TEXT)\")")
        appendLine("    }")
        appendLine("    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit")
        appendLine("    fun save(key: String, value: String) {")
        appendLine("        writableDatabase.execSQL(\"INSERT OR REPLACE INTO kv_store (key_name, val) VALUES (?, ?)\", arrayOf(key, value))")
        appendLine("    }")
        appendLine("    fun load(key: String): String = readableDatabase.rawQuery(\"SELECT val FROM kv_store WHERE key_name = ?\", arrayOf(key)).use {")
        appendLine("        if (it.moveToFirst()) it.getString(0) ?: \"\" else \"\"")
        appendLine("    }")
        appendLine("    fun remove(key: String) { writableDatabase.execSQL(\"DELETE FROM kv_store WHERE key_name = ?\", arrayOf(key)) }")
        appendLine("}")
    }

    private fun generateActivityKt(
        pkg: String,
        project: BuilderProject,
        screen: AppScreen,
        className: String,
        layoutName: String
    ): String {
        val blockMap = screen.logicProgram.blocks.associateBy { it.id }
        val openEvents = screen.logicProgram.blocks.filter { it.typeId == "evt_screen_open" || it.typeId == "evt_app_start" }
        val clickEvents = screen.logicProgram.blocks.filter { it.typeId == "evt_click" }

        return buildString {
            appendLine("package $pkg")
            appendLine()
            appendLine("import android.content.*")
            appendLine("import android.graphics.Color")
            appendLine("import android.os.*")
            appendLine("import android.widget.*")
            appendLine("import androidx.appcompat.app.AlertDialog")
            appendLine("import androidx.appcompat.app.AppCompatActivity")
            appendLine("import kotlinx.coroutines.*")
            appendLine("import okhttp3.*")
            appendLine("import org.json.JSONObject")
            appendLine()
            appendLine("class $className : AppCompatActivity() {")
            appendLine("    private val uiScope = CoroutineScope(Dispatchers.Main + SupervisorJob())")
            appendLine("    private val httpClient = OkHttpClient()")
            appendLine("    private lateinit var db: LocalDbHelper")
            appendLine()
            appendLine("    override fun onCreate(savedInstanceState: Bundle?) {")
            appendLine("        super.onCreate(savedInstanceState)")
            appendLine("        setContentView(R.layout.$layoutName)")
            appendLine("        db = LocalDbHelper(this)")
            appendLine("        intent.extras?.keySet()?.forEach { k ->")
            appendLine("            AppRuntimeStore.vars[\"param_\$k\"] = intent.extras?.getString(k).orEmpty()")
            appendLine("        }")
            appendLine()
            openEvents.forEach { evt ->
                emitBlockChainKt(evt.nextBlockId, blockMap, project, "        ", this)
            }
            clickEvents.forEach { evt ->
                val vId = sanitizeIdentifier(evt.inputs["viewId"].orEmpty(), "view")
                appendLine("        findViewById<android.view.View>(R.id.$vId)?.setOnClickListener {")
                emitBlockChainKt(evt.nextBlockId, blockMap, project, "            ", this)
                appendLine("        }")
            }
            appendLine("    }")
            appendLine()
            appendLine("    override fun onDestroy() {")
            appendLine("        super.onDestroy()")
            appendLine("        uiScope.cancel()")
            appendLine("    }")
            appendLine("}")
        }
    }

    private fun emitBlockChainKt(
        startId: String?,
        blockMap: Map<String, LogicBlock>,
        project: BuilderProject,
        indent: String,
        sb: StringBuilder,
        visited: Set<String> = emptySet()
    ) {
        var cur = startId
        val seen = visited.toMutableSet()
        while (cur != null && cur !in seen) {
            seen.add(cur)
            val b = blockMap[cur] ?: break
            when (b.typeId) {
                "var_set", "var_declare" -> {
                    val n = escapeKt(b.inputs["name"].orEmpty())
                    val v = escapeKt(b.inputs["value"].orEmpty())
                    sb.appendLine("${indent}AppRuntimeStore.vars[\"$n\"] = AppRuntimeStore.interpolate(\"$v\")")
                }
                "var_change" -> {
                    val n = escapeKt(b.inputs["name"].orEmpty())
                    val d = b.inputs["delta"]?.toDoubleOrNull() ?: 1.0
                    sb.appendLine("${indent}run { val curV = AppRuntimeStore.vars[\"$n\"]?.toDoubleOrNull() ?: 0.0; AppRuntimeStore.vars[\"$n\"] = (curV + $d).let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() } }")
                }
                "ui_set_text" -> {
                    val vId = sanitizeIdentifier(b.inputs["viewId"].orEmpty(), "txt")
                    val txt = escapeKt(b.inputs["text"].orEmpty())
                    sb.appendLine("${indent}findViewById<TextView>(R.id.$vId)?.text = AppRuntimeStore.interpolate(\"$txt\")")
                }
                "ui_get_input" -> {
                    val vId = sanitizeIdentifier(b.inputs["viewId"].orEmpty(), "edt")
                    val dest = escapeKt(b.inputs["dest"].orEmpty())
                    sb.appendLine("${indent}AppRuntimeStore.vars[\"$dest\"] = findViewById<EditText>(R.id.$vId)?.text?.toString().orEmpty()")
                }
                "ui_toast" -> {
                    val msg = escapeKt(b.inputs["message"].orEmpty())
                    sb.appendLine("${indent}Toast.makeText(this, AppRuntimeStore.interpolate(\"$msg\"), Toast.LENGTH_SHORT).show()")
                }
                "ui_dialog" -> {
                    val t = escapeKt(b.inputs["title"].orEmpty())
                    val m = escapeKt(b.inputs["message"].orEmpty())
                    sb.appendLine("${indent}AlertDialog.Builder(this).setTitle(AppRuntimeStore.interpolate(\"$t\")).setMessage(AppRuntimeStore.interpolate(\"$m\")).setPositiveButton(\"تایید\", null).show()")
                }
                "ui_open_screen" -> {
                    val targetName = b.inputs["screenName"].orEmpty()
                    val targetScreen = project.screens.firstOrNull { it.name.equals(targetName, true) }
                    val targetClass = "${sanitizeClassName(targetScreen?.name ?: targetName)}Activity"
                    val key = escapeKt(b.inputs["extraKey"].orEmpty())
                    val valTpl = escapeKt(b.inputs["extraValue"].orEmpty())
                    sb.appendLine("${indent}startActivity(Intent(this, $targetClass::class.java).apply {")
                    if (key.isNotEmpty()) sb.appendLine("$indent    putExtra(\"$key\", AppRuntimeStore.interpolate(\"$valTpl\"))")
                    sb.appendLine("$indent})")
                }
                "ctrl_if", "ctrl_else_if" -> {
                    val l = escapeKt(b.inputs["left"].orEmpty())
                    val op = b.inputs["op"] ?: "=="
                    val r = escapeKt(b.inputs["right"].orEmpty())
                    val condExpr = when (op.trim()) {
                        ">", "<", ">=", "<=" -> "(AppRuntimeStore.interpolate(\"$l\").toDoubleOrNull() ?: 0.0) $op (AppRuntimeStore.interpolate(\"$r\").toDoubleOrNull() ?: 0.0)"
                        "!=" -> "AppRuntimeStore.interpolate(\"$l\") != AppRuntimeStore.interpolate(\"$r\")"
                        else -> "AppRuntimeStore.interpolate(\"$l\") == AppRuntimeStore.interpolate(\"$r\")"
                    }
                    sb.appendLine("${indent}if ($condExpr) {")
                    emitBlockChainKt(b.branchYesBlockId, blockMap, project, "$indent    ", sb, seen)
                    if (b.branchNoBlockId != null) {
                        sb.appendLine("$indent} else {")
                        emitBlockChainKt(b.branchNoBlockId, blockMap, project, "$indent    ", sb, seen)
                    }
                    sb.appendLine("$indent}")
                }
                "ctrl_repeat" -> {
                    val cnt = b.inputs["count"]?.toIntOrNull() ?: 1
                    sb.appendLine("${indent}repeat($cnt) {")
                    emitBlockChainKt(b.branchYesBlockId, blockMap, project, "$indent    ", sb, seen)
                    sb.appendLine("$indent}")
                }
                "db_save" -> {
                    val k = escapeKt(b.inputs["table"].orEmpty())
                    val v = escapeKt(b.inputs["value"].orEmpty())
                    sb.appendLine("${indent}db.save(AppRuntimeStore.interpolate(\"$k\"), AppRuntimeStore.interpolate(\"$v\"))")
                }
                "db_load" -> {
                    val k = escapeKt(b.inputs["table"].orEmpty())
                    val dest = escapeKt(b.inputs["dest"].orEmpty())
                    sb.appendLine("${indent}AppRuntimeStore.vars[\"$dest\"] = db.load(AppRuntimeStore.interpolate(\"$k\"))")
                }
                "dev_vibrate" -> {
                    val ms = b.inputs["ms"]?.toLongOrNull() ?: 100L
                    sb.appendLine("${indent}(getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator)?.vibrate(VibrationEffect.createOneShot($ms, VibrationEffect.DEFAULT_AMPLITUDE))")
                }
                "dev_clipboard" -> {
                    val txt = escapeKt(b.inputs["text"].orEmpty())
                    sb.appendLine("${indent}(getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText(\"app\", AppRuntimeStore.interpolate(\"$txt\")))")
                }
                "net_http_get" -> {
                    val url = escapeKt(b.inputs["url"].orEmpty())
                    val respVar = escapeKt(b.inputs["responseVar"] ?: "apiResponse")
                    sb.appendLine("${indent}uiScope.launch(Dispatchers.IO) {")
                    sb.appendLine("$indent    try {")
                    sb.appendLine("$indent        val req = Request.Builder().url(AppRuntimeStore.interpolate(\"$url\")).build()")
                    sb.appendLine("$indent        httpClient.newCall(req).execute().use { r -> AppRuntimeStore.vars[\"$respVar\"] = r.body?.string().orEmpty() }")
                    sb.appendLine("$indent        withContext(Dispatchers.Main) {")
                    emitBlockChainKt(b.branchYesBlockId, blockMap, project, "$indent            ", sb, seen)
                    sb.appendLine("$indent        }")
                    sb.appendLine("$indent    } catch (_: Exception) {")
                    sb.appendLine("$indent        withContext(Dispatchers.Main) {")
                    emitBlockChainKt(b.branchNoBlockId, blockMap, project, "$indent            ", sb, seen)
                    sb.appendLine("$indent        }")
                    sb.appendLine("$indent    }")
                    sb.appendLine("$indent}")
                }
                "net_parse_json" -> {
                    val jVar = escapeKt(b.inputs["jsonVar"].orEmpty())
                    val key = escapeKt(b.inputs["key"].orEmpty())
                    val dest = escapeKt(b.inputs["dest"] ?: "parsed")
                    sb.appendLine("${indent}AppRuntimeStore.vars[\"$dest\"] = runCatching { JSONObject(AppRuntimeStore.interpolate(\"$jVar\")).optString(\"$key\") }.getOrDefault(\"\")")
                }
                "err_log" -> {
                    val msg = escapeKt(b.inputs["message"].orEmpty())
                    sb.appendLine("${indent}android.util.Log.d(\"GerehSazApp\", AppRuntimeStore.interpolate(\"$msg\"))")
                }
            }
            cur = b.nextBlockId
        }
    }

    private fun sanitizeIdentifier(raw: String, fallback: String): String {
        val clean = raw.replace(Regex("[^a-zA-Z0-9_]"), "_")
        return if (clean.isBlank() || clean.first().isDigit()) fallback else clean
    }

    private fun sanitizeFileName(raw: String): String =
        raw.lowercase().replace(Regex("[^a-z0-9_]"), "_").ifBlank { "main" }

    private fun sanitizeClassName(raw: String): String {
        val clean = raw.replace(Regex("[^a-zA-Z0-9]"), "")
        return clean.replaceFirstChar { it.uppercase() }.ifBlank { "Main" }
    }

    private fun escapeXml(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    private fun escapeKt(s: String): String = s
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")
        .replace("\n", "\\n")

    private fun normalizeColorHex(hex: String, fallback: String): String {
        val clean = hex.trim()
        return if (Regex("^#([0-9A-Fa-f]{6}|[0-9A-Fa-f]{8})$").matches(clean)) clean else fallback
    }
}
