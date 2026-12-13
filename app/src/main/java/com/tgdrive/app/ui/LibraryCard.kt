package com.tgdrive.app.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tgdrive.app.transfer.LibraryItem
import com.tgdrive.app.transfer.formatBytes
import java.text.DateFormat
import java.util.Date

@Composable
fun LibraryCard(
    items: List<LibraryItem>,
    loading: Boolean,
    notice: String?,
    onRefresh: () -> Unit,
    onDownload: (LibraryItem) -> Unit,
    onCancel: (LibraryItem) -> Unit,
    onOpen: (LibraryItem) -> Unit,
    onSave: (LibraryItem, Uri) -> Unit,
    onRemoveCopy: (LibraryItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    var pendingSave by remember { mutableStateOf<LibraryItem?>(null) }
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        val item = pendingSave
        pendingSave = null
        if (uri != null && item != null) onSave(item, uri)
    }
    val dateFormat = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }

    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Your files (${items.size})", style = MaterialTheme.typography.titleMedium)
            OutlinedButton(onClick = onRefresh, enabled = !loading) {
                Text(if (loading) "Loading..." else "Refresh")
            }
            if (loading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            if (notice != null) Text(notice, color = MaterialTheme.colorScheme.primary)
            if (!loading && items.isEmpty()) Text("No files yet. Upload something above.")

            items.forEach { item ->
                HorizontalDivider()
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(item.name, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    val size = if (item.sizeBytes > 0) formatBytes(item.sizeBytes) + " · " else ""
                    Text(
                        size + dateFormat.format(Date(item.dateSeconds * 1000L)),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    val progress = item.progress
                    when {
                        progress != null -> {
                            Text("Downloading ${(progress * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                            TextButton(onClick = { onCancel(item) }) { Text("Cancel") }
                        }
                        item.localPath != null -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { onOpen(item) }) { Text("Open") }
                                OutlinedButton(onClick = {
                                    pendingSave = item
                                    saver.launch(item.name)
                                }) { Text("Save to phone") }
                            }
                            TextButton(onClick = { onRemoveCopy(item) }) { Text("Free up space on phone") }
                        }
                        else -> {
                            Button(onClick = { onDownload(item) }) { Text("Download") }
                        }
                    }
                    if (item.error != null) {
                        Text(item.error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}
