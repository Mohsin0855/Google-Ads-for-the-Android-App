package com.example.photoeditor.core.ads.common

import android.content.Context
import android.content.Intent
import android.provider.Settings

object Commons {
    const val KEY_OPEN_FROM = "4456546"
    const val OPEN_FROM_DEFAULT = 0
    const val OPEN_FROM_NOTIFICATION_DAILY = 2
    const val OPEN_FROM_NOTIFICATION_PINNED = 3
    const val OPEN_FROM_SHORTCUT = 4
    const val OPEN_FROM_NOTIFICATION_KILL_APP = 5
    const val OPEN_FROM_WIDGET = 6

    var skipResumeOnce = false

    fun needSkipResume() {
        skipResumeOnce = true
    }

    fun Context.openWifiSetting() {
        runCatching {
            val intent = Intent(Settings.ACTION_WIFI_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        }
    }

    fun Context.getPreference(name: String): Any? {
        val mSharedPreferences = this.getSharedPreferences("recovery_prefs", Context.MODE_PRIVATE)
        return mSharedPreferences.all[name]
    }
}