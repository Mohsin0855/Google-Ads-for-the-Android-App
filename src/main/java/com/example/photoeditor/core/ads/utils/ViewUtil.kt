package com.example.photoeditor.core.ads.utils

import android.view.View
import android.view.ViewParent
import timber.log.Timber

fun View.requestLayoutWithDelay(delayMillis: Long) {
    postDelayed({
        val t = parent?.parent?.parent
        if (t == null) {
            postDelayed({
                val k = parent?.parent?.parent
                if (k != null) {
                    k.requestLayout()
                } else {
                    Timber.tag("requestLayoutWithDelay").d("parent is null again")
                }
            }, delayMillis)
        } else {
            t.requestLayout()
        }
    }, delayMillis)
}

private fun ViewParent?.findAndroidComposeViewParent(): ViewParent? = when {
    this != null && this::class.java.simpleName == "AndroidComposeView" -> this
    this != null -> this.parent.findAndroidComposeViewParent()
    else -> null
}

fun View.makeGoneOrVisible(isGone: Boolean) {
    tryWithoutCatch { this.visibility = if (isGone) View.GONE else View.VISIBLE }
}

fun View.makeGone() {
    tryWithoutCatch { this.visibility = View.GONE }
}

fun View.makeVisible() {
    tryWithoutCatch { this.visibility = View.VISIBLE }
}

fun View.makeInvisible() {
    tryWithoutCatch { this.visibility = View.INVISIBLE }
}