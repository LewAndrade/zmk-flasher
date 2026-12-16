package dev.lewandrade.zmkflasher.data

import android.content.Context
import dev.lewandrade.zmkflasher.usb.Uf2Validator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

enum class ThemeMode {
    SYSTEM, LIGHT, DARK;

    fun next(): ThemeMode = when (this) {
        SYSTEM -> LIGHT
        LIGHT -> DARK
        DARK -> SYSTEM
    }

    val label: String
        get() = when (this) {
            SYSTEM -> "Auto"
            LIGHT -> "Light"
            DARK -> "Dark"
        }
}

data class RepoSettings(
    val repoSlug: String = DEFAULT_REPO,
    val releaseTag: String = DEFAULT_TAG,
    val githubToken: String = "",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
) {
    companion object {
        const val DEFAULT_REPO = "LewAndrade/zmk-config"
        const val DEFAULT_TAG = "latest-build"
    }
}

class FirmwareRepository(context: Context) {
    private val prefs = context.getSharedPreferences("zmk_flasher_prefs", Context.MODE_PRIVATE)
    private val rootDir = File(context.filesDir, "firmware").apply { mkdirs() }
    private val blobsDir = File(rootDir, "blobs").apply { mkdirs() }
    private val buildsDir = File(rootDir, "builds").apply { mkdirs() }

    fun loadSettings(): RepoSettings {
        val modeName = prefs.getString("theme_mode", ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name
        val themeMode = runCatching { ThemeMode.valueOf(modeName) }.getOrDefault(ThemeMode.SYSTEM)
        return RepoSettings(
            repoSlug = prefs.getString("repo_slug", RepoSettings.DEFAULT_REPO)
                ?.ifBlank { RepoSettings.DEFAULT_REPO } ?: RepoSettings.DEFAULT_REPO,
            releaseTag = prefs.getString("release_tag", RepoSettings.DEFAULT_TAG)
                ?.ifBlank { RepoSettings.DEFAULT_TAG } ?: RepoSettings.DEFAULT_TAG,
            githubToken = prefs.getString("github_token", "") ?: "",
            themeMode = themeMode,
        )
    }

    fun saveSettings(settings: RepoSettings) {
        prefs.edit()
            .putString("repo_slug", settings.repoSlug.trim())
            .putString("release_tag", settings.releaseTag.trim())
            .putString("github_token", settings.githubToken.trim())
            .putString("theme_mode", settings.themeMode.name)
            .apply()
    }

    fun getLastFlashedSha(halfKey: String): String? =
        prefs.getString("flashed_sha_$halfKey", null)

    fun setLastFlashedSha(halfKey: String, sha256: String) {
        prefs.edit().putString("flashed_sha_$halfKey", sha256).apply()
    }

    fun getSelectedTag(): String? = prefs.getString("selected_tag", null)

    fun setSelectedTag(tag: String) {
        prefs.edit().putString("selected_tag", tag).apply()
    }

    fun blobFileFor(artifact: ArtifactInfo): File = File(blobsDir, "${artifact.sha256.lowercase()}.uf2")

    fun manifestFileFor(tag: String): File =
        File(buildsDir, "${tag.replace(Regex("[^A-Za-z0-9._-]"), "_")}.json")

    fun isCachedAndValid(artifact: ArtifactInfo): Boolean {
        val file = blobFileFor(artifact)
        if (!file.isFile || file.length() != artifact.size) return false
        return sha256Hex(file.readBytes()).equals(artifact.sha256, ignoreCase = true)
    }

    fun loadCachedManifest(tag: String? = getSelectedTag()): FirmwareManifest? {
        if (!tag.isNullOrBlank()) {
            val f = manifestFileFor(tag)
            if (f.isFile) {
                runCatching { return FirmwareManifest.parse(f.readText(), tag) }
            }
        }
        val legacy = File(rootDir, "manifest.json")
        if (legacy.isFile) {
            return runCatching { FirmwareManifest.parse(legacy.readText()) }.getOrNull()
        }
        return buildsDir.listFiles()
            ?.filter { it.extension == "json" }
            ?.maxByOrNull { it.lastModified() }
            ?.let { runCatching { FirmwareManifest.parse(it.readText()) }.getOrNull() }
    }

    fun loadCachedHistory(): List<FirmwareManifest> =
        buildsDir.listFiles()
            ?.filter { it.extension == "json" }
            ?.mapNotNull { runCatching { FirmwareManifest.parse(it.readText()) }.getOrNull() }
            ?.sortedByDescending { it.builtAt }
            ?: emptyList()

    suspend fun fetchReleaseHistory(
        settings: RepoSettings = loadSettings(),
    ): List<BuildReleaseSummary> = withContext(Dispatchers.IO) {
        val apiUrl = "https://api.github.com/repos/${settings.repoSlug}/releases?per_page=20"
        val raw = httpGetBytes(apiUrl, settings.githubToken, acceptOctet = false).toString(Charsets.UTF_8)
        val arr = JSONArray(raw)
        val versioned = mutableListOf<BuildReleaseSummary>()
        var rolling: BuildReleaseSummary? = null

        for (i in 0 until arr.length()) {
            val rel = arr.getJSONObject(i)
            val tag = rel.optString("tag_name", "")
            val title = rel.optString("name", "").ifBlank { tag }
            val publishedAt = rel.optString("published_at", "")
            val body = rel.optString("body", "")
            val assetsArr = rel.optJSONArray("assets") ?: JSONArray()
            val urls = mutableMapOf<String, String>()
            for (j in 0 until assetsArr.length()) {
                val a = assetsArr.getJSONObject(j)
                val name = a.getString("name")
                val dl = if (settings.githubToken.isNotBlank()) a.getString("url")
                else a.getString("browser_download_url")
                urls[name] = dl
            }
            if (!urls.containsKey("manifest.json")) continue
            val summary = BuildReleaseSummary(tag, title, publishedAt, body, urls)
            when {
                tag.startsWith("build-") -> versioned.add(summary)
                tag == settings.releaseTag -> rolling = summary
            }
        }

        val list = if (versioned.isNotEmpty()) versioned else listOfNotNull(rolling)
        list.mapIndexed { idx, item -> item.copy(isLatest = idx == 0) }
    }

    suspend fun syncRelease(
        tag: String,
        assetUrls: Map<String, String> = emptyMap(),
        settings: RepoSettings = loadSettings(),
        onStatus: (String) -> Unit = {},
    ): FirmwareManifest = withContext(Dispatchers.IO) {
        val resolvedUrls = assetUrls.ifEmpty { resolveTagAssetUrls(settings, tag) }
        onStatus("Fetching build info ($tag)...")
        val manifestUrl = resolvedUrls["manifest.json"] ?: directReleaseUrl(settings, tag, "manifest.json")
        val manifestText = httpGetBytes(
            manifestUrl,
            settings.githubToken,
            acceptOctet = settings.githubToken.isNotBlank() && manifestUrl.contains("api.github.com"),
        ).toString(Charsets.UTF_8)

        val manifest = FirmwareManifest.parse(manifestText, fallbackTag = tag)
        manifestFileFor(tag).writeText(manifestText)

        for ((_, artifact) in manifest.artifacts) {
            if (!isCachedAndValid(artifact)) {
                onStatus("Downloading ${artifact.file}...")
                val url = resolvedUrls[artifact.file] ?: directReleaseUrl(settings, tag, artifact.file)
                val bytes = httpGetBytes(
                    url,
                    settings.githubToken,
                    acceptOctet = settings.githubToken.isNotBlank() && url.contains("api.github.com"),
                )
                val actualHash = sha256Hex(bytes)
                require(actualHash.equals(artifact.sha256, ignoreCase = true)) {
                    "SHA-256 mismatch for ${artifact.file}"
                }
                val validation = Uf2Validator.validate(bytes)
                require(validation.isValid) {
                    "Invalid UF2 binary for ${artifact.file}: ${validation.error}"
                }
                val tmp = File(blobsDir, "${artifact.sha256.lowercase()}.tmp")
                tmp.writeBytes(bytes)
                tmp.renameTo(blobFileFor(artifact))
            }
        }
        setSelectedTag(tag)
        manifest
    }

    private fun directReleaseUrl(settings: RepoSettings, tag: String, filename: String): String =
        "https://github.com/${settings.repoSlug}/releases/download/$tag/$filename"

    private fun resolveTagAssetUrls(settings: RepoSettings, tag: String): Map<String, String> {
        if (settings.githubToken.isBlank()) return emptyMap()
        val apiUrl = "https://api.github.com/repos/${settings.repoSlug}/releases/tags/$tag"
        val json = JSONObject(httpGetBytes(apiUrl, settings.githubToken, acceptOctet = false).toString(Charsets.UTF_8))
        val assets = json.optJSONArray("assets") ?: return emptyMap()
        val map = mutableMapOf<String, String>()
        for (i in 0 until assets.length()) {
            val a = assets.getJSONObject(i)
            map[a.getString("name")] = a.getString("url")
        }
        return map
    }

    companion object {
        fun sha256Hex(bytes: ByteArray): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            return digest.joinToString("") { "%02x".format(it) }
        }

        fun httpGetBytes(
            urlStr: String,
            token: String = "",
            acceptOctet: Boolean = false,
            onProgress: ((downloaded: Long, total: Long) -> Unit)? = null,
        ): ByteArray {
            var current = urlStr
            var redirects = 0
            while (redirects < 5) {
                val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = 15_000
                    readTimeout = 45_000
                    setRequestProperty("User-Agent", "ZMK-Flasher-Android/1.1")
                    setRequestProperty("Cache-Control", "no-cache")
                    if (acceptOctet) {
                        setRequestProperty("Accept", "application/octet-stream")
                    }
                    if (token.isNotBlank() && current.startsWith("https://api.github.com/")) {
                        setRequestProperty("Authorization", "Bearer $token")
                    }
                }
                val code = conn.responseCode
                if (code in 301..308) {
                    val loc = conn.getHeaderField("Location")
                        ?: error("Redirect ($code) without Location header")
                    conn.disconnect()
                    current = loc
                    redirects++
                    continue
                }
                if (code !in 200..299) {
                    val errBody = runCatching { conn.errorStream?.readBytes()?.toString(Charsets.UTF_8) }.getOrNull()
                    conn.disconnect()
                    error("HTTP $code fetching release${if (!errBody.isNullOrBlank()) ": ${errBody.take(140)}" else ""}")
                }
                val total = conn.contentLengthLong
                return conn.inputStream.use { input ->
                    val out = java.io.ByteArrayOutputStream()
                    val buf = ByteArray(16 * 1024)
                    var readTotal = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                        readTotal += n
                        onProgress?.invoke(readTotal, total)
                    }
                    out.toByteArray()
                }.also { conn.disconnect() }
            }
            error("Too many redirects")
        }
    }
}
