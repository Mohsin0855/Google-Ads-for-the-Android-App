package com.example.photoeditor.core.ads.adunit.banner

import android.app.Activity
import android.os.Bundle
import com.example.photoeditor.core.ads.R
import com.example.photoeditor.core.ads.ads.adunit.banner.AdViewCustom
import com.example.photoeditor.core.ads.ads.adunit.AdDataConfig
import com.example.photoeditor.core.ads.ads.adunit.AdUnit
import com.example.photoeditor.core.ads.ads.adunit.banner.BannerSize
import com.example.photoeditor.core.ads.ads.adunit.banner.BannerType
import com.example.photoeditor.core.ads.ads.adunit.common.AdsStatus
import com.example.photoeditor.core.ads.ads.adunit.decodeAdUnit
import com.example.photoeditor.core.ads.eventTracking.trackingIaaDataBucketEvent
import com.example.photoeditor.core.ads.common.AppScreenState
import com.example.photoeditor.core.ads.utils.AppUtils.toast
import com.example.photoeditor.core.ads.utils.Tracking
import com.google.ads.mediation.admob.AdMobAdapter
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdValue
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.OnPaidEventListener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import kotlin.coroutines.resume

class BannerAdUnit(
    vararg adIDs: Pair<String, String>,
    val name: String,
    var bannerType: BannerType = BannerType.BANNER_ADAPTIVE,
    private val timeout: Long = 20000,
    private val defaultEnable: Boolean = true,
    staticPlacement: String = "",
    var onImpression: () -> Unit = {},
    var onClicked: () -> Unit = {},
) : AdUnit<AdViewCustom>(listAdData = adIDs.filter { it.first.isNotEmpty() }
    .map {
        AdDataConfig(
            defaultId = it.second.decodeAdUnit,
            name = it.first.decodeAdUnit,
            defaultEnable = defaultEnable
        )
    },
    staticPlacement = staticPlacement
) {

    var adWidth: Int = 0 // default full screen

    private var requestStartTime: Long = 0L
    private var adValueValue: Double? = null

    companion object {
        private val banners = arrayListOf<BannerAdUnit>()
        fun getBanner(
            adUnitName: String,
            adUnit: String,
            bannerType: BannerType = BannerType.BANNER_ADAPTIVE
        ): BannerAdUnit {
            var banner = banners.find { ban -> ban.name == adUnitName }
            return if (banner == null) {
                banner = BannerAdUnit(
                    adUnitName to adUnit,
                    name = adUnitName,
                    bannerType = bannerType
                )
                banners.add(banner)
                banner
            } else {
                banner.apply {
                    this.bannerType = bannerType
                }
            }
        }
    }

    fun loadAd(activity: Activity) {
        if (!enabled || !adsManager.canShowAnyAd()) {
            Timber.tag(TAG)
                .d("loadAd: fail ${listAdData.map { it.name }} $enabled/${adsManager.canShowAnyAd()}")
            _statusFlow.value = AdsStatus.FAIL
            return
        }

        if (shouldLoadAd()) {
            adRequestId = java.util.UUID.randomUUID().toString()
            _statusFlow.value = AdsStatus.LOADING
            Timber.tag(TAG).d("loadAd: load ${name.decodeAdUnit} - type $bannerType")
            CoroutineScope(Dispatchers.IO).launch {
                withContext(Dispatchers.Main) {
                    val result = withTimeoutOrNull(timeout) {
                        var adViewCustom: AdViewCustom? = null
                        for (adConfig in listAdData) {
                            requestStartTime = System.currentTimeMillis()
                            adViewCustom = fetchAd(
                                activity = activity,
                                adDataConfig = adConfig,
                                onLoadImpression = {
                                    adImpressionTime = System.currentTimeMillis()
                                    _statusFlow.value = AdsStatus.IMPRESSED
                                    onImpression()
                                },
                                onLoadClicked = {
                                    onClicked()
                                }
                            )
                            if (adViewCustom != null) break
                        }
                        adViewCustom
                    }
                    if (result != null) {
                        if (bannerType == BannerType.BANNER_COLLAPSIBLE) {
                            adData?.ad?.destroy()
                        }
                        adData = result
                        adLoadedTime = System.currentTimeMillis()
                        _statusFlow.value = AdsStatus.SUCCESS
                    } else {
                        adData = null
                        _statusFlow.value = AdsStatus.FAIL
                    }
                }
            }
        } else {
            Timber.tag(TAG).d("loadAd:ad is available $status")
        }
    }

    private suspend fun fetchAd(
        activity: Activity,
        adDataConfig: AdDataConfig,
        onLoadImpression: () -> Unit,
        onLoadClicked: () -> Unit
    ): AdViewCustom? {
        return suspendCancellableCoroutine { continuation ->
            try {
                if (!adDataConfig.enable) {
                    continuation.resume(null)
                } else {
                    val adView = AdView(activity)
                    adView.adUnitId = adDataConfig.id
                    adView.setAdSize(
                        if (adWidth == 0) {
                            BannerSize.adSize(activity, bannerType)
                        } else {
                            BannerSize.adSize(activity, adWidth, bannerType)
                        }
                    )
                    adView.adListener = object : AdListener() {
                        override fun onAdLoaded() {
                            super.onAdLoaded()
                            val mediation = adView.responseInfo?.mediationAdapterClassName
                            val isFB = mediation?.contains("facebook") == true
                            Timber.tag(TAG)
                                .d("onAdLoaded: ${displayText(adDataConfig)} - $mediation")

                            if (adDataConfig.name.isNotEmpty()) {
                                Tracking.logEvent("loaded_${adDataConfig.name}")
                                if (isFB) {
                                    Tracking.logEvent("loaded_meta_${adDataConfig.name}")
                                }
                            }

                            val loadedResponseInfo = adView.responseInfo
                            val adSource = loadedResponseInfo?.loadedAdapterResponseInfo?.adSourceName ?: loadedResponseInfo?.mediationAdapterClassName
                            val loadedTimeMs = if (requestStartTime > 0) System.currentTimeMillis() - requestStartTime else 0L
                            val currentScreen = AppScreenState.previousScreen

                            CoroutineScope(Dispatchers.IO).launch {
                                trackingIaaDataBucketEvent(
                                    eventName = "iaa_loaded",
                                    adRequestId = adRequestId,
                                    adMediation = loadedResponseInfo?.responseExtras?.getString("mediation_group_name"),
                                    adMediationAbTestName = loadedResponseInfo?.responseExtras?.getString("mediation_ab_test_name"),
                                    adMediationAbTestVariant = loadedResponseInfo?.responseExtras?.getString("mediation_ab_test_variant"),
                                    adFormat = "banner",
                                    adUnitId = adDataConfig.id,
                                    adUnitName = adDataConfig.name,
                                    adSource = adSource,
                                    adSourceId = loadedResponseInfo?.loadedAdapterResponseInfo?.adSourceId,
                                    adSourceInstance = loadedResponseInfo?.loadedAdapterResponseInfo?.adSourceInstanceName,
                                    adSourceInstanceId = loadedResponseInfo?.loadedAdapterResponseInfo?.adSourceInstanceId,
                                    mediaFormat = "image",
                                    loadedTime = loadedTimeMs.toString(),
                                    screenName = currentScreen
                                )
                            }

                            adView.onPaidEventListener = OnPaidEventListener { adValue: AdValue ->
                                val paidScreen = AppScreenState.previousScreen
                                val placementValue = staticPlacement
                                    .ifEmpty { adPlacement }
                                    .ifEmpty { paidScreen }
                                val impressionResponseInfo = adView.responseInfo

                                if (adDataConfig.name.isNotEmpty()) {
                                    Tracking.logEvent("impression_${adDataConfig.name}")
                                    if (isFB) {
                                        Tracking.logEvent("impression_meta_${adDataConfig.name}")
                                    }
                                }
                                if (adValue.valueMicros != 0L) {
                                    Timber.tag(TAG)
                                        .d("OnPaidEvent banner:${adValue.valueMicros / 1000000} ${adValue.currencyCode}")
                                }

                                adValueValue = (adValue.valueMicros / 1_000_000.0)

                                CoroutineScope(Dispatchers.IO).launch {
                                    trackingIaaDataBucketEvent(
                                        eventName = "iaa_impression",
                                        adRequestId = adRequestId,
                                        adMediation = impressionResponseInfo?.responseExtras?.getString("mediation_group_name"),
                                        adFormat = "banner",
                                        adUnitId = adDataConfig.id,
                                        adUnitName = adDataConfig.name,
                                        adSource = impressionResponseInfo?.loadedAdapterResponseInfo?.adSourceName,
                                        adSourceId = impressionResponseInfo?.loadedAdapterResponseInfo?.adSourceId,
                                        adSourceInstance = impressionResponseInfo?.loadedAdapterResponseInfo?.adSourceInstanceName,
                                        adSourceInstanceId = impressionResponseInfo?.loadedAdapterResponseInfo?.adSourceInstanceId,
                                        adPlacement = placementValue,
                                        screenName = paidScreen,
                                        mediaFormat = "image",
                                        isShow = true,
                                        currency = adValue.currencyCode,
                                        value = adValueValue
                                    )
                                }
                            }

                            requestStartTime = 0L

                            continuation.resume(
                                AdViewCustom(
                                    ad = adView,
                                    name = adDataConfig.name,
                                    isMeta = isFB
                                )
                            )
                        }

                        override fun onAdFailedToLoad(error: LoadAdError) {
                            super.onAdFailedToLoad(error)
                            Timber.tag(TAG)
                                .e("onAdFailedToLoad: ${displayText(adDataConfig)} ${error.message}")

                            val adSource = error.responseInfo?.loadedAdapterResponseInfo?.adSourceName ?: error.responseInfo?.mediationAdapterClassName
                            val currentScreen = AppScreenState.previousScreen
                            val failLoadTimeMs = if (requestStartTime > 0) {
                                System.currentTimeMillis() - requestStartTime
                            } else {
                                null
                            }
                            val errorResponseInfo = error.responseInfo
                            requestStartTime = 0L
                            CoroutineScope(Dispatchers.IO).launch {
                                trackingIaaDataBucketEvent(
                                    eventName = "iaa_fail_load",
                                    adRequestId = adRequestId,
                                    adMediation = errorResponseInfo?.responseExtras?.getString("mediation_group_name"),
                                    adFormat = "banner",
                                    adUnitId = adDataConfig.id,
                                    adUnitName = adDataConfig.name,
                                    adSource = adSource,
                                    errorCode = error.code.toString(),
                                    errorMessage = error.message,
                                    loadedTime = failLoadTimeMs.toString(),
                                    screenName = currentScreen
                                )
                            }

                            continuation.resume(null)
                        }

                        override fun onAdImpression() {
                            super.onAdImpression()
                            Timber.tag(TAG).d("onAdImpression: ${displayText(adDataConfig)}")
                            onLoadImpression()
                        }

                        override fun onAdClicked() {
                            adsManager.clickedAnyAds = true
                            adsManager.disableAdResumeOneTime = true
                            super.onAdClicked()
                            Timber.tag(TAG).d("onAdClicked: ${displayText(adDataConfig)}")

                            val currentScreen = AppScreenState.previousScreen
                            val clickResponseInfo = adData?.ad?.responseInfo
                            adClickTime = System.currentTimeMillis()
                            val clickInterval = if (adImpressionTime > 0) adClickTime - adImpressionTime else 0L

                            CoroutineScope(Dispatchers.IO).launch {
                                trackingIaaDataBucketEvent(
                                    eventName = "iaa_click",
                                    adRequestId = adRequestId,
                                    adFormat = "banner",
                                    adUnitId = adDataConfig.id,
                                    adUnitName = adDataConfig.name,
                                    adMediation = clickResponseInfo?.responseExtras?.getString("mediation_group_name"),
                                    adMediationAbTestName = clickResponseInfo?.responseExtras?.getString("mediation_ab_test_name"),
                                    adMediationAbTestVariant = clickResponseInfo?.responseExtras?.getString("mediation_ab_test_variant"),
                                    adSource = clickResponseInfo?.loadedAdapterResponseInfo?.adSourceName,
                                    adSourceId = clickResponseInfo?.loadedAdapterResponseInfo?.adSourceId,
                                    adSourceInstance = clickResponseInfo?.loadedAdapterResponseInfo?.adSourceInstanceName,
                                    adSourceInstanceId = clickResponseInfo?.loadedAdapterResponseInfo?.adSourceInstanceId,
                                    adPlacement = staticPlacement.ifEmpty { adPlacement.ifEmpty { currentScreen } },
                                    screenName = currentScreen,
                                    mediaFormat = "image",
                                    seeToClickTime = clickInterval.toString()
                                )
                            }

                            onLoadClicked()
                            activity.toast(R.string.ads_click_reminder)

                            if (adDataConfig.name.isNotEmpty()) {
                                Tracking.logEvent("clicked_${adDataConfig.name}")
                                if (adData?.isMeta == true) {
                                    Tracking.logEvent("clicked_meta_${adDataConfig.name}")
                                }
                            }
                        }
                    }

                    // start loadAd
                    Timber.tag(TAG).d("loading:  ${displayText(adDataConfig)}")
                    val requestScreen = AppScreenState.previousScreen
                    CoroutineScope(Dispatchers.IO).launch {
                        trackingIaaDataBucketEvent(
                            eventName = "iaa_request",
                            adRequestId = adRequestId,
                            adMediation = "admob",
                            adFormat = "banner",
                            adUnitId = adDataConfig.id,
                            adUnitName = adDataConfig.name,
                            screenName = requestScreen
                        )
                    }

                    adView.loadAd(
                        AdRequest.Builder()
                            .apply {
                                if (bannerType == BannerType.BANNER_COLLAPSIBLE) {
                                    val extras = Bundle()
                                    extras.putString("collapsible", "bottom")
                                    addNetworkExtrasBundle(AdMobAdapter::class.java, extras)
                                }
                            }
                            .build()
                    )
                }

                continuation.invokeOnCancellation {
                    Timber.tag(TAG).e("loadAd:  ${adDataConfig.id} canceled: ${it?.message}")
                }
            } catch (ex: Exception) {
                ex.printStackTrace()
                continuation.resume(null)
            }
        }
    }

    override fun releaseAd() {
        adData?.ad?.destroy()
        adData = null
    }
}
