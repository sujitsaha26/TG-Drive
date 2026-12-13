package com.tgdrive.app.transfer

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

object RecentList {
    /** Puts [id] first, removing an earlier copy, and keeps at most [max] entries. */
    fun push(list: List<Long>, id: Long, max: Int = 30): List<Long> =
        (listOf(id) + list.filter { it != id }).take(max)
}

/** Which files you starred and which you opened lately. Kept on this phone only. */
class UserLists(context: Context) {
    private val prefs = context.getSharedPreferences("user_lists", Context.MODE_PRIVATE)

    var favorites by mutableStateOf(
        (prefs.getStringSet("favorites", emptySet()) ?: emptySet()).mapNotNull { it.toLongOrNull() }.toSet(),
    )
        private set

    var recents by mutableStateOf(
        (prefs.getString("recents", "") ?: "").split(",").mapNotNull { it.toLongOrNull() },
    )
        private set

    fun toggleFavorite(messageId: Long) {
        favorites = if (messageId in favorites) favorites - messageId else favorites + messageId
        prefs.edit().putStringSet("favorites", favorites.map { it.toString() }.toSet()).apply()
    }

    fun noteOpened(messageId: Long) {
        recents = RecentList.push(recents, messageId)
        prefs.edit().putString("recents", recents.joinToString(",")).apply()
    }
}
