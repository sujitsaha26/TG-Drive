package com.tgdrive.app.ui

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tgdrive.app.telegram.StorageChoice
import com.tgdrive.app.transfer.CategoryStat
import androidx.compose.foundation.layout.fillMaxSize
import com.tgdrive.app.transfer.FileCategory
import com.tgdrive.app.transfer.LibraryStats
import com.tgdrive.app.transfer.TransferSummary
import com.tgdrive.app.transfer.formatBytes
import com.tgdrive.app.update.UpdateCard
import com.tgdrive.app.update.UpdateInfo
import com.tgdrive.app.update.UpdateState
import java.util.Calendar

/** The first page: a greeting, the status of your cloud, the storage channel and the file types. */
@Composable
fun HomeScreen(
    userName: String?,
    avatarPath: String?,
    channelTitle: String,
    selectedChatId: Long,
    choices: List<StorageChoice>,
    choicesLoading: Boolean,
    onLoadChoices: () -> Unit,
    onSelectStorage: (StorageChoice) -> Unit,
    stats: LibraryStats,
    loading: Boolean,
    notice: String?,
    transfers: TransferSummary,
    updateState: UpdateState,
    onCheckUpdate: () -> Unit,
    onInstallUpdate: (UpdateInfo) -> Unit,
    onUpload: () -> Unit,
    onRefresh: () -> Unit,
    onOpenCategory: (FileCategory) -> Unit,
    onOpenTransfers: () -> Unit,
    onOpenFiles: () -> Unit,
    contentPadding: PaddingValues,
) {
    var showPicker by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 16.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item { Header(userName, avatarPath, Modifier.padding(horizontal = 20.dp)) }

        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "${greeting()}, ${userName ?: "there"}!",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "Your files, all in one place.",
                    style = MaterialTheme.typography.bodyLarge,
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

        item { CloudCard(userName, stats, onUpload, Modifier.padding(horizontal = 20.dp)) }

        if (transfers.active > 0) {
            item { TransferBanner(transfers, onOpenTransfers, Modifier.padding(horizontal = 20.dp)) }
        }

        item {
            SectionTitle("Telegram storage", "Refresh", onRefresh, enabled = !loading)
        }
        item { Spacer(Modifier.height(0.dp)) }
        item {
            Surface(
                modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Files are kept in:",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { onLoadChoices(); showPicker = true }) {
                            Text("Change", color = MaterialTheme.colorScheme.tertiary)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Filled.Cloud, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(32.dp))
                        Text(
                            channelTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        Text("Selected", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.tertiary)
                    }
                    if (showPicker) {
                        StoragePickerDialog(
                            choices = choices,
                            loading = choicesLoading,
                            selectedChatId = selectedChatId,
                            onSelect = { showPicker = false; onSelectStorage(it) },
                            onDismiss = { showPicker = false },
                        )
                    }
                }
            }
        }

        item { SectionTitle("Your library", "View all", onOpenFiles) }
        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    (if (loading) "Syncing" else "Up to date") + ", ${stats.totalFiles} ${if (stats.totalFiles == 1) "file" else "files"}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (loading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                if (notice != null) Text(notice, color = MaterialTheme.colorScheme.tertiary)
            }
        }
        stats.byCategory.chunked(3).forEach { row ->
            item(key = "cat-" + row.first().category.name) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    row.forEach { stat -> CategoryTileCard(stat, onOpenCategory, Modifier.weight(1f)) }
                }
            }
        }
    }
}

private fun greeting(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 5..11 -> "Good Morning"
    in 12..16 -> "Good Afternoon"
    in 17..20 -> "Good Evening"
    else -> "Good Night"
}

@Composable
private fun Header(userName: String?, avatarPath: String?, modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(
            modifier = Modifier.size(56.dp).clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Cloud, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(32.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "TG DRIVE",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                color = MaterialTheme.colorScheme.tertiary,
            )
            Text(
                "Personal cloud drive",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Box(
            modifier = Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            val initial = userName?.trim()?.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "T"
            Text(
                initial,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            // Your Telegram profile picture, once it has arrived, covers the letter.
            if (avatarPath != null) {
                coil.compose.AsyncImage(
                    model = java.io.File(avatarPath),
                    contentDescription = "Your profile picture",
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String, action: String, onAction: () -> Unit, enabled: Boolean = true) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        TextButton(onClick = onAction, enabled = enabled) { Text(action, color = MaterialTheme.colorScheme.tertiary) }
    }
}

/** The big blue card: how your cloud is doing, who is connected, and the upload button. */
@Composable
private fun CloudCard(userName: String?, stats: LibraryStats, onUpload: () -> Unit, modifier: Modifier = Modifier) {
    val on = MaterialTheme.colorScheme.onPrimaryContainer
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Column(modifier = Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Filled.CloudDone, contentDescription = null, tint = on, modifier = Modifier.size(28.dp))
                Text("CLOUD STORAGE", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = on)
            }
            if (stats.totalFiles == 0) {
                Text("Ready for your files", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = on)
                Text("Upload your first file to start building your library.", style = MaterialTheme.typography.bodyLarge, color = on.copy(alpha = 0.9f))
            } else {
                Text(
                    formatBytes(stats.totalBytes),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = on,
                )
                Text(
                    "${stats.totalFiles} files in your cloud, ${stats.onPhoneFiles} on this phone (${formatBytes(stats.onPhoneBytes)}).",
                    style = MaterialTheme.typography.bodyLarge,
                    color = on.copy(alpha = 0.9f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(shape = RoundedCornerShape(28.dp), color = Color.White.copy(alpha = 0.2f), modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Filled.CloudDone, contentDescription = null, tint = on, modifier = Modifier.size(22.dp))
                        Column {
                            Text("Connected", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = on)
                            Text(userName ?: "Telegram", style = MaterialTheme.typography.bodySmall, color = on, maxLines = 1)
                        }
                    }
                }
                Button(
                    onClick = onUpload,
                    modifier = Modifier.weight(1.3f).height(56.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        contentColor = MaterialTheme.colorScheme.tertiary,
                    ),
                ) {
                    Text("Upload files", fontWeight = FontWeight.Bold)
                    Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.padding(start = 8.dp).size(20.dp))
                }
            }
        }
    }
}

@Composable
private fun CategoryTileCard(stat: CategoryStat, onOpenCategory: (FileCategory) -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.clip(MaterialTheme.shapes.large).clickable { onOpenCategory(stat.category) },
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 18.dp, horizontal = 8.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                CategoryStyle.icon(stat.category),
                contentDescription = null,
                tint = CategoryStyle.color(stat.category),
                modifier = Modifier.size(34.dp),
            )
            Text(stat.category.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, textAlign = TextAlign.Center)
            Text("${stat.count}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.tertiary)
        }
    }
}

@Composable
private fun TransferBanner(summary: TransferSummary, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Filled.SwapVert, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                Text(summary.describe(), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                summary.percent?.let { Text("$it%", style = MaterialTheme.typography.titleSmall) }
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
