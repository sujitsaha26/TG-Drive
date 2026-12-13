package com.tgdrive.app

import android.app.Application
import com.tgdrive.app.telegram.TelegramManager
import com.tgdrive.app.transfer.LibraryManager
import com.tgdrive.app.transfer.UploadManager

class TgDriveApp : Application() {
    lateinit var telegram: TelegramManager
        private set
    lateinit var uploads: UploadManager
        private set
    lateinit var library: LibraryManager
        private set

    override fun onCreate() {
        super.onCreate()
        telegram = TelegramManager(this)
        uploads = UploadManager(this, telegram)
        library = LibraryManager(this, telegram)
        telegram.start()
    }
}
