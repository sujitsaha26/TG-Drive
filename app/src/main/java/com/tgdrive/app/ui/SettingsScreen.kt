package com.tgdrive.app.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.ui.Alignment
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tgdrive.app.security.AppLock
import com.tgdrive.app.security.PinResult
import com.tgdrive.app.security.RelockDelay
import com.tgdrive.app.ui.theme.ThemeMode
import com.tgdrive.app.update.UpdateCard
import com.tgdrive.app.update.UpdateInfo
import com.tgdrive.app.update.UpdateState

@Composable
fun SettingsScreen(
    userName: String?,
    channelTitle: String,
    versionName: String,
    themeMode: ThemeMode,
    onThemeMode: (ThemeMode) -> Unit,
    updateState: UpdateState,
    onCheckUpdate: () -> Unit,
    onInstallUpdate: (UpdateInfo) -> Unit,
    onLogout: () -> Unit,
    appLock: AppLock,
    biometricAvailable: Boolean,
    onBlockScreenshots: (Boolean) -> Unit,
    contentPadding: PaddingValues,
) {
    var confirmLogout by remember { mutableStateOf(false) }
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
            start = 20.dp,
            end = 20.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { Text("Settings", style = MaterialTheme.typography.headlineMedium) }

        item {
            Section("Account") {
                Text(userName ?: "Signed in", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Storage channel: $channelTitle",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(onClick = { confirmLogout = true }) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("Log out", modifier = Modifier.padding(start = 8.dp))
                }
            }
        }

        item {
            SecuritySection(appLock, biometricAvailable, onBlockScreenshots)
        }

        item {
            Section("Appearance") {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = mode == themeMode,
                            onClick = { onThemeMode(mode) },
                            label = { Text(mode.label) },
                        )
                    }
                }
            }
        }

        item {
            UpdateCard(state = updateState, onCheck = onCheckUpdate, onInstall = onInstallUpdate)
        }

        item {
            Section("About") {
                Text("TG Drive, version $versionName", style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Files stay in your own Telegram account. Nothing is sent to any other server.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text("Log out of Telegram?") },
            text = { Text("Your files stay in the channel. You can sign in again any time.") },
            confirmButton = {
                TextButton(onClick = { confirmLogout = false; onLogout() }) { Text("Log out") }
            },
            dismissButton = {
                TextButton(onClick = { confirmLogout = false }) { Text("Stay signed in") }
            },
        )
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}

private sealed interface PinFlow {
    data object None : PinFlow
    data object SetFirst : PinFlow
    data class SetConfirm(val first: String) : PinFlow
    data object VerifyForDisable : PinFlow
    data object VerifyForChange : PinFlow
}

@Composable
private fun SwitchRow(title: String, text: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (text != null) {
                Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SecuritySection(appLock: AppLock, biometricAvailable: Boolean, onBlockScreenshots: (Boolean) -> Unit) {
    val settings = appLock.settings
    var flow by remember { mutableStateOf<PinFlow>(PinFlow.None) }
    var error by remember { mutableStateOf<String?>(null) }

    fun close() {
        flow = PinFlow.None
        error = null
    }

    Section("Security") {
        SwitchRow(
            title = "App lock",
            text = "Ask for a 4-digit PIN when the app is opened.",
            checked = settings.pinSet,
            onChange = { on ->
                error = null
                flow = if (on) PinFlow.SetFirst else PinFlow.VerifyForDisable
            },
        )
        if (settings.pinSet) {
            if (biometricAvailable) {
                SwitchRow(
                    title = "Unlock with fingerprint or face",
                    text = null,
                    checked = settings.useBiometric,
                    onChange = appLock::setBiometric,
                )
            }
            Text("Lock again", style = MaterialTheme.typography.bodyMedium)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RelockDelay.entries.forEach { d ->
                    FilterChip(
                        selected = d == settings.delay,
                        onClick = { appLock.setDelay(d) },
                        label = { Text(d.label) },
                    )
                }
            }
            OutlinedButton(onClick = { error = null; flow = PinFlow.VerifyForChange }) { Text("Change PIN") }
        }
        SwitchRow(
            title = "Hide app in screenshots",
            text = "Also hides the app preview in the recent apps list.",
            checked = settings.blockScreenshots,
            onChange = onBlockScreenshots,
        )
    }

    when (val f = flow) {
        PinFlow.None -> Unit
        PinFlow.SetFirst -> PinDialog(
            title = "Choose a PIN",
            subtitle = "Pick 4 digits you will remember.",
            error = error,
            onDismiss = ::close,
            onComplete = { pin -> error = null; flow = PinFlow.SetConfirm(pin) },
        )
        is PinFlow.SetConfirm -> PinDialog(
            title = "Type the PIN again",
            subtitle = null,
            error = error,
            onDismiss = ::close,
            onComplete = { pin ->
                if (pin == f.first) {
                    appLock.setPin(pin)
                    close()
                } else {
                    error = "The two PINs are different. Start again."
                    flow = PinFlow.SetFirst
                }
            },
        )
        PinFlow.VerifyForDisable, PinFlow.VerifyForChange -> PinDialog(
            title = "Enter your current PIN",
            subtitle = null,
            error = error,
            onDismiss = ::close,
            onComplete = { pin ->
                when (val r = appLock.verify(pin)) {
                    PinResult.Ok -> {
                        error = null
                        if (f == PinFlow.VerifyForDisable) {
                            appLock.disable()
                            close()
                        } else {
                            flow = PinFlow.SetFirst
                        }
                    }
                    is PinResult.Wrong -> error = "Wrong PIN."
                    is PinResult.LockedOut -> error = "Too many wrong tries. Wait ${r.seconds} s."
                }
            },
        )
    }
}
