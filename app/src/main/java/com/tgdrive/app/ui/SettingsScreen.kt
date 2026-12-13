package com.tgdrive.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
            top = contentPadding.calculateTopPadding() + 16.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
            start = 20.dp,
            end = 20.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column {
                Text("Settings", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                Text(
                    "Protect your personal cloud storage.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            Section("APPEARANCE") {
                Text("Choose how TG Drive looks.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                ThemeMode.entries.forEach { mode ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { onThemeMode(mode) },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        RadioButton(selected = mode == themeMode, onClick = { onThemeMode(mode) })
                        Column {
                            Text(
                                when (mode) {
                                    ThemeMode.LIGHT -> "Light mode"
                                    ThemeMode.DARK -> "Dark mode"
                                    ThemeMode.SYSTEM -> "System default"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (mode == ThemeMode.SYSTEM) {
                                Text(
                                    "Follows your phone's current theme.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            UpdateCard(state = updateState, onCheck = onCheckUpdate, onInstall = onInstallUpdate, versionName = versionName)
        }

        item {
            Section("TELEGRAM ACCOUNT") {
                Text(userName ?: "Signed in", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "Storage channel: $channelTitle",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "Sign out from this Telegram account and connect another one. Your files stay in the channel.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(onClick = { confirmLogout = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Switch Telegram account")
                }
            }
        }

        item {
            SecuritySection(appLock, biometricAvailable, onBlockScreenshots)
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
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                color = MaterialTheme.colorScheme.tertiary,
            )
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
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            if (text != null) {
                Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

    Section("SECURITY") {
        if (!settings.pinSet) {
            Text("PIN lock is off", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("Ask for a 4-digit PIN every time the app is opened.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = { error = null; flow = PinFlow.SetFirst }, modifier = Modifier.fillMaxWidth()) {
                Text("Turn on PIN lock")
            }
        } else {
            Text("PIN lock is on", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "A 4-digit PIN is needed to open the app. It is stored only as a salted hash.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = { error = null; flow = PinFlow.VerifyForChange }, modifier = Modifier.fillMaxWidth()) {
                Text("Change PIN")
            }
            OutlinedButton(onClick = { error = null; flow = PinFlow.VerifyForDisable }, modifier = Modifier.fillMaxWidth()) {
                Text("Turn off PIN lock")
            }

            if (biometricAvailable) {
                Text(
                    if (settings.useBiometric) "Biometric unlock is on" else "Biometric unlock is off",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "Use your fingerprint or face. The PIN always works as a fallback.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(onClick = { appLock.setBiometric(!settings.useBiometric) }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (settings.useBiometric) "Turn off biometric unlock" else "Turn on biometric unlock")
                }
            }

            Text(
                "AUTO LOCK",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                color = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.padding(top = 8.dp),
            )
            Text("Lock the app after it stays in the background for:", color = MaterialTheme.colorScheme.onSurfaceVariant)
            RelockDelay.entries.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    row.forEach { d ->
                        FilterChip(
                            selected = d == settings.delay,
                            onClick = { appLock.setDelay(d) },
                            label = { Text(d.label) },
                        )
                    }
                }
            }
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
