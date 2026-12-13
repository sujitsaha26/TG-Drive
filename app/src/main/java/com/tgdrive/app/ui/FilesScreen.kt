package com.tgdrive.app.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tgdrive.app.transfer.FileCategory
import com.tgdrive.app.transfer.LibraryItem
import com.tgdrive.app.transfer.SortBy
import java.text.DateFormat

/** The whole library: search, filter by kind, sort, and every file as a grid card or a list row. */
@Composable
fun FilesScreen(
    visible: List<LibraryItem>,
    total: Int,
    channelTitle: String,
    loading: Boolean,
    notice: String?,
    category: FileCategory,
    onCategory: (FileCategory) -> Unit,
    query: String,
    onQuery: (String) -> Unit,
    sort: SortBy,
    onNextSort: () -> Unit,
    gridView: Boolean,
    onToggleView: () -> Unit,
    favoritesOnly: Boolean,
    onFavoritesOnly: (Boolean) -> Unit,
    recentOnly: Boolean,
    onRecentOnly: (Boolean) -> Unit,
    dateFormat: DateFormat,
    actions: FileActions,
    contentPadding: PaddingValues,
) {
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 16.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(if (gridView) 12.dp else 4.dp),
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column {
                    Text("My files", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                    Text(channelTitle, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = onQuery,
                    placeholder = { Text("Search files") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { onQuery("") }) {
                                Icon(Icons.Filled.Clear, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = favoritesOnly,
                        onClick = { onFavoritesOnly(!favoritesOnly) },
                        label = { Text("Favorites") },
                        leadingIcon = { Icon(Icons.Filled.Star, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    )
                    FilterChip(
                        selected = recentOnly,
                        onClick = { onRecentOnly(!recentOnly) },
                        label = { Text("Opened lately") },
                    )
                    FileCategory.entries.forEach { c ->
                        FilterChip(
                            selected = c == category,
                            onClick = { onCategory(c) },
                            label = { Text(c.label) },
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val count = if (visible.size == total) "$total" else "${visible.size} of $total"
                    Text(
                        "$count ${if (total == 1) "file" else "files"}",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onNextSort) { Text("Sort: ${sort.label}", color = MaterialTheme.colorScheme.tertiary) }
                    TextButton(onClick = onToggleView) {
                        Text(if (gridView) "View: Grid" else "View: List", color = MaterialTheme.colorScheme.tertiary)
                    }
                }
                if (loading) {
                    Text("Syncing your library", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                if (notice != null) Text(notice, color = MaterialTheme.colorScheme.tertiary)
                if (!loading && total == 0) {
                    Text(
                        "No files yet. Upload something from the Home or Transfers tab.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (!loading && total > 0 && visible.isEmpty()) {
                    Text(
                        when {
                            favoritesOnly -> "No favorites here yet. Tap the three dots on a file and choose Add to favorites."
                            recentOnly -> "Nothing opened lately. Files you open will show up here."
                            else -> "Nothing matches. Try a shorter search or pick All."
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (gridView) {
            visible.chunked(2).forEach { pair ->
                item(key = "grid-" + pair.first().messageId) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp).height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        pair.forEach { file ->
                            FileGridCard(file, dateFormat, actions, Modifier.weight(1f).fillMaxHeight())
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        } else {
            items(visible, key = { it.messageId }) { file ->
                FileRow(file, dateFormat, actions)
            }
        }
    }
}
