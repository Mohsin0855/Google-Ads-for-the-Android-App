package com.example.photoeditor.core.ads.utils

import android.Manifest
import android.Manifest.permission.POST_NOTIFICATIONS
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

object PermissionUtil {


    fun Context?.checkPermission(permission: String) =
        this != null && ContextCompat.checkSelfPermission(
            this,
            permission
        ) == PackageManager.PERMISSION_GRANTED

    fun Context?.checkPermissionRational(permission: String) =
        this is Activity && ActivityCompat.shouldShowRequestPermissionRationale(this, permission)


    val Context?.allowCamera: Boolean
        get() = this != null && checkPermission(Manifest.permission.CAMERA)

    val Context?.allowNotification: Boolean
        get() = this != null && (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || checkPermission(
            POST_NOTIFICATIONS
        )
                )
}