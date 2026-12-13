package com.tgdrive.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tgdrive.app.transfer.CategoryStat
import com.tgdrive.app.transfer.FileCategory
import com.tgdrive.app.transfer.LibraryItem
import com.tgdrive.app.transfer.LibraryStats
import com.tgdrive.app.transfer.TransferSummary
import com.tgdrive.app.transfer.formatBytes
import com.tgdrive.app.update.UpdateCard
import com.tgdrive.app.update.UpdateInfo
import com.tgdrive.app.update.UpdateState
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
        item { Greeting(userName, channelTitle, Modifier.padding(horizontal = 20.dp)) }

        item {
            UpdateCard(
                state = updateState,
                onCheck = onCheckUpdate,
                onInstall = onInstallUpdate,
                compact = true,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }

        item { StorageHero(stats, Modifier.padding(horizontal = 20.dp)) }

        if (transfers.active > 0) {
            item { TransferBanner(transfers, onOpenTransfers, Modifier.padding(horizontal = 20.dp)) }
        }

        item {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Button(onClick = onUpload, modifier = Modifier.weight(1f).height(52.dp)) {
                    Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(20.dp))
                    Text("Upload files", modifier = Modifier.padding(start = 8.dp))
                }
                FilledTonalButton(onClick = onRefresh, enabled = !loading, modifier = Modifier.weight(1f).height(52.dp)) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(20.dp))
                    Text(if (loading) "Loading" else "Refresh", modifier = Modifier.padding(start = 8.dp))
                }
            }
        }

        if (loading) {
            item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) }
        }

        if (notice != null) {
            item {
                Text(notice, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 20.dp))
            }
        }

        item {
            Text(
                "Browse by type",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }
        stats.byCategory.chunked(2).forEach { pair ->
            item(key = "cat-" + pair.first().category.name) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    pair.forEach { stat -> CategoryBox(stat, onOpenCategory, Modifier.weight(1f)) }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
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

        item {
            if (recent.isEmpty()) {
                Text(
                    if (loading) "Reading your channel..." else "Nothing here yet. Tap Upload files to add your first one.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            } else {
                Surface(
                    modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                ) {
                    Column(modifier = Modifier.padding(vertical = 8.dp)) {
                        recent.forEach { file -> FileRow(file, dateFormat, actions) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Greeting(userName: String?, channelTitle: String, modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(
            modifier = Modifier.size(52.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            val initial = userName?.trim()?.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "T"
            Text(
                initial,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        Column {
            Text(
                "Welcome back",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(userName ?: "TG Drive", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        }
    }
}

/**
 * The memorable thing on Home: a deep-green card with a ring that splits your cloud into its kinds of
 * file, sized by the space each one takes, with the total in big type beside it.
 */
@Composable
private fun StorageHero(stats: LibraryStats, modifier: Modifier = Modifier) {
    val on = MaterialTheme.colorScheme.onPrimary
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.primary,
    ) {
        Column(modifier = Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Box(modifier = Modifier.size(132.dp), contentAlignment = Alignment.Center) {
                    Ring(stats, track = on.copy(alpha = 0.18f), modifier = Modifier.size(132.dp))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "${stats.totalFiles}",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = on,
                        )
                        Text(
                            if (stats.totalFiles == 1) "file" else "files",
                            style = MaterialTheme.typography.bodySmall,
                            color = on.copy(alpha = 0.8f),
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("In your cloud", style = MaterialTheme.typography.labelLarge, color = on.copy(alpha = 0.8f))
                    Text(
                        formatBytes(stats.totalBytes),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = on,
                    )
                }
            }
            Surface(shape = CircleShape, color = on.copy(alpha = 0.16f)) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Filled.PhoneAndroid, contentDescription = null, modifier = Modifier.size(16.dp), tint = on)
                    Text(
                        "${stats.onPhoneFiles} on this phone, ${formatBytes(stats.onPhoneBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = on,
                    )
                }
            }
        }
    }
}

@Composable
private fun Ring(stats: LibraryStats, track: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val thickness = 16.dp.toPx()
        val topLeft = Offset(thickness / 2, thickness / 2)
        val arcSize = Size(size.width - thickness, size.height - thickness)
        drawArc(
            color = track,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = thickness),
        )
        val used = stats.byCategory.filter { it.bytes > 0 }
        val total = used.sumOf { it.bytes }.toFloat()
        if (total <= 0f) return@Canvas
        val gap = if (used.size > 1) 5f else 0f
        var start = -90f
        for (stat in used) {
            val sweep = stat.bytes / total * 360f
            drawArc(
                color = CategoryStyle.color(stat.category),
                startAngle = start + gap / 2,
                sweepAngle = (sweep - gap).coerceAtLeast(1.5f),
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = thickness, cap = StrokeCap.Butt),
            )
            start += sweep
        }
    }
}

@Composable
private fun CategoryBox(stat: CategoryStat, onOpenCategory: (FileCategory) -> Unit, modifier: Modifier = Modifier) {
    val color = CategoryStyle.color(stat.category)
    Surface(
        modifier = modifier.clip(MaterialTheme.shapes.extraLarge).clickable { onOpenCategory(stat.category) },
        shape = MaterialTheme.shapes.extraLarge,
        color = color.copy(alpha = 0.13f),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            CategoryTile(stat.category, size = 40.dp)
            Spacer(Modifier.height(10.dp))
            Text(stat.category.label, style = MaterialTheme.typography.titleSmall)
            Text(formatBytes(stat.bytes), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "${stat.count} ${if (stat.count == 1) "file" else "files"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Start,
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
