package dev.lewandrade.zmkflasher.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class AppUpdateInfo(
    val versionTag: String,
    val versionName: String,
    val notes: String,
    val apkUrl: String,
    val apkSize: Long,
)

object AppUpdater {
    const val APP_REPO = "LewAndrade/zmk-flasher"

    fun isNewerVersion(candidate: String, current: String): Boolean {
        val c = parseSemver(candidate)
        val cur = parseSemver(current)
        for (i in 0 until maxOf(c.size, cur.size)) {
            val a = c.getOrElse(i) { 0 }
            val b = cur.getOrElse(i) { 0 }
            if (a != b) return a > b
        }
        return false
    }

    private fun parseSemver(raw: String): List<Int> =
        raw.trim().removePrefix("v").removePrefix("V")
            .substringBefore("-")
            .split(".")
            .map { it.toIntOrNull() ?: 0 }

    suspend fun checkForUpdate(currentVersion: String): AppUpdateInfo? = withContext(Dispatchers.IO) {
        val url = "https://api.github.com/repos/$APP_REPO/releases/latest"
        val raw = FirmwareRepository.httpGetBytes(url).toString(Charsets.UTF_8)
        val rel = JSONObject(raw)
        val tag = rel.optString("tag_name", "")
        if (tag.isBlank() || !isNewerVersion(tag, currentVersion)) return@withContext null

        val assets = rel.optJSONArray("assets") ?: JSONArray()
        for (i in 0 until assets.length()) {
            val a = assets.getJSONObject(i)
            val name = a.optString("name", "")
            if (name.endsWith(".apk", ignoreCase = true)) {
                return@withContext AppUpdateInfo(
                    versionTag = tag,
                    versionName = tag.removePrefix("v"),
                    notes = rel.optString("body", ""),
                    apkUrl = a.getString("browser_download_url"),
                    apkSize = a.optLong("size", 0L),
                )
            }
        }
        null
    }

    suspend fun downloadApk(
        context: Context,
        update: AppUpdateInfo,
        onProgress: (downloaded: Long, total: Long) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val target = File(dir, "zmk-flasher-${update.versionTag}.apk")
        val bytes = FirmwareRepository.httpGetBytes(update.apkUrl, onProgress = onProgress)
        target.writeBytes(bytes)
        target
    }
}
