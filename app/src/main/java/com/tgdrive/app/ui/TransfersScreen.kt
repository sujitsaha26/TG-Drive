package com.tgdrive.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tgdrive.app.transfer.LibraryItem
import com.tgdrive.app.transfer.UploadItem
import com.tgdrive.app.transfer.UploadState
import com.tgdrive.app.transfer.formatBytes

private enum class TransferFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    COMPLETED("Completed"),
    FAILED("Failed"),
}

private fun UploadItem.isActive() = state is UploadState.Preparing || state is UploadState.Uploading

/** Everything going up or coming down right now, plus what just finished or failed. */
@Composable
fun TransfersScreen(
    uploads: List<UploadItem>,
    downloads: List<LibraryItem>,
    onChooseFiles: () -> Unit,
    onClearFinished: () -> Unit,
    onCancelDownload: (LibraryItem) -> Unit,
    contentPadding: PaddingValues,
) {
    var filterIndex by rememberSaveable { mutableIntStateOf(0) }
    val filter = TransferFilter.entries[filterIndex]

    val active = uploads.count { it.isActive() } + downloads.size
    val completed = uploads.count { it.state is UploadState.Done }
    val failed = uploads.count { it.state is UploadState.Failed }

    val shownUploads = uploads.asReversed().filter {
        when (filter) {
            TransferFilter.ALL -> true
            TransferFilter.ACTIVE -> it.isActive()
            TransferFilter.COMPLETED -> it.state is UploadState.Done
            TransferFilter.FAILED -> it.state is UploadState.Failed
        }
    }
    val shownDownloads = if (filter == TransferFilter.ALL || filter == TransferFilter.ACTIVE) downloads else emptyList()

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 16.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
            start = 20.dp,
            end = 20.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column {
                Text("Transfers", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                Text(
                    "Watch uploads and downloads. They keep going in the background.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TransferFilter.entries.forEach { f ->
                    FilterChip(
                        selected = f == filter,
                        onClick = { filterIndex = f.ordinal },
                        label = { Text(f.label) },
                    )
                }
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
            ) {
                Row(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                    Stat("Active", active, MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
                    Stat("Completed", completed, MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                    Stat("Failed", failed, MaterialTheme.colorScheme.error, Modifier.weight(1f))
                }
            }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Uploads", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                if (uploads.any { !it.isActive() }) {
                    TextButton(onClick = onClearFinished) { Text("Clear finished", color = MaterialTheme.colorScheme.tertiary) }
                }
                TextButton(onClick = onChooseFiles) { Text("Choose files", color = MaterialTheme.colorScheme.tertiary) }
            }
        }
        if (shownUploads.isEmpty()) {
            item {
                Text(
                    if (uploads.isEmpty()) "No uploads yet." else "Nothing here for this filter.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        shownUploads.forEach { item ->
            item(key = "u" + item.id) {
                val size = if (item.sizeBytes > 0) ", ${formatBytes(item.sizeBytes)}" else ""
                when (val state = item.state) {
                    UploadState.Preparing -> TransferCard(
                        icon = { Icon(Icons.Filled.CloudUpload, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary) },
                        name = item.name,
                        line = "Preparing$size",
                        progress = null,
                        indeterminate = true,
                    )
                    is UploadState.Uploading -> TransferCard(
                        icon = { Icon(Icons.Filled.CloudUpload, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary) },
                        name = item.name,
                        line = "Uploading ${(state.progress * 100).toInt()}%$size",
                        progress = state.progress,
                    )
                    UploadState.Done -> TransferCard(
                        icon = { Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary) },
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

        item {
            Text("Downloads", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        if (shownDownloads.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Filled.SwapVert, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(40.dp))
                        Text("No downloads yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Downloads and their progress will appear here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
        shownDownloads.forEach { file ->
            item(key = "d" + file.messageId) {
                TransferCard(
                    icon = { Icon(Icons.Filled.CloudDownload, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary) },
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
        }
    }
}

@Composable
private fun Stat(label: String, value: Int, color: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("$value", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = color)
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
