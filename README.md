# Android Ads & App Events Library (`:core:ads`)

A reusable Android library module (`com.example.photoeditor.core.ads`) for **Google AdMob** monetization, **UMP GDPR Consent**, **Firebase Remote Config**, **Google Play Billing** (ad-free subscription gating), and **Firebase Analytics App Event Tracking**, built for **Jetpack Compose** (with View/XML interoperability).

---

## Features

- **Ad Formats**:
  - **Banner** (`BannerView`, `BannerAdUnit`, `BannerType` — adaptive, inline adaptive, collapsible) with automatic lifecycle handling and shimmer loading.
  - **Native** (`NativeView`, `NativeAdUnit`) with remote-configurable XML layouts, Facebook Audience Network fallback layout config, and shimmer loading.
  - **Interstitial** (`InterstitialAdUnit`) with waterfall/floor IDs (`high`, `medium`, `default`), frequency/interval capping (`showInterAdInApp`), and result/paywall flows.
  - **App Open Resume** (`AppOpenAdUnit`) managed automatically via `BaseAds` (`ActivityLifecycleCallbacks` + `ProcessLifecycleOwner`).
  - **Rewarded / Rewarded Interstitial** (`RewardAdUnit`).
- **UMP Consent & SDK Init**: `BaseAds.requestUMP()` handles Google User Messaging Platform consent and `MobileAds.initialize()` with a 3-second adapter timeout fallback.
- **Billing & Ad-Free Gating**: `BillingManager` exposes `isPurchasedFlow: StateFlow<Boolean>` so Compose UI (`BannerView`, `NativeView`) and `AdsManager` immediately hide ads when a user purchases.
- **Remote Config**: `RemoteConfigManager` fetches Firebase Remote Config values into `SharedPrefs` and exposes `fetchedStateFlow`.
- **App Event Tracking**: Full user-journey analytics (`screen_show`, `screen_exit`, `button_click`, `overlay_show`, `overlay_exit`, `iap_*`, `rate_app`, and automatic `iaa_*` ad events) with a Compose `Modifier.clickableWithTracking` helper.

---

## 1. Module Setup

### 1.1 Include `:core:ads` in `settings.gradle.kts`

Place this repository as `:core:ads` (or your chosen module path) and include it in `settings.gradle.kts`:

```kotlin
include(":app", ":core:ads")
```

### 1.2 Add module dependency in `app/build.gradle.kts`

```kotlin
dependencies {
    implementation(project(":core:ads"))
}
```

### 1.3 Configure `AndroidManifest.xml` in `:app`

Add your AdMob App ID inside `<application>` in `app/src/main/AndroidManifest.xml` (`INTERNET`, `ACCESS_NETWORK_STATE`, and `WAKE_LOCK` are already declared in `:core:ads`):

```xml
<application ...>
    <meta-data
        android:name="com.google.android.gms.ads.APPLICATION_ID"
        android:value="ca-app-pub-xxxxxxxxxxxxxxxx~yyyyyyyyyy" />
</application>
```

---

## 2. Gradle Flavors & Base64 Ad Unit IDs (`app/build.gradle.kts`)

All `AdUnit` classes (`InterstitialAdUnit`, `NativeAdUnit`, `AppOpenAdUnit`, `RewardAdUnit`, `BannerAdUnit`) expect `Pair<String, String>` arguments where **both** the remote-config key name and the default AdMob unit ID are **Base64-encoded** (decoded at runtime via `String.decodeAdUnit`).

Configure `Tester` (Google AdMob test IDs) and `Production` (your real AdMob unit IDs) flavors in `app/build.gradle.kts`:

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

            // Interstitial
            addAdField("inter_splash_high", "ca-app-pub-3940256099942544/1033173712")
            addAdField("inter_splash_medium", "ca-app-pub-3940256099942544/1033173712")
            addAdField("inter_splash", "ca-app-pub-3940256099942544/1033173712")
            addAdField("inter_splash_r_high", "ca-app-pub-3940256099942544/1033173712")
            addAdField("inter_splash_r_medium", "ca-app-pub-3940256099942544/1033173712")
            addAdField("inter_splash_r", "ca-app-pub-3940256099942544/1033173712")
            addAdField("inter_close_paywall_high", "ca-app-pub-3940256099942544/1033173712")
            addAdField("inter_close_paywall", "ca-app-pub-3940256099942544/1033173712")
            addAdField("inter_in_app", "ca-app-pub-3940256099942544/1033173712")

            // Native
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
            // Add your production AdMob unit IDs using addAdField(...)
        }
    }
}
```

> **Note:** In `BillingManager.kt`, update `setupBillingClient()` with your Google Play Console subscription product IDs (`weekly`, `weeklyFirst`, `monthly`, `yearly`) before releasing.

---

## 3. Core Setup (`AdsManager`, Koin DI, `MainActivity`)

### 3.1 Subclass `AdsManager` in `:app`

Create `AppAdsManager` in your `:app` module extending `com.example.photoeditor.core.ads.ads.AdsManager`:

```kotlin
class AppAdsManager(
    application: Application,
    prefs: SharedPrefs,
    billingManager: BillingManager,
) : AdsManager(application, prefs, billingManager) {

    override val activitiesEnableAdResume: List<String> = listOf(
        "MainActivity"
    )

    override val screenSkipAdResume: List<String> = listOf(
        "SplashScreen",
        "PaywallScreen"
    )

    override val appOpenResume by lazy {
        AppOpenAdUnit(
            BuildConfig.resume_app_open_high_name to BuildConfig.resume_app_open_high,
            BuildConfig.resume_app_open_name to BuildConfig.resume_app_open,
            staticPlacement = "resume_app_open"
        )
    }

    override val interSplash by lazy {
        InterstitialAdUnit(
            BuildConfig.inter_splash_high_name to BuildConfig.inter_splash_high,
            BuildConfig.inter_splash_medium_name to BuildConfig.inter_splash_medium,
            BuildConfig.inter_splash_name to BuildConfig.inter_splash,
            staticPlacement = "inter_splash"
        )
    }

    override val interSplashReturn by lazy {
        InterstitialAdUnit(
            BuildConfig.inter_splash_r_high_name to BuildConfig.inter_splash_r_high,
            BuildConfig.inter_splash_r_medium_name to BuildConfig.inter_splash_r_medium,
            BuildConfig.inter_splash_r_name to BuildConfig.inter_splash_r,
            staticPlacement = "inter_splash_r"
        )
    }

    override val interPaywall by lazy {
        InterstitialAdUnit(
            BuildConfig.inter_close_paywall_high_name to BuildConfig.inter_close_paywall_high,
            BuildConfig.inter_close_paywall_name to BuildConfig.inter_close_paywall,
            staticPlacement = "inter_close_paywall"
        )
    }

    // Optional: in-app & result interstitials
    override val interInApp by lazy {
        InterstitialAdUnit(
            BuildConfig.inter_in_app_name to BuildConfig.inter_in_app,
            staticPlacement = "inter_in_app"
        )
    }

    override val nativeLanguage by lazy {
        NativeAdUnit(
            BuildConfig.native_language_high_name to BuildConfig.native_language_high,
            BuildConfig.native_language_medium_name to BuildConfig.native_language_medium,
            BuildConfig.native_language_name to BuildConfig.native_language,
            staticPlacement = "native_language"
        )
    }

    override val nativeLanguageAlt by lazy {
        NativeAdUnit(
            BuildConfig.native_lang_alt_high_name to BuildConfig.native_lang_alt_high,
            BuildConfig.native_lang_alt_medium_name to BuildConfig.native_lang_alt_medium,
            BuildConfig.native_lang_alt_name to BuildConfig.native_lang_alt,
            staticPlacement = "native_lang_alt"
        )
    }

    override val nativeOnboard1 by lazy {
        NativeAdUnit(
            BuildConfig.native_ob1_high_name to BuildConfig.native_ob1_high,
            BuildConfig.native_ob1_medium_name to BuildConfig.native_ob1_medium,
            BuildConfig.native_ob1_name to BuildConfig.native_ob1,
            staticPlacement = "native_ob1"
        )
    }

    override val nativeFSOB by lazy {
        NativeAdUnit(
            BuildConfig.native_fsob_high_name to BuildConfig.native_fsob_high,
            BuildConfig.native_fsob_medium_name to BuildConfig.native_fsob_medium,
            BuildConfig.native_fsob_name to BuildConfig.native_fsob,
            staticPlacement = "native_fsob"
        )
    }

    override val nativeOnboard4 by lazy {
        NativeAdUnit(
            BuildConfig.native_ob4_high_name to BuildConfig.native_ob4_high,
            BuildConfig.native_ob4_medium_name to BuildConfig.native_ob4_medium,
            BuildConfig.native_ob4_name to BuildConfig.native_ob4,
            staticPlacement = "native_ob4"
        )
    }

    override val nativeUninstall by lazy {
        NativeAdUnit(
            BuildConfig.native_uninstall_high_name to BuildConfig.native_uninstall_high,
            BuildConfig.native_uninstall_name to BuildConfig.native_uninstall,
            staticPlacement = "native_uninstall"
        )
    }
}
```

### 3.2 Initialize Koin & Billing in `Application`

`adsModule` (from `com.example.photoeditor.core.ads.di.adsModule`) provides `BillingManager`, `SharedPrefs`, and `RemoteConfigManager`. Register `adsModule` and bind your `AppAdsManager`:

```kotlin
val appModule = module {
    single<AdsManager> { AppAdsManager(androidApplication(), get(), get()) }
}

class MyApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@MyApplication)
            modules(adsModule, appModule)
        }
        val billingManager: BillingManager = getKoin().get()
        billingManager.setupBillingClient()
    }
}
```

### 3.3 Configure `MainActivity`

Provide `LocalActivityResultRegistryOwner` for safe `Activity` resolution in `BannerView`, reset ad state in `onCreate`, and observe `isPurchasedFlow`:

```kotlin
class MainActivity : ComponentActivity() {
    private val adsManager: AdsManager by inject()
    private val billingManager: BillingManager by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        adsManager.resetState()

        setContent {
            val isPremium by billingManager.isPurchasedFlow.collectAsState()

            CompositionLocalProvider(
                LocalActivityResultRegistryOwner provides this@MainActivity
            ) {
                AppNavGraph(isPremium = isPremium)
            }
        }
    }
}
```

---

## 4. Implementing Ads in Jetpack Compose

### 4.1 Splash Flow (UMP Consent + Parallel Banner & Interstitial)

1. Request UMP consent when online (`adsManager.requestUMP(activity, enableDebug = BuildConfig.DEBUG, resetData = false)`). If offline, delay and navigate.
2. Combine `adsManager.consentFinished`, `adsManager.initFinished`, `adsManager.isConnected`, and `remoteConfigManager.fetchedStateFlow`.
3. Once all are `true`, load `interSplash` (or `interSplashReturn`), preload `nativeLanguage`, and show `BannerView` for Splash.
4. Call `adsManager.enableAdResume = true` when navigating away from Splash.

```kotlin
// Preload & show Splash interstitial
val currentInter = if (isFirstOpen) adsManager.interSplash else adsManager.interSplashReturn
currentInter.loadAd(context)

// When ready:
currentInter.show(
    activity = activity,
    condition = adsManager.canShowAnyAd(),
    onNextAction = {
        adsManager.enableAdResume = true
        onNavigateNext()
    }
)
```

### 4.2 Banner Ads (`BannerView`)

`BannerView` automatically skips rendering when `billingManager.isPurchasedFlow` is `true` and observes `ComponentActivity` lifecycle events (`ON_RESUME`, `ON_PAUSE`, `ON_DESTROY`).

```kotlin
BannerView(
    modifier = Modifier.fillMaxWidth(),
    adUnit = BuildConfig.banner_all,
    adUnitName = BuildConfig.banner_all_name,
    position = "banner_all",
    bannerType = BannerType.BANNER_ADAPTIVE, // or BANNER_INLINE_ADAPTIVE, BANNER_COLLAPSIBLE, etc.
    allowLoadAd = true,
    keepAdWaitLoading = true
)
```

To observe banner status (e.g., for Splash impression wait):

```kotlin
val splashBannerStatus by BannerAdUnit
    .getBanner(
        adUnit = BuildConfig.banner_splash,
        adUnitName = BuildConfig.banner_splash_name,
        bannerType = BannerType.BANNER_ADAPTIVE
    )
    .statusFlow
    .collectAsState()
```

### 4.3 Native Ads (`NativeView`)

Preload the `NativeAdUnit` before displaying `NativeView` (e.g., on screen entry or previous screen), then pass `layoutConfig` and `layoutFaceBookConfig`:

```kotlin
LaunchedEffect(Unit) {
    if (adsManager.canShowAnyAd() && adsManager.nativeLanguage.status == AdsStatus.NONE) {
        adsManager.nativeLanguage.loadAd(context)
    }
}

NativeView(
    modifier = Modifier.fillMaxWidth(),
    nativeAdUnit = adsManager.nativeLanguage,
    layoutConfig = "native_language_layout" to R.layout.native_media_ctr_bot_big_filled,
    layoutFaceBookConfig = "native_language_fb_layout" to R.layout.native_media_ctr_bot_big_filled,
    keepAdWaitLoading = false,
    reloadAd = { adsManager.reloadLang && adsManager.nativeLanguage.isClicked }
)
```

Remote Config can override the layout string (e.g. `"native_media_ctr_bot_big_filled"`, `"native_media_ctr_top_small_stroke"`, `"native_none_media_action_big_filled"`, etc.) via `SharedPrefs`.

### 4.4 In-App Interstitials & Frequency Capping

`AdsManager` manages click counts (`screen_skip_inter`) and cooldown intervals (`interval_skip_inter`) from `SharedPrefs` / Remote Config:

```kotlin
// Show interstitial on an in-app navigation/action
adsManager.showInterAdInApp(
    activity = activity,
    placementAds = "inter_in_app_placement",
    onNextAction = {
        // Proceed to target screen
    }
)

// Or count a click without showing an ad (preloads when approaching eligibility)
adsManager.countFeatureClickWithoutAd()
```

For result or paywall close interstitials:

```kotlin
adsManager.interPaywall.show(
    activity = activity,
    condition = isFromFlow && adsManager.canShowAnyAd() && adsManager.interPaywall.status == AdsStatus.SUCCESS,
    onNextAction = { onClosePaywall() }
)
```

### 4.5 App Open Resume (`AppOpenAdUnit`)

`BaseAds` automatically loads `appOpenResume` in `onActivityPaused` and shows it in `onActivityResumed` when:
- `activity::class.java.simpleName in activitiesEnableAdResume`
- `adsManager.enableAdResume == true`
- `AppScreenState.lastScreen !in screenSkipAdResume`
- `isShowingAds == false` and `disableAdResumeOneTime == false`

To temporarily suppress App Open Resume (e.g., before launching a system picker or permission dialog):

```kotlin
adsManager.disableAdResumeOnTime()
```

---

## 5. App Events / Event Tracking Implementation

The library provides user-journey event tracking in `com.example.photoeditor.core.ads.eventTracking` backed by Firebase Analytics (`Tracking.logEvent`), plus automatic `iaa_*` ad lifecycle events inside every `AdUnit`.

### 5.1 Navigation State (`AppScreenState`)

`AppScreenState` tracks `previousScreen`, `lastScreen`, and `lastClickEventName`. Update `AppScreenState.trackingScreen(screenName)` in your `NavController` destination listener:

```kotlin
navController.addOnDestinationChangedListener { _, destination, _ ->
    destination.route?.let { route ->
        AppScreenState.trackingScreen(screenName = route, loadAds = false)
    }
}
```

### 5.2 Screen Tracking

Log `screen_show` (and optionally `screen_exit` on dispose) in every Compose screen:

```kotlin
LaunchedEffect(Unit) {
    trackingScreenShowBucketEvent(
        screenName = "ScrHome",
        buttonName = AppScreenState.lastClickEventName,
        prevScreenName = AppScreenState.previousScreen
    )
}
```

### 5.3 Button Click Tracking

Use `Modifier.clickableWithTracking` for clickable Compose elements, or call `trackingButtonClickDataBucketEvent` directly:

```kotlin
// Using Modifier extension
Box(
    modifier = Modifier.clickableWithTracking(
        eventName = "BtnSettings",
        isPaywall = "false" // pass "true" inside paywall screens
    ) {
        onOpenSettings()
    }
)

// Manual call in Button / IconButton
Button(onClick = {
    trackingButtonClickDataBucketEvent(
        buttonName = "BtnExport",
        screenName = AppScreenState.previousScreen,
        isPaywall = "false"
    )
    onExport()
}) {
    Text("Export")
}
```

### 5.4 Overlay / Dialog / BottomSheet Tracking

Use `DisposableEffect` to log `overlay_show` and `overlay_exit` with duration:

```kotlin
DisposableEffect(Unit) {
    val startTime = System.currentTimeMillis()
    trackingOverlayShowDataBucketEvent(
        overlayName = "OvlRateUs",
        buttonName = AppScreenState.lastClickEventName,
        screenName = AppScreenState.previousScreen
    )

    onDispose {
        trackingOverlayExitDataBucketEvent(
            overlayName = "OvlRateUs",
            durationOverlay = System.currentTimeMillis() - startTime
        )
    }
}
```

### 5.5 In-App Purchase (IAP) Tracking

Use `trackingIapDataBucketEvent` on paywall screens for `iap_show_{pkg}`, `iap_click_{pkg}`, `iap_close_{pkg}`, `iap_purchase_{pkg}`, `iap_purchase_fail_{pkg}`, `iap_restore_{pkg}`, and `iap_restore_fail_{pkg}`:

```kotlin
trackingIapDataBucketEvent(
    context = context,
    eventName = "iap_show_yearly",
    appVersion = BuildConfig.VERSION_NAME,
    iapPlacement = "onboarding",
    paywall = "default",
    paywallVersion = "1",
    packName = "yearly",
    price = "$29.99",
    currency = "USD",
    packDuration = 365,
    isTrial = 1,
    trialDuration = 3
)
```

### 5.6 Rate App Tracking

```kotlin
if (rating > 0) {
    trackingRateAppEvent(rateValue = rating)
}
```

### 5.7 Automatic Ad Events (`trackingIaaDataBucketEvent`)

Every `AdUnit` (`BannerAdUnit`, `NativeAdUnit`, `InterstitialAdUnit`, `AppOpenAdUnit`, `RewardAdUnit`) automatically logs `trackingIaaDataBucketEvent` for ad requests, loads, impressions, clicks, and failures with `ad_format`, `ad_unit_id`, `ad_unit_name`, `screen_name`, `value`, `currency`, and error details.

---

## 6. Remote Config Keys Reference

`RemoteConfigManager` automatically syncs all Firebase Remote Config keys into `SharedPrefs`:

| Key | Type | Default | Description |
| --- | --- | --- | --- |
| `<ad_unit_name>` | `Boolean` | `true` | Enable/disable a specific ad unit ID |
| `<ad_unit_name>_adunit` | `String` | `""` | Override the default AdMob unit ID remotely |
| `screen_skip_inter` | `Long` | `2` | Minimum clicks before showing next in-app interstitial |
| `interval_skip_inter` | `Long` | `20000` | Minimum milliseconds between in-app interstitials |
| `time_load_before_interval` | `Long` | `5000` | Preload lead time (ms) before interval expires |
| `reload_ob1`, `reload_ob3`, `reload_fsn`, `reload_lang`, `reload_lang_alt`, `reload_home`, `reload_inter_in_app` | `Boolean` | `true` | Control ad reload behavior after click/impression |

---

## 7. Verification Checklist

- [ ] `Tester` flavor builds cleanly (`./gradlew :app:compileTesterDebugKotlin`) and displays Google test ads.
- [ ] `MobileAds` initializes with UMP consent on Splash and `adsManager.enableAdResume = true` is set after Splash exits.
- [ ] `BannerView` and `NativeView` hide immediately when `billingManager.isPurchasedFlow` emits `true`.
- [ ] Screen, button, overlay, IAP, and ad (`iaa_*`) events appear in Firebase Analytics DebugView.
