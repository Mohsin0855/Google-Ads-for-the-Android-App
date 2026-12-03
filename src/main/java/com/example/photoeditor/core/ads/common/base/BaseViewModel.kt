package com.example.photoeditor.core.ads.common.base

import androidx.lifecycle.LifecycleObserver
import androidx.lifecycle.ViewModel
import com.example.photoeditor.core.ads.utils.ITag
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import timber.log.Timber
import kotlin.coroutines.CoroutineContext

open class BaseViewModel internal constructor() : ViewModel(), LifecycleObserver, CoroutineScope,
    ITag {

    init {
        Timber.tag(TAG).d("$TAG initialized")
    }

    override val coroutineContext: CoroutineContext
        get() = Dispatchers.IO

    override fun onCleared() {
        super.onCleared()
        Timber.tag(TAG).w("onCleared: $TAG")
    }

    fun errorHandle(exception: (Throwable) -> Unit) = CoroutineExceptionHandler { _, throwable ->
        exception.invoke(throwable)
    }
}