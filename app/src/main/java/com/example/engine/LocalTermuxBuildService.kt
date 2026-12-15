package com.example.engine

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.TimeoutCancellationException
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID
import java.util.zip.ZipFile
import kotlin.time.Duration.Companion.minutes

class LocalTermuxBuildService(private val context: Context) {
    suspend fun build(
        projectZip: File,
        applicationId: String,
        versionName: String,
        onLog: (String) -> Unit
    ): File = coroutineScope {
        require(projectZip.exists() && projectZip.length() > 0L) { "فایل سورس پروژه برای بیلد محلی پیدا نشد." }

        @Suppress("DEPRECATION")
        val termuxInstalled = runCatching { context.packageManager.getPackageInfo(TERMUX_PACKAGE, 0) }.isSuccess
        require(termuxInstalled) {
            "برای بیلد مستقیم روی گوشی، ابتدا Termux را از F-Droid نصب کنید و یک‌بار باز کنید."
        }
        require(context.checkSelfPermission(RUN_COMMAND_PERMISSION) == PackageManager.PERMISSION_GRANTED) {
            "مجوز Termux فعال نیست. در تنظیمات اندروید ← برنامه گره‌ساز ← مجوزهای بیشتر، گزینه Run commands in Termux environment را فعال کنید."
        }

        val buildId = UUID.randomUUID().toString().replace("-", "").take(12)
        val outputDir = File(context.filesDir, "builds/local-device").apply { mkdirs() }
        val safeName = applicationId.replace(Regex("[^A-Za-z0-9._-]"), "_").take(80)
        val safeVersion = versionName.replace(Regex("[^A-Za-z0-9._-]"), "_").take(40)
        val apkFile = File(outputDir, safeName + "_" + safeVersion + "_" + buildId + ".apk")
        val bridge = LocalBuildHttpBridge(projectZip, apkFile) { line ->
            launch(Dispatchers.Main) { onLog(line) }
        }
        val serverJob = launch(Dispatchers.IO) { bridge.serve() }

        try {
            val command = Intent(ACTION_RUN_COMMAND).apply {
                setClassName(TERMUX_PACKAGE, TERMUX_SERVICE)
                putExtra(EXTRA_COMMAND_PATH, "/data/data/com.termux/files/usr/bin/bash")
                putExtra(EXTRA_ARGUMENTS, arrayOf("-s"))
                putExtra(EXTRA_STDIN, createBuildScript(bridge.baseUrl, buildId))
                putExtra(EXTRA_WORKDIR, "~")
                putExtra(EXTRA_BACKGROUND, true)
            }
            try {
                context.startService(command)
            } catch (e: Exception) {
                throw IllegalStateException(
                    "اجرای Termux شروع نشد. در فایل ~/.termux/termux.properties مقدار allow-external-apps=true را فعال و termux-reload-settings را اجرا کنید. جزئیات: " + e.message,
                    e
                )
            }

            onLog("Termux باز شد؛ ابزارها و Gradle روی همین گوشی اجرا می‌شوند.")
            onLog("سورس از اتصال محلی 127.0.0.1 عبور می‌کند و به سرور خارجی ارسال نمی‌شود.")

            try {
                withTimeout(25.minutes) { bridge.firstContact.await() }
            } catch (_: TimeoutCancellationException) {
                throw IllegalStateException(
                    "Termux فرمان را اجرا نکرد. allow-external-apps=true، نسخه جدید Termux و مجوز Run commands in Termux environment را بررسی کنید."
                )
            }
            withTimeout(90.minutes) { bridge.result.await() }.also {
                onLog("✔ APK واقعی به‌صورت محلی ساخته و به حافظه خصوصی برنامه بازگردانده شد.")
            }
        } finally {
            bridge.close()
            serverJob.cancelAndJoin()
        }
    }

    private fun createBuildScript(bridgeUrl: String, buildId: String): String {
        val d = '$'
        return """
            set -Eeuo pipefail
            BRIDGE_URL='${bridgeUrl}'
            WORK="${d}HOME/.cache/gerehsaz/local-${buildId}"
            LOG_FILE="${d}WORK/build.log"
            mkdir -p "${d}WORK" "${d}HOME/tmp"
            exec > >(tee -a "${d}LOG_FILE" | while IFS= read -r line; do
              printf '%s' "${d}line" | curl -fsS -X POST "${d}BRIDGE_URL/log" --data-binary @- >/dev/null 2>&1 || true
            done) 2>&1

            report_failure() {
              CODE="${d}?"
              trap - ERR
              if [ -f "${d}LOG_FILE" ]; then
                tail -c 90000 "${d}LOG_FILE" | curl -fsS -X POST "${d}BRIDGE_URL/error" --data-binary @- >/dev/null || true
              else
                echo "Local Android build failed with exit code ${d}CODE" | curl -fsS -X POST "${d}BRIDGE_URL/error" --data-binary @- >/dev/null || true
              fi
              exit "${d}CODE"
            }
            trap report_failure ERR

            echo "[GerehSaz] Building on this Android phone."
            curl -fsS "${d}BRIDGE_URL/ping" >/dev/null

            NEED_TOOLCHAIN=0
            for tool in java apksigner d8 zipalign curl unzip; do
              command -v "${d}tool" >/dev/null 2>&1 || NEED_TOOLCHAIN=1
            done
            if [ ! -x "${d}PREFIX/opt/android-sdk/build-tools/36.1.0/aapt2" ]; then
              NEED_TOOLCHAIN=1
            fi
            if [ "${d}NEED_TOOLCHAIN" -eq 1 ]; then
              pkg update -y
              pkg install -y openjdk-21 android-sdk apksigner d8 zipalign curl unzip
            else
              echo "[GerehSaz] Native toolchain already installed; skipping package update."
            fi

            export JAVA_HOME="${d}PREFIX/lib/jvm/java-21-openjdk"
            if [ ! -x "${d}JAVA_HOME/bin/java" ]; then
              JAVA_BIN="${d}(command -v java)"
              JAVA_HOME="${d}(dirname "${d}(dirname "${d}(readlink -f "${d}JAVA_BIN")")")"
              export JAVA_HOME
            fi
            export ANDROID_HOME="${d}PREFIX/opt/android-sdk"
            export ANDROID_SDK_ROOT="${d}ANDROID_HOME"
            export PATH="${d}JAVA_HOME/bin:${d}ANDROID_HOME/build-tools/36.1.0:${d}ANDROID_HOME/platform-tools:${d}PREFIX/bin:${d}PATH"
            java -version

            echo "[GerehSaz] Fetching source through local 127.0.0.1..."
            curl -fL --retry 3 "${d}BRIDGE_URL/source.zip" -o "${d}WORK/project.zip"
            mkdir -p "${d}WORK/project"
            unzip -q -o "${d}WORK/project.zip" -d "${d}WORK/project"
            cd "${d}WORK/project"

            TARGET_SDK="${d}(grep -oE 'compileSdk[[:space:]]*=[[:space:]]*[0-9]+' app/build.gradle.kts | grep -oE '[0-9]+' | head -n 1)"
            TARGET_SDK="${d}{TARGET_SDK:-35}"
            SDK_MANAGER="${d}(find "${d}ANDROID_HOME" -type f -name sdkmanager 2>/dev/null | sort -V | tail -n 1)"
            if [ -z "${d}SDK_MANAGER" ]; then SDK_MANAGER="${d}(command -v sdkmanager || true)"; fi
            if [ ! -f "${d}ANDROID_HOME/platforms/android-${d}TARGET_SDK/android.jar" ]; then
              if [ -z "${d}SDK_MANAGER" ]; then
                echo "Android SDK platform ${d}TARGET_SDK is missing and sdkmanager was not found."
                exit 2
              fi
              yes | "${d}SDK_MANAGER" --sdk_root="${d}ANDROID_HOME" --install "platforms;android-${d}TARGET_SDK"
            fi

            AAPT2="${d}ANDROID_HOME/build-tools/36.1.0/aapt2"
            if [ ! -x "${d}AAPT2" ]; then
              AAPT2="${d}(find "${d}ANDROID_HOME/build-tools" -type f -name aapt2 2>/dev/null | sort -V | tail -n 1)"
            fi
            if [ -z "${d}AAPT2" ] || [ ! -x "${d}AAPT2" ]; then AAPT2="${d}(command -v aapt2 || true)"; fi
            if [ -z "${d}AAPT2" ] || [ ! -x "${d}AAPT2" ]; then
              echo "Termux native aapt2 was not found. Install the android-sdk package."
              exit 3
            fi

            GRADLE_VERSION=8.9
            CACHE="${d}HOME/.cache/gerehsaz"
            GRADLE_HOME="${d}CACHE/gradle-${d}GRADLE_VERSION"
            if [ ! -x "${d}GRADLE_HOME/bin/gradle" ]; then
              curl -fL --retry 3 "https://services.gradle.org/distributions/gradle-${d}GRADLE_VERSION-bin.zip" -o "${d}CACHE/gradle-${d}GRADLE_VERSION-bin.zip"
              unzip -q -o "${d}CACHE/gradle-${d}GRADLE_VERSION-bin.zip" -d "${d}CACHE"
            fi

            cat >> gradle.properties <<EOF
            android.aapt2FromMavenOverride=${d}AAPT2
            org.gradle.jvmargs=-Xmx1280m -XX:MaxMetaspaceSize=384m -Dfile.encoding=UTF-8 -Djava.io.tmpdir=${d}HOME/tmp
            org.gradle.workers.max=2
            org.gradle.parallel=false
            kotlin.compiler.execution.strategy=in-process
            EOF

            echo "[GerehSaz] Running :app:assembleDebug on the phone CPU..."
            GRADLE_ARGS=(--no-daemon --max-workers=2 --stacktrace)
            if ! curl -fsSI --connect-timeout 3 https://repo.maven.apache.org/maven2/ >/dev/null 2>&1; then
              echo "[GerehSaz] Network is unavailable; using cached Gradle dependencies in offline mode."
              GRADLE_ARGS+=(--offline)
            fi
            "${d}GRADLE_HOME/bin/gradle" "${d}GRADLE_ARGS[@]" :app:assembleDebug

            APK="${d}(find app/build/outputs/apk/debug -type f -name '*.apk' | head -n 1)"
            if [ -z "${d}APK" ] || [ ! -s "${d}APK" ]; then
              echo "Gradle finished without producing a debug APK."
              exit 4
            fi

            echo "[GerehSaz] Signing APK with Termux-native zipalign and apksigner..."
            mkdir -p "${d}HOME/.android"
            KEYSTORE="${d}HOME/.android/gerehsaz-debug.keystore"
            if [ ! -f "${d}KEYSTORE" ]; then
              keytool -genkeypair -v \
                -keystore "${d}KEYSTORE" \
                -alias androiddebugkey \
                -keyalg RSA -keysize 2048 -validity 10000 \
                -storepass android -keypass android \
                -dname "CN=GerehSaz Debug,O=GerehSaz,C=US"
            fi
            "${d}PREFIX/bin/zipalign" -f 4 "${d}APK" "${d}WORK/aligned.apk"
            "${d}PREFIX/bin/apksigner" sign \
              --ks "${d}KEYSTORE" \
              --ks-key-alias androiddebugkey \
              --ks-pass pass:android \
              --key-pass pass:android \
              --v2-signing-enabled true \
              --v3-signing-enabled true \
              --v1-signing-enabled false \
              --out "${d}WORK/app-signed.apk" "${d}WORK/aligned.apk"
            "${d}PREFIX/bin/apksigner" verify --verbose "${d}WORK/app-signed.apk"
            trap - ERR
            curl -fS --retry 2 -X POST --data-binary @"${d}WORK/app-signed.apk" "${d}BRIDGE_URL/result.apk"
            echo "[GerehSaz] BUILD SUCCESSFUL — signed APK returned to the app."
        """.trimIndent()
    }

    companion object {
        private const val TERMUX_PACKAGE = "com.termux"
        private const val TERMUX_SERVICE = "com.termux.app.RunCommandService"
        private const val RUN_COMMAND_PERMISSION = "com.termux.permission.RUN_COMMAND"
        private const val ACTION_RUN_COMMAND = "com.termux.RUN_COMMAND"
        private const val EXTRA_COMMAND_PATH = "com.termux.RUN_COMMAND_PATH"
        private const val EXTRA_ARGUMENTS = "com.termux.RUN_COMMAND_ARGUMENTS"
        private const val EXTRA_STDIN = "com.termux.RUN_COMMAND_STDIN"
        private const val EXTRA_WORKDIR = "com.termux.RUN_COMMAND_WORKDIR"
        private const val EXTRA_BACKGROUND = "com.termux.RUN_COMMAND_BACKGROUND"
    }
}

private class LocalBuildHttpBridge(
    private val sourceZip: File,
    private val outputApk: File,
    private val onLog: (String) -> Unit
) {
    private val secret = UUID.randomUUID().toString().replace("-", "")
    private val server = ServerSocket(0, 4, InetAddress.getByName("127.0.0.1"))
    val baseUrl = "http://127.0.0.1:" + server.localPort + "/$secret"
    val firstContact = CompletableDeferred<Unit>()
    val result = CompletableDeferred<File>()

    fun close() { runCatching { server.close() } }

    suspend fun serve() {
        try {
            while (currentCoroutineContext().isActive && !result.isCompleted) {
                handle(server.accept())
            }
        } catch (_: IOException) {
            // Expected when close() shuts down the socket.
        }
    }

    private fun handle(socket: Socket) {
        socket.use { client ->
            val input = BufferedInputStream(client.getInputStream())
            val output = client.getOutputStream()
            try {
                val parts = readAsciiLine(input).split(" ")
                if (parts.size < 2) throw IOException("Malformed request")
                val method = parts[0]
                val path = parts[1].substringBefore("?")
                val headers = mutableMapOf<String, String>()
                while (true) {
                    val line = readAsciiLine(input)
                    if (line.isEmpty()) break
                    val colon = line.indexOf(':')
                    if (colon > 0) headers[line.substring(0, colon).trim().lowercase()] = line.substring(colon + 1).trim()
                }
                if (!path.startsWith("/$secret/")) {
                    respond(output, 404, "Not Found")
                    return
                }
                when {
                    method == "GET" && path.endsWith("/ping") -> {
                        firstContact.complete(Unit)
                        respond(output, 200, "OK")
                    }
                    method == "GET" && path.endsWith("/source.zip") -> {
                        firstContact.complete(Unit)
                        val length = sourceZip.length()
                        output.write("HTTP/1.1 200 OK\r\nContent-Type: application/zip\r\nContent-Length: $length\r\nConnection: close\r\n\r\n".toByteArray(Charsets.US_ASCII))
                        sourceZip.inputStream().use { it.copyTo(output) }
                        output.flush()
                    }
                    method == "POST" && path.endsWith("/log") -> {
                        val length = (headers["content-length"]?.toLongOrNull() ?: 0L).coerceIn(0L, 8_000L)
                        val body = ByteArrayOutputStream()
                        copyExact(input, body, length)
                        respond(output, 200, "Log received")
                        val line = body.toString("UTF-8").trim()
                        if (line.isNotEmpty()) onLog(line)
                    }
                    method == "POST" && path.endsWith("/result.apk") -> {
                        val length = headers["content-length"]?.toLongOrNull() ?: throw IOException("Missing Content-Length")
                        if (length !in 1..(250L * 1024L * 1024L)) throw IOException("APK size is invalid")
                        outputApk.parentFile?.mkdirs()
                        FileOutputStream(outputApk).use { copyExact(input, it, length) }
                        respond(output, 200, "APK received")
                        val valid = runCatching {
                            ZipFile(outputApk).use { it.getEntry("AndroidManifest.xml") != null }
                        }.getOrDefault(false)
                        if (valid) result.complete(outputApk)
                        else {
                            outputApk.delete()
                            result.completeExceptionally(IOException("فایل برگشتی APK معتبر نیست."))
                        }
                    }
                    method == "POST" && path.endsWith("/error") -> {
                        val length = (headers["content-length"]?.toLongOrNull() ?: 0L).coerceIn(0L, 100_000L)
                        val body = ByteArrayOutputStream()
                        copyExact(input, body, length)
                        respond(output, 200, "Error received")
                        result.completeExceptionally(IOException("کامپایل محلی Termux شکست خورد: " + body.toString("UTF-8").take(12000)))
                    }
                    else -> respond(output, 404, "Not Found")
                }
            } catch (e: Exception) {
                runCatching { respond(output, 500, e.message ?: "Bridge error") }
                if (!result.isCompleted) result.completeExceptionally(e)
            }
        }
    }

    private fun respond(output: java.io.OutputStream, code: Int, message: String) {
        val body = message.toByteArray(Charsets.UTF_8)
        val reason = if (code == 200) "OK" else if (code == 404) "Not Found" else "Error"
        output.write(("HTTP/1.1 $code $reason\r\nContent-Type: text/plain; charset=utf-8\r\nContent-Length: " + body.size + "\r\nConnection: close\r\n\r\n").toByteArray(Charsets.US_ASCII))
        output.write(body)
        output.flush()
    }

    private fun readAsciiLine(input: BufferedInputStream): String {
        val bytes = ByteArrayOutputStream()
        while (true) {
            val value = input.read()
            if (value < 0) throw EOFException("Unexpected end of HTTP headers")
            if (value == 10) break
            if (value != 13) bytes.write(value)
            if (bytes.size() > 16_384) throw IOException("HTTP header too large")
        }
        return bytes.toString("US-ASCII")
    }

    private fun copyExact(input: BufferedInputStream, output: java.io.OutputStream, length: Long) {
        var remaining = length
        val buffer = ByteArray(32 * 1024)
        while (remaining > 0) {
            val count = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
            if (count < 0) throw EOFException("Unexpected end of request body")
            output.write(buffer, 0, count)
            remaining -= count
        }
        output.flush()
    }
}
