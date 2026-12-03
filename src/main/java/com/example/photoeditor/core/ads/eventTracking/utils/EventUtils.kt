package com.example.photoeditor.core.ads.eventTracking.utils

import android.os.Bundle
import androidx.compose.foundation.clickable
import androidx.compose.ui.Modifier
import com.example.photoeditor.core.ads.eventTracking.trackingButtonClickDataBucketEvent
import com.example.photoeditor.core.ads.common.AppScreenState

fun bundleOfNotNull(vararg pairs: Pair<String, Any?>): Bundle {
    return Bundle().apply {
        pairs.forEach { (key, value) ->
            if (value != null) {
                when (value) {
                    is String -> putString(key, value)
                    is Int -> putInt(key, value)
                    is Long -> putLong(key, value)
                    is Boolean -> putBoolean(key, value)
                    is Double -> putDouble(key, value)
                    is Float -> putFloat(key, value)
                    else -> putString(key, value.toString())
                }
            }
        }
    }
}

fun Modifier.clickableWithTracking(
    eventName: String,
    isPaywall: String = "false",
    onClick: () -> Unit
): Modifier = this.then(
    Modifier.clickable {
        trackingButtonClickDataBucketEvent(
            buttonName = eventName,
            screenName = AppScreenState.previousScreen,
            isPaywall = isPaywall
        )
        onClick()
    }
)