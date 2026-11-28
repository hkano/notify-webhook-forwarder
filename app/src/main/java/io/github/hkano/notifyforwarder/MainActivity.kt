package io.github.hkano.notifyforwarder

import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        statusText = TextView(this).apply {
            textSize = 16f
            setPadding(48, 48, 48, 32)
        }

        val openSettingsButton = Button(this).apply {
            text = "Open Notification Access Settings"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 64, 32, 32)
            addView(statusText)
            addView(openSettingsButton)
        }

        setContentView(layout)
    }

    override fun onResume() {
        super.onResume()
        val enabled = isNotificationListenerEnabled()
        statusText.text = if (enabled) {
            "Status: Notification access is enabled."
        } else {
            "Status: Notification access is disabled.\nTap the button below to enable it."
        }
    }

    private fun isNotificationListenerEnabled(): Boolean {
        val flat = Settings.Secure.getString(contentResolver, "enabled_notification_listeners") ?: return false
        val targetComponent = ComponentName(this, NotificationForwardService::class.java).flattenToString()
        return flat.split(":").any { it.equals(targetComponent, ignoreCase = true) }
    }
}
