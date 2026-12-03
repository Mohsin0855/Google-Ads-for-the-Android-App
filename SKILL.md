---
name: event-tracking-implementation
description: Standard procedure and guidelines for implementing the complete user journey event tracking suite across the project.
---

# Event Tracking Implementation Skill

This skill defines the process for implementing the standard user journey event tracking suite across the project. When asked to "implement event tracking," ensure the following steps and rules are applied.

## 1. AppScreenState Management

The project relies on `AppScreenState` to keep track of user navigation for event context.

*   `AppScreenState.previousScreen`: The name of the screen the user was previously on.
*   `AppScreenState.lastClickEventName`: The name of the button the user clicked to arrive at the current screen.

Always ensure these are updated when firing `trackingScreenShowBucketEvent`.

## 2. Implementing Screen Tracking

Every screen (e.g., `HomeScreen`, `SettingsScreen`) must have a `LaunchedEffect` that logs when the screen is shown and sets the `previousScreen` state.

```kotlin
LaunchedEffect(Unit) {
    trackingScreenShowBucketEvent(
        screenName = "ScrMyNewScreen",
        buttonName = AppScreenState.lastClickEventName,
        prevScreenName = AppScreenState.previousScreen
    )
}
```

## 3. Implementing Button Click Tracking

Every interactive element (`Button`, `IconButton`, `Modifier.clickable`) should trigger `trackingButtonClickDataBucketEvent`.

If using the `Modifier.clickableWithTracking` utility:
```kotlin
Modifier.clickableWithTracking("BtnMyButtonAction") {
    // Action
}
```

If calling manually:
```kotlin
Button(onClick = {
    trackingButtonClickDataBucketEvent(
        buttonName = "BtnMyButtonAction",
        screenName = AppScreenState.previousScreen
    )
    // Action
})
```

## 4. Implementing Overlay / Dialog Tracking

Dialogs and BottomSheets must track when they are shown and dismissed. Use `DisposableEffect` in Compose or standard lifecycle callbacks in View-based fragments.

```kotlin
DisposableEffect(Unit) {
    val startTime = System.currentTimeMillis()
    trackingOverlayShowDataBucketEvent(
        overlayName = "OvlMyDialog",
        buttonName = AppScreenState.lastClickEventName,
        screenName = AppScreenState.previousScreen
    )
    
    onDispose {
        trackingOverlayExitDataBucketEvent(
            overlayName = "OvlMyDialog",
            durationOverlay = System.currentTimeMillis() - startTime
        )
    }
}
```

## 5. Implementing IAP Tracking

Subscription and paywall screens require specialized tracking using `trackingIapDataBucketEvent`. The standard flows to track are:

1.  **iap_show_{package_id}**: Fired when the paywall is displayed.
2.  **iap_close_{package_id}**: Fired when the user dismisses the paywall.
3.  **iap_click_{package_id}**: Fired when the user clicks the purchase/continue button.
4.  **iap_purchase_{package_id}**: Fired when the billing library successfully completes the purchase.
5.  **iap_purchase_fail_{package_id}**: Fired when the billing library returns an error or the user cancels.
6.  **iap_restore_{package_id}**: Fired on successful purchase restore.
7.  **iap_restore_fail_{package_id}**: Fired on failed purchase restore.

*Note: Always pass `isPaywall = "true"` to button click tracking inside the paywall.*

## 6. Implementing Rate App Tracking

When a user submits a rating (e.g., via a Rate Us dialog), fire the `trackingRateAppEvent(rating)`.

```kotlin
if (rating > 0) {
    trackingRateAppEvent(rating)
}
```

## 7. Generate Event Tracking Documentation Table

**CRITICAL REQUIREMENT:** After implementing event tracking across the codebase, you MUST create or update a markdown artifact (e.g., `event_tracking_table.md`) containing a table of all implemented events. 

The table must have the following columns:
1.  **Event Name**: The identifier used in tracking (e.g., `ScrHome`, `BtnSettings`, `OvlRateUs`).
2.  **Screen/Component Name**: The Kotlin file or component where the event is implemented.
3.  **Button/Trigger Location**: The specific action or lifecycle method that triggers the event.
