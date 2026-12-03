package com.example.photoeditor.core.ads.ads

import com.example.photoeditor.core.ads.BuildConfig

object AdsConfig {
    val debug: Boolean
        get() = BuildConfig.DEBUG

    val listDeviceTest by lazy {
        listOf(
            "544DA240CD46B29C61B81B987EFBDC68",
            "9306A142ED62C71E95709ED2B1BEF0F4"
        )
    }
}