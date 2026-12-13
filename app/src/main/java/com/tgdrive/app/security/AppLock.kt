package com.tgdrive.app.security

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class RelockDelay(val label: String, val millis: Long) {
    IMMEDIATELY("Now", 0L),
    TEN_SECONDS("10 sec", 10_000L),
    THIRTY_SECONDS("30 sec", 30_000L),
    ONE_MINUTE("1 min", 60_000L),
    FIFTEEN_MINUTES("15 min", 900_000L),
    THIRTY_MINUTES("30 min", 1_800_000L),
    ONE_HOUR("1 hour", 3_600_000L),
}

data class LockSettings(
    val pinSet: Boolean,
    val useBiometric: Boolean,
    val delay: RelockDelay,
    val blockScreenshots: Boolean,
)

sealed interface PinResult {
    data object Ok : PinResult
    data class Wrong(val triesLeft: Int) : PinResult
    data class LockedOut(val seconds: Int) : PinResult
}

/** The PIN (stored only as a salted hash, encrypted by the Keystore) and the lock preferences. */
class AppLock(context: Context, private val store: SecureStore = SecureStore(context)) {
    private val prefs = context.getSharedPreferences("app_lock", Context.MODE_PRIVATE)

    var settings by mutableStateOf(load())
        private set

    private fun load() = LockSettings(
        // If the encrypted PIN can no longer be read, the lock counts as off instead of locking the owner out forever.
        pinSet = store.getString(KEY_PIN) != null,
        useBiometric = prefs.getBoolean("biometric", false),
        delay = runCatching { RelockDelay.valueOf(prefs.getString("delay", null) ?: "") }
            .getOrDefault(RelockDelay.ONE_MINUTE),
        blockScreenshots = prefs.getBoolean("block_screenshots", false),
    )

    fun setPin(pin: String) {
        require(LockLogic.isValidPin(pin))
        store.putString(KEY_PIN, LockLogic.newHash(pin))
        prefs.edit().putInt("failures", 0).putLong("locked_until", 0).apply()
        settings = load()
    }

    fun disable() {
        store.remove(KEY_PIN)
        prefs.edit().putBoolean("biometric", false).putInt("failures", 0).putLong("locked_until", 0).apply()
        settings = load()
    }

    fun setBiometric(on: Boolean) {
        prefs.edit().putBoolean("biometric", on).apply()
        settings = load()
    }

    fun setDelay(delay: RelockDelay) {
        prefs.edit().putString("delay", delay.name).apply()
        settings = load()
    }

    fun setBlockScreenshots(on: Boolean) {
        prefs.edit().putBoolean("block_screenshots", on).apply()
        settings = load()
    }

    fun verify(pin: String): PinResult {
        val now = System.currentTimeMillis()
        val until = prefs.getLong("locked_until", 0)
        if (now < until) return PinResult.LockedOut(((until - now + 999) / 1000).toInt())
        val stored = store.getString(KEY_PIN) ?: return PinResult.Ok
        if (LockLogic.matches(pin, stored)) {
            prefs.edit().putInt("failures", 0).putLong("locked_until", 0).apply()
            return PinResult.Ok
        }
        val failures = prefs.getInt("failures", 0) + 1
        val wait = LockLogic.lockoutMillis(failures)
        prefs.edit()
            .putInt("failures", failures)
            .putLong("locked_until", if (wait > 0) now + wait else 0)
            .apply()
        return if (wait > 0) PinResult.LockedOut((wait / 1000).toInt()) else PinResult.Wrong(5 - failures % 5)
    }

    private companion object {
        const val KEY_PIN = "app_lock_pin"
    }
}
