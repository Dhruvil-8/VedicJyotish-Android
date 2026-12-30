package com.example.vedicjyotish.ui.apple

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

object AppUpdateHelper {
    private const val RELEASES_API_URL =
        "https://api.github.com/repos/Dhruvil-8/VedicJyotish-Android/releases/latest"
    private const val RELEASES_PAGE_URL =
        "https://github.com/Dhruvil-8/VedicJyotish-Android/releases/latest"

    data class UpdateInfo(
        val currentVersion: String,
        val latestVersion: String,
        val releaseNotes: String,
        val downloadUrl: String,
        val isUpdateAvailable: Boolean
    )

    fun installedVersionName(context: Context): String = runCatching {
        val pm = context.packageManager
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(context.packageName, 0)
        }
        info.versionName ?: "1.0.0"
    }.getOrDefault("1.0.0")

    fun installedVersionCode(context: Context): Long = runCatching {
        val pm = context.packageManager
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(context.packageName, 0)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode
        else @Suppress("DEPRECATION") info.versionCode.toLong()
    }.getOrDefault(1L)

    /**
     * Compares dotted semantic versions (e.g. "v1.0.2" vs "1.0.1").
     * Returns > 0 if [remote] is newer than [local].
     */
    fun compareVersions(remote: String, local: String): Int {
        val rParts = remote.trim().removePrefix("v").removePrefix("V")
            .substringBefore("-").split(".").map { it.toIntOrNull() ?: 0 }
        val lParts = local.trim().removePrefix("v").removePrefix("V")
            .substringBefore("-").split(".").map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(rParts.size, lParts.size)
        for (i in 0 until maxLen) {
            val rv = rParts.getOrElse(i) { 0 }
            val lv = lParts.getOrElse(i) { 0 }
            if (rv != lv) return rv - lv
        }
        return 0
    }

    /**
     * Checks GitHub Releases API (manual user-initiated, GMS-free).
     * Never tracks users or runs in the background.
     */
    suspend fun checkForUpdate(context: Context): Result<UpdateInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val current = installedVersionName(context)
            val conn = (URL(RELEASES_API_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "VedicJyotish-Android/$current")
            }
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    error("GitHub returned HTTP $code")
                }
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val root = JsonParser.parseString(body).asJsonObject
                val tag = root.get("tag_name")?.asString?.removePrefix("v")?.removePrefix("V") ?: current
                val notes = root.get("body")?.asString?.trim().orEmpty()
                val htmlUrl = root.get("html_url")?.asString ?: RELEASES_PAGE_URL

                // Prefer direct release APK asset if present
                var apkUrl: String? = null
                val assets = root.getAsJsonArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.size()) {
                        val a = assets[i].asJsonObject
                        val name = a.get("name")?.asString.orEmpty()
                        val url = a.get("browser_download_url")?.asString
                        if (name.endsWith(".apk", ignoreCase = true) && !url.isNullOrBlank()) {
                            // Prefer universal/release APK
                            if (apkUrl == null || name.contains("release", true) || name.contains("universal", true)) {
                                apkUrl = url
                            }
                        }
                    }
                }

                UpdateInfo(
                    currentVersion = current,
                    latestVersion = tag,
                    releaseNotes = notes.take(600),
                    downloadUrl = apkUrl ?: htmlUrl,
                    isUpdateAvailable = compareVersions(tag, current) > 0
                )
            } finally {
                conn.disconnect()
            }
        }
    }

    fun openDownload(context: Context, url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}
