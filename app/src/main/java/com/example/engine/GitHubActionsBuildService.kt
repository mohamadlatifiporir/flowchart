package com.example.engine

import android.content.Context
import android.util.Base64
import com.example.model.AndroidBuildConfig
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

data class GitHubApkBuildResult(val apkFile: File, val workflowUrl: String, val branchName: String)

class GitHubActionsBuildService(private val context: Context) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS).readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS).callTimeout(150, TimeUnit.SECONDS).build()
    private val jsonType = "application/vnd.github+json".toMediaType()
    private val apiBase = "https://api.github.com"

    suspend fun buildGeneratedProject(
        repositoryInput: String, tokenInput: String, generatedFiles: List<GeneratedFile>,
        config: AndroidBuildConfig, onLog: (String) -> Unit
    ): GitHubApkBuildResult {
        require(tokenInput.isNotBlank()) { "توکن GitHub وارد نشده است." }
        val repo = repositoryInput.trim().removePrefix("https://github.com/").trimEnd('/')
        require(Regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$").matches(repo)) {
            "نام مخزن باید به شکل owner/repository باشد."
        }
        require(generatedFiles.isNotEmpty()) { "هیچ سورسی برای بیلد تولید نشده است." }
        val token = tokenInput.trim()

        onLog("۱) بررسی دسترسی مخزن GitHub...")
        val info = api("GET", "$apiBase/repos/$repo", token)
        val defaultBranch = info.optString("default_branch").ifBlank { "main" }
        val ref = api("GET", "$apiBase/repos/$repo/git/ref/heads/${encodePath(defaultBranch)}", token)
        val parent = ref.getJSONObject("object").getString("sha")
        val parentCommit = api("GET", "$apiBase/repos/$repo/git/commits/$parent", token)
        val baseTree = parentCommit.getJSONObject("tree").getString("sha")

        onLog("۲) ارسال ${generatedFiles.size} فایل سورس...")
        val entries = JSONArray()
        generatedFiles.forEachIndexed { index, file ->
            val encoded = Base64.encodeToString(file.content.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
            val blob = api("POST", "$apiBase/repos/$repo/git/blobs", token,
                JSONObject().put("content", encoded).put("encoding", "base64"))
            entries.put(JSONObject()
                .put("path", "mobile-build-input/${file.path.trimStart('/')}")
                .put("mode", "100644").put("type", "blob").put("sha", blob.getString("sha")))
            if ((index + 1) % 5 == 0 || index == generatedFiles.lastIndex) {
                onLog("ارسال فایل‌ها: ${index + 1}/${generatedFiles.size}")
            }
        }

        onLog("۳) ثبت سورس در شاخهٔ موقت...")
        val tree = api("POST", "$apiBase/repos/$repo/git/trees", token,
            JSONObject().put("base_tree", baseTree).put("tree", entries))
        val commit = api("POST", "$apiBase/repos/$repo/git/commits", token,
            JSONObject().put("message", "Build generated Android app ${config.versionName}")
                .put("tree", tree.getString("sha")).put("parents", JSONArray().put(parent)))
        val branch = "mobile-build-${System.currentTimeMillis()}-${UUID.randomUUID().toString().take(6)}"
        api("POST", "$apiBase/repos/$repo/git/refs", token,
            JSONObject().put("ref", "refs/heads/$branch").put("sha", commit.getString("sha")))

        onLog("۴) شروع Workflow اندروید...")
        api("POST", "$apiBase/repos/$repo/actions/workflows/android-apk.yml/dispatches", token,
            JSONObject().put("ref", branch).put("inputs",
                JSONObject().put("project_path", "mobile-build-input").put("build_type", "debug")),
            allowEmptyResponse = true)

        onLog("۵) انتظار برای شروع بیلد روی GitHub...")
        var run: JSONObject? = null
        for (attempt in 0 until 36) {
            delay(5000)
            val data = api("GET",
                "$apiBase/repos/$repo/actions/workflows/android-apk.yml/runs?branch=$branch&event=workflow_dispatch&per_page=5",
                token)
            val runs = data.optJSONArray("workflow_runs") ?: JSONArray()
            for (i in 0 until runs.length()) {
                val candidate = runs.optJSONObject(i) ?: continue
                if (candidate.optString("head_branch") == branch) { run = candidate; break }
            }
            if (run != null) break
        }
        val workflowRun = run ?: error("GitHub درخواست را دریافت کرد اما اجرای Workflow پیدا نشد. شاخه: $branch")
        val runId = workflowRun.getLong("id")
        val workflowUrl = workflowRun.optString("html_url")
        onLog("۶) Gradle در GitHub در حال کامپایل است؛ اجرای شمارهٔ $runId")

        var completed: JSONObject? = null
        for (attempt in 0 until 240) {
            delay(5000)
            val current = api("GET", "$apiBase/repos/$repo/actions/runs/$runId", token)
            if (current.optString("status") == "completed") { completed = current; break }
            if (attempt % 6 == 5) onLog("بیلد هنوز در حال اجراست (${(attempt + 1) * 5} ثانیه)...")
        }
        val finalRun = completed ?: error("زمان انتظار بیلد به پایان رسید. گزارش: $workflowUrl")
        if (finalRun.optString("conclusion") != "success") {
            error("بیلد ناموفق بود (${finalRun.optString("conclusion")}). گزارش: $workflowUrl")
        }

        onLog("۷) دریافت Artifact...")
        val artifactsResponse = api("GET", "$apiBase/repos/$repo/actions/runs/$runId/artifacts", token)
        val artifacts = artifactsResponse.optJSONArray("artifacts") ?: JSONArray()
        var artifactId: Long? = null
        for (i in 0 until artifacts.length()) {
            val artifact = artifacts.optJSONObject(i) ?: continue
            if (artifact.optString("name") == "android-apk" && !artifact.optBoolean("expired")) {
                artifactId = artifact.optLong("id").takeIf { it > 0 }; break
            }
        }
        val id = artifactId ?: error("بیلد موفق بود اما Artifact به نام android-apk پیدا نشد: $workflowUrl")
        val outputDir = File(context.filesDir, "builds/github-apk").apply { mkdirs() }
        val archive = File(outputDir, "artifact-$runId.zip")
        downloadToFile("$apiBase/repos/$repo/actions/artifacts/$id/zip", token, archive)

        val apk = File(outputDir, "${safe(config.applicationId)}-${safe(config.versionName)}-$runId.apk")
        var found = false
        ZipInputStream(archive.inputStream().buffered()).use { input ->
            var entry = input.nextEntry
            while (entry != null) {
                if (!entry.isDirectory && entry.name.endsWith(".apk", true)) {
                    FileOutputStream(apk).use { output -> input.copyTo(output) }
                    found = true; break
                }
                input.closeEntry(); entry = input.nextEntry
            }
        }
        require(found && apk.exists() && apk.length() > 0L) { "فایل APK در Artifact پیدا نشد." }
        onLog("✔ APK واقعی دریافت شد: ${apk.name} (${apk.length() / 1024} KB)")
        runCatching { api("DELETE", "$apiBase/repos/$repo/git/refs/heads/$branch", token, allowEmptyResponse = true) }
        return GitHubApkBuildResult(apk, workflowUrl, branch)
    }

    private suspend fun api(
        method: String, url: String, token: String, body: JSONObject? = null,
        allowEmptyResponse: Boolean = false
    ): JSONObject = withContext(Dispatchers.IO) {
        val builder = Request.Builder().url(url)
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
        if (body != null) builder.method(method, body.toString().toRequestBody(jsonType))
        else builder.method(method, null)
        http.newCall(builder.build()).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val message = runCatching { JSONObject(text).optString("message") }.getOrNull()
                error("GitHub API ${response.code}: ${message ?: text.take(250)}")
            }
            if (text.isBlank()) {
                if (allowEmptyResponse) JSONObject() else error("پاسخ خالی از GitHub دریافت شد.")
            } else JSONObject(text)
        }
    }

    private suspend fun downloadToFile(url: String, token: String, target: File) =
        withContext(Dispatchers.IO) {
            val request = Request.Builder().url(url)
                .header("Authorization", "Bearer $token")
                .header("Accept", "application/vnd.github+json").get().build()
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("دریافت Artifact ناموفق بود: HTTP ${response.code}")
                val body = response.body ?: error("Artifact خالی است.")
                target.parentFile?.mkdirs()
                body.byteStream().use { input -> FileOutputStream(target).use { output -> input.copyTo(output) } }
            }
        }

    private fun encodePath(value: String) =
        java.net.URLEncoder.encode(value, "UTF-8").replace("+", "%20")
    private fun safe(value: String) = value.replace(Regex("[^A-Za-z0-9._-]"), "_").take(80).ifBlank { "app" }
}
