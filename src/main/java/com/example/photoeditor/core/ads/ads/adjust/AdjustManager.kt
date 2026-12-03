package com.example.photoeditor.core.ads.ads.adjust

import android.app.Application
import android.content.Context
//import com.adjust.sdk.Adjust
//import com.adjust.sdk.AdjustAdRevenue
//import com.adjust.sdk.AdjustConfig
//import com.adjust.sdk.LogLevel
import com.example.photoeditor.core.ads.utils.ITag
import com.google.android.gms.ads.AdValue

class AdjustManager(
    private val app: Application
) : ITag {


    init {
//        val environment = if (BuildConfig.DEBUG) AdjustConfig.ENVIRONMENT_SANDBOX
//        else AdjustConfig.ENVIRONMENT_PRODUCTION
//
//        val config = AdjustConfig(app, "7leluwg7rny8", environment)
//
//        // Change the log level.
//        config.setLogLevel(if (BuildConfig.DEBUG) LogLevel.DEBUG else LogLevel.VERBOSE)
//        config.setOnAttributionChangedListener { attribution ->
//            Timber.Forest.tag(TAG).d("Attribution callback called!")
//        }
//
//        // Set event success tracking delegate.
//        config.setOnEventTrackingSucceededListener { eventSuccessResponseData ->
//            Timber.Forest.tag(TAG).d("Event success data: $eventSuccessResponseData")
//        }
//        // Set event failure tracking delegate.
//        config.setOnEventTrackingFailedListener { eventFailureResponseData ->
//            Timber.Forest.tag(TAG).e("Event failure data: $eventFailureResponseData")
//        }
//
//        // Set session success tracking delegate.
//        config.setOnSessionTrackingSucceededListener { sessionSuccessResponseData ->
//            Timber.Forest.tag(TAG).d("Session success data: $sessionSuccessResponseData")
//        }
//
//        // Set session failure tracking delegate.
//        config.setOnSessionTrackingFailedListener { sessionFailureResponseData ->
//            Timber.Forest.tag(TAG).e("Session failure data: $sessionFailureResponseData")
//        }
//        config.enableSendingInBackground()
//        Adjust.initSdk(config)
//        if (config.isValid) {
//            Timber.Forest.tag(TAG).d(": init success ")
//        } else {
//            Timber.Forest.tag(TAG).e("init fail: ")
//        }
    }

    fun logAdRevenue(
        context: Context,
        adValue: AdValue,
        adUnit: String,
        type: String,
        mediation: String?
    ) {
//        Timber.tag(TAG).i("logAdRevenue: $adUnit - $mediation")
//
//        val adRevenue = AdjustAdRevenue("admob_sdk")
//        adRevenue.setRevenue(adValue.valueMicros / 1000000.0, adValue.currencyCode)
//        adRevenue.setAdRevenueNetwork(mediation)
//        Adjust.trackAdRevenue(adRevenue)
//
//        val params = Bundle()
//        params.putString(FirebaseAnalytics.Param.AD_PLATFORM, "Admob")
//        params.putString(FirebaseAnalytics.Param.AD_SOURCE, mediation)
//        params.putString(FirebaseAnalytics.Param.AD_FORMAT, type.lowercase())
//        params.putString(FirebaseAnalytics.Param.AD_UNIT_NAME, adUnit)
//        params.putDouble(FirebaseAnalytics.Param.VALUE, adValue.valueMicros / 1000000.0)
//        params.putString(FirebaseAnalytics.Param.CURRENCY, adValue.currencyCode)
//        Tracking.logEventAdsImpression(params)
//
//        // Tracking for facebook
//        FacebookSdk.setIsDebugEnabled(BuildConfig.DEBUG)
//        if (BuildConfig.DEBUG) FacebookSdk.addLoggingBehavior(LoggingBehavior.APP_EVENTS)
//        val logger = AppEventsLogger.newLogger(context)
//        val facebookParams = Bundle()
//        facebookParams.putString(AppEventsConstants.EVENT_PARAM_CURRENCY, adValue.currencyCode)
//        logger.logEvent(
//            eventName = AppEventsConstants.EVENT_NAME_AD_IMPRESSION,
//            valueToSum = adValue.valueMicros / 1000000.0,
//            parameters = facebookParams
//        )

    }
}