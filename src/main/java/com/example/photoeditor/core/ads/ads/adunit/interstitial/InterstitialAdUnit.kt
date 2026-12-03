package com.example.photoeditor.core.ads.ads.adunit.interstitial

import android.app.Activity
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
import com.example.photoeditor.core.ads.R
import com.example.photoeditor.core.ads.ads.adunit.AdDataConfig
import com.example.photoeditor.core.ads.ads.adunit.AdUnit
import com.example.photoeditor.core.ads.ads.adunit.common.AdErrorCode
import com.example.photoeditor.core.ads.ads.adunit.common.AdLoadError
import com.example.photoeditor.core.ads.ads.adunit.common.AdsStatus
import com.example.photoeditor.core.ads.ads.adunit.decodeAdUnit
import com.example.photoeditor.core.ads.eventTracking.trackingIaaDataBucketEvent
import com.example.photoeditor.core.ads.common.AppScreenState
import com.example.photoeditor.core.ads.utils.AppUtils.toast
import com.example.photoeditor.core.ads.utils.Tracking
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdValue
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.OnPaidEventListener
import com.google.android.gms.ads.admanager.AdManagerAdRequest
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import java.util.UUID
import kotlin.coroutines.resume

class InterstitialAdUnit(
    vararg adIDs: Pair<String, String>,
    private val timeout: Long = 20000,
    private val defaultEnable: Boolean = true,
    staticPlacement: String = "",
    var onImpression: () -> Unit = {},
    var onClicked: () -> Unit = {},
    var onLoaded: (success: Boolean) -> Unit = {},
) : AdUnit<InterstitialAdCustom>(listAdData = adIDs.filter { it.first.isNotEmpty() }
    .map {
        AdDataConfig(
            defaultId = it.second.decodeAdUnit,
            name = it.first.decodeAdUnit,
            defaultEnable = defaultEnable
        )
    },
    staticPlacement = staticPlacement
) {

    var adValueValue: Double? = null
    private var requestStartTime: Long = 0L

    init {
        Timber.tag(TAG).d("init ${listAdData.map { it.name }}")
    }

    var disableOnTime = arrayListOf<String>()

    fun forceShow(activity: Activity?, condition: Boolean = true, onNextAction: () -> Unit = {}) {

        var shouldNext = true
        fun next() {
            try {
                if (!shouldNext) return
                onNextAction.invoke()

                shouldNext = false
            } catch (_: Exception) {
                next()
            }
        }
        if (condition && activity != null) {
            show(
                activity = activity,
                condition = true,
                onNextAction = {
                    next()
                },
                onAdFailedToShow = {
                    next()
                },
                onAdClosed = {
                    next()
                },
                onInterstitialShow = {
                    next()
                }
            )
        } else {
            next()
        }
    }

    fun canShowAd() =
        !(!enabled || !adsManager.canShowAnyAd() || adsManager.isShowingAds) && status == AdsStatus.SUCCESS

    fun show(
        activity: Activity,
        condition: Boolean = true,
        onNextAction: () -> Unit = {},
        onAdFailedToShow: (adError: AdLoadError?) -> Unit = {},
        onInterstitialShow: () -> Unit = {},
        onAdClosed: () -> Unit = {},
    ) {
        Timber.tag(TAG).d("show: ${listAdData.map { it.name }}")
        if (!enabled || !adsManager.canShowAnyAd() || !condition || adsManager.isShowingAds) {
            Timber.tag(TAG)
                .e("show: error $enabled/${adsManager.canShowAnyAd()}/$condition/${adsManager.isShowingAds}")
            onNextAction()
            return
        }

        when (status) {
            AdsStatus.NONE, AdsStatus.LOADING, AdsStatus.FAIL, AdsStatus.IMPRESSED -> {
                Timber.tag(TAG).e("show: error status -> $status")
                onNextAction()
            }

            AdsStatus.SUCCESS -> {
                adData?.ad?.setImmersiveMode(true)
                adData?.ad?.fullScreenContentCallback = object : FullScreenContentCallback() {
                    override fun onAdClicked() {
                        adsManager.clickedAnyAds = true
                        adsManager.disableAdResumeOneTime = true

                        val currentScreen = AppScreenState.previousScreen
                        val adUnitId = listAdData.firstOrNull { it.defaultId == adData?.ad?.adUnitId }?.defaultId
                        val clickResponseInfo = adData?.ad?.responseInfo
                        adClickTime = System.currentTimeMillis()
                        val clickInterval = if (adImpressionTime > 0) adClickTime - adImpressionTime else 0L

                        CoroutineScope(Dispatchers.IO).launch {
                            trackingIaaDataBucketEvent(
                                eventName = "iaa_click",
                                adRequestId = adRequestId,
                                adFormat = "interstitial",
                                adUnitId = adUnitId,
                                adUnitName = adData?.name,
                                adMediation = clickResponseInfo?.responseExtras?.getString("mediation_group_name"),
                                adMediationAbTestName = clickResponseInfo?.responseExtras?.getString("mediation_ab_test_name"),
                                adMediationAbTestVariant = clickResponseInfo?.responseExtras?.getString("mediation_ab_test_variant"),
                                adSource = clickResponseInfo?.loadedAdapterResponseInfo?.adSourceName,
                                adSourceId = clickResponseInfo?.loadedAdapterResponseInfo?.adSourceId,
                                adSourceInstance = clickResponseInfo?.loadedAdapterResponseInfo?.adSourceInstanceName,
                                adSourceInstanceId = clickResponseInfo?.loadedAdapterResponseInfo?.adSourceInstanceId,
                                adPlacement = staticPlacement.ifEmpty { adPlacement.ifEmpty { currentScreen } },
                                screenName = currentScreen,
                                seeToClickTime = clickInterval.toString()
                            )
                        }

                        super.onAdClicked()
                        onClicked()
                        activity.toast(R.string.ads_click_reminder)
                        if (adData?.name?.isNotEmpty() == true) {
                            Tracking.logEvent("clicked_${adData?.name}")
                            if (adData?.isMeta == true) {
                                Tracking.logEvent("clicked_meta_${adData?.name}")
                            }
                        }
                    }

                    override fun onAdDismissedFullScreenContent() {
                        super.onAdDismissedFullScreenContent()
                        val currentScreen = AppScreenState.previousScreen
                        val adUnitId = listAdData.firstOrNull { it.defaultId == adData?.ad?.adUnitId }?.defaultId

                        val durationMs = if (adImpressionTime > 0) {
                            System.currentTimeMillis() - adImpressionTime
                        } else {
                            null
                        }

                        val responseInfo = adData?.ad?.responseInfo

                        CoroutineScope(Dispatchers.IO).launch {
                            trackingIaaDataBucketEvent(
                                eventName = "iaa_complete",
                                adRequestId = adRequestId,
                                adFormat = "interstitial",
                                adUnitId = adUnitId,
                                adUnitName = adData?.name,
                                adMediation = responseInfo?.responseExtras?.getString("mediation_group_name"),
                                adMediationAbTestName = responseInfo?.responseExtras?.getString("mediation_ab_test_name"),
                                adMediationAbTestVariant = responseInfo?.responseExtras?.getString("mediation_ab_test_variant"),
                                adSource = responseInfo?.loadedAdapterResponseInfo?.adSourceName,
                                adSourceId = responseInfo?.loadedAdapterResponseInfo?.adSourceId,
                                adSourceInstance = responseInfo?.loadedAdapterResponseInfo?.adSourceInstanceName,
                                adSourceInstanceId = responseInfo?.loadedAdapterResponseInfo?.adSourceInstanceId,
                                adPlacement = staticPlacement.ifEmpty { adPlacement.ifEmpty { currentScreen } },
                                screenName = currentScreen,
                                durationAds = durationMs.toString(),
                                endType = "completed"
                            )
                        }

                        onAdClosed()
                        adsManager.disableAdResumeOneTime = true
                        adsManager.isShowingAds = false
                    }

                    override fun onAdFailedToShowFullScreenContent(error: AdError) {
                        super.onAdFailedToShowFullScreenContent(error)

                        val currentScreen = AppScreenState.previousScreen
                        val adUnitId = listAdData.firstOrNull { it.defaultId == adData?.ad?.adUnitId }?.defaultId
                        val responseInfo = adData?.ad?.responseInfo

                        CoroutineScope(Dispatchers.IO).launch {
                            trackingIaaDataBucketEvent(
                                eventName = "iaa_fail_show",
                                adRequestId = adRequestId,
                                adFormat = "interstitial",
                                adUnitId = adUnitId,
                                adUnitName = adData?.name,
                                adMediation = responseInfo?.responseExtras?.getString("mediation_group_name"),
                                adMediationAbTestName = responseInfo?.responseExtras?.getString("mediation_ab_test_name"),
                                adMediationAbTestVariant = responseInfo?.responseExtras?.getString("mediation_ab_test_variant"),
                                adSource = responseInfo?.loadedAdapterResponseInfo?.adSourceName,
                                adSourceId = responseInfo?.loadedAdapterResponseInfo?.adSourceId,
                                adSourceInstance = responseInfo?.loadedAdapterResponseInfo?.adSourceInstanceName,
                                adSourceInstanceId = responseInfo?.loadedAdapterResponseInfo?.adSourceInstanceId,
                                adPlacement = staticPlacement.ifEmpty { adPlacement.ifEmpty { currentScreen } },
                                screenName = currentScreen,
                                errorCode = error.code.toString(),
                                errorMessage = error.message
                            )
                        }

                        Timber.tag(TAG).e("onAdFailedToShowFullScreenContent: ${error.message}")
                        onAdFailedToShow(AdLoadError(error.code, error.message))
                        adsManager.isShowingAds = false
                        _statusFlow.value = AdsStatus.FAIL
                    }

                    override fun onAdImpression() {
                        super.onAdImpression()
                        Timber.tag(TAG).d("onAdImpression: ${listAdData.map { it.name }}")
                        adImpressionTime = System.currentTimeMillis()
                        onImpression()
                        _statusFlow.value = AdsStatus.IMPRESSED
                    }

                    override fun onAdShowedFullScreenContent() {
                        super.onAdShowedFullScreenContent()
                        onInterstitialShow()
                    }
                }

                adsManager.isShowingAds = true

                if (activity is ComponentActivity && activity.lifecycle.currentState.isAtLeast(
                        Lifecycle.State.RESUMED
                    )
                ) {
                    adData?.ad?.show(activity)
                } else {
                    Timber.tag(TAG).d("showAds: cannot show ad in background")
                    onAdFailedToShow(
                        AdLoadError(
                            AdErrorCode.ERROR_CODE_SHOW_IN_BACKGROUND.code,
                            "cannot show ads in background"
                        )
                    )
                    adsManager.isShowingAds = false
                }
            }
        }
    }

    fun loadAd(context: Context) {
        if (!enabled || !adsManager.canShowAnyAd()) {
            Timber.tag(TAG)
                .d("loadAd: fail ${listAdData.firstOrNull()?.name} $enabled/${adsManager.canShowAnyAd()}")
            _statusFlow.value = AdsStatus.FAIL
            return
        }

        if (shouldLoadAd()) {
            adRequestId = UUID.randomUUID().toString()
            _statusFlow.value = AdsStatus.LOADING
            CoroutineScope(Dispatchers.IO).launch {
                withContext(Dispatchers.Main) {
                    val result = withTimeoutOrNull(timeout) {
                        var interstitialAdCustom: InterstitialAdCustom? = null
                        for (adConfig in listAdData) {
                            if (adConfig.name in disableOnTime) {
                                disableOnTime.remove(adConfig.name)
                            } else {
                                requestStartTime = System.currentTimeMillis()
                                interstitialAdCustom =
                                    fetchAd(context = context, adDataConfig = adConfig)
                                if (interstitialAdCustom != null) break
                            }
                        }
                        interstitialAdCustom
                    }
                    onLoaded(result != null)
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
        } else {
            Timber.tag(TAG).d("loadAd:ad is available $status")
        }
    }

    private suspend fun fetchAd(
        context: Context,
        adDataConfig: AdDataConfig,
    ): InterstitialAdCustom? {
        return suspendCancellableCoroutine { continuation ->
            try {
                if (!adDataConfig.enable) {
                    continuation.resume(null)
                } else {
                    Timber.tag(TAG).d("loading: ${displayText(adDataConfig)}")

                    val requestScreen = AppScreenState.previousScreen
                    CoroutineScope(Dispatchers.IO).launch {
                        trackingIaaDataBucketEvent(
                            eventName = "iaa_request",
                            adRequestId = adRequestId,
                            adMediation = "admob",
                            adFormat = "interstitial",
                            adUnitId = adDataConfig.id,
                            adUnitName = adDataConfig.name,
                            screenName = requestScreen
                        )
                    }

                    val adRequest = AdManagerAdRequest.Builder().build()
                    InterstitialAd.load(
                        context,
                        adDataConfig.id,
                        adRequest,
                        object : InterstitialAdLoadCallback() {
                            override fun onAdLoaded(interAd: InterstitialAd) {
                                super.onAdLoaded(interAd)
                                val mediation = interAd.responseInfo.mediationAdapterClassName
                                val isFB = mediation?.contains("facebook") == true
                                Timber.tag(TAG)
                                    .d("onAdLoaded: ${displayText(adDataConfig)} - $mediation")

                                if (adDataConfig.name.isNotEmpty()) {
                                    Tracking.logEvent("loaded_${adDataConfig.name}")
                                    if (isFB) {
                                        Tracking.logEvent("loaded_meta_${adDataConfig.name}")
                                    }
                                }

                                val currentScreen = AppScreenState.previousScreen
                                val loadedTimeMs = if (requestStartTime > 0) {
                                    System.currentTimeMillis() - requestStartTime
                                } else {
                                    null
                                }
                                requestStartTime = 0L

                                val loadedResponseInfo = interAd.responseInfo
                                val adSource = loadedResponseInfo?.loadedAdapterResponseInfo?.adSourceName ?: loadedResponseInfo?.mediationAdapterClassName

                                CoroutineScope(Dispatchers.IO).launch {
                                    trackingIaaDataBucketEvent(
                                        eventName = "iaa_loaded",
                                        adRequestId = adRequestId,
                                        adMediation = loadedResponseInfo?.responseExtras?.getString("mediation_group_name"),
                                        adMediationAbTestName = loadedResponseInfo?.responseExtras?.getString("mediation_ab_test_name"),
                                        adMediationAbTestVariant = loadedResponseInfo?.responseExtras?.getString("mediation_ab_test_variant"),
                                        adFormat = "interstitial",
                                        adUnitId = adDataConfig.id,
                                        adUnitName = adDataConfig.name,
                                        adSource = adSource,
                                        adSourceId = loadedResponseInfo?.loadedAdapterResponseInfo?.adSourceId,
                                        adSourceInstance = loadedResponseInfo?.loadedAdapterResponseInfo?.adSourceInstanceName,
                                        adSourceInstanceId = loadedResponseInfo?.loadedAdapterResponseInfo?.adSourceInstanceId,
                                        loadedTime = loadedTimeMs.toString(),
                                        screenName = currentScreen
                                    )
                                }

                                interAd.onPaidEventListener =
                                    OnPaidEventListener { adValue: AdValue ->
                                        if (adDataConfig.name.isNotEmpty()) {
                                            Tracking.logEvent("impression_${adDataConfig.name}")
                                            if (isFB) {
                                                Tracking.logEvent("impression_meta_${adDataConfig.name}")
                                            }
                                        }
                                        if (adValue.valueMicros != 0L) {
                                            Timber.tag(TAG).d(
                                                "OnPaidEvent interstitial:${adValue.valueMicros / 1000000} ${adValue.currencyCode}"
                                            )
                                        }

                                        adValueValue = (adValue.valueMicros / 1_000_000.0)

                                        val paidScreen = AppScreenState.previousScreen
                                        val placementValue = staticPlacement
                                            .ifEmpty { adPlacement }
                                            .ifEmpty { paidScreen }
                                        val impressionResponseInfo = interAd.responseInfo

                                        CoroutineScope(Dispatchers.IO).launch {
                                            trackingIaaDataBucketEvent(
                                                eventName = "iaa_impression",
                                                adRequestId = adRequestId,
                                                adMediation = impressionResponseInfo?.responseExtras?.getString("mediation_group_name"),
                                                adFormat = "interstitial",
                                                adUnitId = adDataConfig.id,
                                                adUnitName = adDataConfig.name,
                                                adSource = impressionResponseInfo?.loadedAdapterResponseInfo?.adSourceName,
                                                adSourceId = impressionResponseInfo?.loadedAdapterResponseInfo?.adSourceId,
                                                adSourceInstance = impressionResponseInfo?.loadedAdapterResponseInfo?.adSourceInstanceName,
                                                adSourceInstanceId = impressionResponseInfo?.loadedAdapterResponseInfo?.adSourceInstanceId,
                                                adPlacement = placementValue,
                                                screenName = paidScreen,
                                                isShow = true,
                                                currency = adValue.currencyCode,
                                                value = adValueValue
                                            )
                                        }
                                    }

                                continuation.resume(
                                    InterstitialAdCustom(
                                        ad = interAd,
                                        name = adDataConfig.name,
                                        isMeta = isFB
                                    )
                                )
                            }

                            override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                                super.onAdFailedToLoad(loadAdError)
                                Timber.tag(TAG)
                                    .e("onAdFailedToLoad: ${displayText(adDataConfig)} ${loadAdError.message}")

                                val currentScreen = AppScreenState.previousScreen
                                val failLoadTimeMs = if (requestStartTime > 0) {
                                    System.currentTimeMillis() - requestStartTime
                                } else {
                                    null
                                }
                                requestStartTime = 0L

                                val adSource = loadAdError.responseInfo?.loadedAdapterResponseInfo?.adSourceName ?: loadAdError.responseInfo?.mediationAdapterClassName
                                val errorResponseInfo = loadAdError.responseInfo

                                CoroutineScope(Dispatchers.IO).launch {
                                    trackingIaaDataBucketEvent(
                                        eventName = "iaa_fail_load",
                                        adRequestId = adRequestId,
                                        adMediation = errorResponseInfo?.responseExtras?.getString("mediation_group_name"),
                                        adFormat = "interstitial",
                                        adUnitId = adDataConfig.id,
                                        adUnitName = adDataConfig.name,
                                        adSource = adSource,
                                        errorCode = loadAdError.code.toString(),
                                        errorMessage = loadAdError.message,
                                        loadedTime = failLoadTimeMs.toString(),
                                        screenName = currentScreen
                                    )
                                }

                                continuation.resume(null)
                            }
                        })
                }
                continuation.invokeOnCancellation {
                    Timber.tag(TAG).e("loadAd: ${adDataConfig.id} canceled: ${it?.message}")
                }
            } catch (ex: Exception) {
                ex.printStackTrace()
                continuation.resume(null)
            }
        }
    }
}
