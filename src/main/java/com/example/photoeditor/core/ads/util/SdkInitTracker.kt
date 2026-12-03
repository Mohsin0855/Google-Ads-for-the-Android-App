package com.example.photoeditor.core.ads.util

import timber.log.Timber

object SdkInitTracker {
    enum class SdkKey {
        REMOTE_CONFIG,
        UMP,
        ADMOB,
        BILLING
    }

    enum class Status {
        SUCCESS,
        FAILED
    }

    fun markDone(key: SdkKey, startTime: Long, status: Status = Status.SUCCESS) {
        val elapsed = System.currentTimeMillis() - startTime
        Timber.tag("SdkInitTracker").d("$key finished with $status in ${elapsed}ms")
    }
}
