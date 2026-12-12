package com.tgdrive.app

import android.app.Application
import com.tgdrive.app.telegram.TelegramManager
import com.tgdrive.app.transfer.UploadManager

class TgDriveApp : Application() {
    lateinit var telegram: TelegramManager
        private set
    lateinit var uploads: UploadManager
        private set

    override fun onCreate() {
        super.onCreate()
        telegram = TelegramManager(this)
        uploads = UploadManager(this, telegram)
        telegram.start()
    }
}
