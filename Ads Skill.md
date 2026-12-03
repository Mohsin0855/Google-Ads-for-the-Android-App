---
name: compose-ads-integration
description: >-
  Reusable guide to integrate the modified :core:ads (cct-ads-sdk) module into any Jetpack Compose
  multi-module Android app (:app, :core:ads, :feature:*), preserving the host app's RemoteConfigManager,
  SharedPrefs, and BillingManager while configuring Banner, Interstitial, Native, AppOpenResume,
  and the full first-open flow (Splash, Language, Onboarding, Paywall, Uninstall).
---

# Compose Multi-Module Ads Integration Skill (`:core:ads`)

Use this skill when the modified `:core:ads` module has been copied into a Jetpack Compose multi-module Android app (`:app`, `:core:ads`, `:feature:*`).

---

## 1. Audit Before Implementing (Dynamic Replace-or-Implement)

Before adding any ad to `:app` or `:feature:*`:
1. Search `:app`, `:core:*`, and `:feature:*` for existing ad references (`core.ads`, `AdsManager`, `BillingManager`, `RemoteConfigManager`, `SharedPrefs`, `BannerView`, `NativeView`, `AdView`).
2. **If legacy ad calls exist**: remove old ad UI/flags/load calls and replace them with the `:core:ads` Compose slots and callbacks at the same screen position and lifecycle timing.
3. **If no ads exist yet**: implement the `:core:ads` Compose slots and callbacks directly.

---

## 2. Adapt `:core:ads` to the Host App

If `:core:ads` was copied from PhotoEditor into a new app with a different package/namespace:
1. Update `namespace` in `core/ads/build.gradle.kts` (if needed) and update package/imports to match the host app's `:core:ads` package (or keep `com.example.photoeditor.core.ads` if shared).
2. Keep the host app's `SharedPrefs` keys, `RemoteConfigManager` keys, and `BillingManager` SKUs (keeping `isPurchasedFlow: StateFlow<Boolean>` so Compose views react immediately on purchase).
3. Verify `:core:ads` retains:
    - `BaseAds.initMobileAds()` 3-second adapter timeout fallback (prevents stalled mediation adapters from blocking `_initFinished`).
    - `AdsManager.resetState()` resetting `interSplash`, `interSplashReturn`, `appOpenResume`, and `nativeLanguage`.
    - `BannerView.kt` safe `Activity` lookup (`LocalActivity.current ?: context.findActivity() ?: (LocalActivityResultRegistryOwner.current as? Activity)`), `LaunchedEffect(Unit)` initial/re-open load, `DisposableEffect(activity)` `ComponentActivity.lifecycle` observer, and `AdView` focus clearing.

---

## 3. Gradle Flavors & Base64 Ad IDs (`app/build.gradle.kts`)

Define `flavorDimensions += "version"` with `Tester` (Google AdMob test IDs) and `Production` (the app's real AdMob unit IDs), Base64-encoding both `${fieldName}_name` and `fieldName` into `BuildConfig`:

```kotlin
import java.util.Base64

android {
    buildFeatures {
        compose = true
        buildConfig = true
    }

    flavorDimensions += "version"
    productFlavors {
        fun com.android.build.api.dsl.ProductFlavor.addAdField(fieldName: String, value: String) {
            val encodedName = Base64.getEncoder().encodeToString(fieldName.toByteArray())
            val encodedAdUnit = Base64.getEncoder().encodeToString(value.toByteArray())
            buildConfigField("String", "${fieldName}_name", "\"$encodedName\"")
            buildConfigField("String", fieldName, "\"$encodedAdUnit\"")
        }

        create("Tester") {
            // Banner
            addAdField("banner_splash", "ca-app-pub-3940256099942544/2014213617")
            addAdField("banner_all", "ca-app-pub-3940256099942544/2014213617")

            // Interstitial Splash & Return & Close Paywall
            addAdField("inter_splash_high", "ca-app-pub-3940256099942544/1033173712")
            addAdField("inter_splash_medium", "ca-app-pub-3940256099942544/1033173712")
            addAdField("inter_splash", "ca-app-pub-3940256099942544/1033173712")
            addAdField("inter_splash_r_high", "ca-app-pub-3940256099942544/1033173712")
            addAdField("inter_splash_r_medium", "ca-app-pub-3940256099942544/1033173712")
            addAdField("inter_splash_r", "ca-app-pub-3940256099942544/1033173712")
            addAdField("inter_close_paywall_high", "ca-app-pub-3940256099942544/1033173712")
            addAdField("inter_close_paywall", "ca-app-pub-3940256099942544/1033173712")

            // Native (Language, Language Alt, OB1, FSOB, OB4, Uninstall)
            addAdField("native_language_high", "ca-app-pub-3940256099942544/2247696110")
            addAdField("native_language_medium", "ca-app-pub-3940256099942544/2247696110")
            addAdField("native_language", "ca-app-pub-3940256099942544/2247696110")
            addAdField("native_lang_alt_high", "ca-app-pub-3940256099942544/2247696110")
            addAdField("native_lang_alt_medium", "ca-app-pub-3940256099942544/2247696110")
            addAdField("native_lang_alt", "ca-app-pub-3940256099942544/2247696110")
            addAdField("native_ob1_high", "ca-app-pub-3940256099942544/2247696110")
            addAdField("native_ob1_medium", "ca-app-pub-3940256099942544/2247696110")
            addAdField("native_ob1", "ca-app-pub-3940256099942544/2247696110")
            addAdField("native_fsob_high", "ca-app-pub-3940256099942544/2247696110")
            addAdField("native_fsob_medium", "ca-app-pub-3940256099942544/2247696110")
            addAdField("native_fsob", "ca-app-pub-3940256099942544/2247696110")
            addAdField("native_ob4_high", "ca-app-pub-3940256099942544/2247696110")
            addAdField("native_ob4_medium", "ca-app-pub-3940256099942544/2247696110")
            addAdField("native_ob4", "ca-app-pub-3940256099942544/2247696110")
            addAdField("native_uninstall_high", "ca-app-pub-3940256099942544/2247696110")
            addAdField("native_uninstall", "ca-app-pub-3940256099942544/2247696110")

            // App Open Resume
            addAdField("resume_app_open_high", "ca-app-pub-3940256099942544/9257395921")
            addAdField("resume_app_open", "ca-app-pub-3940256099942544/9257395921")
        }

        create("Production") {
            // Add the app's real AdMob unit IDs with addAdField(...)
        }
    }
}
```

---

## 4. `:app` AdsManager, DI, `MainActivity`, & `NavGraph`

1. **`AppAdsManager` in `:app`**: Subclass `AdsManager` from `:core:ads` and override `screenSkipAdResume`, `activitiesEnableAdResume`, `appOpenResume`, `interSplash`, `interSplashReturn`, `interPaywall`, `nativeLanguage`, `nativeLanguageAlt`, `nativeOnboard1`, `nativeFSOB`, `nativeOnboard4`, and `nativeUninstall` using `BuildConfig.*_name to BuildConfig.*`.
2. **DI (`Application.onCreate`)**: Load `adsModule` and `appModule` (binding `single<AdsManager> { AppAdsManager(androidApplication(), get(), get()) }`), and call `billingManager.setupBillingClient()`.
3. **`MainActivity`**:
    - Observe `val isPremium by billingManager.isPurchasedFlow.collectAsState()`.
    - Provide `LocalActivityResultRegistryOwner provides this@MainActivity` in `CompositionLocalProvider`.
    - Call `adsManager.resetState()` in `onCreate`.
4. **`AppNavGraph`**:
    - Never import `:app` from `:feature:*`.
    - Track Compose routes via `navController.addOnDestinationChangedListener` -> `AppScreenState.trackingScreen(screenName, loadAds = false)`.
    - Pass `@Composable () -> Unit` ad slots (`splashBannerAd`, `bannerAd`) and `splashBannerStatus` (`BannerAdUnit.getBanner(...).statusFlow.collectAsState()`) into feature screens.

---

## 5. Screen-by-Screen Compose Flows

### A. `SplashScreen`
1. Call `adsManager.requestUMP(...)` when online; if offline, `delay(5000)` then navigate.
2. In a single `combine(consentFinished, initFinished, isConnected, remoteConfigManager.fetchedStateFlow)`:
    - Trigger `POST_NOTIFICATIONS` permission prompt once `consentFinished` is `true` (if not granted and `!checkPermissionRational`).
    - Once all 4 are `true`:
        - Set `canShowBottomAdSplash = true` so `splashBannerAd()` starts loading **immediately** in parallel with `currentInter`.
        - Load `currentInter` (`interSplash` if first open else `interSplashReturn`).
        - Preload `nativeUninstall` (if shortcut) or `nativeLanguage` (if first open).
3. **Banner visibility**: Wrap `splashBannerAd()` in a `Box` using `Modifier.fillMaxWidth().height(0.dp).alpha(0f)` while notification permission is still open (`!flowAds.second`), switching to `Modifier.fillMaxWidth()` as soon as the dialog dismisses.
4. **Capped banner impression wait**: Observe `splashBannerStatus` from `AppNavGraph`. When `currentInter` is `SUCCESS` and notification permission is resolved:
    - Do **not** gate `LifecycleResumeEffect` on `hasWindowFocus`.
    - If `splashBannerStatus` is `IMPRESSED` or `FAIL` -> call `showSplash()` immediately.
    - If `splashBannerStatus` is `SUCCESS` -> wait up to **500 ms** for `iaa_impression`, then `showSplash()`.
    - If `splashBannerStatus` is still `NONE` / `LOADING` -> wait up to a **1.8 s** cap before calling `showSplash()`.
5. On `gotoNextScreen()`, set `adsManager.enableAdResume = true`.

### B. `LanguageScreen`
- Hide native ad when `isFromSettings == true`.
- Show `NativeView` with `nativeLanguage` before selection and `nativeLanguageAlt` after selection.
- Preload `nativeLanguageAlt` on entry, and `nativeOnboard1` + `nativeFSOB` when a language is selected on first open.
- On `LifecycleResumeEffect`, if `nativeLanguage.isClicked || nativeLanguageAlt.isClicked`, show help dialog and reset flags.

### C. `OnBoardingScreen` (`HorizontalPager`)
- Preload `nativeOnboard4` and `interPaywall` (if `!isPurchased && canShowAnyAd()`) on entry.
- Collect `nativeFSOB.statusFlow`; `hasAds = status != AdsStatus.NONE && status != AdsStatus.FAIL`.
- **Prevent duplicate requests**: In `snapshotFlow { pagerState.currentPage }`, only preload forward/current ads when `status == AdsStatus.NONE` (never re-request `page - 1` on `Ob2`).
- Set `keepAdWaitLoading = false` and `reloadAd = { false }` on `Ob1` and `Ob4` `NativeView`s (and `reloadAd = { adsManager.reloadFsn && adsManager.nativeFSOB.isClicked }` on `FSOB`).
- Handle `clickedNativeOb1`, `clickedNativeFsn`, `clickedNativeOb4` in `LifecycleResumeEffect`.

### D. `HomeScreen`, `SubscriptionScreen`, & `UninstallScreen`
- **`HomeScreen`**: Render `bannerAd: @Composable () -> Unit` slot in `bottomBar`.
- **Paywalls**: Gate `adsManager.interPaywall.show(...)` on `isFromFlow && adsManager.canShowAnyAd() && adsManager.interPaywall.status == AdsStatus.SUCCESS`.
- **`FirstUninstallScreen`**: Render `NativeView` with `adsManager.nativeUninstall`.

---

## 6. Verification Checklist
- [ ] `./gradlew :app:compileTesterDebugKotlin` succeeds with zero errors.
- [ ] `Tester` flavor shows Google test ads for Splash Banner, Splash Interstitial, Language Native, Onboarding Native/FSOB, Home Banner, Paywall Close Interstitial, Uninstall Native, and AppOpenResume.
- [ ] Splash banner request fires in parallel with Splash interstitial, stays hidden while the notification permission dialog is open, and impresses before Splash exits.
- [ ] Onboarding `Ob1` does not fire duplicate `iaa_request`s when swiping to `Ob2`.
- [ ] Purchased users (`billingManager.isPurchasedFlow`) see zero ads.