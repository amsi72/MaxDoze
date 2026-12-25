package com.maxdoze.app.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import com.maxdoze.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseInfo(
    val versionName: String,
    val downloadUrl: String?,
    val releasePageUrl: String,
    val changelog: String
)

class UpdateChecker(private val context: Context) {

    companion object {
        private const val REPO_RELEASES_API = "https://api.github.com/repos/amsi72/MaxDoze/releases/latest"
        private const val REPO_RELEASES_WEB = "https://github.com/amsi72/MaxDoze/releases"
    }

    suspend fun checkLatestRelease(): ReleaseInfo? = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(REPO_RELEASES_API).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "MaxDoze-Android/${BuildConfig.VERSION_NAME}")
            }
            try {
                if (conn.responseCode !in 200..299) return@withContext null
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                val rawTag = json.optString("tag_name").trim()
                val cleanTag = rawTag.removePrefix("v").removePrefix("V")
                if (cleanTag.isBlank()) return@withContext null

                val htmlUrl = json.optString("html_url").ifBlank { REPO_RELEASES_WEB }
                val releaseNotes = json.optString("body").trim()

                var apkUrl: String? = null
                val assets = json.optJSONArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        if (asset.optString("name").endsWith(".apk", ignoreCase = true)) {
                            apkUrl = asset.optString("browser_download_url")
                            break
                        }
                    }
                }
                // Fallback to direct tagged APK inside releases/ folder
                if (apkUrl.isNullOrBlank()) {
                    apkUrl = "https://github.com/amsi72/MaxDoze/raw/$rawTag/releases/MaxDoze-$rawTag.apk"
                }

                if (isNewerVersion(cleanTag, BuildConfig.VERSION_NAME)) {
                    ReleaseInfo(
                        versionName = cleanTag,
                        downloadUrl = apkUrl,
                        releasePageUrl = htmlUrl,
                        changelog = releaseNotes
                    )
                } else {
                    null
                }
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    suspend fun downloadAndInstallApk(apkUrl: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            val apkFile = File(updatesDir, "maxdoze_update.apk")

            val conn = openWithRedirects(apkUrl) ?: return@withContext false
            try {
                if (conn.responseCode !in 200..299) return@withContext false
                conn.inputStream.use { input ->
                    apkFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
            } finally {
                conn.disconnect()
            }

            if (!apkFile.exists() || apkFile.length() < 100_000L) return@withContext false

            val packageInstaller = context.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            val sessionId = packageInstaller.createSession(params)
            val session = packageInstaller.openSession(sessionId)

            session.openWrite("maxdoze_apk", 0, apkFile.length()).use { out ->
                apkFile.inputStream().use { input -> input.copyTo(out) }
                session.fsync(out)
            }

            val intent = Intent(context, UpdateInstallReceiver::class.java)
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val pendingIntent = PendingIntent.getBroadcast(context, sessionId, intent, flags)
            session.commit(pendingIntent.intentSender)
            session.close()
            true
        }.getOrDefault(false)
    }

    private fun openWithRedirects(urlStr: String, maxRedirects: Int = 5): HttpURLConnection? {
        var current = urlStr
        repeat(maxRedirects) {
            if (!current.startsWith("https://", ignoreCase = true)) return null
            val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                connectTimeout = 12_000
                readTimeout = 30_000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "MaxDoze-Android/${BuildConfig.VERSION_NAME}")
            }
            val code = conn.responseCode
            if (code in 300..399) {
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                if (loc.isNullOrBlank()) return null
                current = loc
            } else {
                return conn
            }
        }
        return null
    }

    fun isNewerVersion(remote: String, local: String): Boolean {
        val remoteParts = remote.removePrefix("v").removePrefix("V").split(".").map { it.toIntOrNull() ?: 0 }
        val localParts = local.removePrefix("v").removePrefix("V").split(".").map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(remoteParts.size, localParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val l = localParts.getOrElse(i) { 0 }
            if (r > l) return true
            if (r < l) return false
        }
        return false
    }
}
