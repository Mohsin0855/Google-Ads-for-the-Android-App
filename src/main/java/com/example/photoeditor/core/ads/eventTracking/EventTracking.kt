package com.example.photoeditor.core.ads.eventTracking

import com.example.photoeditor.core.ads.common.Commons
import com.example.photoeditor.core.ads.eventTracking.utils.bundleOfNotNull
import com.example.photoeditor.core.ads.common.AppScreenState
import com.example.photoeditor.core.ads.utils.Tracking.logEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

fun trackingScreenShowBucketEvent(
    screenName: String? = null,
    buttonName: String? = null,
    prevScreenName: String? = null,
) {
    val bundle = bundleOfNotNull(
        "screen_name" to screenName,
        "button_name" to buttonName,
        "prev_screen_name" to prevScreenName,
    )

    logEvent("screen_show", bundle)

    screenName?.let { AppScreenState.previousScreen = it }
}

fun trackingScreenExitBucketEvent(
    prevScreenName: String? = null,
    durationPrevScreen: Long? = null,
) {
    val bundle = bundleOfNotNull(
        "prev_screen_name" to prevScreenName,
        "duration_prev_screen_n" to durationPrevScreen,
    )

    logEvent("screen_exit", bundle)
}

fun trackingOverlayShowDataBucketEvent(
    overlayName: String? = null,
    buttonName: String? = null,
    screenName: String? = null,
) {
    val bundle = bundleOfNotNull(
        "overlay_name" to overlayName,
        "button_name" to buttonName,
        "screen_name" to screenName,
    )

    logEvent("overlay_show", bundle)
}

fun trackingOverlayExitDataBucketEvent(
    overlayName: String? = null,
    durationOverlay: Long? = null,
) {
    CoroutineScope(Dispatchers.IO).launch {
        val bundle = bundleOfNotNull(
            "overlay_name" to overlayName,
            "duration_overlay_n" to durationOverlay,
        )

        logEvent("overlay_exit", bundle)
    }
}

fun trackingButtonClickDataBucketEvent(
    buttonName: String? = null,
    overlayName: String? = null,
    screenName: String? = null,
    isPaywall: String? = "false",
) {
    val bundle = bundleOfNotNull(
        "button_name" to buttonName,
        "overlay_name" to overlayName,
        "screen_name" to screenName,
        "is_paywall" to isPaywall,
    )

    logEvent("button_click", bundle)
    AppScreenState.lastClickEventName = buttonName
}

fun trackingIapDataBucketEvent(
    context: android.content.Context,
    eventName: String,
    appVersion: String? = null,
    iapPlacement: String? = null,
    paywall: String = "default",
    paywallVersion: String = "1",
    triggerType: String? = null,
    packName: String? = null,
    price: String? = null,
    currency: String? = null,
    packDuration: Int? = null,
    isTrial: Int? = null,
    trialDuration: Int? = null
) {
    val firebaseAnalytics = com.google.firebase.analytics.FirebaseAnalytics.getInstance(context)
    val installTime = with(Commons) {
        context.getPreference("installTimestamp") as? Long ?: System.currentTimeMillis()
    }
    val installDay = java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.getDefault()).format(java.util.Date(installTime))
    val eventDate = java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.getDefault()).format(java.util.Date())
    val retentionDay = ((System.currentTimeMillis() - installTime) / (1000 * 60 * 60 * 24)).toString()

    val onSuccessOrFailure = { pseudoId: String? ->
        val bundle = bundleOfNotNull(
            "app_name" to "Editora",
            "platform" to "Android",
            "app_version" to appVersion,
            "install_day" to installDay,
            "event_date" to eventDate,
            "retention_day" to retentionDay,
            "iap_placement" to iapPlacement,
            "paywall" to paywall,
            "paywall_version" to paywallVersion,
            "trigger_type" to triggerType,
            "pack_name" to packName,
            "price" to price,
            "currency" to currency,
            "pack_duration" to packDuration,
            "is_trial" to isTrial,
            "trial_duration" to trialDuration
        )
        pseudoId?.let { bundle.putString("user_pseudo_id", it) }
        logEvent(eventName, bundle)
    }

    firebaseAnalytics.appInstanceId
        .addOnSuccessListener { pseudoId -> onSuccessOrFailure(pseudoId) }
        .addOnFailureListener { onSuccessOrFailure(null) }
}

fun trackingIaaDataBucketEvent(
    eventName: String,
    adRequestId: String? = null,
    adFormat: String? = null,
    adNetwork: String? = null,
    adUnitName: String? = null,
    adUnitId: String? = null,
    adMediation: String? = null,
    adMediationAbTestName: String? = null,
    adMediationAbTestVariant: String? = null,
    adPlacement: String? = null,
    adSource: String? = null,
    adSourceId: String? = null,
    adSourceInstance: String? = null,
    adSourceInstanceId: String? = null,
    adSize: String? = null,
    screenName: String? = null,
    mediaFormat: String? = null,
    loadedTime: String? = null,
    seeToClickTime: String? = null,
    isShow: Boolean? = null,
    value: Double? = null,
    currency: String? = null,
    endType: String? = null,
    durationAds: String? = null,
    clickInterval: Long? = null,
    errorCode: String? = null,
    errorMessage: String? = null,
    adPlatform: String? = "admob",
) {
    val bundle = bundleOfNotNull(
        "ad_request_id" to adRequestId,
        "ad_format" to adFormat,
        "ad_network" to adNetwork,
        "ad_unit_name" to adUnitName,
        "ad_unit_id" to adUnitId,
        "ad_mediation" to adMediation,
        "ad_mediation_ab_test_name" to adMediationAbTestName,
        "ad_mediation_ab_test_variant" to adMediationAbTestVariant,
        "ad_placement" to adPlacement,
        "ad_source" to adSource,
        "ad_source_id" to adSourceId,
        "ad_source_instance" to adSourceInstance,
        "ad_source_instance_id" to adSourceInstanceId,
        "ad_size" to adSize,
        "screen_name" to screenName,
        "media_format" to mediaFormat,
        "loaded_time" to loadedTime,
        "see_to_click_time" to seeToClickTime,
        "is_show" to isShow,
        "value" to value,
        "currency" to currency,
        "end_type" to endType,
        "duration_ads" to durationAds,
        "click_interval" to clickInterval,
        "error_code" to errorCode,
        "error_message" to errorMessage,
        "ad_platform" to adPlatform,
    )

    logEvent(eventName, bundle)
}

fun trackingRateAppEvent(
    rateValue: Int
) {
    CoroutineScope(Dispatchers.IO).launch {
        val bundle = bundleOfNotNull(
            "rate_value" to rateValue
        )
        logEvent("rate_app", bundle)
    }
}