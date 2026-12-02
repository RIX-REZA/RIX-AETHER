package com.rix.vpn.core

import android.content.Context
import android.os.Build
import com.rix.vpn.data.LogBus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * The two update paths, in one place.
 *
 *  * the **app** is an APK: the check compares the release tag with the
 *    installed versionName and hands back the release page. It never installs
 *    anything on its own, because an APK that replaces itself without the
 *    user looking is exactly the behaviour this app exists to avoid.
 *  * the **core** is `libaether.so`. It changes far more often than the
 *    screens, so it can be replaced without a new APK: the file is downloaded
 *    to the app's private directory, its SHA-256 is checked against the
 *    published sidecar, and `NativeBridge` loads it in preference to the one
 *    inside the APK on the next start.
 *
 * The repository is private at the moment, so an anonymous GitHub API call
 * answers 404. That is reported as a reason, not as "up to date", and the
 * release page is still offered so the owner can open it signed in.
 */
object Updater {

    const val REPO = "RIX-REZA/aether-private"
    const val RELEASES_PAGE = "https://github.com/$REPO/releases/latest"

    /**
     * The core itself is not ours. Aether is built by CluvexStudio and its
     * releases are public, so the core check needs no token and no account:
     * it reads their newest tag and downloads from them. This repository is
     * only where RIX itself lives, and it is private, which is why the app
     * check still falls back to opening the release page.
     */
    const val CORE_REPO = "CluvexStudio/Aether"
    const val CORE_PAGE = "https://github.com/$CORE_REPO/releases/latest"
    /** Version this build was made from; reported when nothing newer exists. */
    const val BUNDLED_CORE_VERSION = "2.4.0"

    private const val API_LATEST = "https://api.github.com/repos/$REPO/releases/latest"
    private const val CORE_API_LATEST = "https://api.github.com/repos/$CORE_REPO/releases/latest"
    private const val TIMEOUT_MS = 15_000

    data class Latest(
        val tag: String,
        val version: String,
        val page: String,
        val apkUrl: String?,
        val coreUrl: String?,
        val coreShaUrl: String?,
        val error: String? = null
    )

    data class AppStatus(
        val local: String,
        val latest: Latest?,
        val available: Boolean,
        val error: String?
    )

    /** Files the updater owns. The directory is app-private, never shared. */
    fun coreDir(context: Context): File = File(context.filesDir, "core").apply { mkdirs() }

    fun installedCoreFile(context: Context): File = File(coreDir(context), "libaether.so")

    fun coreOverridePath(context: Context): String? =
        installedCoreFile(context).takeIf { it.isFile && it.length() > 0 }?.absolutePath

    /** The ABI name the release assets use, e.g. `arm64-v8a`. */
    fun abi(): String {
        val best = Build.SUPPORTED_ABIS.firstOrNull().orEmpty()
        return when {
            best.startsWith("arm64") -> "arm64-v8a"
            best.startsWith("armeabi") -> "armeabi-v7a"
            best.startsWith("x86_64") -> "x86_64"
            best.startsWith("x86") -> "x86"
            else -> best.ifEmpty { "arm64-v8a" }
        }
    }

    fun localVersion(context: Context): String = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"
    } catch (t: Throwable) {
        "?"
    }

    /** Compares dotted versions numerically; anything unreadable is older. */
    fun isNewer(candidate: String, current: String): Boolean {
        fun parts(text: String) = text.trim().trimStart('v', 'V')
            .split('.')
            .map { it.takeWhile(Char::isDigit).toIntOrNull() ?: -1 }
        val a = parts(candidate)
        val b = parts(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    suspend fun fetchLatest(): Latest = withContext(Dispatchers.IO) {
        try {
            parseRelease(get(API_LATEST), RELEASES_PAGE, wantApk = true)
        } catch (t: Throwable) {
            unreachable(t, RELEASES_PAGE, wantApk = true)
        }
    }

    /** Upstream Aether, never our repository. */
    suspend fun fetchCoreLatest(): Latest = withContext(Dispatchers.IO) {
        try {
            parseRelease(get(CORE_API_LATEST), CORE_PAGE, wantApk = false)
        } catch (t: Throwable) {
            unreachable(t, CORE_PAGE, wantApk = false)
        }
    }

    /** A network failure is "nothing known", never an exception. */
    private fun unreachable(t: Throwable, pageFallback: String, wantApk: Boolean): Latest {
        val message = when {
            t.message?.contains("404") == true ->
                if (wantApk) "مخزن خصوصی است؛ صفحهٔ انتشار در مرورگر باز می‌شود / the repository is private"
                else "انتشار آپ استریم خوانده نشد / no upstream release found"
            else -> t.message ?: t.javaClass.simpleName
        }
        return Latest("", "", pageFallback, null, null, null, message)
    }

    private fun parseRelease(body: String, pageFallback: String, wantApk: Boolean): Latest = try {
            val root = JSONObject(body)
            val tag = root.optString("tag_name")
            val page = root.optString("html_url").ifEmpty { RELEASES_PAGE }
            val assets = root.optJSONArray("assets")

            var apk: String? = null
            var core: String? = null
            var coreSha: String? = null
            val coreName = "libaether-${abi()}.so"
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    val name = asset.optString("name")
                    val url = asset.optString("browser_download_url")
                    when {
                        // Prefer the universal APK when there is one; it is the
                        // only asset that installs on every device.
                        wantApk && name.endsWith("-Universal.apk", true) -> apk = url
                        wantApk && apk == null && name.endsWith(".apk", true) -> apk = url
                        name == coreName -> core = url
                        name == "$coreName.sha256" -> coreSha = url
                    }
                }
            }
            Latest(tag, tag.trimStart('v', 'V'), page, apk, core, coreSha)
        } catch (t: Throwable) {
            unreachable(t, pageFallback, wantApk)
        }

    /** Is there a newer Aether upstream than the core we shipped? */
    suspend fun checkCore(context: Context): AppStatus = withContext(Dispatchers.IO) {
        val local = installedCoreVersion(context)
        val bundled = if (local == "bundled" || local == "custom") BUNDLED_CORE_VERSION else local
        val latest = fetchCoreLatest()
        val available = latest.error == null && latest.version.isNotEmpty() &&
            isNewer(latest.version, bundled)
        AppStatus(bundled, latest, available, latest.error)
    }

    suspend fun checkApp(context: Context): AppStatus = withContext(Dispatchers.IO) {
        val local = localVersion(context)
        val latest = fetchLatest()
        val available = latest.error == null && latest.version.isNotEmpty() &&
            isNewer(latest.version, local)
        AppStatus(local, latest, available, latest.error)
    }

    /**
     * Downloads, verifies and installs a new core. Returns the new version
     * string on success. The caller must make sure the core is not running:
     * the library cannot be swapped under a live tunnel.
     */
    suspend fun installCore(context: Context): Result<String> = withContext(Dispatchers.IO) {
        val latest = fetchCoreLatest()
        if (latest.error != null) return@withContext Result.failure(IllegalStateException(latest.error))
        val url = latest.coreUrl
            ?: return@withContext Result.failure(IllegalStateException("هستهٔ این معماری در انتشار نیست / no core for ${abi()}"))

        val dir = coreDir(context)
        val target = installedCoreFile(context)
        val staging = File(dir, "libaether.so.new")
        try {
            LogBus.i("update", "downloading ${latest.coreUrl}")
            // Bytes, not a String: a .so round-tripped through UTF-8 would be
            // silently corrupted and fail to load.
            staging.writeBytes(request(url))

            val actual = sha256(staging)
            val expected = latest.coreShaUrl?.let { runCatching { get(it).trim().split(Regex("\\s+")).first() }.getOrNull() }
            if (!expected.isNullOrBlank() && !expected.equals(actual, ignoreCase = true)) {
                staging.delete()
                return@withContext Result.failure(IllegalStateException("چکیدهٔ هسته نمی‌خواند / checksum mismatch"))
            }
            if (expected.isNullOrBlank()) {
                LogBus.i("update", "no sidecar for ${latest.coreUrl}; installed sha256 $actual")
            }

            if (target.exists()) {
                val backup = File(dir, "libaether.so.bak")
                backup.delete()
                target.renameTo(backup)
            }
            if (!staging.renameTo(target)) {
                staging.copyTo(target, overwrite = true)
                staging.delete()
            }
            File(dir, "version.txt").writeText(latest.version)
            LogBus.i("update", "core ${latest.version} installed (${actual.take(12)}…)")
            Result.success(latest.version)
        } catch (t: Throwable) {
            staging.delete()
            LogBus.e("update", "core install failed: ${t.message}")
            Result.failure(t)
        }
    }

    /** Rolls back to the previous core, if one is still there. */
    fun rollback(context: Context): Boolean {
        val dir = coreDir(context)
        val backup = File(dir, "libaether.so.bak")
        if (!backup.isFile) return false
        val target = installedCoreFile(context)
        target.delete()
        return backup.renameTo(target)
    }

    fun installedCoreVersion(context: Context): String =
        File(coreDir(context), "version.txt")
            .takeIf { it.isFile }?.readText()?.trim()?.ifEmpty { null }
            ?: if (installedCoreFile(context).isFile) "custom" else "bundled"

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun get(url: String): String = request(url).toString(Charsets.UTF_8)

    private fun request(url: String): ByteArray {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            requestMethod = "GET"
            // GitHub requires a User-Agent and asks for the JSON media type.
            setRequestProperty("User-Agent", "RIX-Android")
            setRequestProperty("Accept", "application/vnd.github+json")
            instanceFollowRedirects = true
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code")
            }
            return connection.inputStream.use { it.readBytes() }
        } finally {
            connection.disconnect()
        }
    }
}
