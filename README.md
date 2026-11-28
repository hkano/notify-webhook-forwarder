# notify-webhook-forwarder

Minimal Android notification listener that filters incoming notifications and forwards matching ones to a custom HTTPS webhook endpoint.

## Features

- Listens to Android notifications using `NotificationListenerService`
- Filters by package name, include keywords, and exclude keywords
- Ignores ongoing/persistent notifications
- Sends JSON payloads over HTTPS POST on a background thread
- Minimal permissions (`INTERNET` and `BIND_NOTIFICATION_LISTENER_SERVICE` only)

## Payload Format

```json
{
  "token": "YOUR_SECRET_TOKEN",
  "app": "App Name",
  "packageName": "com.example.app",
  "title": "Notification Title",
  "text": "Notification Body"
}
