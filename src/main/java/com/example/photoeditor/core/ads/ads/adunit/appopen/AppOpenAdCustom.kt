package com.example.photoeditor.core.ads.ads.adunit.appopen

import androidx.compose.runtime.Immutable
import com.google.android.gms.ads.appopen.AppOpenAd

@Immutable
data class AppOpenAdCustom(
    val ad: AppOpenAd,
    val name: String,
    val isMeta: Boolean
)