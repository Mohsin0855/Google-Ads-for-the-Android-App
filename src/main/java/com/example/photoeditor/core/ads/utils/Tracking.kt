package com.example.photoeditor.core.ads.utils

import android.os.Bundle
import com.google.firebase.Firebase
import com.google.firebase.analytics.analytics
import timber.log.Timber

object Tracking {
    private val TAG: String
        get() = this::class.java.simpleName

    var currentSessionNumber: Int = 1

    fun logEvent(name: String, bundle: Bundle? = null) {
        tryWithoutCatch {
            val enrichedBundle = (bundle ?: Bundle()).apply {
                putInt("session_number", currentSessionNumber)
            }
            Firebase.analytics.logEvent(name, enrichedBundle)
            Timber.tag(TAG).d("logEvent: $name - $enrichedBundle")
        }
    }

    fun logEventTracking(eventName: String, bundle: Bundle? = null) {
        Firebase.analytics.logEvent(eventName, bundle)
        Timber.tag(TAG).d("logEventTracking: $eventName - $bundle")
    }

    fun logEventAdsImpression(bundle: Bundle?) {
        tryWithoutCatch {
            Firebase.analytics.logEvent("in_app_ad_impression", bundle)
            Timber.tag(TAG).d("in_app_ad_impression: bundle $bundle")
        }
    }

    fun logEventPurchase(bundle: Bundle?) {
        tryWithoutCatch {
            Firebase.analytics.logEvent("inapp_purchase_custom", bundle)
            Timber.tag(TAG).d("inapp_purchase_custom: bundle $bundle")
        }
    }

}