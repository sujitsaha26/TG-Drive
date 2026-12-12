package com.tgdrive.app

import android.app.Application
import com.tgdrive.app.telegram.TelegramManager

class TgDriveApp : Application() {
    lateinit var telegram: TelegramManager
        private set

    override fun onCreate() {
        super.onCreate()
        telegram = TelegramManager(this)
        telegram.start()
    }
}
