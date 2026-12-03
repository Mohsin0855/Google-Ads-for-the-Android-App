package com.example.photoeditor.core.ads.common

import com.example.photoeditor.core.ads.utils.ITag
import timber.log.Timber

object AppScreenState : ITag {

    var screenCreated = 0
    var previousScreen = ""
    var lastScreen = ""
    var seenHome = false

    var lastClickEventName: String? = null

    var durationPrevScreen: Long = 0

    var screenStartTime = 0L

    enum class PaywallOpenType { Popup, Click }
    var paywallOpenType: PaywallOpenType = PaywallOpenType.Popup

    fun trackingScreen(screenName: String, loadAds: Boolean = false) {
        registerScreen(screenName)
    }

    fun registerScreen(screenName: String) {
        if (screenName.isBlank() || screenName == lastScreen) {
            return
        }
        screenCreated++
        lastScreen = screenName
        Timber.tag(TAG).d("register screen $screenCreated")
    }

    fun minusScreen() {
        screenCreated--
        Timber.tag(TAG).d("minus screen $screenCreated")
    }
}