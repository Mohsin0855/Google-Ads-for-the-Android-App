package com.example.photoeditor.core.ads.ads

import android.app.Activity
import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.photoeditor.core.ads.ads.adunit.BaseAds
import com.example.photoeditor.core.ads.ads.adunit.interstitial.InterstitialAdUnit
import com.example.photoeditor.core.ads.ads.adunit.natiive.NativeAdUnit
import com.example.photoeditor.core.ads.ads.adunit.reward.RewardAdUnit
import com.example.photoeditor.core.ads.preference.SharedPrefs
import com.example.photoeditor.core.ads.billing.BillingManager
import com.example.photoeditor.core.ads.utils.AppUtils
import com.example.photoeditor.core.ads.utils.tryWithoutCatch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import timber.log.Timber
import kotlin.math.max

abstract class AdsManager(
    protected val application: Application,
    val prefs: SharedPrefs,
    protected val billingManager: BillingManager,
) : BaseAds(application, prefs) {

    fun isSubscribed(): Boolean {
        return billingManager.isPurchased
    }

    val requestingNotificationPermission = MutableStateFlow(false)

    fun disableAdResumeOnTime() {
        disableAdResumeOneTime = true
    }

    var lastShowInterstitial by mutableLongStateOf(0L)
    var bottomBarClickCount: Int = 0
    var interResultShownForCurrentResult: Boolean = false
    private var isFirstInterInApp: Boolean = true

    private fun canShowInterstitialAdInApp(): Boolean {
        if (isSubscribed()) {
            Timber.tag(TAG).d("User is subscribed - cannot show ads")
            return false
        }

        val clicksSinceLastAd = bottomBarClickCount
        val timeSinceLastAd = System.currentTimeMillis() - lastShowInterstitial
        val requiredInterval = prefs.intervalSkipInter
        val requiredClicks = if (isFirstInterInApp) 1L else prefs.screenSkipInter

        val clickConditionMet = clicksSinceLastAd >= requiredClicks
        val timeConditionMet = isFirstInterInApp || timeSinceLastAd >= requiredInterval

        Timber.tag(TAG).d("Interstitial eligibility check:")
        Timber.tag(TAG)
            .d("  Bottom bar clicks since last ad: $clicksSinceLastAd / $requiredClicks")
        Timber.tag(TAG)
            .d("  Time since last ad: ${timeSinceLastAd}ms / ${requiredInterval}ms")
        Timber.tag(TAG).d("  Can show: ${clickConditionMet && timeConditionMet}")

        return clickConditionMet && timeConditionMet
    }

    fun canShowAnyAd(): Boolean {
        return !isSubscribed() && consentSuccess && AppUtils.isNetworkConnected(application)
    }


    fun loadInterInApp() {
        if (!canShowAnyAd()) {
            Timber.tag(TAG).d("Cannot show any ads - skipping loadInterInApp")
            return
        }
        val inter = interInApp ?: return
        if (isFirstInterInApp || canShowInterstitialAdInApp() || prefs.intervalSkipInter <= 0L) {
            Timber.tag(TAG).d("loadInterInApp: load immediately")
            inter.loadAd(application)
        } else {
            val timeDelay = max(
                (prefs.intervalSkipInter - prefs.timeLoadBeforeInternal) - (System.currentTimeMillis() - lastShowInterstitial),
                0L
            )
            if (timeDelay <= 0L) {
                Timber.tag(TAG).d("loadInterInApp: timeDelay=0, load immediately")
                inter.loadAd(application)
            } else {
                CoroutineScope(Dispatchers.Main).launch {
                    delay(timeMillis = timeDelay)
                    Timber.tag(TAG).d("loadInterInApp: delayed load after ${timeDelay}ms")
                    inter.loadAd(application)
                }
            }
        }
    }

    fun countFeatureClickWithoutAd() {
        if (!canShowAnyAd()) return
        bottomBarClickCount++
        Timber.tag(TAG).d("countFeatureClickWithoutAd: bottomBarClickCount=$bottomBarClickCount")
        if (canShowInterstitialAdInApp() && interInApp?.canShowAd() != true && reloadInterInApp) {
            interInApp?.resetIfFailOrImpressed()
            loadInterInApp()
        }
    }

    fun showInterAdInApp(
        activity: Activity?,
        placementAds: String,
        onNextAction: () -> Unit
    ) {
        Timber.tag(TAG).d("showInterAdInApp: placement=$placementAds, activity=$activity")
        if (activity == null) {
            Timber.tag(TAG).d("Activity is null - proceeding without ad")
            onNextAction()
            return
        }
        if (!canShowAnyAd()) {
            Timber.tag(TAG).d("User subscribed - proceeding without ad")
            onNextAction()
            return
        }

        val enableAdsAtPlacement = prefs.getBoolean(placementAds, true)
        if (!enableAdsAtPlacement) {
            Timber.tag(TAG).d("Skip ads at this placement")
            onNextAction()
            return
        }

        bottomBarClickCount++
        val inter = interInApp
        val isEligible = canShowInterstitialAdInApp()
        val adIsReady = inter?.canShowAd() == true

        Timber.tag(TAG).d("Show interstitial check:")
        Timber.tag(TAG).d("  Is eligible: $isEligible")
        Timber.tag(TAG).d("  Ad is ready: $adIsReady")

        if (isEligible && adIsReady && inter != null) {
            Timber.tag(TAG).d("Showing interstitial ad")
            inter.forceShow(
                activity = activity,
                condition = true,
                onNextAction = {
                    isFirstInterInApp = false
                    bottomBarClickCount = 0
                    lastShowInterstitial = System.currentTimeMillis()
                    Timber.tag(TAG).d("Ad shown - counters reset")
                    if (reloadInterInApp) {
                        inter.resetIfFailOrImpressed()
                        loadInterInApp()
                    }
                    onNextAction()
                }
            )
        } else {
            if (!adIsReady && reloadInterInApp && inter != null) {
                inter.resetIfFailOrImpressed()
                loadInterInApp()
            }
            Timber.tag(TAG).d("Skipping ad - proceeding to next action")
            onNextAction()
        }
    }

    abstract val interSplash: InterstitialAdUnit
    abstract val interSplashReturn: InterstitialAdUnit
    protected open val interInApp: InterstitialAdUnit? = null

    abstract val interPaywall: InterstitialAdUnit

    open val interResult: InterstitialAdUnit? = null

    fun resetInterResultFlow() {
        interResultShownForCurrentResult = false
    }

    fun loadInterResult() {
        if (!canShowAnyAd()) {
            Timber.tag(TAG).d("Cannot show any ads - skipping loadInterResult")
            return
        }
        interResult?.resetIfFailOrImpressed()
        interResult?.loadAd(application)
    }

    fun showInterResult(
        activity: Activity,
        onNextAction: () -> Unit
    ) {
        val inter = interResult
        if (!canShowAnyAd() || inter == null) {
            onNextAction()
            return
        }
        var proceeded = false
        fun proceed() {
            if (proceeded) return
            proceeded = true
            onNextAction()
        }
        inter.show(
            activity = activity,
            condition = true,
            onInterstitialShow = {
                interResultShownForCurrentResult = true
                lastShowInterstitial = System.currentTimeMillis()
            },
            onAdClosed = {
                proceed()
            },
            onAdFailedToShow = {
                proceed()
            },
            onNextAction = {
                proceed()
            }
        )
    }

    abstract val nativeLanguage: NativeAdUnit
    abstract val nativeLanguageAlt: NativeAdUnit
    abstract val nativeUninstall: NativeAdUnit
    abstract val nativeOnboard1: NativeAdUnit
    abstract val nativeFSOB: NativeAdUnit
    abstract val nativeOnboard4: NativeAdUnit
    open val nativeHome: NativeAdUnit? = null

    val clickedShowRewardVideo = MutableStateFlow(false)
    open val rewardUnlockDetail: RewardAdUnit? = null

    fun resetState() {
        Timber.tag(TAG).d("resetState: ")
        tryWithoutCatch {
            isShowingAds = false
            appOpenResume.resetIfFailOrImpressed()
            interSplash.resetIfFailOrImpressed()
            interSplashReturn.resetIfFailOrImpressed()
            nativeLanguage.resetIfFailOrImpressed()

            clickedUninstallNative = false
            clickedNativeFsn = false
            clickedNativeOb1 = false
            clickedNativeOb4 = false
        }
    }

    // state clicked
    var clickedUninstallNative by mutableStateOf(false)
    var clickedNativeOb1 by mutableStateOf(false)
    var clickedNativeOb4 by mutableStateOf(false)
    var clickedNativeFsn by mutableStateOf(false)

    // config
    val reloadOb1: Boolean
        get() = prefs.getBoolean("reload_ob1", true)

    val reloadOb3: Boolean
        get() = prefs.getBoolean("reload_ob3", true)

    val reloadFsn: Boolean
        get() = prefs.getBoolean("reload_fsn", true)

    val reloadInterInApp: Boolean
        get() = prefs.getBoolean("reload_inter_in_app", true)

    val reloadLang: Boolean
        get() = prefs.getBoolean("reload_lang", true)

    val reloadLangAlt: Boolean
        get() = prefs.getBoolean("reload_lang_alt", true)

    val reloadHome: Boolean
        get() = prefs.getBoolean("reload_home", true)
}