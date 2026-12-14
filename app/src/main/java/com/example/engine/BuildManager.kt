package com.example.engine

import android.content.Context
import android.net.Uri
import com.example.model.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class BuildDiagnostic(
    val isError: Boolean,
    val titleFa: String,
    val detailFa: String,
    val fixSuggestionFa: String
)

data class BuildPipelineState(
    val isBuilding: Boolean = false,
    val currentStageIndex: Int = 0,
    val totalStages: Int = 10,
    val stageNameFa: String = "",
    val logs: List<String> = emptyList(),
    val diagnostics: List<BuildDiagnostic> = emptyList(),
    val generatedZipFile: File? = null,
    val downloadedApkFile: File? = null,
    val lastStatus: BuildStatus? = null
)

class BuildManager(private val context: Context) {

    private val _state = MutableStateFlow(BuildPipelineState())
    val state: StateFlow<BuildPipelineState> = _state.asStateFlow()

    private var buildJob: Job? = null

    private val stages = listOf(
        "۱. دریافت ساختار UI و صفحات",
        "۲. استخراج منطق بلوک‌ها و فلوچارت",
        "۳. اعتبارسنجی کامل پروژه و شناسه‌ها",
        "۴. تبدیل گراف منطقی به AST اجرایی معتبر",
        "۵. تولید منابع XML، رشته‌ها و Manifest",
        "۶. تولید کد Kotlin Native و SQLite/HTTP",
        "۷. پیکربندی ساختار استاندارد Gradle پروژه",
        "۸. بسته‌بندی پروژه آماده بیلد (ZIP Bundle)",
        "۹. ارسال/اجرای کامپایل در میزبان Gradle یا بررسی امضا",
        "۱۰. اعتبارسنجی نهایی و ثبت در تاریخچه بیلد"
    )

    fun startBuild(
        project: BuilderProject,
        remoteServerUrl: String,
        githubRepository: String,
        githubPersonalAccessToken: String,
        scope: CoroutineScope,
        onFinished: (BuildRecord) -> Unit
    ) {
        buildJob?.cancel()
        buildJob = scope.launch {
            val startMs = System.currentTimeMillis()
            val logs = mutableListOf<String>()

            fun pushLog(idx: Int, msg: String) {
                logs += msg
                _state.update {
                    it.copy(
                        isBuilding = true,
                        currentStageIndex = idx,
                        stageNameFa = stages.getOrElse(idx - 1) { "" },
                        logs = logs.toList(),
                        diagnostics = emptyList(),
                        generatedZipFile = null,
                        downloadedApkFile = null,
                        lastStatus = null
                    )
                }
            }

            try {
                pushLog(1, "خواندن ${project.screens.size} صفحه و ${project.screens.sumOf { it.components.size }} المان رابط کاربری...")
                delay(120)

                val totalBlocks = project.screens.sumOf { it.logicProgram.blocks.size }
                pushLog(2, "تحلیل $totalBlocks بلوک منطقی و گره‌های فلوچارت...")
                delay(120)

                pushLog(3, "بررسی اعتبار Application ID، SDK و یکتایی شناسه‌های View...")
                val diagnostics = validateProject(project)
                val errors = diagnostics.filter { it.isError }
                if (errors.isNotEmpty()) {
                    logs += "❌ ${errors.size} خطای بحرانی در اعتبارسنجی یافت شد."
                    val record = BuildRecord(
                        versionName = project.buildConfig.versionName,
                        versionCode = project.buildConfig.versionCode,
                        isRelease = project.buildConfig.releaseMode,
                        status = BuildStatus.FAILED,
                        durationMs = System.currentTimeMillis() - startMs,
                        summaryMessage = errors.first().titleFa
                    )
                    _state.update {
                        it.copy(
                            isBuilding = false,
                            diagnostics = diagnostics,
                            logs = logs.toList(),
                            lastStatus = BuildStatus.FAILED
                        )
                    }
                    onFinished(record)
                    return@launch
                }

                pushLog(4, "همگام‌سازی AST بلوک‌ها و گره‌های فلوچارت...")
                delay(100)

                pushLog(5, "تولید AndroidManifest.xml و فایل‌های XML لایه‌ها...")
                val generatedFiles = withContext(Dispatchers.Default) {
                    AndroidCodeGenerator.generateProjectFiles(project)
                }
                delay(120)

                pushLog(6, "تولید ${generatedFiles.count { it.language == "kotlin" }} فایل کد Kotlin Native...")
                val buildDir = File(context.filesDir, "builds/${project.id}").apply {
                    deleteRecursively()
                    mkdirs()
                }
                withContext(Dispatchers.IO) {
                    generatedFiles.forEach { gf ->
                        val out = File(buildDir, gf.path)
                        out.parentFile?.mkdirs()
                        out.writeText(gf.content, Charsets.UTF_8)
                    }
                }

                pushLog(7, "ایجاد ساختار Gradle (build.gradle.kts, settings.gradle.kts, CI Workflow)...")
                delay(120)

                pushLog(8, "ساخت بسته فشرده استاندارد پروژه اندروید (.zip)...")
                val zipFile = File(context.filesDir, "builds/${sanitizeFile(project.name)}_android_project.zip")
                withContext(Dispatchers.IO) {
                    zipDirectory(buildDir, zipFile)
                }
                logs += "✔ بسته پروژه در ${zipFile.name} (${zipFile.length() / 1024} KB) ایجاد شد."

                pushLog(9, "بررسی اتصال سرور بیلد Gradle و پیکربندی امضای دیجیتال...")
                var apkFile: File? = null
                var finalStatus = BuildStatus.SUCCESS
                var summary = "پروژه استاندارد اندروید با موفقیت تولید و بسته‌بندی شد"

                if (githubRepository.isNotBlank() && githubPersonalAccessToken.isNotBlank()) {
                    logs += "ارسال سورس پروژه به $githubRepository برای کامپایل GitHub Actions..."
                    val result = GitHubActionsBuildService(context).buildGeneratedProject(
                        repositoryInput = githubRepository,
                        tokenInput = githubPersonalAccessToken,
                        generatedFiles = generatedFiles,
                        config = project.buildConfig,
                        onLog = { message ->
                            logs += message
                            _state.update { it.copy(logs = logs.toList(), stageNameFa = "بیلد ابری GitHub Actions") }
                        }
                    )
                    apkFile = result.apkFile
                    logs += "✔ Workflow موفق شد: ${result.workflowUrl}"
                    summary = "APK واقعی با GitHub Actions کامپایل و به گوشی دریافت شد"
                    finalStatus = BuildStatus.SUCCESS
                } else if (remoteServerUrl.isNotBlank()) {
                    logs += "در حال ارسال پروژه به سرور بیلد: $remoteServerUrl ..."
                    val remoteResult = uploadToRemoteBuildServer(remoteServerUrl, zipFile, project.buildConfig)
                    if (remoteResult.isSuccess) {
                        apkFile = remoteResult.getOrNull()
                        logs += "✔ فایل APK واقعی از سرور بیلد دریافت شد: ${apkFile?.name}"
                        summary = "فایل APK از سرور بیلد کامپایل و دریافت شد"
                    } else {
                        logs += "⚠ ارتباط با سرور بیلد برقرار نشد (${remoteResult.exceptionOrNull()?.message}). خروجی ZIP آماده کامپایل محلی است."
                        finalStatus = BuildStatus.REMOTE_QUEUED
                        summary = "پروژه Android Native تولید شد؛ تنظیم GitHub Actions یا سرور بیلد لازم است"
                    }
                } else {
                    logs += "ℹ ZIP سورس ساخته شد؛ برای دریافت APK واقعی، مخزن GitHub و توکن دارای مجوز را در تنظیمات وارد کنید."
                    finalStatus = BuildStatus.REMOTE_QUEUED
                    summary = "سورس Android Native آماده شد؛ بیلد APK هنوز اجرا نشده است"
                }

                pushLog(10, "تکمیل عملیات و ثبت در تاریخچه بیلد.")
                val record = BuildRecord(
                    versionName = project.buildConfig.versionName,
                    versionCode = project.buildConfig.versionCode,
                    isRelease = project.buildConfig.releaseMode,
                    status = finalStatus,
                    outputZipPath = zipFile.absolutePath,
                    outputApkPath = apkFile?.absolutePath.orEmpty(),
                    durationMs = System.currentTimeMillis() - startMs,
                    summaryMessage = summary
                )
                _state.update {
                    it.copy(
                        isBuilding = false,
                        currentStageIndex = 10,
                        logs = logs.toList(),
                        diagnostics = diagnostics,
                        generatedZipFile = zipFile,
                        downloadedApkFile = apkFile,
                        lastStatus = finalStatus
                    )
                }
                onFinished(record)
            } catch (e: CancellationException) {
                logs += "⛔ عملیات بیلد توسط کاربر لغو شد."
                val record = BuildRecord(
                    versionName = project.buildConfig.versionName,
                    versionCode = project.buildConfig.versionCode,
                    isRelease = project.buildConfig.releaseMode,
                    status = BuildStatus.CANCELLED,
                    durationMs = System.currentTimeMillis() - startMs,
                    summaryMessage = "لغو شده توسط کاربر"
                )
                _state.update {
                    it.copy(isBuilding = false, logs = logs.toList(), lastStatus = BuildStatus.CANCELLED)
                }
                onFinished(record)
            } catch (e: Exception) {
                val message = e.message ?: "خطای نامشخص در فرایند ساخت APK"
                logs += "❌ خطا: $message"
                val record = BuildRecord(
                    versionName = project.buildConfig.versionName,
                    versionCode = project.buildConfig.versionCode,
                    isRelease = project.buildConfig.releaseMode,
                    status = BuildStatus.FAILED,
                    outputZipPath = "",
                    outputApkPath = "",
                    durationMs = System.currentTimeMillis() - startMs,
                    summaryMessage = message.take(180)
                )
                _state.update {
                    it.copy(isBuilding = false, logs = logs.toList(), lastStatus = BuildStatus.FAILED, currentStageIndex = 10)
                }
                onFinished(record)
            }
        }
    }

    fun cancelBuild() {
        buildJob?.cancel()
    }

    fun exportZipToUri(sourceZip: File, destUri: Uri): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(destUri)?.use { os ->
            sourceZip.inputStream().use { input -> input.copyTo(os) }
        } ?: error("دسترسی به مسیر خروجی ممکن نیست")
    }

    fun exportApkToUri(sourceApk: File, destUri: Uri): Result<Unit> = runCatching {
        require(sourceApk.exists() && sourceApk.length() > 0L) { "فایل APK پیدا نشد یا خالی است." }
        context.contentResolver.openOutputStream(destUri)?.use { output ->
            sourceApk.inputStream().use { input -> input.copyTo(output) }
        } ?: error("دسترسی به محل ذخیره APK ممکن نیست")
    }

    fun validateProject(project: BuilderProject): List<BuildDiagnostic> {
        val list = mutableListOf<BuildDiagnostic>()
        val pkgRegex = Regex("^[a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*)+$")
        if (!pkgRegex.matches(project.buildConfig.applicationId)) {
            list += BuildDiagnostic(
                isError = true,
                titleFa = "فرمت Application ID نامعتبر است",
                detailFa = "شناسه فعلی «${project.buildConfig.applicationId}» استاندارد پکیج اندروید نیست.",
                fixSuggestionFa = "از فرمت چندبخشی حروف کوچک استفاده کنید، مانند: com.company.myapp"
            )
        }
        if (project.buildConfig.minSdk > project.buildConfig.targetSdk) {
            list += BuildDiagnostic(
                isError = true,
                titleFa = "نسخه minSdk از targetSdk بیشتر است",
                detailFa = "minSdk=${project.buildConfig.minSdk} نمی‌تواند بزرگ‌تر از targetSdk=${project.buildConfig.targetSdk} باشد.",
                fixSuggestionFa = "مقدار minSdk را روی 24 و targetSdk را روی 35 تنظیم کنید."
            )
        }
        if (project.screens.none { it.id == project.startScreenId }) {
            list += BuildDiagnostic(
                isError = true,
                titleFa = "صفحه شروع (Launcher) مشخص نیست",
                detailFa = "هیچ صفحه‌ای به‌عنوان صفحه آغازین برنامه انتخاب نشده است.",
                fixSuggestionFa = "در بخش مدیریت صفحات، یک صفحه را به‌عنوان صفحه شروع انتخاب کنید."
            )
        }
        project.screens.forEach { scr ->
            val duplicateIds = scr.components.groupBy { it.viewId }.filter { it.value.size > 1 }.keys
            if (duplicateIds.isNotEmpty()) {
                list += BuildDiagnostic(
                    isError = true,
                    titleFa = "شناسه تکراری در صفحه ${scr.name}",
                    detailFa = "شناسه المان‌های ${duplicateIds.joinToString()} تکراری است و باعث خطای کامپایل XML می‌شود.",
                    fixSuggestionFa = "در پنل Properties طراح UI، برای هر المان یک viewId یکتا بگذارید."
                )
            }
            val flowIssues = LogicSyncEngine.validateFlowchart(scr.logicProgram)
            flowIssues.filter { it.severityError }.forEach { fi ->
                list += BuildDiagnostic(
                    isError = false,
                    titleFa = "هشدار فلوچارت در ${scr.name}",
                    detailFa = fi.messageFa,
                    fixSuggestionFa = "در ویرایشگر فلوچارت گره شروع یا رویداد اضافه کنید."
                )
            }
        }
        if (project.buildConfig.releaseMode && !project.buildConfig.keystoreConfigured) {
            list += BuildDiagnostic(
                isError = false,
                titleFa = "امضای دیجیتال Release تنظیم نشده",
                detailFa = "حالت Release فعال است اما نام کلید/فایل Keystore پیکربندی نشده است.",
                fixSuggestionFa = "در تنظیمات امضای دیجیتال نام Alias و مشخصات Keystore را ثبت کنید."
            )
        }
        return list
    }

    private suspend fun uploadToRemoteBuildServer(
        serverUrl: String,
        zipFile: File,
        config: AndroidBuildConfig
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = serverUrl.trimEnd('/') + "/api/build-apk"
            val client = OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(120, TimeUnit.SECONDS)
                .build()
            val body = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("release", config.releaseMode.toString())
                .addFormDataPart("applicationId", config.applicationId)
                .addFormDataPart(
                    "projectZip",
                    zipFile.name,
                    zipFile.asRequestBody("application/zip".toMediaType())
                )
                .build()
            val req = Request.Builder().url(cleanUrl).post(body).build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val outApk = File(zipFile.parentFile, "${config.applicationId}_${config.versionName}.apk")
                resp.body?.byteStream()?.use { input ->
                    FileOutputStream(outApk).use { out -> input.copyTo(out) }
                } ?: error("پاسخ خالی از سرور")
                outApk
            }
        }
    }

    private fun zipDirectory(sourceDir: File, destZip: File) {
        destZip.parentFile?.mkdirs()
        ZipOutputStream(BufferedOutputStream(FileOutputStream(destZip))).use { zos ->
            sourceDir.walkTopDown().filter { it.isFile }.forEach { file ->
                val rel = file.relativeTo(sourceDir).path.replace("\\", "/")
                zos.putNextEntry(ZipEntry(rel))
                file.inputStream().use { it.copyTo(zos) }
                zos.closeEntry()
            }
        }
    }

    private fun sanitizeFile(s: String) = s.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "project" }
}
