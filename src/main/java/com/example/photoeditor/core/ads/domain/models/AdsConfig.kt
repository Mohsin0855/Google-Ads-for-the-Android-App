package com.example.photoeditor.core.ads.domain.models


data class AdsConfig(
    val splashAd: String,
    val openResumeAd: String,
    val interstitials: List<RewardConfig>,
    val rewards: List<RewardConfig>,
    val nativeBanners: List<NativeBannerConfig>,
)

data class InterstitialConfig(
    val adUnitId: String, // unitId of the ad,
)

data class RewardConfig(
    val adUnitId: String, // unitId of the ad,
)

data class NativeBannerConfig(
    val placement: String, // position ads in screen
    val type: String, // native or banner
    val adUnitId: String, // unitId of the ad,
    val enable: Boolean, // is ad enabled
    val forceReload: Boolean // reload new ad
)