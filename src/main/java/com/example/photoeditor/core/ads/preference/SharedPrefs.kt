package com.example.photoeditor.core.ads.preference

import android.app.Application
import timber.log.Timber

class SharedPrefs(val app: Application) : SharePreference(app) {

    init {
        Timber.tag(TAG).d("init: ")
    }

    var trackedLanguage: Boolean by SharedPreferenceProperty("trackedLanguage", false)
    var firstOnboard: Boolean by SharedPreferenceProperty("firstOnboard", true)
    var screenSkipInter: Long by SharedPreferenceProperty("screen_skip_inter", 2)
    var intervalSkipInter: Long by SharedPreferenceProperty("interval_skip_inter", 20000)
    var timeLoadBeforeInternal: Long by SharedPreferenceProperty("time_load_before_interval", 5000)
    var isPurchased: Boolean by SharedPreferenceProperty("is_purchased", false)
    var openTo: String by SharedPreferenceProperty("open_to_dest", "")
}
