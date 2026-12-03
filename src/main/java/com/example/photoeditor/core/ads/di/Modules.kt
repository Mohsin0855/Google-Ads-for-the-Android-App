package com.example.photoeditor.core.ads.di

import com.example.photoeditor.core.ads.remoteconfig.RemoteConfigManager
import com.example.photoeditor.core.ads.preference.SharedPrefs
import com.example.photoeditor.core.ads.billing.BillingManager
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module

val adsModule = module {
    single { BillingManager(androidContext(), get()) }
    singleOf(::SharedPrefs)
    singleOf(::RemoteConfigManager)
}