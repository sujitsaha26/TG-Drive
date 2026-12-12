package com.tgdrive.app.update

import java.net.HttpURLConnection
import java.net.URL

/** One published version of the app. */
data class UpdateInfo(
    val versionName: String,
    val versionCode: Int,
    val apkUrl: String,
    /** 0 when unknown (the size is then taken from the download itself). */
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
     * GitHub answers ".../releases/latest" with a redirect to ".../releases/tag/<tag>".
     * Returns that tag, or null if the address does not point at a release.
     */
    fun tagFromLocation(location: String?): String? {
        if (location == null) return null
        val tag = location.substringAfter("/releases/tag/", "").substringBefore('?').trim('/')
        return tag.takeIf { it.isNotEmpty() }
    }

    /**
     * Finds the newest release WITHOUT the GitHub API (whose logged-out limit of 60 requests an hour
     * is shared by everyone on the same mobile network and often runs out). Blocking: call from a
     * background thread. Returns null when nothing has been published yet.
     */
    fun fetchLatest(): UpdateInfo? {
        val repo = UpdateConfig.RELEASES_REPO
        val conn = URL("https://github.com/$repo/releases/latest").openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 15_000
            conn.readTimeout = 15_000
            conn.instanceFollowRedirects = false
            conn.setRequestProperty("User-Agent", "TGDrive-updater")
            val code = conn.responseCode
            if (code == 404) return null
            if (code !in 300..399) throw IllegalStateException("GitHub answered with code $code")
            val tag = tagFromLocation(conn.getHeaderField("Location")) ?: return null
            val versionCode = versionCodeFromTag(tag) ?: return null
            return UpdateInfo(
                versionName = tag.removePrefix("v"),
                versionCode = versionCode,
                // CI always names the file TGDrive-<tag>.apk
                apkUrl = "https://github.com/$repo/releases/download/$tag/TGDrive-$tag.apk",
                sizeBytes = 0,
            )
        } finally {
            conn.disconnect()
        }
    }
}
