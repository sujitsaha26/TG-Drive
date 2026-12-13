package com.tgdrive.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tgdrive.app.transfer.Categories
import com.tgdrive.app.transfer.CategoryStat
import com.tgdrive.app.transfer.FileCategory
import com.tgdrive.app.transfer.LibraryItem
import com.tgdrive.app.transfer.LibraryStats
import com.tgdrive.app.transfer.formatBytes
import java.text.DateFormat
import java.util.Date

/** Numbers for each kind of file, and the files added most recently. */
@Composable
fun OverviewScreen(
    stats: LibraryStats,
    recent: List<LibraryItem>,
    dateFormat: DateFormat,
    onItem: (LibraryItem) -> Unit,
    onOpenCategory: (FileCategory) -> Unit,
    onOpenFiles: () -> Unit,
    contentPadding: PaddingValues,
) {
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 16.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text(
                "Overview",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }

        item {
            Surface(
                modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Storage overview", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                "${stats.totalFiles} ${if (stats.totalFiles == 1) "file" else "files"}",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Total size", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(formatBytes(stats.totalBytes), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        }
                    }
                    StackedBar(stats)
                    stats.byCategory.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.height(IntrinsicSize.Max),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            pair.forEach { stat ->
                                CategoryCard(stat, stats.totalBytes, onOpenCategory, Modifier.weight(1f).fillMaxHeight())
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Recently added", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = onOpenFiles) { Text("View all", color = MaterialTheme.colorScheme.tertiary) }
            }
        }

        if (recent.isEmpty()) {
            item {
                Text(
                    "Nothing yet. Files you upload will show up here.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
        }
        recent.forEach { file ->
            item(key = "recent-" + file.messageId) {
                RecentCard(file, dateFormat, onItem, Modifier.padding(horizontal = 20.dp))
            }
        }
    }
}

@Composable
private fun StackedBar(stats: LibraryStats) {
    val used = stats.byCategory.filter { it.bytes > 0 }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(12.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        used.forEach { stat ->
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .weight(stat.bytes.toFloat())
                    .height(12.dp)
                    .background(CategoryStyle.color(stat.category)),
            )
        }
    }
}

@Composable
private fun CategoryCard(
    stat: CategoryStat,
    totalBytes: Long,
    onOpenCategory: (FileCategory) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.clip(MaterialTheme.shapes.large).clickable { onOpenCategory(stat.category) },
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stat.category.label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("${stat.count}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(formatBytes(stat.bytes), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val share = if (totalBytes > 0) (stat.bytes.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f
            LinearProgressIndicator(
                progress = { share },
                color = CategoryStyle.color(stat.category),
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            )
        }
    }
}

@Composable
private fun RecentCard(item: LibraryItem, dateFormat: DateFormat, onItem: (LibraryItem) -> Unit, modifier: Modifier = Modifier) {
    val kind = Categories.of(item.name, item.mimeType)
    Surface(
        modifier = modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).clickable { onItem(item) },
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            CategoryTile(kind)
            Column(modifier = Modifier.weight(1f)) {
                Text(item.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val size = if (item.sizeBytes > 0) ", " + formatBytes(item.sizeBytes) else ""
                Text(kind.label + size, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                dateFormat.format(Date(item.dateSeconds * 1000L)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
