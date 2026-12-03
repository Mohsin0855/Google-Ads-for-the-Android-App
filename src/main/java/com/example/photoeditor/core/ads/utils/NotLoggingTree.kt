package com.example.photoeditor.core.ads.utils

import timber.log.Timber

open class NotLoggingTree : Timber.Tree() {
    protected override fun log(
        priority: Int, tag: String?,
        message: String, t: Throwable?
    ) {

    }

}