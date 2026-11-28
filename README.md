# notify-webhook-forwarder

Minimal Android notification listener that filters incoming notifications and forwards matching ones to a custom HTTPS webhook endpoint.

## Features

- Listens to Android notifications using NotificationListenerService
- Filters by package name, include keywords, and exclude keywords
- Ignores ongoing/persistent notifications
- Sends JSON payloads over HTTPS POST on a background thread
- Minimal permissions (INTERNET and BIND_NOTIFICATION_LISTENER_SERVICE only)

## Setup

1. Copy Config.kt.example to Config.kt (ignored by Git via .gitignore).
2. Set WEBHOOK_URL, WEBHOOK_TOKEN, and the filter lists in Config.kt.
3. Build and install the debug APK (./gradlew assembleDebug or ./gradlew installDebug).
4. Enable Notification access for the app in Android Settings.

## Filtering

- Skips ongoing/persistent notifications (isOngoing / FLAG_ONGOING_EVENT) and notifications from this app itself.
- ALLOWED_PACKAGES: When non-empty, only forwards notifications matching these package names.
- EXCLUDE_KEYWORDS: Skips notifications whose title or text contains any listed keyword (case-insensitive).
- INCLUDE_KEYWORDS: When non-empty, forwards only notifications containing at least one listed keyword (case-insensitive).

## Payload Format

{
  "token": "YOUR_SECRET_TOKEN",
  "app": "App Name",
  "packageName": "com.example.app",
  "title": "Notification Title",
  "text": "Notification Body"
}
