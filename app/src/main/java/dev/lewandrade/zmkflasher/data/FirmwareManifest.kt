package dev.lewandrade.zmkflasher.data

import org.json.JSONObject

data class GitMeta(
    val sha: String,
    val branch: String,
    val dirty: Boolean,
    val message: String,
)

data class ArtifactInfo(
    val key: String,
    val file: String,
    val sha256: String,
    val size: Long,
    val builtAt: String,
)

data class FirmwareManifest(
    val version: Int,
    val buildId: String,
    val note: String,
    val builtAt: String,
    val board: String,
    val layers: List<String>,
    val changes: List<String>,
    val git: GitMeta,
    val artifacts: Map<String, ArtifactInfo>,
) {
    val displayTitle: String
        get() = note.ifBlank {
            if (!git.dirty && git.message.isNotBlank()) git.message
            else buildId.ifBlank { "Firmware build" }
        }

    companion object {
        fun parse(jsonText: String, fallbackTag: String = ""): FirmwareManifest {
            val root = JSONObject(jsonText)
            val gitObj = root.optJSONObject("git") ?: JSONObject()
            val git = GitMeta(
                sha = gitObj.optString("sha", ""),
                branch = gitObj.optString("branch", ""),
                dirty = gitObj.optBoolean("dirty", false),
                message = gitObj.optString("message", ""),
            )
            val artifactsObj = root.optJSONObject("artifacts") ?: JSONObject()
            val artifacts = linkedMapOf<String, ArtifactInfo>()
            val keys = artifactsObj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val obj = artifactsObj.getJSONObject(key)
                artifacts[key] = ArtifactInfo(
                    key = key,
                    file = obj.getString("file"),
                    sha256 = obj.getString("sha256"),
                    size = obj.getLong("size"),
                    builtAt = obj.optString("built_at", ""),
                )
            }
            val layers = buildList {
                val arr = root.optJSONArray("layers")
                if (arr != null) {
                    for (i in 0 until arr.length()) add(arr.optString(i))
                }
            }.filter { it.isNotBlank() }

            val changes = buildList {
                val arr = root.optJSONArray("changes")
                if (arr != null) {
                    for (i in 0 until arr.length()) add(arr.optString(i))
                }
            }.filter { it.isNotBlank() }

            val buildId = root.optString("build_id", "").ifBlank { fallbackTag }
            val note = root.optString("note", "")

            return FirmwareManifest(
                version = root.optInt("version", 1),
                buildId = buildId,
                note = note,
                builtAt = root.optString("built_at", ""),
                board = root.optString("board", ""),
                layers = layers,
                changes = changes,
                git = git,
                artifacts = artifacts,
            )
        }
    }
}

data class BuildReleaseSummary(
    val tag: String,
    val title: String,
    val publishedAt: String,
    val body: String,
    val assetUrls: Map<String, String>,
    val isLatest: Boolean = false,
)
