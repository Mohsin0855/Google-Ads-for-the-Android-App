package com.example.photoeditor.core.ads.utils

import androidx.compose.runtime.staticCompositionLocalOf

val LocalScreenTAG = staticCompositionLocalOf {
    ""
}

interface ITag {
    val TAG: String
        get() = this::class.java.simpleName
}