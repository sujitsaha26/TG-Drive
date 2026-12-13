package com.tgdrive.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tgdrive.app.transfer.Categories
import com.tgdrive.app.transfer.FileCategory
import com.tgdrive.app.transfer.LibraryItem
import com.tgdrive.app.transfer.formatBytes
import java.text.DateFormat
import java.util.Date

/** What a file row lets the person do with a file. */
class FileActions(
    val onDownload: (LibraryItem) -> Unit,
    val onCancel: (LibraryItem) -> Unit,
    val onOpen: (LibraryItem) -> Unit,
    val onSave: (LibraryItem) -> Unit,
    val onRemoveCopy: (LibraryItem) -> Unit,
    val onToggleFavorite: (LibraryItem) -> Unit,
    val onDelete: (LibraryItem) -> Unit,
    /** Message ids of starred files. */
    val favorites: Set<Long>,
)

/**
 * One file: coloured icon, name, size and date, and the one action that fits its state
 * (download, view/play/open, or cancel). Less common actions sit in the "more" menu.
 */
@Composable
fun FileRow(
    item: LibraryItem,
    dateFormat: DateFormat,
    actions: FileActions,
    modifier: Modifier = Modifier,
) {
    val kind = Categories.of(item.name, item.mimeType)
    val progress = item.progress
    val onPhone = item.localPath != null
    val canOpenNow = onPhone || kind == FileCategory.PHOTOS

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable {
                when {
                    progress != null -> Unit
                    canOpenNow -> actions.onOpen(item)
                    else -> actions.onDownload(item)
                }
            }
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CategoryTile(kind)
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        item.name,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (item.messageId in actions.favorites) {
                        Icon(
                            Icons.Filled.Star,
                            contentDescription = "Favorite",
                            tint = Color(0xFFE8A91C),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                val size = if (item.sizeBytes > 0) formatBytes(item.sizeBytes) + ", " else ""
                val where = when {
                    item.busy != null -> item.busy
                    progress != null -> "Downloading ${(progress * 100).toInt()}%"
                    onPhone -> "On this phone"
                    else -> "Cloud only"
                }
                Text(
                    size + dateFormat.format(Date(item.dateSeconds * 1000L)) + ", " + where,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (progress != null) {
                if (item.busy == null) {
                    IconButton(onClick = { actions.onCancel(item) }) {
                        Icon(Icons.Filled.Close, contentDescription = "Cancel download")
                    }
                }
            } else {
                val (icon, label) = primaryAction(kind, canOpenNow)
                IconButton(onClick = { if (canOpenNow) actions.onOpen(item) else actions.onDownload(item) }) {
                    Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary)
                }
                RowMenu(item, actions)
            }
        }
        if (progress != null) {
            if (item.busy != null) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
            } else {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                )
            }
        }
        if (item.error != null) {
            Text(
                item.error,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

internal fun primaryAction(kind: FileCategory, canOpenNow: Boolean): Pair<ImageVector, String> = when {
    !canOpenNow -> Icons.Filled.Download to "Download"
    kind == FileCategory.PHOTOS -> Icons.Filled.Visibility to "View"
    kind == FileCategory.VIDEOS || kind == FileCategory.AUDIO -> Icons.Filled.PlayArrow to "Play"
    else -> Icons.AutoMirrored.Filled.OpenInNew to "Open"
}

@Composable
internal fun RowMenu(item: LibraryItem, actions: FileActions) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Filled.MoreVert, contentDescription = "More actions")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(if (item.messageId in actions.favorites) "Remove from favorites" else "Add to favorites") },
                onClick = { open = false; actions.onToggleFavorite(item) },
            )
            if (item.localPath != null) {
                DropdownMenuItem(
                    text = { Text("Save to phone") },
                    onClick = { open = false; actions.onSave(item) },
                )
                DropdownMenuItem(
                    text = { Text("Free up space on phone") },
                    onClick = { open = false; actions.onRemoveCopy(item) },
                )
            } else {
                DropdownMenuItem(
                    text = { Text("Download") },
                    onClick = { open = false; actions.onDownload(item) },
                )
            }
            DropdownMenuItem(
                text = { Text("Delete from cloud", color = MaterialTheme.colorScheme.error) },
                onClick = { open = false; actions.onDelete(item) },
            )
        }
    }
}


/** A file as a card with a big icon, for the grid view of the Files tab. */
@Composable
fun FileGridCard(
    item: LibraryItem,
    dateFormat: DateFormat,
    actions: FileActions,
    modifier: Modifier = Modifier,
) {
    val kind = Categories.of(item.name, item.mimeType)
    val progress = item.progress
    val onPhone = item.localPath != null
    val canOpenNow = onPhone || kind == FileCategory.PHOTOS
    androidx.compose.material3.Surface(
        modifier = modifier
            .clip(MaterialTheme.shapes.large)
            .clickable {
                when {
                    progress != null -> Unit
                    canOpenNow -> actions.onOpen(item)
                    else -> actions.onDownload(item)
                }
            },
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        Column(
            modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                if (item.messageId in actions.favorites) {
                    Icon(
                        Icons.Filled.Star,
                        contentDescription = "Favorite",
                        tint = Color(0xFFE8A91C),
                        modifier = Modifier.align(Alignment.TopStart).padding(top = 12.dp).size(16.dp),
                    )
                }
                CategoryTile(kind, size = 52.dp, modifier = Modifier.align(Alignment.Center).padding(top = 12.dp))
                Box(modifier = Modifier.align(Alignment.TopEnd)) { RowMenu(item, actions) }
            }
            Text(
                item.name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            val size = if (item.sizeBytes > 0) ", " + formatBytes(item.sizeBytes) else ""
            Text(
                kind.label + size,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            when {
                item.busy != null -> {
                    Text(item.busy, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                progress != null -> {
                    Text(
                        "Downloading ${(progress * 100).toInt()}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                    androidx.compose.material3.TextButton(onClick = { actions.onCancel(item) }) { Text("Cancel") }
                }
                else -> {
                    val (_, label) = primaryAction(kind, canOpenNow)
                    androidx.compose.material3.TextButton(
                        onClick = { if (canOpenNow) actions.onOpen(item) else actions.onDownload(item) },
                    ) { Text(label) }
                }
            }
            if (item.error != null) {
                Text(item.error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
