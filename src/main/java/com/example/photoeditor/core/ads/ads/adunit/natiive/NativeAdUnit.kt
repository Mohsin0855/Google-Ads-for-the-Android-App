package com.example.photoeditor.core.ads.ads.adunit.natiive

import android.content.Context
import com.example.photoeditor.core.ads.R
import com.example.photoeditor.core.ads.ads.adunit.AdDataConfig
import com.example.photoeditor.core.ads.ads.adunit.AdUnit
import com.example.photoeditor.core.ads.ads.adunit.common.AdsStatus
import com.example.photoeditor.core.ads.ads.adunit.decodeAdUnit
import com.example.photoeditor.core.ads.eventTracking.trackingIaaDataBucketEvent
import com.example.photoeditor.core.ads.common.AppScreenState
import com.example.photoeditor.core.ads.utils.AppUtils.toast
import com.example.photoeditor.core.ads.utils.Tracking
import com.example.photoeditor.core.ads.utils.tryWithoutCatch
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdValue
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.VideoOptions
import com.google.android.gms.ads.formats.AdManagerAdViewOptions
import com.google.android.gms.ads.nativead.NativeAdOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import java.util.UUID
import kotlin.coroutines.resume

class NativeAdUnit(
    vararg adIDs: Pair<String, String>,
    var volume: Float = 0f,
    private val timeout: Long = 20000,
    private val defaultEnable: Boolean = true,
    private val delayFloor: Long = 0,
    staticPlacement: String = "",
    val onImpression: (String) -> Unit = {},
    val onClicked: (String) -> Unit = {},
) : AdUnit<NativeAdCustom>(listAdData = adIDs.filter { it.first.isNotEmpty() }
    .map {
        AdDataConfig(
            defaultId = it.second.decodeAdUnit,
            name = it.first.decodeAdUnit,
            defaultEnable = defaultEnable
        )
    },
    staticPlacement = staticPlacement
) {

    init {
        Timber.tag(TAG).d("createAds ${listAdData.map { it.name }}: ")
    }

    var isClicked: Boolean = false

    private var requestStartTime: Long = 0L
    private var adValueValue: Double? = null

    fun addOnGoing() = enabled && status != AdsStatus.NONE && status != AdsStatus.FAIL

    fun loadAd(context: Context) {
        Timber.tag(TAG).d("loadAd: ")
        if (!enabled || !adsManager.canShowAnyAd()) {
            Timber.tag(TAG)
                .d("loadAd: fail ${listAdData.firstOrNull()?.name} $enabled/${adsManager.canShowAnyAd()}")
            _statusFlow.value = AdsStatus.FAIL
            return
        }

        if (shouldLoadAd()) {
            val minTimeReloadIfNotClick = SharedPrefs.getLong("native_min_time_reload", 0)
            if (status == AdsStatus.IMPRESSED && !isClicked && minTimeReloadIfNotClick > 0 && System.currentTimeMillis() - adLoadedTime < minTimeReloadIfNotClick) {
                Timber.tag(TAG).d("ad just show < ${minTimeReloadIfNotClick / 1000}s")
                return
            }

            adRequestId = UUID.randomUUID().toString()
            _statusFlow.value = AdsStatus.LOADING
            CoroutineScope(Dispatchers.IO).launch {
                withContext(Dispatchers.Main) {
                    isClicked = false
                    val result = withTimeoutOrNull(timeout) {
                        var nativeAdCustom: NativeAdCustom? = null
                        for (adConfig in listAdData) {
                            requestStartTime = System.currentTimeMillis()
                            nativeAdCustom = fetchAd(
                                context = context,
                                adDataConfig = adConfig,
                                onLoadImpression = {
                                    adImpressionTime = System.currentTimeMillis()
                                    onImpression(it)
                                    _statusFlow.value = AdsStatus.IMPRESSED
                                },
                                onLoadClicked = {
                                    isClicked = true
                                    onClicked(it)
                                }
                            )
                            if (nativeAdCustom != null) break
                            delay(delayFloor)
                        }
                        nativeAdCustom
                    }
                    if (result != null) {
                        adData = result
                        adLoadedTime = System.currentTimeMillis()
                        _statusFlow.value = AdsStatus.SUCCESS
                    } else {
                        adData = null
                        _statusFlow.value = AdsStatus.FAIL
                    }
                }
            }
        }
    }

    private suspend fun fetchAd(
        context: Context,
        adDataConfig: AdDataConfig,
        onLoadImpression: (String) -> Unit,
        onLoadClicked: (String) -> Unit
    ): NativeAdCustom? {
        return suspendCancellableCoroutine { continuation ->
            try {
                if (!adDataConfig.enable) {
                    continuation.resume(null)
                } else {
                    val videoOptions = VideoOptions.Builder()
                        .setStartMuted(volume == 0f)
                        .build()

                    val adOptions = NativeAdOptions.Builder()
                        .setVideoOptions(videoOptions)
                        .build()

                    Timber.tag(TAG).d("loading : ${displayText(adDataConfig)}")
                    val adLoader = AdLoader.Builder(context, adDataConfig.id)
                        .forNativeAd { nativeAd ->
                            val mediation = nativeAd.responseInfo?.mediationAdapterClassName
                            val isFB = mediation?.contains("facebook") == true
                            Timber.tag(TAG)
                                .d("onAdLoaded: ${displayText(adDataConfig)} - $mediation")

                            val currentScreen = AppScreenState.previousScreen
                            val loadedTimeMs = if (requestStartTime > 0) {
                                System.currentTimeMillis() - requestStartTime
                            } else {
                                null
                            }
                            requestStartTime = 0L
                            val mediaFormat = when {
                                nativeAd.mediaContent?.hasVideoContent() == true -> "video"
                                nativeAd.mediaContent != null -> "image"
                                else -> "non_media"
                            }
                            val loadedResponseInfo = nativeAd.responseInfo
                            CoroutineScope(Dispatchers.IO).launch {
                                trackingIaaDataBucketEvent(
                                    eventName = "iaa_loaded",
                                    adRequestId = adRequestId,
                                    adMediation = loadedResponseInfo?.responseExtras?.getString("mediation_group_name"),
                                    adMediationAbTestName = loadedResponseInfo?.responseExtras?.getString("mediation_ab_test_name"),
                                    adMediationAbTestVariant = loadedResponseInfo?.responseExtras?.getString("mediation_ab_test_variant"),
                                    adFormat = "native",
                                    adUnitId = adDataConfig.id,
                                    adUnitName = adDataConfig.name,
                                    adSource = loadedResponseInfo?.loadedAdapterResponseInfo?.adSourceName ?: loadedResponseInfo?.mediationAdapterClassName,
                                    adSourceId = loadedResponseInfo?.loadedAdapterResponseInfo?.adSourceId,
                                    adSourceInstance = loadedResponseInfo?.loadedAdapterResponseInfo?.adSourceInstanceName,
                                    adSourceInstanceId = loadedResponseInfo?.loadedAdapterResponseInfo?.adSourceInstanceId,
                                    mediaFormat = mediaFormat,
                                    loadedTime = loadedTimeMs.toString(),
                                    screenName = currentScreen
                                )
                            }

                            if (adDataConfig.name.isNotEmpty()) {
                                Tracking.logEvent("loaded_${adDataConfig.name}")
                                if (isFB) {
                                    Tracking.logEvent("loaded_meta_${adDataConfig.name}")
                                }
                            }
                            nativeAd.setOnPaidEventListener { adValue: AdValue ->
                                val paidScreen = AppScreenState.previousScreen
                                val placementValue = staticPlacement
                                    .ifEmpty { adPlacement }
                                    .ifEmpty { paidScreen }
                                val impressionResponseInfo = nativeAd.responseInfo

                                val paidMediaFormat = when {
                                    nativeAd.mediaContent?.hasVideoContent() == true -> "video"
                                    nativeAd.mediaContent != null -> "image"
                                    else -> "non_media"
                                }

                                if (adDataConfig.name.isNotEmpty()) {
                                    Tracking.logEvent("impression_${adDataConfig.name}")
                                    if (isFB) {
                                        Tracking.logEvent("impression_meta_${adDataConfig.name}")
                                    }
                                }

                                adValueValue = (adValue.valueMicros / 1_000_000.0)

                                CoroutineScope(Dispatchers.IO).launch {
                                    trackingIaaDataBucketEvent(
                                        eventName = "iaa_impression",
                                        adRequestId = adRequestId,
                                        adMediation = impressionResponseInfo?.responseExtras?.getString("mediation_group_name"),
                                        adFormat = "native",
                                        adUnitId = adDataConfig.id,
                                        adUnitName = adDataConfig.name,
                                        adSource = impressionResponseInfo?.loadedAdapterResponseInfo?.adSourceName,
                                        adSourceId = impressionResponseInfo?.loadedAdapterResponseInfo?.adSourceId,
                                        adSourceInstance = impressionResponseInfo?.loadedAdapterResponseInfo?.adSourceInstanceName,
                                        adSourceInstanceId = impressionResponseInfo?.loadedAdapterResponseInfo?.adSourceInstanceId,
                                        adPlacement = placementValue,
                                        screenName = paidScreen,
                                        mediaFormat = paidMediaFormat,
                                        isShow = true,
                                        currency = adValue.currencyCode,
                                        value = adValueValue
                                    )
                                }
                            }

                            continuation.resume(
                                NativeAdCustom(
                                    ad = nativeAd,
                                    name = adDataConfig.name,
                                    isMeta = isFB
                                )
                            )
                        }.withAdManagerAdViewOptions(AdManagerAdViewOptions.Builder().apply {
                            setManualImpressionsEnabled(false)
                        }.build())
                        .withAdListener(object : AdListener() {
                            override fun onAdFailedToLoad(error: LoadAdError) {
                                Timber.tag(TAG)
                                    .e("onAdFailedToLoad: ${displayText(adDataConfig)} ${error.message}")

                                val currentScreen = AppScreenState.previousScreen
                                val failLoadTimeMs = if (requestStartTime > 0) {
                                    System.currentTimeMillis() - requestStartTime
                                } else {
                                    null
                                }
                                requestStartTime = 0L
                                val adSource = error.responseInfo?.loadedAdapterResponseInfo?.adSourceName ?: error.responseInfo?.mediationAdapterClassName
                                val errorResponseInfo = error.responseInfo

                                CoroutineScope(Dispatchers.IO).launch {
                                    trackingIaaDataBucketEvent(
                                        eventName = "iaa_fail_load",
                                        adRequestId = adRequestId,
                                        adMediation = errorResponseInfo?.responseExtras?.getString("mediation_group_name"),
                                        adFormat = "native",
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
                                Timber.tag(TAG).w("onAdImpression: ${displayText(adDataConfig)}")
                                onLoadImpression(adDataConfig.id)
                            }

                            override fun onAdClicked() {
                                adsManager.clickedAnyAds = true
                                adsManager.disableAdResumeOneTime = true
                                super.onAdClicked()
                                Timber.tag(TAG).d("onAdClicked: ${displayText(adDataConfig)}")

                                val currentScreen = AppScreenState.previousScreen
                                adClickTime = System.currentTimeMillis()
                                val clickInterval = if (adImpressionTime > 0) adClickTime - adImpressionTime else 0L
                                val clickResponseInfo = adData?.ad?.responseInfo
                                val clickMediaFormat = when {
                                    adData?.ad?.mediaContent?.hasVideoContent() == true -> "video"
                                    adData?.ad?.mediaContent != null -> "image"
                                    else -> "non_media"
                                }

                                CoroutineScope(Dispatchers.IO).launch {
                                    trackingIaaDataBucketEvent(
                                        eventName = "iaa_click",
                                        adRequestId = adRequestId,
                                        adFormat = "native",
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
                                        mediaFormat = clickMediaFormat,
                                        seeToClickTime = clickInterval.toString()
                                    )
                                }

                                onLoadClicked(adDataConfig.id)
                                context.toast(R.string.ads_click_reminder)
                                if (adDataConfig.name.isNotEmpty()) {
                                    Tracking.logEvent("clicked_${adDataConfig.name}")
                                    if (adData?.isMeta == true) {
                                        Tracking.logEvent("clicked_meta_${adDataConfig.name}")
                                    }
                                }
                            }
                        })
                        .withNativeAdOptions(adOptions)
                        .build()

                    val requestScreen = AppScreenState.previousScreen
                    CoroutineScope(Dispatchers.IO).launch {
                        trackingIaaDataBucketEvent(
                            eventName = "iaa_request",
                            adRequestId = adRequestId,
                            adMediation = "admob",
                            adFormat = "native",
                            adUnitId = adDataConfig.id,
                            adUnitName = adDataConfig.name,
                            screenName = requestScreen
                        )
                    }

                    adLoader.loadAd(AdRequest.Builder().build())
                }

                continuation.invokeOnCancellation {
                    Timber.tag(TAG)
                        .e("loadAd: ${displayText(adDataConfig)} canceled: ${it?.message}")
                }
            } catch (ex: Exception) {
                ex.printStackTrace()
                continuation.resume(null)
            }
        }
    }

    override fun releaseAd() {
        Timber.tag(TAG).d("releaseAd: ")
        tryWithoutCatch {
            isClicked = false
            adData?.ad?.destroy()
        }
    }
}
