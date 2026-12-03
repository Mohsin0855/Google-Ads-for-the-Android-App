package com.example.photoeditor.core.ads.ads.adunit.banner

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import com.example.photoeditor.core.ads.ads.adunit.banner.view.BannerView

object ComposeBanner {
    fun setBannerContent(
        composeView: ComposeView,
        adUnit: String,
        adUnitName: String,
        bannerType: BannerType,
    ) {
        composeView.setContent {
            ComposeBanner(adUnit, adUnitName, bannerType)
        }
    }
}

@Composable
private fun ComposeBanner(adUnit: String, adUnitName: String, bannerType: BannerType) {
    BannerView(
        adUnit = adUnit,
        adUnitName = adUnitName,
        bannerType = bannerType
    )
}