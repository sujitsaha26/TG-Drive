package com.tgdrive.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tgdrive.app.transfer.FileCategory

/** The colour and icon each kind of file wears everywhere in the app. */
object CategoryStyle {
    fun color(category: FileCategory): Color = when (category) {
        FileCategory.PHOTOS -> Color(0xFFE8833A)
        FileCategory.VIDEOS -> Color(0xFF7C5CD6)
        FileCategory.AUDIO -> Color(0xFFD6457A)
        FileCategory.DOCUMENTS -> Color(0xFF2F7FD8)
        FileCategory.ARCHIVES -> Color(0xFFC49A1A)
        FileCategory.OTHER -> Color(0xFF7A8A82)
        FileCategory.ALL -> Color(0xFF0F6B45)
    }

    fun icon(category: FileCategory): ImageVector = when (category) {
        FileCategory.PHOTOS -> Icons.Filled.Image
        FileCategory.VIDEOS -> Icons.Filled.Videocam
        FileCategory.AUDIO -> Icons.Filled.MusicNote
        FileCategory.DOCUMENTS -> Icons.Filled.Description
        FileCategory.ARCHIVES -> Icons.Filled.FolderZip
        FileCategory.OTHER -> Icons.Filled.InsertDriveFile
        FileCategory.ALL -> Icons.Filled.Folder
    }
}

/** A rounded square in the category colour with its icon inside. */
@Composable
fun CategoryTile(category: FileCategory, size: Dp = 44.dp, modifier: Modifier = Modifier) {
    val color = CategoryStyle.color(category)
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size / 3.2f))
            .background(color.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(CategoryStyle.icon(category), contentDescription = null, tint = color, modifier = Modifier.size(size / 2))
    }
}
