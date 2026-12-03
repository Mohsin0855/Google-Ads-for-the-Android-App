package com.example.photoeditor.core.ads.common.base

import androidx.fragment.app.Fragment
import com.example.photoeditor.core.ads.ads.AdsManager
import com.example.photoeditor.core.ads.preference.SharedPrefs
import com.example.photoeditor.core.ads.billing.BillingManager
import com.example.photoeditor.core.ads.common.AppScreenState
import com.example.photoeditor.core.ads.utils.ITag
import com.google.firebase.Firebase
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.analytics.analytics
import com.google.firebase.analytics.logEvent
import org.koin.android.ext.android.inject

abstract class BaseFragment : Fragment(), ITag {

    protected val adsManager: AdsManager by inject()
    protected val SharedPrefs: SharedPrefs by inject()
    protected val BillingManager: BillingManager by inject()

//    abstract val containInterInApp: Boolean

    override fun onResume() {
        super.onResume()
        // tracking screen time
        Firebase.analytics.logEvent(FirebaseAnalytics.Event.SCREEN_VIEW) {
            param(FirebaseAnalytics.Param.SCREEN_NAME, TAG)
        }
        AppScreenState.registerScreen(TAG)
//        if (containInterInApp) {
//            adsManager.loadInterInApp()
//        }
    }
}