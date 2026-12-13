package com.tgdrive.app.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * The update status. With [compact] (used on Home) it stays hidden unless there is something to do,
 * so the dashboard is not cluttered by "you are up to date".
 */
@Composable
fun UpdateCard(
    state: UpdateState,
    onCheck: () -> Unit,
    onInstall: (UpdateInfo) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    versionName: String? = null,
) {
    if (compact && (state == UpdateState.Idle || state == UpdateState.Checking ||
            state == UpdateState.UpToDate || state == UpdateState.NoRelease)
    ) return

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = if (compact) MaterialTheme.shapes.large else MaterialTheme.shapes.extraLarge,
        color = if (compact) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!compact) {
                Text(
                    "APP UPDATES",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    letterSpacing = androidx.compose.ui.unit.TextUnit(1f, androidx.compose.ui.unit.TextUnitType.Sp),
                    color = MaterialTheme.colorScheme.tertiary,
                )
                if (versionName != null) {
                    Text(
                        "TG Drive $versionName",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    )
                }
            }
            when (state) {
                UpdateState.Idle -> {
                    OutlinedButton(onClick = onCheck) { Text("Check for updates") }
                }
                UpdateState.Checking -> {
                    Text("Checking...")
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                UpdateState.UpToDate -> {
                    Text("You have the latest version.")
                    OutlinedButton(onClick = onCheck) { Text("Check again") }
                }
                UpdateState.NoRelease -> {
                    Text("No published version found yet.")
                    OutlinedButton(onClick = onCheck) { Text("Check again") }
                }
                is UpdateState.Available -> {
                    Text("New version ${state.info.versionName} is ready.", style = MaterialTheme.typography.titleSmall)
                    Button(onClick = { onInstall(state.info) }) { Text("Update now") }
                }
                is UpdateState.NeedsPermission -> {
                    Text("Allow TG Drive to install updates in the screen that just opened, then come back and press the button.")
                    Button(onClick = { onInstall(state.info) }) { Text("Update now") }
                }
                is UpdateState.Downloading -> {
                    Text("Downloading update, ${(state.progress * 100).toInt()}%")
                    LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth())
                }
                UpdateState.Installing -> {
                    Text("Installing. Confirm if Android asks.")
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                is UpdateState.Failed -> {
                    Text(state.message, color = MaterialTheme.colorScheme.error)
                    OutlinedButton(onClick = onCheck) { Text("Try again") }
                }
            }
        }
    }
}
