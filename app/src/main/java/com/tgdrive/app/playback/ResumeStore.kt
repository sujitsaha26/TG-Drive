package com.tgdrive.app.playback

import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.Player

object ResumeLogic {
    /**
     * The position to remember for "continue watching", or 0 to forget it.
     * Very early positions and the last 5 seconds are not worth resuming.
     */
    fun positionToStore(positionMs: Long, durationMs: Long?): Long = when {
        durationMs != null && positionMs >= durationMs - 5_000 -> 0L
        positionMs > 3_000 -> positionMs
        else -> 0L
    }
}

/** Remembers where you stopped in each video/song, so playing it again continues from there. */
class ResumeStore(context: Context) {
    private val prefs = context.getSharedPreferences("tgdrive_resume", Context.MODE_PRIVATE)

    fun get(messageId: Long): Long = prefs.getLong(messageId.toString(), 0L)

    fun save(player: Player) {
        val id = player.currentMediaItem?.mediaId ?: return
        val duration = player.duration.takeIf { it != C.TIME_UNSET && it > 0 }
        val position = ResumeLogic.positionToStore(player.currentPosition, duration)
        val editor = prefs.edit()
        if (position > 0) editor.putLong(id, position) else editor.remove(id)
        editor.apply()
    }
}
