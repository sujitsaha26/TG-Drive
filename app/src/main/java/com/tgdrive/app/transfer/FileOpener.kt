package com.tgdrive.app.transfer

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import java.io.File

object FileOpener {
    /** Opens a downloaded file with another app. Returns a message if it could not be opened, else null. */
    fun open(context: Context, item: LibraryItem): String? {
        val path = item.localPath ?: return "Download the file first."
        val file = File(path)
        if (!file.exists()) return "The downloaded copy is gone. Download it again."
        val uri = try {
            FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        } catch (e: IllegalArgumentException) {
            return "This file cannot be shared with other apps."
        }
        val extension = fileExtension(item.name)
        val type = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
            ?: item.mimeType.takeIf { it.isNotBlank() }
            ?: "*/*"
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, type)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return try {
            context.startActivity(intent)
            null
        } catch (e: ActivityNotFoundException) {
            "No app on this phone can open this kind of file. Use \"Save to phone\" instead."
        }
    }
}
