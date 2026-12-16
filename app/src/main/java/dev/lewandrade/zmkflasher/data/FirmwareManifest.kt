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
    val builtAt: String,
    val board: String,
    val git: GitMeta,
    val artifacts: Map<String, ArtifactInfo>,
) {
    companion object {
        fun parse(jsonText: String): FirmwareManifest {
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
            return FirmwareManifest(
                version = root.optInt("version", 1),
                builtAt = root.optString("built_at", ""),
                board = root.optString("board", ""),
                git = git,
                artifacts = artifacts,
            )
        }
    }
}
