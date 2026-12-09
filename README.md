# Fulfillment — Mindful Android Focus & Short-Form Blocker

Fulfillment is a native Android app (Kotlin + Jetpack Compose) inspired by **Regain** that restricts brainrot short-form content (**Instagram Reels**, **YouTube Shorts**, **TikTok**, **Facebook Reels**, **Snapchat Spotlight**, **Reddit Watch**) during Focus Mode while allowing **Instagram Posts/DMs** and **long-form YouTube videos** when enabled.

## Features Implemented
- **Selective Short-Form Blocking (`FulfillmentAccessibilityService`)**:
  - Detects and blocks Instagram Reels, YouTube Shorts, TikTok, Facebook Reels, Snapchat Spotlight, and Reddit Watch.
  - Allows Instagram feed posts/DMs and YouTube long-form video playback via toggleable rules (`Allow Instagram Posts & DMs`, `Allow Long-Form YouTube`).
  - Displays a mindful pause overlay with optional breathing countdown before a 5-minute emergency pass.
- **Mindful Telemetry**:
  - **Device Unlocks**: Counted via `FocusMonitorService` (`Intent.ACTION_USER_PRESENT`).
  - **Short-Form Swipe-Ups**: Counted per app (IG Reels, YT Shorts, Others) on scroll events in `FulfillmentAccessibilityService`.
  - **App Usage Hours**: Queried from `UsageStatsManager.queryEvents()` via `UsageStatsHelper` for Today and Last 7 Days.
- **Focus Schedules (`FocusScheduleManager`)**:
  - Create, enable/disable, and delete recurring schedules (supports weekdays/weekends and overnight windows).
- **Calendar 15-Minute Pre-Event Prompt (`CalendarSyncManager`)**:
  - Reads upcoming events via `CalendarContract.Instances`, schedules an alarm 15 minutes before start time, and prompts the user via interactive notification (`Yes, Focus` / `Snooze 5m` / `Skip`) or `CalendarFocusPromptActivity` to auto-enable Focus Mode for the event duration.

## Build & Run
1. Open this folder (`/Users/kushalgupta/Documents/side_projects/fulfillment`) in **Android Studio** (JDK 17 + Android SDK 35).
2. Let Gradle sync (or run `./gradlew test` / `gradle assembleDebug` once JDK & Android SDK are configured).
3. Install on an Android device (API 26+) and grant permissions in the **Rules** tab:
   - Accessibility Service (`Fulfillment Focus & Short-Form Blocker`)
   - Usage Access
   - Calendar Read Access
   - Notifications & Exact Alarms
