package com.example.photoeditor.core.ads.remoteconfig

import com.example.photoeditor.core.ads.BuildConfig
import com.example.photoeditor.core.ads.preference.SharedPrefs
import com.example.photoeditor.core.ads.util.SdkInitTracker
import com.google.firebase.Firebase
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigValue
import com.google.firebase.remoteconfig.remoteConfig
import com.google.firebase.remoteconfig.remoteConfigSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import timber.log.Timber

class RemoteConfigManager(
    private var pref: SharedPrefs
) {

    private val TAG: String
        get() = this::class.java.simpleName

    init {
        fetchRemoteConfig()
    }

    private val _fetchedFlow = MutableStateFlow(false)
    val fetchedStateFlow = _fetchedFlow.asStateFlow()

    fun fetchRemoteConfig() {
        Timber.tag(TAG).e("fetchRemoteConfig: start fetching")
        CoroutineScope(Dispatchers.IO).launch {
            val remoteConfig = Firebase.remoteConfig
            val configSettings = remoteConfigSettings {
                this.setFetchTimeoutInSeconds(3600)
                this.setFetchTimeoutInSeconds(5)
            }

            val startTime = System.currentTimeMillis()

            remoteConfig.setConfigSettingsAsync(configSettings)

            remoteConfig.fetchAndActivate().addOnCompleteListener { task ->
                CoroutineScope(Dispatchers.IO).launch {
                    if (task.isSuccessful) {

                        SdkInitTracker.markDone(
                            SdkInitTracker.SdkKey.REMOTE_CONFIG,
                            startTime
                        )

                        val keys = remoteConfig.getKeysByPrefix("")
                        for (key in keys) {
                            val rawValue = remoteConfig.getValue(key)
                            if (rawValue.source == FirebaseRemoteConfig.VALUE_SOURCE_REMOTE) {
                                pref.put(key, rawValue)
                                if (rawValue.isLong()) {
                                    pref.put(key, rawValue.asLong())
                                    Timber.tag(TAG)
                                        .e("fetchRemoteConfig long: $key: ${rawValue.asLong()}")
                                } else if (rawValue.isDouble()) {
                                    pref.put(key, rawValue.asDouble().toFloat())
                                    Timber.tag(TAG)
                                        .e("fetchRemoteConfig double: $key: ${rawValue.asDouble()}")
                                } else if (rawValue.isBoolean()) {
                                    pref.put(key, rawValue.asBoolean())
                                    Timber.tag(TAG)
                                        .e("fetchRemoteConfig boolean: $key: ${rawValue.asBoolean()}")
                                } else if (rawValue.isString()) {
                                    pref.put(key, rawValue.asString())
                                    Timber.tag(TAG)
                                        .e("fetchRemoteConfig string: $key: ${rawValue.asString()}")
                                } else if (rawValue.isByteArray()) {
                                    pref.put(key, rawValue.asByteArray())
                                    Timber.tag(TAG)
                                        .e("fetchRemoteConfig bytearray: $key: ${rawValue.asByteArray()}")
                                }
                            }
                        }
                    } else {
                        SdkInitTracker.markDone(
                            SdkInitTracker.SdkKey.REMOTE_CONFIG,
                            startTime,
                            SdkInitTracker.Status.FAILED
                        )
                    }


                    _fetchedFlow.value = true
                }
            }.addOnFailureListener {
                SdkInitTracker.markDone(
                    SdkInitTracker.SdkKey.REMOTE_CONFIG,
                    startTime,
                    SdkInitTracker.Status.FAILED
                )
                _fetchedFlow.value = true
            }.addOnSuccessListener {
                Timber.tag(TAG).d("fetchRemoteConfig: addOnSuccessListener")
            }.addOnCanceledListener {
                Timber.tag(TAG).d("fetchRemoteConfig: addOnCanceledListener")
                SdkInitTracker.markDone(
                    SdkInitTracker.SdkKey.REMOTE_CONFIG,
                    startTime,
                    SdkInitTracker.Status.FAILED
                )
            }
        }
    }
}