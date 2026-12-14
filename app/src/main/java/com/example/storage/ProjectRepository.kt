package com.example.storage

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.example.engine.LogicSyncEngine
import com.example.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.*
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

private val Context.ideSettingsDataStore by preferencesDataStore(name = "gerehsaz_ide_settings")

class ProjectRepository(private val context: Context) {

    private val projectsDir: File by lazy {
        File(context.filesDir, "projects").apply { mkdirs() }
    }

    private val backupsDir: File by lazy {
        File(context.filesDir, "backups").apply { mkdirs() }
    }

    object SettingsKeys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_KEY = stringPreferencesKey("accent_key")
        val LANGUAGE = stringPreferencesKey("language")
        val SHOW_GRID = booleanPreferencesKey("show_grid")
        val AUTO_SAVE = booleanPreferencesKey("auto_save")
        val SNAP_TO_GRID = booleanPreferencesKey("snap_to_grid")
        val REMOTE_BUILD_URL = stringPreferencesKey("remote_build_url")
        val GITHUB_REPOSITORY = stringPreferencesKey("github_repository")
        val GITHUB_TOKEN = stringPreferencesKey("github_personal_access_token")
    }

    val settingsFlow: Flow<IdeSettings> = context.ideSettingsDataStore.data.map { prefs ->
        IdeSettings(
            themeMode = runCatching { ThemeMode.valueOf(prefs[SettingsKeys.THEME_MODE] ?: "") }
                .getOrDefault(ThemeMode.DARK),
            accentKey = prefs[SettingsKeys.ACCENT_KEY] ?: "indigo",
            language = runCatching { AppLanguage.valueOf(prefs[SettingsKeys.LANGUAGE] ?: "") }
                .getOrDefault(AppLanguage.FA),
            showGrid = prefs[SettingsKeys.SHOW_GRID] ?: true,
            autoSave = prefs[SettingsKeys.AUTO_SAVE] ?: true,
            snapToGrid = prefs[SettingsKeys.SNAP_TO_GRID] ?: true,
            remoteBuildServerUrl = prefs[SettingsKeys.REMOTE_BUILD_URL] ?: "",
            githubRepository = prefs[SettingsKeys.GITHUB_REPOSITORY] ?: "mohamadlatifiporir/flowchart",
            githubPersonalAccessToken = GitHubTokenVault.decrypt(prefs[SettingsKeys.GITHUB_TOKEN] ?: "")
        )
    }

    suspend fun updateSettings(settings: IdeSettings) {
        context.ideSettingsDataStore.edit { prefs ->
            prefs[SettingsKeys.THEME_MODE] = settings.themeMode.name
            prefs[SettingsKeys.ACCENT_KEY] = settings.accentKey
            prefs[SettingsKeys.LANGUAGE] = settings.language.name
            prefs[SettingsKeys.SHOW_GRID] = settings.showGrid
            prefs[SettingsKeys.AUTO_SAVE] = settings.autoSave
            prefs[SettingsKeys.SNAP_TO_GRID] = settings.snapToGrid
            prefs[SettingsKeys.REMOTE_BUILD_URL] = settings.remoteBuildServerUrl
            prefs[SettingsKeys.GITHUB_REPOSITORY] = settings.githubRepository
            prefs[SettingsKeys.GITHUB_TOKEN] = GitHubTokenVault.encrypt(settings.githubPersonalAccessToken)
        }
    }

    suspend fun loadAllProjects(): List<BuilderProject> = withContext(Dispatchers.IO) {
        val files = projectsDir.listFiles()?.filter { it.isDirectory } ?: emptyList()
        val loaded = files.mapNotNull { dir ->
            val jsonFile = File(dir, "project.json")
            if (jsonFile.exists()) {
                runCatching {
                    val project = ProjectJsonSerializer.fromJsonString(jsonFile.readText(Charsets.UTF_8))
                    ensureSyncedFlowcharts(project)
                }.getOrNull()
            } else null
        }.sortedByDescending { it.updatedAtMs }

        if (loaded.isEmpty()) {
            // Seed starter project on first launch
            val starter = ensureSyncedFlowcharts(
                ProjectTemplates.createFromTemplate(ProjectTemplates.TemplateKind.COUNTER)
            )
            saveProject(starter)
            listOf(starter)
        } else {
            loaded
        }
    }

    private fun ensureSyncedFlowcharts(project: BuilderProject): BuilderProject {
        val syncedScreens = project.screens.map { screen ->
            if (screen.logicProgram.blocks.isNotEmpty() && screen.logicProgram.flowNodes.isEmpty()) {
                screen.copy(logicProgram = LogicSyncEngine.syncBlocksToFlowchart(screen.logicProgram))
            } else {
                screen
            }
        }
        return project.copy(screens = syncedScreens)
    }

    suspend fun saveProject(project: BuilderProject): BuilderProject = withContext(Dispatchers.IO) {
        val updated = project.copy(updatedAtMs = System.currentTimeMillis())
        val dir = File(projectsDir, updated.id).apply { mkdirs() }
        val targetFile = File(dir, "project.json")
        val tmpFile = File(dir, "project.json.tmp")
        tmpFile.writeText(ProjectJsonSerializer.toJsonString(updated), Charsets.UTF_8)
        if (targetFile.exists()) targetFile.delete()
        tmpFile.renameTo(targetFile)
        updated
    }

    suspend fun deleteProject(projectId: String) = withContext(Dispatchers.IO) {
        File(projectsDir, projectId).deleteRecursively()
    }

    suspend fun duplicateProject(project: BuilderProject): BuilderProject = withContext(Dispatchers.IO) {
        val copy = project.copy(
            id = "proj_${UUID.randomUUID().toString().take(8)}",
            name = "${project.name} (کپی)",
            createdAtMs = System.currentTimeMillis(),
            updatedAtMs = System.currentTimeMillis()
        )
        saveProject(copy)
    }

    suspend fun exportProjectBundleToUri(project: BuilderProject, uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val json = ProjectJsonSerializer.toJsonString(project)
            context.contentResolver.openOutputStream(uri)?.use { os ->
                ZipOutputStream(BufferedOutputStream(os)).use { zos ->
                    zos.putNextEntry(ZipEntry("project.json"))
                    zos.write(json.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()
                }
            } ?: error("Cannot open output stream")
            Unit
        }
    }

    suspend fun importProjectFromUri(uri: Uri): Result<BuilderProject> = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: error("Cannot read selected file")
            val jsonText = if (bytes.size >= 2 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()) {
                // ZIP file
                var extracted: String? = null
                ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        if (entry.name.endsWith("project.json")) {
                            extracted = zis.readBytes().toString(Charsets.UTF_8)
                            break
                        }
                        entry = zis.nextEntry
                    }
                }
                extracted ?: error("فایل project.json در آرشیو یافت نشد")
            } else {
                bytes.toString(Charsets.UTF_8)
            }
            val parsed = ProjectJsonSerializer.fromJsonString(jsonText).copy(
                id = "proj_${UUID.randomUUID().toString().take(8)}",
                updatedAtMs = System.currentTimeMillis()
            )
            saveProject(ensureSyncedFlowcharts(parsed))
        }
    }

    suspend fun createBackupFile(): File = withContext(Dispatchers.IO) {
        val all = loadAllProjects()
        val outFile = File(backupsDir, "gerehsaz_backup_${System.currentTimeMillis()}.zip")
        ZipOutputStream(BufferedOutputStream(FileOutputStream(outFile))).use { zos ->
            all.forEach { proj ->
                zos.putNextEntry(ZipEntry("${proj.id}/project.json"))
                zos.write(ProjectJsonSerializer.toJsonString(proj).toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
        }
        outFile
    }

    suspend fun copyPickedResource(projectId: String, uri: Uri, displayName: String, kind: ResourceKind): ProjectResource =
        withContext(Dispatchers.IO) {
            val resDir = File(File(projectsDir, projectId), "assets").apply { mkdirs() }
            val safeName = displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val dest = File(resDir, "${System.currentTimeMillis()}_$safeName")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output -> input.copyTo(output) }
            }
            ProjectResource(
                name = displayName,
                kind = kind,
                uriOrPath = dest.absolutePath,
                sizeBytes = dest.length()
            )
        }
}
