# SharpenFocus for Android (v0.1.0)

Kotlin + Jetpack Compose. Blocks apps, websites and keywords with an Accessibility Service.

## Install the test build
Copy `SharpenFocus-0.1.0-debug.apk` to your phone, open it, allow "Install unknown apps" for your file manager, then install.
Open SharpenFocus, agree to the disclosure, create your lock, then tap "Open settings" and switch on "SharpenFocus blocker" under Accessibility.
On Android 13+, if the switch is greyed out: App info > ⋮ > Allow restricted settings.

## Build
Needs JDK 17+ and the Android SDK (platform 35). `gradle assembleDebug` (or open in Android Studio).
Debug builds show the Razorpay support link; release builds hide it (Play policy).

## Code map
- `Store.kt` local state, sessions, schedule, stats, PBKDF2 lock
- `BlockerService.kt` accessibility service: apps, browser URLs, keywords, adult filter, Shorts/Reels, other browsers, Settings guard
- `BlockActivity.kt` the I AM INDISTRACTABLE block screen
- `MainActivity.kt` disclosure, lock setup, Focus / Block / Stats / More tabs, unlock challenge
- `Content.kt` sourced quotes, phrase, domain lists
