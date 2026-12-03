package com.example.photoeditor.core.ads.ads.adunit.appopen.listener

import com.example.photoeditor.core.ads.ads.adunit.common.AdLoadError


interface AppOpenShowListener {

    fun onAdShowSuccess() {

    }

    fun onAdFailedToShow(adError: AdLoadError?) {

    }

    fun onAdClosed() {

    }

    fun onAdClicked() {

    }

    fun onAdImpression() {

    }
}