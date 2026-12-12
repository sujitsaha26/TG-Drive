package com.tgdrive.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tgdrive.app.transfer.UploadItem
import com.tgdrive.app.transfer.UploadState
import com.tgdrive.app.transfer.formatBytes

@Composable
fun UploadsCard(
    items: List<UploadItem>,
    onPicked: (List<Uri>) -> Unit,
    onClearFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) onPicked(uris)
    }
    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Upload", style = MaterialTheme.typography.titleMedium)
            Text("Pick any files. They are sent to your private channel as originals, unchanged. Keep the app open until they finish.")
            Button(onClick = { picker.launch(arrayOf("*/*")) }) { Text("Choose files") }

            items.asReversed().forEach { item ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val size = if (item.sizeBytes > 0) " (${formatBytes(item.sizeBytes)})" else ""
                    when (val state = item.state) {
                        UploadState.Preparing -> {
                            Text("Preparing$size...", style = MaterialTheme.typography.bodySmall)
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        is UploadState.Uploading -> {
                            Text("Uploading ${(state.progress * 100).toInt()}%$size", style = MaterialTheme.typography.bodySmall)
                            LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth())
                        }
                        UploadState.Done -> Text("Uploaded$size", style = MaterialTheme.typography.bodySmall)
                        is UploadState.Failed -> Text(
                            "Failed: ${state.message}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            if (items.any { it.state is UploadState.Done || it.state is UploadState.Failed }) {
                TextButton(onClick = onClearFinished) { Text("Clear finished") }
            }
        }
    }
}
