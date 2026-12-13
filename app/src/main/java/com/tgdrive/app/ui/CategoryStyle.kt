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
        FileCategory.PHOTOS -> Color(0xFF4A86E0)
        FileCategory.VIDEOS -> Color(0xFF8F67D6)
        FileCategory.AUDIO -> Color(0xFF4FBF8A)
        FileCategory.DOCUMENTS -> Color(0xFFF0A23A)
        FileCategory.ARCHIVES -> Color(0xFF3CC4C0)
        FileCategory.OTHER -> Color(0xFF8A97A8)
        FileCategory.ALL -> Color(0xFF3355CC)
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
