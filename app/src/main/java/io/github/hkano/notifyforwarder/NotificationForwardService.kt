package io.github.hkano.notifyforwarder

import android.app.Notification
import android.content.pm.PackageManager
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

class NotificationForwardService : NotificationListenerService() {

    private val ioExecutor = Executors.newSingleThreadExecutor()

    // Track the most recent forwarded notification to suppress duplicates within DEDUP_WINDOW_MS
    private var lastSignature: String? = null
    private var lastForwardedAtMs: Long = 0L

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val notificationItem = sbn ?: return

        // Skip ongoing or persistent notifications (e.g., media playback, active downloads)
        if (notificationItem.isOngoing || (notificationItem.notification.flags and Notification.FLAG_ONGOING_EVENT) != 0) {
            return
        }

        // Skip group summary notifications to avoid duplicate entries
        if ((notificationItem.notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) {
            return
        }

        val packageName = notificationItem.packageName ?: return
        if (packageName == this.packageName) {
            return
        }

        if (Config.ALLOWED_PACKAGES.isNotEmpty() && packageName !in Config.ALLOWED_PACKAGES) {
            return
        }

        val extras = notificationItem.notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString().orEmpty()

        val combined = "$title\n$text"
        val combinedLower = combined.lowercase()

        if (Config.EXCLUDE_KEYWORDS.any { combined.contains(it, ignoreCase = true) }) {
            return
        }

        if (Config.INCLUDE_KEYWORDS.isNotEmpty()) {
            val matched = Config.INCLUDE_KEYWORDS.any { combinedLower.contains(it.lowercase()) }
            if (!matched) {
                return
            }
        }

        // Skip duplicate notifications arriving within DEDUP_WINDOW_MS
        val nowMs = SystemClock.elapsedRealtime()
        val signature = "$packageName|$title|$text"
        if (signature == lastSignature && (nowMs - lastForwardedAtMs) < DEDUP_WINDOW_MS) {
            return
        }
        lastSignature = signature
        lastForwardedAtMs = nowMs

        val appLabel = resolveAppLabel(packageName)
        val jsonPayload = buildJsonPayload(
            token = Config.WEBHOOK_TOKEN,
            app = appLabel,
            packageName = packageName,
            title = title,
            text = text
        )

        ioExecutor.execute {
            postJson(Config.WEBHOOK_URL, jsonPayload)
        }
    }

    private fun resolveAppLabel(packageName: String): String {
        return try {
            val info = packageManager.getApplicationInfo(packageName, 0)
            packageManager.getApplicationLabel(info).toString()
        } catch (_: PackageManager.NameNotFoundException) {
            packageName
        }
    }

    private fun buildJsonPayload(
        token: String,
        app: String,
        packageName: String,
        title: String,
        text: String
    ): String {
        return "{" +
            "\"token\":\"${escapeJson(token)}\"," +
            "\"app\":\"${escapeJson(app)}\"," +
            "\"packageName\":\"${escapeJson(packageName)}\"," +
            "\"title\":\"${escapeJson(title)}\"," +
            "\"text\":\"${escapeJson(text)}\"" +
            "}"
    }

    private fun escapeJson(value: String): String {
        val sb = StringBuilder(value.length)
        for (ch in value) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> {
                    if (ch.code < 0x20) {
                        sb.append(String.format("\\u%04x", ch.code))
                    } else {
                        sb.append(ch)
                    }
                }
            }
        }
        return sb.toString()
    }

    private fun postJson(targetUrl: String, jsonBody: String) {
        if (targetUrl.isBlank() || targetUrl.contains("example.com/webhook")) {
            Log.w(TAG, "WEBHOOK_URL is not configured.")
            return
        }

        var connection: HttpURLConnection? = null
        try {
            val url = URL(targetUrl)
            if (!url.protocol.equals("https", ignoreCase = true)) {
                Log.w(TAG, "Refusing non-HTTPS WEBHOOK_URL.")
                return
            }
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10_000
                readTimeout = 15_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }

            OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(jsonBody)
                writer.flush()
            }

            val code = connection.responseCode
            if (code !in 200..299) {
                val errBody = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                Log.e(TAG, "Webhook HTTP $code: $errBody")
            } else {
                Log.d(TAG, "Webhook sent successfully (HTTP $code)")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to post notification", e)
        } finally {
            connection?.disconnect()
        }
    }

    override fun onDestroy() {
        ioExecutor.shutdown()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "NotifyForwardService"
        private const val DEDUP_WINDOW_MS = 5_000L
    }
}
