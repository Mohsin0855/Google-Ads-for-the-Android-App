package com.example.photoeditor.core.ads.ads.adunit.reward

import android.app.Activity
import android.content.Context
import androidx.core.os.bundleOf
import com.example.photoeditor.core.ads.R
import com.example.photoeditor.core.ads.ads.adunit.AdDataConfig
import com.example.photoeditor.core.ads.ads.adunit.AdUnit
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
import com.google.android.gms.ads.rewarded.RewardItem
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.gms.ads.rewardedinterstitial.RewardedInterstitialAd
import com.google.android.gms.ads.rewardedinterstitial.RewardedInterstitialAdLoadCallback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import java.util.UUID
import kotlin.coroutines.resume

class RewardAdUnit(
    vararg adIDs: Pair<String, String>, // name - ad unit
    private val timeout: Long = 20000,
    private val defaultEnable: Boolean = true,
    staticPlacement: String = "",
    private val rewardType: RewardType = RewardType.Video,
    var onImpression: () -> Unit = {},
    var onClicked: () -> Unit = {},
) : AdUnit<RewardAd>(listAdData = adIDs.filter { it.first.isNotEmpty() && it.second.isNotEmpty() }
    .map {
        AdDataConfig(
            defaultId = it.second.decodeAdUnit,
            name = it.first.decodeAdUnit,
            defaultEnable = defaultEnable
        )
    },
    staticPlacement = staticPlacement
) {

    var adsEarned = false

    private var requestStartTime: Long = 0L
    private var adValueCurrency: String? = null
    private var adValueValue: Double? = null

    fun canShowAd() =
        enabled && adsManager.canShowAnyAd() && !adsManager.isShowingAds && status == AdsStatus.SUCCESS

    fun show(
        activity: Activity,
        condition: Boolean = true,
        onUserEarnedReward: (RewardItem) -> Unit = {},
        onNextAction: () -> Unit = {},
        onAdFailedToShow: (adError: AdLoadError?) -> Unit = {},
        onRewardShownShow: () -> Unit = {},
        onAdClosed: () -> Unit = {},
    ) {
        if (!condition || !canShowAd()) {
            Timber.tag(TAG).e(
                "show: error $enabled/${adsManager.canShowAnyAd()}/$condition/${adsManager.isShowingAds}"
            )
            onNextAction()
            return
        }

        when (status) {
            AdsStatus.NONE, AdsStatus.LOADING, AdsStatus.FAIL, AdsStatus.IMPRESSED -> {
                Timber.tag(TAG).e("show: error status -> $status")
                onNextAction()
            }

            AdsStatus.SUCCESS -> {
                val fullScreenContentCallback = object : FullScreenContentCallback() {
                    override fun onAdClicked() {
                        super.onAdClicked()
                        if (adData?.name?.isNotEmpty() == true) {
                            Tracking.logEvent("clicked_${adData?.name}")
                        }
                        activity.toast(R.string.ads_click_reminder)
                        onClicked()

                        val currentScreen = AppScreenState.previousScreen
                        val adUnit = listAdData.firstOrNull {
                            it.id == (adData?.rewardedAd?.adUnitId
                                ?: adData?.rewardedInterstitialAd?.adUnitId)
                        }

                        val adResponseInfo = when (rewardType) {
                            RewardType.Video -> adData?.rewardedAd?.responseInfo
                            RewardType.Interstitial -> adData?.rewardedInterstitialAd?.responseInfo
                        }

                        adClickTime = System.currentTimeMillis()
                        val clickInterval = if (adImpressionTime > 0) adClickTime - adImpressionTime else 0L
                        CoroutineScope(Dispatchers.IO).launch {
                            trackingIaaDataBucketEvent(
                                eventName = "iaa_click",
                                adRequestId = adRequestId,
                                adFormat = "rewarded",
                                adUnitId = adUnit?.id,
                                adUnitName = adData?.name,
                                adMediation = adResponseInfo?.responseExtras?.getString("mediation_group_name"),
                                adMediationAbTestName = adResponseInfo?.responseExtras?.getString("mediation_ab_test_name"),
                                adMediationAbTestVariant = adResponseInfo?.responseExtras?.getString("mediation_ab_test_variant"),
                                adSource = adResponseInfo?.loadedAdapterResponseInfo?.adSourceName,
                                adSourceId = adResponseInfo?.loadedAdapterResponseInfo?.adSourceId,
                                adSourceInstance = adResponseInfo?.loadedAdapterResponseInfo?.adSourceInstanceName,
                                adSourceInstanceId = adResponseInfo?.loadedAdapterResponseInfo?.adSourceInstanceId,
                                adPlacement = staticPlacement.ifEmpty { adPlacement.ifEmpty { currentScreen } },
                                screenName = currentScreen,
                                mediaFormat = "video",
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
                        val adUnit = listAdData.firstOrNull {
                            it.id == (adData?.rewardedAd?.adUnitId
                                ?: adData?.rewardedInterstitialAd?.adUnitId)
                        }
                        val durationMs = if (adImpressionTime > 0) {
                            System.currentTimeMillis() - adImpressionTime
                        } else {
                            null
                        }

                        val responseInfo = when (rewardType) {
                            RewardType.Video -> adData?.rewardedAd?.responseInfo
                            RewardType.Interstitial -> adData?.rewardedInterstitialAd?.responseInfo
                        }

                        CoroutineScope(Dispatchers.IO).launch {
                            trackingIaaDataBucketEvent(
                                eventName = "iaa_complete",
                                adRequestId = adRequestId,
                                adFormat = "rewarded",
                                adUnitId = adUnit?.id,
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
                                endType = if (adsEarned) "completed" else "skipped"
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
                        val adUnit = listAdData.firstOrNull {
                            it.id == (adData?.rewardedAd?.adUnitId
                                ?: adData?.rewardedInterstitialAd?.adUnitId)
                        }

                        val responseInfo = when (rewardType) {
                            RewardType.Video -> adData?.rewardedAd?.responseInfo
                            RewardType.Interstitial -> adData?.rewardedInterstitialAd?.responseInfo
                        }

                        CoroutineScope(Dispatchers.IO).launch {
                            trackingIaaDataBucketEvent(
                                eventName = "iaa_fail_show",
                                adRequestId = adRequestId,
                                adFormat = "rewarded",
                                adUnitId = adUnit?.id,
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
                        adImpressionTime = System.currentTimeMillis()
                        onImpression()
                        _statusFlow.value = AdsStatus.IMPRESSED
                    }

                    override fun onAdShowedFullScreenContent() {
                        super.onAdShowedFullScreenContent()
                        adsManager.hideLoading()
                        onRewardShownShow()
                    }
                }

                when (rewardType) {
                    RewardType.Video -> {
                        val admobReward = adData?.rewardedAd
                        if (admobReward == null) onAdFailedToShow(
                            AdLoadError(
                                0,
                                "Reward ad is null"
                            )
                        )
                        else {
                            adsManager.isShowingAds = true
                            admobReward.fullScreenContentCallback = fullScreenContentCallback
                            admobReward.show(activity) {
                                adsEarned = true
                                Timber.tag(TAG).d("onUserEarnedReward: ${admobReward.adUnitId}")
                                onUserEarnedReward(it)
                            }
                        }
                    }

                    RewardType.Interstitial -> {
                        val admobReward = adData?.rewardedInterstitialAd
                        if (admobReward == null) onAdFailedToShow(
                            AdLoadError(
                                0,
                                "Reward ad is null"
                            )
                        )
                        else {
                            adsManager.isShowingAds = true
                            admobReward.fullScreenContentCallback = fullScreenContentCallback
                            admobReward.show(activity) {
                                adsEarned = true
                                Timber.tag(TAG).d("onUserEarnedReward: ${admobReward.adUnitId}")
                                onUserEarnedReward(it)
                            }
                        }
                    }
                }
            }
        }
    }

    fun loadAd(context: Context) {
        if (!enabled || !adsManager.canShowAnyAd()) {
            Timber.tag(TAG).d("loadAd: fail disable/internet/consent/billing")
            _statusFlow.value = AdsStatus.FAIL
            return
        }

        if (shouldLoadAd()) {
            adsEarned = false
            adRequestId = UUID.randomUUID().toString()
            _statusFlow.value = AdsStatus.LOADING
            CoroutineScope(Dispatchers.IO).launch {
                withContext(Dispatchers.Main) {
                    val result = withTimeoutOrNull(timeout) {
                        var rewardAd: RewardAd? = null
                        for (adConfig in listAdData) {
                            requestStartTime = System.currentTimeMillis()
                            rewardAd = fetchAd(context = context, adDataConfig = adConfig)
                            if (rewardAd != null) break
                        }
                        rewardAd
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
    ): RewardAd? {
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
                            adFormat = "rewarded",
                            adUnitId = adDataConfig.id,
                            adUnitName = adDataConfig.name,
                            screenName = requestScreen
                        )
                    }

                    val adRequest = AdRequest.Builder().build()
                    when (rewardType) {
                        RewardType.Video -> {
                            val start = System.currentTimeMillis()
                            RewardedAd.load(
                                context,
                                adDataConfig.id,
                                adRequest,
                                object : RewardedAdLoadCallback() {
                                    override fun onAdFailedToLoad(adError: LoadAdError) {
                                        super.onAdFailedToLoad(adError)
                                        Timber.tag(TAG)
                                            .e("onAdFailedToLoad: ${displayText(adDataConfig)} ${adError.message}")

                                        val currentScreen = AppScreenState.previousScreen
                                        val failLoadTimeMs = if (requestStartTime > 0) {
                                            System.currentTimeMillis() - requestStartTime
                                        } else {
                                            null
                                        }
                                        requestStartTime = 0L
                                        val adSource = adError.responseInfo?.loadedAdapterResponseInfo?.adSourceName ?: adError.responseInfo?.mediationAdapterClassName
                                        val errorResponseInfo = adError.responseInfo

                                        CoroutineScope(Dispatchers.IO).launch {
                                            trackingIaaDataBucketEvent(
                                                eventName = "iaa_fail_load",
                                                adRequestId = adRequestId,
                                                adMediation = errorResponseInfo?.responseExtras?.getString("mediation_group_name"),
                                                adFormat = "rewarded",
                                                adUnitId = adDataConfig.id,
                                                adUnitName = adDataConfig.name,
                                                adSource = adSource,
                                                errorCode = adError.code.toString(),
                                                errorMessage = adError.message,
                                                loadedTime = failLoadTimeMs.toString(),
                                                screenName = currentScreen
                                            )
                                        }

                                        continuation.resume(null)
                                    }

                                    override fun onAdLoaded(ad: RewardedAd) {
                                        super.onAdLoaded(ad)
                                        val mediation =
                                            ad.responseInfo.mediationAdapterClassName?.split(".")
                                                ?.lastOrNull()
                                        Timber.tag(TAG)
                                            .d("onAdLoaded: ${displayText(adDataConfig)} - $mediation")

                                        val rewardAd = RewardAd(
                                            rewardedAd = ad,
                                            name = adDataConfig.name
                                        )
                                        if (adDataConfig.name.isNotEmpty()) {
                                            Tracking.logEvent("loaded_${adDataConfig.name}")
                                        }

                                        val currentScreen = AppScreenState.previousScreen
                                        val loadedTimeMs = if (requestStartTime > 0) {
                                            System.currentTimeMillis() - requestStartTime
                                        } else {
                                            null
                                        }
                                        requestStartTime = 0L

                                        val loadedResponseInfo = ad.responseInfo
                                        val adSource = loadedResponseInfo.loadedAdapterResponseInfo?.adSourceName ?: loadedResponseInfo.mediationAdapterClassName

                                        CoroutineScope(Dispatchers.IO).launch {
                                            trackingIaaDataBucketEvent(
                                                eventName = "iaa_loaded",
                                                adRequestId = adRequestId,
                                                adMediation = loadedResponseInfo.responseExtras?.getString("mediation_group_name"),
                                                adMediationAbTestName = loadedResponseInfo.responseExtras?.getString("mediation_ab_test_name"),
                                                adMediationAbTestVariant = loadedResponseInfo.responseExtras?.getString("mediation_ab_test_variant"),
                                                adFormat = "rewarded",
                                                adUnitId = adDataConfig.id,
                                                adUnitName = adDataConfig.name,
                                                adSource = adSource,
                                                adSourceId = loadedResponseInfo.loadedAdapterResponseInfo?.adSourceId,
                                                adSourceInstance = loadedResponseInfo.loadedAdapterResponseInfo?.adSourceInstanceName,
                                                adSourceInstanceId = loadedResponseInfo.loadedAdapterResponseInfo?.adSourceInstanceId,
                                                mediaFormat = "video",
                                                loadedTime = loadedTimeMs.toString(),
                                                screenName = currentScreen
                                            )
                                        }

                                        ad.onPaidEventListener =
                                            OnPaidEventListener { adValue: AdValue ->
                                                if (adDataConfig.name.isNotEmpty()) {
                                                    Tracking.logEvent("impression_${adDataConfig.name}")
                                                }
                                                if (adValue.valueMicros != 0L) {
                                                    Timber.tag(TAG).d(
                                                        TAG,
                                                        "OnPaidEvent interstitial:${adValue.valueMicros / 1000000} ${adValue.currencyCode}"
                                                    )
                                                }

                                                adValueCurrency = adValue.currencyCode
                                                adValueValue = (adValue.valueMicros / 1_000_000.0)

                                                val paidScreen = AppScreenState.previousScreen
                                                val placementValue = staticPlacement
                                                    .ifEmpty { adPlacement }
                                                    .ifEmpty { paidScreen }
                                                val impressionResponseInfo = ad.responseInfo

                                                CoroutineScope(Dispatchers.IO).launch {
                                                    trackingIaaDataBucketEvent(
                                                        eventName = "iaa_impression",
                                                        adRequestId = adRequestId,
                                                        adMediation = impressionResponseInfo.responseExtras?.getString("mediation_group_name"),
                                                        adFormat = "rewarded",
                                                        adUnitId = adDataConfig.id,
                                                        adUnitName = adDataConfig.name,
                                                        adSource = impressionResponseInfo.loadedAdapterResponseInfo?.adSourceName,
                                                        adSourceId = impressionResponseInfo.loadedAdapterResponseInfo?.adSourceId,
                                                        adSourceInstance = impressionResponseInfo.loadedAdapterResponseInfo?.adSourceInstanceName,
                                                        adSourceInstanceId = impressionResponseInfo.loadedAdapterResponseInfo?.adSourceInstanceId,
                                                        mediaFormat = "video",
                                                        adPlacement = placementValue,
                                                        screenName = paidScreen,
                                                        isShow = true,
                                                        currency = adValue.currencyCode,
                                                        value = adValueValue
                                                    )
                                                }
                                            }
                                        Tracking.logEvent(
                                            "time_${adDataConfig.name}", bundleOf(
                                                "time" to (System.currentTimeMillis() - start)
                                            )
                                        )
                                        continuation.resume(rewardAd)
                                    }
                                })
                        }

                        RewardType.Interstitial -> {
                            val start = System.currentTimeMillis()
                            RewardedInterstitialAd.load(
                                context,
                                adDataConfig.id,
                                adRequest,
                                object : RewardedInterstitialAdLoadCallback() {
                                    override fun onAdFailedToLoad(adError: LoadAdError) {
                                        super.onAdFailedToLoad(adError)
                                        Timber.tag(TAG)
                                            .e("onAdFailedToLoad: ${displayText(adDataConfig)} ${adError.message}")

                                        val currentScreen = AppScreenState.previousScreen
                                        val failLoadTimeMs = if (requestStartTime > 0) {
                                            System.currentTimeMillis() - requestStartTime
                                        } else {
                                            null
                                        }
                                        requestStartTime = 0L
                                        val adSource = adError.responseInfo?.loadedAdapterResponseInfo?.adSourceName ?: adError.responseInfo?.mediationAdapterClassName
                                        val errorResponseInfo = adError.responseInfo

                                        CoroutineScope(Dispatchers.IO).launch {
                                            trackingIaaDataBucketEvent(
                                                eventName = "iaa_fail_load",
                                                adRequestId = adRequestId,
                                                adMediation = errorResponseInfo?.responseExtras?.getString("mediation_group_name"),
                                                adFormat = "rewarded",
                                                adUnitId = adDataConfig.id,
                                                adUnitName = adDataConfig.name,
                                                adSource = adSource,
                                                errorCode = adError.code.toString(),
                                                errorMessage = adError.message,
                                                loadedTime = failLoadTimeMs.toString(),
                                                screenName = currentScreen
                                            )
                                        }

                                        continuation.resume(null)
                                    }

                                    override fun onAdLoaded(ad: RewardedInterstitialAd) {
                                        super.onAdLoaded(ad)
                                        val mediation = ad.responseInfo?.mediationAdapterClassName?.split(".")?.lastOrNull()
                                        Timber.tag(TAG)
                                            .d("onAdLoaded: ${displayText(adDataConfig)}")

                                        if (adDataConfig.name.isNotEmpty()) {
                                            Tracking.logEvent("loaded_${adDataConfig.name}")
                                        }

                                        val rewardAd = RewardAd(
                                            rewardedInterstitialAd = ad,
                                            name = adDataConfig.name
                                        )

                                        val currentScreen = AppScreenState.previousScreen
                                        val loadedTimeMs = if (requestStartTime > 0) {
                                            System.currentTimeMillis() - requestStartTime
                                        } else {
                                            null
                                        }
                                        requestStartTime = 0L

                                        val loadedResponseInfo = ad.responseInfo
                                        val adSource = loadedResponseInfo.loadedAdapterResponseInfo?.adSourceName ?: loadedResponseInfo.mediationAdapterClassName

                                        CoroutineScope(Dispatchers.IO).launch {
                                            trackingIaaDataBucketEvent(
                                                eventName = "iaa_loaded",
                                                adRequestId = adRequestId,
                                                adMediation = loadedResponseInfo.responseExtras?.getString("mediation_group_name"),
                                                adMediationAbTestName = loadedResponseInfo.responseExtras?.getString("mediation_ab_test_name"),
                                                adMediationAbTestVariant = loadedResponseInfo.responseExtras?.getString("mediation_ab_test_variant"),
                                                adFormat = "rewarded",
                                                adUnitId = adDataConfig.id,
                                                adUnitName = adDataConfig.name,
                                                adSource = adSource,
                                                adSourceId = loadedResponseInfo.loadedAdapterResponseInfo?.adSourceId,
                                                adSourceInstance = loadedResponseInfo.loadedAdapterResponseInfo?.adSourceInstanceName,
                                                adSourceInstanceId = loadedResponseInfo.loadedAdapterResponseInfo?.adSourceInstanceId,
                                                mediaFormat = "video",
                                                loadedTime = loadedTimeMs.toString(),
                                                screenName = currentScreen
                                            )
                                        }

                                        ad.onPaidEventListener =
                                            OnPaidEventListener { adValue: AdValue ->
                                                if (adDataConfig.name.isNotEmpty()) {
                                                    Tracking.logEvent("impression_${adDataConfig.name}")
                                                }
                                                if (adValue.valueMicros != 0L) {
                                                    Timber.tag(TAG).d(
                                                        TAG,
                                                        "OnPaidEvent interstitial:${adValue.valueMicros / 1000000} ${adValue.currencyCode}"
                                                    )
                                                }

                                                adValueCurrency = adValue.currencyCode
                                                adValueValue = (adValue.valueMicros / 1_000_000.0)

                                                val paidScreen = AppScreenState.previousScreen
                                                val placementValue = staticPlacement
                                                    .ifEmpty { adPlacement }
                                                    .ifEmpty { paidScreen }
                                                val impressionResponseInfo = ad.responseInfo

                                                CoroutineScope(Dispatchers.IO).launch {
                                                    trackingIaaDataBucketEvent(
                                                        eventName = "iaa_impression",
                                                        adRequestId = adRequestId,
                                                        adMediation = impressionResponseInfo.responseExtras?.getString("mediation_group_name"),
                                                        adFormat = "rewarded",
                                                        adUnitId = adDataConfig.id,
                                                        adUnitName = adDataConfig.name,
                                                        adSource = impressionResponseInfo.loadedAdapterResponseInfo?.adSourceName,
                                                        adSourceId = impressionResponseInfo.loadedAdapterResponseInfo?.adSourceId,
                                                        adSourceInstance = impressionResponseInfo.loadedAdapterResponseInfo?.adSourceInstanceName,
                                                        adSourceInstanceId = impressionResponseInfo.loadedAdapterResponseInfo?.adSourceInstanceId,
                                                        mediaFormat = "video",
                                                        adPlacement = placementValue,
                                                        screenName = paidScreen,
                                                        isShow = true,
                                                        currency = adValue.currencyCode,
                                                        value = adValueValue
                                                    )
                                                }
                                            }
                                        Tracking.logEvent(
                                            "time_${adDataConfig.name}", bundleOf(
                                                "time" to (System.currentTimeMillis() - start)
                                            )
                                        )
                                        continuation.resume(rewardAd)
                                    }
                                })
                        }
                    }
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
