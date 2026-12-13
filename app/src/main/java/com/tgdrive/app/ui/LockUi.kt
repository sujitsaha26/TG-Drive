package com.tgdrive.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.tgdrive.app.security.AppLock
import com.tgdrive.app.security.LockLogic
import com.tgdrive.app.security.PinResult
import kotlinx.coroutines.delay

/** Four dots and a number pad. Calls [onComplete] with the four digits as soon as they are typed. */
@Composable
fun PinEntry(
    title: String,
    subtitle: String?,
    error: String?,
    enabled: Boolean,
    onComplete: (String) -> Unit,
    modifier: Modifier = Modifier,
    onBiometric: (() -> Unit)? = null,
) {
    var pin by remember { mutableStateOf("") }
    fun add(digit: Char) {
        if (!enabled || pin.length >= LockLogic.PIN_LENGTH) return
        pin += digit
        if (pin.length == LockLogic.PIN_LENGTH) {
            val done = pin
            pin = ""
            onComplete(done)
        }
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        if (subtitle != null) {
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(vertical = 8.dp)) {
            repeat(LockLogic.PIN_LENGTH) { i ->
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(
                            if (i < pin.length) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant,
                        ),
                )
            }
        }
        Text(
            error ?: " ",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            textAlign = TextAlign.Center,
        )
        listOf("123", "456", "789").forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                row.forEach { d -> Key(enabled = enabled, onClick = { add(d) }) { Text(d.toString(), style = MaterialTheme.typography.headlineSmall) } }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            if (onBiometric != null) {
                Key(enabled = enabled, onClick = onBiometric, plain = true) {
                    Icon(Icons.Filled.Fingerprint, contentDescription = "Use fingerprint", tint = MaterialTheme.colorScheme.primary)
                }
            } else {
                Box(Modifier.size(68.dp))
            }
            Key(enabled = enabled, onClick = { add('0') }) { Text("0", style = MaterialTheme.typography.headlineSmall) }
            Key(enabled = enabled, onClick = { if (pin.isNotEmpty()) pin = pin.dropLast(1) }, plain = true) {
                Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Delete last digit")
            }
        }
    }
}

@Composable
private fun Key(enabled: Boolean, onClick: () -> Unit, plain: Boolean = false, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .size(68.dp)
            .clip(CircleShape)
            .background(if (plain) MaterialTheme.colorScheme.background.copy(alpha = 0f) else MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** Covers the whole app until the right PIN (or fingerprint) is given. */
@Composable
fun LockScreen(
    appLock: AppLock,
    biometricReady: Boolean,
    onUnlocked: () -> Unit,
    onAskBiometric: () -> Unit,
) {
    var error by remember { mutableStateOf<String?>(null) }
    var waitSeconds by remember { mutableIntStateOf(0) }
    val useBiometric = biometricReady && appLock.settings.useBiometric

    LaunchedEffect(Unit) {
        if (useBiometric) {
            delay(350)
            onAskBiometric()
        }
    }
    LaunchedEffect(waitSeconds > 0) {
        while (waitSeconds > 0) {
            delay(1000)
            waitSeconds -= 1
            if (waitSeconds == 0) error = null
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize().pointerInput(Unit) { },
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier.size(56.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            PinEntry(
                title = "Enter your PIN",
                subtitle = "TG Drive is locked",
                error = error,
                enabled = waitSeconds == 0,
                modifier = Modifier.padding(top = 20.dp),
                onBiometric = if (useBiometric) onAskBiometric else null,
                onComplete = { pin ->
                    when (val r = appLock.verify(pin)) {
                        PinResult.Ok -> onUnlocked()
                        is PinResult.Wrong -> error = "Wrong PIN. ${r.triesLeft} tries left before a short wait."
                        is PinResult.LockedOut -> {
                            waitSeconds = r.seconds
                            error = "Too many wrong tries. Wait a moment."
                        }
                    }
                },
            )
            if (waitSeconds > 0) {
                Text("Try again in $waitSeconds s", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** A pop-up that asks for a PIN (used when setting, changing or removing the lock). */
@Composable
fun PinDialog(
    title: String,
    subtitle: String?,
    error: String?,
    onDismiss: () -> Unit,
    onComplete: (String) -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                PinEntry(title = title, subtitle = subtitle, error = error, enabled = true, onComplete = onComplete)
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    }
}
