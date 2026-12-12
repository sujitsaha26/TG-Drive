package com.tgdrive.app.update

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** One published version of the app. */
data class UpdateInfo(
    val versionName: String,
    val versionCode: Int,
    val apkUrl: String,
    val sizeBytes: Long,
)

object UpdateConfig {
    /** Public repository that holds ONLY the APK releases (the source code repo stays private). */
    const val RELEASES_REPO = "sujitsaha26/TG-Drive-Releases"
}

object UpdateChecker {
    /**
     * Release tags look like "v0.1.12". CI uses the last number (the run number) as the Android
     * versionCode, so it is what we compare against the installed app.
     */
    fun versionCodeFromTag(tag: String): Int? =
        tag.trim().removePrefix("v").split('.').lastOrNull()?.toIntOrNull()

    /**
     * Asks GitHub for the newest release. Blocking: call from a background thread.
     * Returns null when nothing has been published yet.
     */
    fun fetchLatest(): UpdateInfo? {
        val url = URL("https://api.github.com/repos/${UpdateConfig.RELEASES_REPO}/releases/latest")
        val conn = url.openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 15_000
            conn.readTimeout = 15_000
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            when (val code = conn.responseCode) {
                200 -> Unit
                404 -> return null
                else -> throw IllegalStateException("GitHub answered with code $code")
            }
            val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            val tag = json.getString("tag_name")
            val versionCode = versionCodeFromTag(tag) ?: return null
            val assets = json.getJSONArray("assets")
            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)
                if (asset.getString("name").endsWith(".apk")) {
                    return UpdateInfo(
                        versionName = tag.removePrefix("v"),
                        versionCode = versionCode,
                        apkUrl = asset.getString("browser_download_url"),
                        sizeBytes = asset.getLong("size"),
                    )
                }
            }
            return null
        } finally {
            conn.disconnect()
        }
    }
}
