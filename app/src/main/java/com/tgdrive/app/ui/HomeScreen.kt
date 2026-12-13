package com.tgdrive.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.tgdrive.app.transfer.CategoryStat
import com.tgdrive.app.transfer.FileCategory
import com.tgdrive.app.transfer.LibraryItem
import com.tgdrive.app.transfer.LibraryStats
import com.tgdrive.app.transfer.TransferSummary
import com.tgdrive.app.transfer.formatBytes
import com.tgdrive.app.update.UpdateCard
import com.tgdrive.app.update.UpdateState
import com.tgdrive.app.update.UpdateInfo
import java.text.DateFormat

/** The dashboard: what is stored, what is moving, and the newest files. */
@Composable
fun HomeScreen(
    userName: String?,
    channelTitle: String,
    stats: LibraryStats,
    loading: Boolean,
    notice: String?,
    recent: List<LibraryItem>,
    transfers: TransferSummary,
    updateState: UpdateState,
    onCheckUpdate: () -> Unit,
    onInstallUpdate: (UpdateInfo) -> Unit,
    dateFormat: DateFormat,
    actions: FileActions,
    onUpload: () -> Unit,
    onRefresh: () -> Unit,
    onOpenCategory: (FileCategory) -> Unit,
    onOpenTransfers: () -> Unit,
    onOpenFiles: () -> Unit,
    contentPadding: PaddingValues,
) {
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "Hi, ${userName ?: "there"}",
                    style = MaterialTheme.typography.headlineMedium,
                )
                Text(
                    "Your files are in $channelTitle",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            UpdateCard(
                state = updateState,
                onCheck = onCheckUpdate,
                onInstall = onInstallUpdate,
                compact = true,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }

        item { StorageOverview(stats, onOpenCategory, Modifier.padding(horizontal = 20.dp)) }

        if (transfers.active > 0) {
            item { TransferBanner(transfers, onOpenTransfers, Modifier.padding(horizontal = 20.dp)) }
        }

        item {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Button(onClick = onUpload, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("Upload files", modifier = Modifier.padding(start = 8.dp))
                }
                FilledTonalButton(onClick = onRefresh, enabled = !loading, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(if (loading) "Loading" else "Refresh", modifier = Modifier.padding(start = 8.dp))
                }
            }
        }

        if (notice != null) {
            item {
                Text(
                    notice,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Recent files", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (recent.isNotEmpty()) TextButton(onClick = onOpenFiles) { Text("See all") }
            }
        }

        if (recent.isEmpty()) {
            item {
                Text(
                    if (loading) "Reading your channel..." else "Nothing here yet. Tap Upload files to add your first one.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
        } else {
            items(recent, key = { it.messageId }) { file ->
                FileRow(file, dateFormat, actions)
            }
        }
    }
}

/**
 * The one memorable thing on Home: a single bar split into coloured segments, one per kind of file,
 * sized by how much space each takes in the cloud. The legend below doubles as shortcuts.
 */
@Composable
private fun StorageOverview(stats: LibraryStats, onOpenCategory: (FileCategory) -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        tonalElevation = 0.dp,
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("In your cloud", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        formatBytes(stats.totalBytes),
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        "${stats.totalFiles} ${if (stats.totalFiles == 1) "file" else "files"}",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.PhoneAndroid,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            " ${stats.onPhoneFiles} on this phone (${formatBytes(stats.onPhoneBytes)})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            SegmentedBar(stats)

            Column {
                stats.byCategory.forEach { stat -> CategoryLine(stat, onOpenCategory) }
            }
        }
    }
}

@Composable
private fun SegmentedBar(stats: LibraryStats) {
    val shape = RoundedCornerShape(50)
    val used = stats.byCategory.filter { it.bytes > 0 }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(16.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        used.forEach { stat ->
            Box(
                modifier = Modifier
                    .weight(stat.bytes.toFloat())
                    .height(16.dp)
                    .background(CategoryStyle.color(stat.category)),
            )
        }
    }
}

@Composable
private fun CategoryLine(stat: CategoryStat, onOpenCategory: (FileCategory) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable { onOpenCategory(stat.category) }
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CategoryTile(stat.category, size = 36.dp)
        Text(stat.category.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.End) {
            Text(formatBytes(stat.bytes), style = MaterialTheme.typography.bodyMedium)
            Text(
                "${stat.count} ${if (stat.count == 1) "file" else "files"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TransferBanner(summary: TransferSummary, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Filled.SwapVert, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                Text(
                    summary.describe(),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f),
                )
                summary.percent?.let {
                    Text("$it%", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
            val p = summary.percent
            if (p != null) {
                LinearProgressIndicator(progress = { p / 100f }, modifier = Modifier.fillMaxWidth())
            } else {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }
    }
}
