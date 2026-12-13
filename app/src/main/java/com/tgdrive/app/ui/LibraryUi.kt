package com.tgdrive.app.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tgdrive.app.transfer.Categories
import com.tgdrive.app.transfer.FileCategory
import com.tgdrive.app.transfer.LibraryItem
import com.tgdrive.app.transfer.SortBy
import com.tgdrive.app.transfer.formatBytes
import java.text.DateFormat
import java.util.Date

/** The title, search box, category chips and sort/refresh buttons above the file list. */
@Composable
fun LibraryHeader(
    shown: Int,
    total: Int,
    loading: Boolean,
    notice: String?,
    category: FileCategory,
    onCategory: (FileCategory) -> Unit,
    query: String,
    onQuery: (String) -> Unit,
    sort: SortBy,
    onNextSort: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val count = if (shown == total) "$total" else "$shown of $total"
            Text("Your files ($count)", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                value = query,
                onValueChange = onQuery,
                label = { Text("Search by name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FileCategory.entries.forEach { c ->
                    FilterChip(
                        selected = c == category,
                        onClick = { onCategory(c) },
                        label = { Text(c.label) },
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onNextSort) { Text("Sort: ${sort.label}") }
                OutlinedButton(onClick = onRefresh, enabled = !loading) {
                    Text(if (loading) "Loading..." else "Refresh")
                }
            }
            if (loading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            if (notice != null) Text(notice, color = MaterialTheme.colorScheme.primary)
            if (!loading && total == 0) Text("No files yet. Upload something above.")
            if (!loading && total > 0 && shown == 0) Text("No files match.")
        }
    }
}

/** One file in the list, with the actions that fit its state (cloud only, downloading, on the phone). */
@Composable
fun LibraryRow(
    item: LibraryItem,
    dateFormat: DateFormat,
    onDownload: (LibraryItem) -> Unit,
    onCancel: (LibraryItem) -> Unit,
    onOpen: (LibraryItem) -> Unit,
    onSave: (LibraryItem) -> Unit,
    onRemoveCopy: (LibraryItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(item.name, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val size = if (item.sizeBytes > 0) formatBytes(item.sizeBytes) + " · " else ""
            Text(
                size + dateFormat.format(Date(item.dateSeconds * 1000L)),
                style = MaterialTheme.typography.bodySmall,
            )
            val kind = Categories.of(item.name, item.mimeType)
            val openLabel = when (kind) {
                FileCategory.PHOTOS -> "View"
                FileCategory.VIDEOS, FileCategory.AUDIO -> "Play"
                else -> "Open"
            }
            val progress = item.progress
            when {
                progress != null -> {
                    Text("Downloading ${(progress * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                    TextButton(onClick = { onCancel(item) }) { Text("Cancel") }
                }
                item.localPath != null -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onOpen(item) }) { Text(openLabel) }
                        OutlinedButton(onClick = { onSave(item) }) { Text("Save to phone") }
                    }
                    TextButton(onClick = { onRemoveCopy(item) }) { Text("Free up space on phone") }
                }
                kind == FileCategory.PHOTOS -> {
                    // A photo can be viewed straight away; it downloads while the viewer opens.
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onOpen(item) }) { Text("View") }
                        OutlinedButton(onClick = { onDownload(item) }) { Text("Download") }
                    }
                }
                else -> Button(onClick = { onDownload(item) }) { Text("Download") }
            }
            if (item.error != null) {
                Text(item.error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
