package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.engine.AndroidCodeGenerator
import com.example.engine.BuildPipelineState
import com.example.model.AndroidBuildConfig
import com.example.model.BuildStatus
import com.example.model.BuilderProject
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun BuildCenterScreen(
    project: BuilderProject,
    buildState: BuildPipelineState,
    remoteServerUrl: String,
    githubRepository: String,
    githubConfigured: Boolean,
    onUpdateBuildConfig: (AndroidBuildConfig) -> Unit,
    onStartBuild: () -> Unit,
    onCancelBuild: () -> Unit,
    onExportZipUri: (android.net.Uri) -> Unit,
    onExportApkUri: (android.net.Uri) -> Unit,
    onOpenSettings: () -> Unit
) {
    var activeSubTab by remember { mutableIntStateOf(0) }
    val generatedFiles = remember(project) { AndroidCodeGenerator.generateProjectFiles(project) }
    var selectedFilePath by remember(generatedFiles) {
        mutableStateOf(generatedFiles.firstOrNull { it.path.endsWith("Activity.kt") }?.path ?: generatedFiles.first().path)
    }
    var showArchitectureDialog by remember { mutableStateOf(false) }

    val saveZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) onExportZipUri(uri)
    }
    val saveApkLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")
    ) { uri ->
        if (uri != null) onExportApkUri(uri)
    }

    Column(Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = activeSubTab) {
            Tab(
                selected = activeSubTab == 0,
                onClick = { activeSubTab = 0 },
                text = { Text("کامپایل و خروجی APK") },
                icon = { Icon(Icons.Default.Build, contentDescription = null) }
            )
            Tab(
                selected = activeSubTab == 1,
                onClick = { activeSubTab = 1 },
                text = { Text("سورس کاتلین و XML (${generatedFiles.size})") },
                icon = { Icon(Icons.Default.Code, contentDescription = null) }
            )
        }

        if (activeSubTab == 0) {
            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                // Transparent Architecture Info Banner
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Column(Modifier.weight(1f)) {
                                Text("سیستم تولید واقعی Android Native", fontWeight = FontWeight.Bold)
                                Text(
                                    if (githubConfigured)
                                        "بیلد ابری فعال است: $githubRepository؛ پس از ساخت، APK واقعی از GitHub Actions به گوشی دریافت می‌شود."
                                    else if (remoteServerUrl.isNotBlank())
                                        "متصل به سرور بیلد Gradle: $remoteServerUrl"
                                    else
                                        "برای کامپایل واقعی، مخزن GitHub و توکن دارای مجوز را در تنظیمات وارد کنید.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            TextButton(onClick = { showArchitectureDialog = true }) { Text("جزئیات") }
                        }
                    }
                }

                // Build Configuration Card
                item {
                    val cfg = project.buildConfig
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("پیکربندی بیلد و امضای اندروید", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            OutlinedTextField(
                                value = cfg.applicationId,
                                onValueChange = { onUpdateBuildConfig(cfg.copy(applicationId = it.trim())) },
                                label = { Text("Application ID (Package Name)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = cfg.versionName,
                                    onValueChange = { onUpdateBuildConfig(cfg.copy(versionName = it.trim())) },
                                    label = { Text("Version Name") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = cfg.versionCode.toString(),
                                    onValueChange = {
                                        onUpdateBuildConfig(cfg.copy(versionCode = it.toIntOrNull()?.coerceAtLeast(1) ?: 1))
                                    },
                                    label = { Text("Version Code") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = cfg.minSdk.toString(),
                                    onValueChange = {
                                        onUpdateBuildConfig(cfg.copy(minSdk = it.toIntOrNull()?.coerceIn(21, 35) ?: cfg.minSdk))
                                    },
                                    label = { Text("Min SDK") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = cfg.targetSdk.toString(),
                                    onValueChange = {
                                        onUpdateBuildConfig(cfg.copy(targetSdk = it.toIntOrNull()?.coerceIn(24, 36) ?: cfg.targetSdk))
                                    },
                                    label = { Text("Target SDK") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("حالت ساخت Release (با امضای دیجیتال)")
                                Switch(
                                    checked = cfg.releaseMode,
                                    onCheckedChange = { onUpdateBuildConfig(cfg.copy(releaseMode = it)) }
                                )
                            }
                            if (cfg.releaseMode) {
                                OutlinedTextField(
                                    value = cfg.keystoreAlias,
                                    onValueChange = {
                                        onUpdateBuildConfig(cfg.copy(keystoreAlias = it, keystoreConfigured = it.isNotBlank()))
                                    },
                                    label = { Text("Keystore Key Alias (رمز عبور ذخیره نمی‌شود)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("تولید خروجی AAB (Google Play Bundle)")
                                    Switch(
                                        checked = cfg.generateAab,
                                        onCheckedChange = { onUpdateBuildConfig(cfg.copy(generateAab = it)) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Build Action & Progress
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = onStartBuild,
                                    enabled = !buildState.isBuilding,
                                    modifier = Modifier.weight(1f).testTag("start_build_btn")
                                ) {
                                    Icon(Icons.Default.RocketLaunch, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (buildState.isBuilding) "در حال ساخت..." else "شروع کامپایل و ساخت")
                                }
                                if (buildState.isBuilding) {
                                    OutlinedButton(onClick = onCancelBuild) {
                                        Text("لغو")
                                    }
                                }
                            }

                            if (buildState.isBuilding || buildState.currentStageIndex > 0) {
                                LinearProgressIndicator(
                                    progress = { buildState.currentStageIndex / buildState.totalStages.toFloat() },
                                    modifier = Modifier.fillMaxWidth().height(8.dp)
                                )
                                Text(
                                    "${buildState.currentStageIndex}/${buildState.totalStages}: ${buildState.stageNameFa}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            buildState.generatedZipFile?.let { zip ->
                                Button(
                                    onClick = { saveZipLauncher.launch(zip.name) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
                                    modifier = Modifier.fillMaxWidth().testTag("export_gradle_zip_btn")
                                ) {
                                    Icon(Icons.Default.Download, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("دریافت فایل پروژه Gradle/Kotlin (${zip.length() / 1024} KB)")
                                }
                            }

                            buildState.downloadedApkFile?.let { apk ->
                                Button(
                                    onClick = { saveApkLauncher.launch(apk.name) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF15803D)),
                                    modifier = Modifier.fillMaxWidth().testTag("download_real_apk_btn")
                                ) {
                                    Icon(Icons.Default.Android, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("دریافت APK واقعی و قابل نصب (${apk.length() / 1024} KB)")
                                }
                                Text(
                                    "فایل توسط Gradle روی GitHub ساخته و به گوشی دانلود شده است. برای نصب، فایل ذخیره‌شده را باز کنید.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (!githubConfigured && remoteServerUrl.isBlank()) {
                                OutlinedButton(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth()) {
                                    Icon(Icons.Default.CloudUpload, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("اتصال GitHub برای ساخت APK روی موبایل")
                                }
                            }
                        }
                    }
                }

                // Diagnostics & Fix Suggestions
                if (buildState.diagnostics.isNotEmpty()) {
                    item {
                        Text("گزارش اعتبارسنجی و خطاها", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    items(buildState.diagnostics) { diag ->
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (diag.isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer
                            )
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(diag.titleFa, fontWeight = FontWeight.Bold)
                                Text(diag.detailFa, style = MaterialTheme.typography.bodySmall)
                                Text("راهکار: ${diag.fixSuggestionFa}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }

                // Live Compiler Log Output
                if (buildState.logs.isNotEmpty()) {
                    item {
                        Surface(
                            color = Color(0xFF0F172A),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("خروجی مراحل Build:", color = Color(0xFF38BDF8), style = MaterialTheme.typography.labelLarge)
                                buildState.logs.forEach { line ->
                                    Text(line, color = Color(0xFFE2E8F0), fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }

                // Build History
                if (project.buildHistory.isNotEmpty()) {
                    item {
                        Text("تاریخچه بیلدها (${project.buildHistory.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    items(project.buildHistory, key = { it.id }) { rec ->
                        val dateTxt = remember(rec.timestampMs) {
                            SimpleDateFormat("MM/dd HH:mm", Locale.US).format(Date(rec.timestampMs))
                        }
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Row(
                                Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text("v${rec.versionName} (${rec.versionCode}) • ${if (rec.isRelease) "Release" else "Debug"}", fontWeight = FontWeight.Bold)
                                    Text(rec.summaryMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        rec.status.labelFa,
                                        color = if (rec.status == BuildStatus.FAILED) MaterialTheme.colorScheme.error else Color(0xFF22C55E),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                    Text(dateTxt, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Generated Native Code Viewer
            val activeFile = generatedFiles.firstOrNull { it.path == selectedFilePath } ?: generatedFiles.first()
            Column(Modifier.fillMaxSize()) {
                LazyRow(
                    contentPadding = PaddingValues(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.background(MaterialTheme.colorScheme.surface)
                ) {
                    items(generatedFiles, key = { it.path }) { gf ->
                        FilterChip(
                            selected = gf.path == activeFile.path,
                            onClick = { selectedFilePath = gf.path },
                            label = { Text(gf.path.substringAfterLast('/'), fontFamily = JetBrainsMonoFontFamily) }
                        )
                    }
                }
                Surface(
                    color = Color(0xFF0B1120),
                    modifier = Modifier.weight(1f).fillMaxWidth()
                ) {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .horizontalScroll(rememberScrollState())
                            .padding(14.dp)
                    ) {
                        Text(
                            "// ${activeFile.path}",
                            color = Color(0xFF38BDF8),
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelMedium
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            activeFile.content,
                            color = Color(0xFFE2E8F0),
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }

    if (showArchitectureDialog) {
        AlertDialog(
            onDismissRequest = { showArchitectureDialog = false },
            title = { Text("معماری فنی و شفافیت کامپایل APK") },
            text = {
                Text(
                    "۱. کدساز واقعی اندروید: تمام صفحات، المان‌ها و بلوک‌های شما به سورس واقعی Kotlin، فایل‌های XML، AndroidManifest و پروژه استاندارد Gradle تبدیل می‌شوند.\n\n" +
                        "۲. محدودیت امنیتی سیستم‌عامل اندروید: روی گوشی‌های عادی بدون روت، اجرای ابزارهای سنگین دسکتاپی مثل JDK و Gradle به‌صورت مستقیم درون حافظه برنامه توسط سیاست‌های امنیتی اندروید (noexec) محدود است و ما هرگز یک فایل ساختگی را به جای APK واقعی تولید نمی‌کنیم.\n\n" +
                        "۳. دو مسیر تولید APK واقعی:\n" +
                        "• مسیر الف: دریافت فایل ZIP پروژه استاندارد (همراه با GitHub Actions) و اجرای ./gradlew assembleDebug.\n" +
                        "• مسیر ب: وارد کردن آدرس یک سرور بیلد Gradle در تنظیمات تا APK امضاشده مستقیماً دانلود شود.",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = { TextButton(onClick = { showArchitectureDialog = false }) { Text("متوجه شدم") } }
        )
    }
}
