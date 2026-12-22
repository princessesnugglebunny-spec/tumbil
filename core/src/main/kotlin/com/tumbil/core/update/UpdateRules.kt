package com.tumbil.core.update

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** A release fetched from the distribution endpoint. */
data class RemoteRelease(
    val tag: String,
    val name: String,
    val apkUrl: String?,
    val publishedAt: String?,
)

/**
 * Reads the distribution release JSON and compares build numbers.
 *
 * The rolling release is named `Latest build · <run number>`, and the app's
 * versionCode is the same run number, so an update is a numeric comparison.
 */
object UpdateRules {

    private val json = Json { ignoreUnknownKeys = true }
    private val trailingNumber = Regex("""(\d+)\s*$""")

    /** Parses a GitHub release payload, or null when it is not a release. */
    fun releaseFrom(raw: String): RemoteRelease? {
        val element = runCatching { json.parseToJsonElement(raw) }.getOrNull() as? JsonObject ?: return null
        val tag = (element["tag_name"] as? JsonPrimitive)?.contentOrNull ?: return null
        val name = (element["name"] as? JsonPrimitive)?.contentOrNull ?: tag
        val assets = element["assets"] as? JsonArray ?: JsonArray(emptyList())
        // Prefer the app release APK: the release also holds the debug and bridge APKs.
        val apk = assets
            .mapNotNull { it as? JsonObject }
            .mapNotNull { asset ->
                val assetName = (asset["name"] as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
                val url = (asset["browser_download_url"] as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
                if (!assetName.endsWith(".apk")) return@mapNotNull null
                assetName to url
            }
            .minByOrNull { (assetName, _) ->
                when {
                    assetName == "app-github-release.apk" -> 0
                    assetName == "app-github-debug.apk" -> 1
                    assetName.startsWith("app-") -> 2
                    else -> 3
                }
            }
            ?.second
        return RemoteRelease(
            tag = tag,
            name = name,
            apkUrl = apk,
            publishedAt = (element["published_at"] as? JsonPrimitive)?.contentOrNull,
        )
    }

    /** Extracts the build number from a release name, or null. */
    fun buildNumber(name: String): Int? =
        trailingNumber.find(name.trim())?.groupValues?.get(1)?.toIntOrNull()

    /** True when [remote] is newer than [local]. */
    fun isNewer(local: Int, remote: Int?): Boolean = remote != null && remote > local
}
