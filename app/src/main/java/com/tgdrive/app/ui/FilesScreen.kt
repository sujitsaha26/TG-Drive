package com.tgdrive.app.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tgdrive.app.transfer.FileCategory
import com.tgdrive.app.transfer.LibraryItem
import com.tgdrive.app.transfer.SortBy
import java.text.DateFormat

/** The whole library: search, filter by kind, sort, and every file as one clean row. */
@Composable
fun FilesScreen(
    visible: List<LibraryItem>,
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
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Files", style = MaterialTheme.typography.headlineMedium)
                        val count = if (visible.size == total) "$total" else "${visible.size} of $total"
                        Text(
                            "$count in your cloud",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onRefresh, enabled = !loading) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh")
                    }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = onQuery,
                    placeholder = { Text("Search by name") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { onQuery("") }) {
                                Icon(Icons.Filled.Clear, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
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
                AssistChip(
                    onClick = onNextSort,
                    label = { Text(sort.label) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = null, modifier = Modifier.padding(0.dp)) },
                )
                if (loading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                if (notice != null) Text(notice, color = MaterialTheme.colorScheme.primary)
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
        items(visible, key = { it.messageId }) { file ->
            FileRow(file, dateFormat, actions)
        }
    }
}
