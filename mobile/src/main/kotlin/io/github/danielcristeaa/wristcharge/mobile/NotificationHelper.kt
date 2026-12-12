package io.github.danielcristeaa.wristcharge.mobile

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import io.github.danielcristeaa.wristcharge.R
import io.github.danielcristeaa.wristcharge.shared.AlertProtocol

object NotificationHelper {
    const val CHANNEL_ID = "watch_battery_alerts"
    private const val NOTIFICATION_ID_ALERT = 1001
    private const val NOTIFICATION_ID_TEST = 1002

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            "Watch Battery Alerts",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Local battery threshold alerts from your paired Wear OS watch."
        }
        manager.createNotificationChannel(channel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun showBatteryAlert(
        context: Context,
        payload: AlertProtocol.BatteryAlertPayload,
        watchName: String? = null,
    ) {
        ensureChannel(context)
        if (!hasNotificationPermission(context)) return

        val label = watchName?.takeIf { it.isNotBlank() } ?: "Watch"
        val title = if (payload.isTest) {
            "WristCharge Test Alert"
        } else {
            "$label Battery Low (${payload.triggeredThreshold}%)"
        }
        val body = if (payload.isTest) {
            "Connection verified! $label battery is currently at ${payload.currentPercent}%."
        } else {
            "$label battery is at ${payload.currentPercent}%. Time to charge."
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_watch_battery)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        val id = if (payload.isTest) NOTIFICATION_ID_TEST else NOTIFICATION_ID_ALERT
        NotificationManagerCompat.from(context).notify(id, notification)
    }
}
