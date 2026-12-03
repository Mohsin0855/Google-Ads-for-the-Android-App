package com.example.photoeditor.core.ads.ads.adunit

import android.util.Base64
import androidx.compose.runtime.Stable
import com.example.photoeditor.core.ads.ads.AdsManager
//import com.example.photoeditor.core.ads.adjust.AdjustManager
import com.example.photoeditor.core.ads.ads.adunit.common.AdsStatus
import com.example.photoeditor.core.ads.preference.SharedPrefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.koin.java.KoinJavaComponent.getKoin

//import java.util.Base64


val String.decodeAdUnit: String

    get() = try {
//        String(Base64.getDecoder().decode(this))
        String(Base64.decode(this, Base64.DEFAULT))
    } catch (ex: Exception) {
        this
    }

data class AdDataConfig(
    val defaultId: String,
    val name: String,
    val defaultEnable: Boolean,
) {
    val enable: Boolean
        get() {
            val SharedPrefs: SharedPrefs = getKoin().get()
            return SharedPrefs.getBoolean(this.name, defaultEnable)
        }

    val id: String
        get() = try {
            val SharedPrefs: SharedPrefs = getKoin().get()
            val ad = SharedPrefs.getString(this.name + "_adunit", "")
            ad.ifEmpty { defaultId }
        } catch (_: Exception) {
            defaultId
        }
}

abstract class AdUnit<T>(
    val listAdData: List<AdDataConfig>,
    val staticPlacement: String = "",
) {
    protected val TAG: String = this::class.java.simpleName

    var adPlacement: String = ""
    var adRequestId: String = ""

    val adsManager: AdsManager = getKoin().get()

//    val adjustManager: AdjustManager = getKoin().get()
    val SharedPrefs: SharedPrefs = getKoin().get()

    var adData: T? = null

    var adLoadedTime: Long = 0L
    var adImpressionTime: Long = 0L
    var adClickTime: Long = 0L

    protected var _statusFlow = MutableStateFlow(AdsStatus.NONE)
    val statusFlow = _statusFlow.asStateFlow()

    val status: AdsStatus
        get() = statusFlow.value

    @Stable
    val enabled: Boolean
        get() = listAdData.any { it.enable }

    fun impressionAtLeast(time: Long = 1000) = System.currentTimeMillis() - adImpressionTime >= time

    val isNoneOrFail: Boolean
        get() = status == AdsStatus.NONE || status == AdsStatus.FAIL

    fun shouldLoadAd() = when (status) {
        AdsStatus.NONE, AdsStatus.FAIL, AdsStatus.IMPRESSED -> true
        AdsStatus.LOADING, AdsStatus.SUCCESS -> false
    }

    fun makeFail() {
        _statusFlow.value = AdsStatus.FAIL
    }

    open fun releaseAd() {}

    open fun reset() {
        releaseAd()
        adData = null
        _statusFlow.value = AdsStatus.NONE
    }

    fun resetIfFailOrImpressed() {
        if (status == AdsStatus.FAIL || status == AdsStatus.IMPRESSED) {
            reset()
        }
    }

    fun displayText(ad: AdDataConfig) = "${ad.name}(${lastID(ad.id)})"

    private fun lastID(unit: String): String {
        val items = unit.split("/")
        return items.lastOrNull() ?: ""
    }
}