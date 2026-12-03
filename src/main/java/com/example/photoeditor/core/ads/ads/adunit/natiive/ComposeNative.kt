package com.example.photoeditor.core.ads.ads.adunit.natiive

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import com.example.photoeditor.core.ads.ads.adunit.natiive.view.NativeView

object ComposeNative {
    fun setNativeContent(
        composeView: ComposeView,
        nativeAdUnit: NativeAdUnit,
        layoutConfig: Pair<String, Int>,
        layoutFaceBookConfig: Pair<String, Int>,
        reloadAd: Boolean,
    ) {
        composeView.setContent {
            ComposeNative(nativeAdUnit, layoutConfig, layoutFaceBookConfig, reloadAd)
        }
    }
}

@Composable
private fun ComposeNative(
    nativeAdUnit: NativeAdUnit,
    layoutConfig: Pair<String, Int>,
    layoutFaceBookConfig: Pair<String, Int>,
    reloadAd: Boolean
) {
    NativeView(
        modifier = Modifier
            .fillMaxWidth(),
        nativeAdUnit = nativeAdUnit,
        layoutConfig = layoutConfig,
        layoutFaceBookConfig = layoutFaceBookConfig,
        reloadAd = { reloadAd }
    )
}