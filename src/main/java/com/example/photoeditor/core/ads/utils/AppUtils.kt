package com.example.photoeditor.core.ads.utils

import android.Manifest
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.annotation.RequiresPermission
import androidx.annotation.StringRes
import timber.log.Timber

object AppUtils {

    private val TAG: String
        get() = this::class.java.simpleName

    var SubscriptionFinish: (() -> Unit)? = null

    fun Context?.toast(@StringRes res: Int) {
        if (this == null) return
        try {
            Timber.tag(TAG).d("toast: shown")
        } catch (ex: Exception) {
            Timber.tag(TAG).e("toast: error ${ex.message}")
        }
    }

    @RequiresPermission(Manifest.permission.ACCESS_NETWORK_STATE)
    fun isNetworkConnected(context: Context?): Boolean {
        if (context != null) {
            var result = false
            val connectivityManager =
                context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val networkCapabilities = connectivityManager.activeNetwork ?: return false
            val actNw =
                connectivityManager.getNetworkCapabilities(networkCapabilities) ?: return false
            result = when {
                actNw.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> true
                actNw.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> true
                actNw.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> true
                else -> false
            }

            return result
        }
        return false
    }

}

fun tryWithoutCatch(block: () -> Unit) {
    try {
        block.invoke()
    } catch (e: Exception) {
        e.printStackTrace()
    }
}