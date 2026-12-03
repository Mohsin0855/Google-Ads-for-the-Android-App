package com.example.photoeditor.core.ads.adunit.appopen

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
import com.example.photoeditor.core.ads.R
import com.example.photoeditor.core.ads.ads.adunit.AdDataConfig
import com.example.photoeditor.core.ads.ads.adunit.AdUnit
import com.example.photoeditor.core.ads.ads.adunit.appopen.AppOpenAdCustom
import com.example.photoeditor.core.ads.ads.adunit.common.AdErrorCode
import com.example.photoeditor.core.ads.ads.adunit.common.AdLoadError
import com.example.photoeditor.core.ads.ads.adunit.common.AdsStatus
import com.example.photoeditor.core.ads.ads.adunit.decodeAdUnit
import com.example.photoeditor.core.ads.eventTracking.trackingIaaDataBucketEvent
import com.example.photoeditor.core.ads.common.AppScreenState
import com.example.photoeditor.core.ads.utils.AppUtils.toast
import com.example.photoeditor.core.ads.utils.Tracking
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdValue
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.OnPaidEventListener
import com.google.android.gms.ads.appopen.AppOpenAd
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import kotlin.coroutines.resume

class AppOpenAdUnit(
    vararg adIDs: Pair<String, String>,
    private val timeout: Long = 20000,
    private val defaultEnable: Boolean = true,
    var onImpression: () -> Unit = {},
    staticPlacement: String = "",
) : AdUnit<AppOpenAdCustom>(listAdData = adIDs.filter { it.first.isNotEmpty() }
    .map {
        AdDataConfig(
            defaultId = it.second.decodeAdUnit,
            name = it.first.decodeAdUnit,
            defaultEnable = defaultEnable
        )
    },
    staticPlacement = staticPlacement
) {

    private var requestStartTime: Long = 0L
    private var adValueCurrency: String? = null
    private var adValueValue: Double? = null

    fun show(
        activity: Activity,
        condition: Boolean = true,
        onNextAction: () -> Unit = {},
        onAdFailedToShow: (adError: AdLoadError?) -> Unit = {},
        onImpression: () -> Unit = {},
        onClicked: () -> Unit = {},
        onAdOpenShow: () -> Unit = {},
        onAdClosed: () -> Unit = {},
    ) {
        if (!enabled || !adsManager.canShowAnyAd() || !condition || adsManager.isShowingAds) {
            Timber.tag(TAG).e("show: error $enabled/${adsManager.canShowAnyAd()}/$condition")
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
                        super.onAdClicked()
                        onClicked()
                        activity.toast(R.string.ads_click_reminder)
                        Tracking.logEvent("clicked_${adData?.name}")
                        if (adData?.isMeta == true) {
                            Tracking.logEvent("clicked_meta_${adData?.name}")
                        }

                        adClickTime = System.currentTimeMillis()
                        val adUnit = listAdData.firstOrNull { it.defaultId == adData?.ad?.adUnitId }
                        val clickResponseInfo = adData?.ad?.responseInfo
                        val clickInterval = if (adImpressionTime > 0) adClickTime - adImpressionTime else 0L
                        CoroutineScope(Dispatchers.IO).launch {
                            trackingIaaDataBucketEvent(
                                eventName = "iaa_click",
                                adRequestId = adRequestId,
                                adFormat = "app_open",
                                adUnitId = adUnit?.defaultId,
                                adUnitName = adData?.name,
                                adMediation = clickResponseInfo?.responseExtras?.getString("mediation_group_name"),
                                adMediationAbTestName = clickResponseInfo?.responseExtras?.getString("mediation_ab_test_name"),
                                adMediationAbTestVariant = clickResponseInfo?.responseExtras?.getString("mediation_ab_test_variant"),
                                adSource = clickResponseInfo?.loadedAdapterResponseInfo?.adSourceName,
                                adSourceId = clickResponseInfo?.loadedAdapterResponseInfo?.adSourceId,
                                adSourceInstance = clickResponseInfo?.loadedAdapterResponseInfo?.adSourceInstanceName,
                                adSourceInstanceId = clickResponseInfo?.loadedAdapterResponseInfo?.adSourceInstanceId,
                                adPlacement = staticPlacement.ifEmpty { adPlacement.ifEmpty { AppScreenState.previousScreen } },
                                screenName = AppScreenState.previousScreen,
                                seeToClickTime = clickInterval.toString()
                            )
                        }
                    }

                    override fun onAdDismissedFullScreenContent() {
                        super.onAdDismissedFullScreenContent()
                        adsManager.hideLoading()
                        onAdClosed()
                        adsManager.isShowingAds = false

                        val currentScreen = AppScreenState.previousScreen
                        val adUnit = listAdData.firstOrNull { it.defaultId == adData?.ad?.adUnitId }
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
                                adFormat = "app_open",
                                adUnitId = adUnit?.defaultId,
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
                    }

                    override fun onAdFailedToShowFullScreenContent(error: AdError) {
                        super.onAdFailedToShowFullScreenContent(error)
                        Timber.tag(TAG).e("onAdFailedToShowFullScreenContent: ${error.message}")
                        adsManager.hideLoading()
                        onAdFailedToShow(AdLoadError(error.code, error.message))
                        adsManager.isShowingAds = false
                        _statusFlow.value = AdsStatus.FAIL

                        val currentScreen = AppScreenState.previousScreen
                        val adUnit = listAdData.firstOrNull { it.defaultId == adData?.ad?.adUnitId }
                        val responseInfo = adData?.ad?.responseInfo
                        CoroutineScope(Dispatchers.IO).launch {
                            trackingIaaDataBucketEvent(
                                eventName = "iaa_fail_show",
                                adRequestId = adRequestId,
                                adFormat = "app_open",
                                adUnitId = adUnit?.defaultId,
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
                    }

                    override fun onAdImpression() {
                        super.onAdImpression()
                        this@AppOpenAdUnit.onImpression()
                        onImpression()
                        _statusFlow.value = AdsStatus.IMPRESSED
                    }

                    override fun onAdShowedFullScreenContent() {
                        super.onAdShowedFullScreenContent()
                        adsManager.hideLoading()
                        onAdOpenShow()
                    }
                }

                adsManager.showLoading()
                adsManager.isShowingAds = true

                Handler(Looper.getMainLooper()).postDelayed({
                    if (activity is ComponentActivity && activity.lifecycle.currentState.isAtLeast(
                            Lifecycle.State.RESUMED
                        )
                    ) {
                        adData?.ad?.show(activity)
                    } else {
                        adsManager.hideLoading()
                        Timber.tag(TAG).d("showAds: cannot show ad in background")
                        onAdFailedToShow(
                            AdLoadError(
                                AdErrorCode.ERROR_CODE_SHOW_IN_BACKGROUND.code,
                                "cannot show ads in background"
                            )
                        )
                        adsManager.isShowingAds = false
                    }
                }, 500)
            }
        }
    }

    fun loadAd(context: Context) {
        if (!enabled || !adsManager.canShowAnyAd()) {
            Timber.tag(TAG).d("loadAd: fail $enabled/${adsManager.canShowAnyAd()}")
            _statusFlow.value = AdsStatus.FAIL
            return
        }

        if (shouldLoadAd()) {
            adRequestId = java.util.UUID.randomUUID().toString()
            _statusFlow.value = AdsStatus.LOADING
            CoroutineScope(Dispatchers.IO).launch {
                withContext(Dispatchers.Main) {
                    val result = withTimeoutOrNull(timeout) {
                        var appOpenAdCustom: AppOpenAdCustom? = null
                        for (adConfig in listAdData) {
                            requestStartTime = System.currentTimeMillis()
                            appOpenAdCustom = fetchAd(context = context, adDataConfig = adConfig)
                            if (appOpenAdCustom != null) break
                        }
                        appOpenAdCustom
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
        } else {
            Timber.tag(TAG).d("loadAd:ad is available $status")
        }
    }

    private suspend fun fetchAd(
        context: Context,
        adDataConfig: AdDataConfig,
    ): AppOpenAdCustom? {
        return suspendCancellableCoroutine { continuation ->
            try {
                if (!adDataConfig.enable) {
                    continuation.resume(null)
                } else {
                    Timber.tag(TAG).d("fetchAd: ${adDataConfig.id}")

                    val requestScreen = AppScreenState.previousScreen
                    CoroutineScope(Dispatchers.IO).launch {
                        trackingIaaDataBucketEvent(
                            eventName = "iaa_request",
                            adRequestId = adRequestId,
                            adMediation = "admob",
                            adFormat = "app_open",
                            adUnitId = adDataConfig.id,
                            adUnitName = adDataConfig.name,
                            screenName = requestScreen
                        )
                    }

                    val request = AdRequest.Builder().build()
                    AppOpenAd.load(
                        context,
                        adDataConfig.id,
                        request,
                        object : AppOpenAd.AppOpenAdLoadCallback() {
                            override fun onAdLoaded(ad: AppOpenAd) {
                                super.onAdLoaded(ad)
                                Timber.tag(TAG).d("onAdLoaded: ${adDataConfig.id}")
                                val isFB =
                                    ad.responseInfo.mediationAdapterClassName?.contains("facebook") == true
                                if (adDataConfig.name.isNotEmpty()) {
                                    Tracking.logEvent("loaded_${adDataConfig.name}")
                                    if (isFB) {
                                        Tracking.logEvent("loaded_fb_${adDataConfig.name}")
                                    }
                                }
                                ad.onPaidEventListener = OnPaidEventListener { adValue: AdValue ->
                                    if (adDataConfig.name.isNotEmpty()) {
                                        Tracking.logEvent("impression_${adDataConfig.name}")
                                        if (isFB) {
                                            Tracking.logEvent("impression_fb_${adDataConfig.name}")
                                        }
                                    }
                                    if (adValue.valueMicros != 0L) {
                                        Timber.tag(TAG)
                                            .d("OnPaidEvent app-open:${adValue.valueMicros / 1000000} ${adValue.currencyCode}")
                                    }

                                    adValueCurrency = adValue.currencyCode
                                    adValueValue = (adValue.valueMicros / 1_000_000.0)
                                    adImpressionTime = System.currentTimeMillis()

                                    val currentScreen = AppScreenState.previousScreen
                                    val impressionResponseInfo = ad.responseInfo
                                    val paidScreen = AppScreenState.previousScreen
                                    val placementValue = staticPlacement
                                        .ifEmpty { adPlacement }
                                        .ifEmpty { paidScreen }

                                    CoroutineScope(Dispatchers.IO).launch {
                                        trackingIaaDataBucketEvent(
                                            eventName = "iaa_impression",
                                            adRequestId = adRequestId,
                                            adMediation = impressionResponseInfo?.responseExtras?.getString("mediation_group_name"),
                                            adFormat = "app_open",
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

                                val currentScreen = AppScreenState.previousScreen
                                val loadedTimeMs = if (requestStartTime > 0) {
                                    System.currentTimeMillis() - requestStartTime
                                } else {
                                    null
                                }
                                requestStartTime = 0L

                                val loadedResponseInfo = ad.responseInfo
                                val adSource = ad.responseInfo?.loadedAdapterResponseInfo?.adSourceName ?: ad.responseInfo?.mediationAdapterClassName

                                CoroutineScope(Dispatchers.IO).launch {
                                    trackingIaaDataBucketEvent(
                                        eventName = "iaa_loaded",
                                        adRequestId = adRequestId,
                                        adMediation = loadedResponseInfo?.responseExtras?.getString("mediation_group_name"),
                                        adMediationAbTestName = loadedResponseInfo?.responseExtras?.getString("mediation_ab_test_name"),
                                        adMediationAbTestVariant = loadedResponseInfo?.responseExtras?.getString("mediation_ab_test_variant"),
                                        adFormat = "app_open",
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

                                continuation.resume(
                                    AppOpenAdCustom(
                                        ad = ad,
                                        name = adDataConfig.name,
                                        isMeta = isFB
                                    )
                                )
                            }

                            override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                                super.onAdFailedToLoad(loadAdError)
                                Timber.tag(TAG)
                                    .e("onAdFailedToLoad: ${adDataConfig.id} ${loadAdError.message}")

                                val currentScreen = AppScreenState.previousScreen
                                val failLoadTimeMs = if (requestStartTime > 0) {
                                    System.currentTimeMillis() - requestStartTime
                                } else {
                                    null
                                }
                                requestStartTime = 0L

                                val errorResponseInfo = loadAdError.responseInfo
                                val adSource = loadAdError.responseInfo?.loadedAdapterResponseInfo?.adSourceName ?: loadAdError.responseInfo?.mediationAdapterClassName

                                CoroutineScope(Dispatchers.IO).launch {
                                    trackingIaaDataBucketEvent(
                                        eventName = "iaa_fail_load",
                                        adRequestId = adRequestId,
                                        adMediation = errorResponseInfo?.responseExtras?.getString("mediation_group_name"),
                                        adFormat = "app_open",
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
