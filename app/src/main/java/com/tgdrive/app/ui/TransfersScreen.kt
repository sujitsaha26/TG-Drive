package com.tgdrive.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tgdrive.app.transfer.LibraryItem
import com.tgdrive.app.transfer.UploadItem
import com.tgdrive.app.transfer.UploadState
import com.tgdrive.app.transfer.formatBytes

/** Everything going up or coming down right now, plus what just finished. */
@Composable
fun TransfersScreen(
    uploads: List<UploadItem>,
    downloads: List<LibraryItem>,
    onChooseFiles: () -> Unit,
    onClearFinished: () -> Unit,
    onCancelDownload: (LibraryItem) -> Unit,
    contentPadding: PaddingValues,
) {
    val finished = uploads.any { it.state is UploadState.Done || it.state is UploadState.Failed }
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
            start = 20.dp,
            end = 20.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Transfers", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Files go to your private channel exactly as they are. Transfers keep running in the background.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(onClick = onChooseFiles) {
                        Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("Choose files", modifier = Modifier.padding(start = 8.dp))
                    }
                    if (finished) TextButton(onClick = onClearFinished) { Text("Clear finished") }
                }
            }
        }

        if (uploads.isEmpty() && downloads.isEmpty()) {
            item {
                Text(
                    "Nothing is moving right now. Choose files to upload, or download from the Files tab.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }

        items(downloads, key = { "d" + it.messageId }) { file ->
            TransferCard(
                icon = { Icon(Icons.Filled.CloudDownload, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                name = file.name,
                line = file.busy ?: "Downloading ${((file.progress ?: 0f) * 100).toInt()}%",
                progress = if (file.busy != null) null else file.progress,
                indeterminate = file.busy != null,
                trailing = if (file.busy != null) null else {
                    {
                        IconButton(onClick = { onCancelDownload(file) }) {
                            Icon(Icons.Filled.Close, contentDescription = "Cancel download")
                        }
                    }
                },
            )
        }

        items(uploads.asReversed(), key = { "u" + it.id }) { item ->
            val size = if (item.sizeBytes > 0) ", ${formatBytes(item.sizeBytes)}" else ""
            when (val state = item.state) {
                UploadState.Preparing -> TransferCard(
                    icon = { Icon(Icons.Filled.CloudUpload, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                    name = item.name,
                    line = "Preparing$size",
                    progress = null,
                    indeterminate = true,
                )
                is UploadState.Uploading -> TransferCard(
                    icon = { Icon(Icons.Filled.CloudUpload, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                    name = item.name,
                    line = "Uploading ${(state.progress * 100).toInt()}%$size",
                    progress = state.progress,
                )
                UploadState.Done -> TransferCard(
                    icon = { Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                    name = item.name,
                    line = "Uploaded$size",
                    progress = null,
                )
                is UploadState.Failed -> TransferCard(
                    icon = { Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                    name = item.name,
                    line = "Failed: ${state.message}",
                    progress = null,
                    isError = true,
                )
            }
        }
    }
}

@Composable
private fun TransferCard(
    icon: @Composable () -> Unit,
    name: String,
    line: String,
    progress: Float?,
    modifier: Modifier = Modifier,
    indeterminate: Boolean = false,
    isError: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                icon()
                Column(modifier = Modifier.weight(1f)) {
                    Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        line,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                trailing?.invoke()
            }
            if (progress != null) {
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
            } else if (indeterminate) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }
    }
}
