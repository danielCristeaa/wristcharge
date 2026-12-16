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
    const val CRITICAL_CHANNEL_ID = "watch_battery_critical"
    const val WATCH_HEALTH_CHANNEL_ID = "watch_monitoring_health"
    const val EXTRA_EXPAND_PERMISSIONS = "io.github.danielcristeaa.wristcharge.EXTRA_EXPAND_PERMISSIONS"
    const val CRITICAL_THRESHOLD_PERCENT = 15
    internal const val NOTIFICATION_ID_ALERT = 1001
    private const val NOTIFICATION_ID_TEST = 1002
    private const val NOTIFICATION_ID_STALE = 1003
    internal const val NOTIFICATION_ID_HIGH_CHARGE = 1004
    private const val REQUEST_CODE_STALE_OPEN = 1003

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Watch Battery Alerts",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Local battery threshold alerts from your paired Wear OS watch."
            }
            manager.createNotificationChannel(channel)
        }

        if (manager.isNotificationPolicyAccessGranted &&
            manager.getNotificationChannel(CRITICAL_CHANNEL_ID) == null
        ) {
            val criticalChannel = NotificationChannel(
                CRITICAL_CHANNEL_ID,
                "Watch Critical Battery Alerts",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Critical watch battery alerts (15% or lower) that can bypass Do Not Disturb."
                setBypassDnd(true)
            }
            manager.createNotificationChannel(criticalChannel)
        }

        if (manager.getNotificationChannel(WATCH_HEALTH_CHANNEL_ID) == null) {
            val healthChannel = NotificationChannel(
                WATCH_HEALTH_CHANNEL_ID,
                "Watch Monitoring Health",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Alerts when your paired watch stops reporting battery status."
            }
            manager.createNotificationChannel(healthChannel)
        }
    }

    fun isCriticalAlert(payload: AlertProtocol.BatteryAlertPayload): Boolean =
        payload.type == AlertProtocol.AlertType.LOW_BATTERY &&
            payload.triggeredThreshold <= CRITICAL_THRESHOLD_PERCENT

    fun resolveChannelId(
        payload: AlertProtocol.BatteryAlertPayload,
        bypassDndEnabled: Boolean,
        dndAccessGranted: Boolean,
    ): String =
        if (isCriticalAlert(payload) && bypassDndEnabled && dndAccessGranted) {
            CRITICAL_CHANNEL_ID
        } else {
            CHANNEL_ID
        }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    internal data class NotificationContent(
        val title: String,
        val body: String,
        val showSnoozeActions: Boolean,
    )

    internal fun buildNotificationContent(
        payload: AlertProtocol.BatteryAlertPayload,
        watchName: String? = null,
        isReminder: Boolean = false,
    ): NotificationContent {
        val label = watchName?.takeIf { it.isNotBlank() } ?: "Watch"
        return when {
            payload.type == AlertProtocol.AlertType.TEST -> NotificationContent(
                title = "WristCharge Test Alert",
                body = "Connection verified! $label battery is currently at ${payload.currentPercent}%.",
                showSnoozeActions = false,
            )
            payload.type == AlertProtocol.AlertType.HIGH_CHARGE -> NotificationContent(
                title = "$label Charged (${payload.triggeredThreshold}%)",
                body = "$label battery is at ${payload.currentPercent}%. Unplug to protect battery health.",
                showSnoozeActions = false,
            )
            isReminder -> NotificationContent(
                title = "$label Battery Reminder (${payload.triggeredThreshold}%)",
                body = "Reminder: $label battery was at ${payload.currentPercent}%. Time to charge.",
                showSnoozeActions = true,
            )
            else -> NotificationContent(
                title = "$label Battery Low (${payload.triggeredThreshold}%)",
                body = "$label battery is at ${payload.currentPercent}%. Time to charge.",
                showSnoozeActions = true,
            )
        }
    }

    internal fun resolveNotificationId(payload: AlertProtocol.BatteryAlertPayload): Int =
        when (payload.type) {
            AlertProtocol.AlertType.TEST -> NOTIFICATION_ID_TEST
            AlertProtocol.AlertType.HIGH_CHARGE -> NOTIFICATION_ID_HIGH_CHARGE
            AlertProtocol.AlertType.LOW_BATTERY -> NOTIFICATION_ID_ALERT
        }

    fun showBatteryAlert(
        context: Context,
        payload: AlertProtocol.BatteryAlertPayload,
        watchName: String? = null,
        isReminder: Boolean = false,
        bypassDndEnabled: Boolean = false,
    ) {
        ensureChannel(context)
        if (!hasNotificationPermission(context)) return

        val dndAccessGranted = PermissionsHealthChecker.isNotificationPolicyAccessGranted(context)
        val channelId = resolveChannelId(
            payload = payload,
            bypassDndEnabled = bypassDndEnabled,
            dndAccessGranted = dndAccessGranted,
        )

        val content = buildNotificationContent(
            payload = payload,
            watchName = watchName,
            isReminder = isReminder,
        )

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_watch_battery)
            .setContentTitle(content.title)
            .setContentText(content.body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(
                if (channelId == CRITICAL_CHANNEL_ID) {
                    NotificationCompat.CATEGORY_ALARM
                } else {
                    NotificationCompat.CATEGORY_STATUS
                },
            )
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        if (content.showSnoozeActions) {
            SnoozeOption.entries.forEach { option ->
                val snoozeIntent = SnoozeAlertReceiver.createIntent(
                    context = context,
                    option = option,
                    payload = payload,
                    watchName = watchName,
                )
                val snoozePendingIntent = PendingIntent.getBroadcast(
                    context,
                    option.requestCode,
                    snoozeIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                builder.addAction(0, option.actionLabel, snoozePendingIntent)
            }
        }

        val id = resolveNotificationId(payload)
        try {
            NotificationManagerCompat.from(context).notify(id, builder.build())
        } catch (_: SecurityException) {
            // Permission revoked at runtime.
        }
    }

    internal fun buildWatchStaleNotificationContent(
        watchName: String?,
        hoursSinceLastCheck: Int,
    ): NotificationContent {
        val label = watchName?.takeIf { it.isNotBlank() } ?: "your watch"
        val safeHours = hoursSinceLastCheck.coerceAtLeast(1)
        return NotificationContent(
            title = "Watch monitoring may be asleep",
            body = "WristCharge hasn't heard from $label in over ${safeHours}h. Your watch may have put it to sleep. Tap for fix steps.",
            showSnoozeActions = false,
        )
    }

    fun showWatchStaleNotification(
        context: Context,
        watchName: String?,
        hoursSinceLastCheck: Int,
    ) {
        ensureChannel(context)
        if (!hasNotificationPermission(context)) return

        val content = buildWatchStaleNotificationContent(
            watchName = watchName,
            hoursSinceLastCheck = hoursSinceLastCheck,
        )

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_EXPAND_PERMISSIONS, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            REQUEST_CODE_STALE_OPEN,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(context, WATCH_HEALTH_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_watch_battery)
            .setContentTitle(content.title)
            .setContentText(content.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content.body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_STALE, builder.build())
        } catch (_: SecurityException) {
            // Permission revoked at runtime.
        }
    }

    fun cancelWatchStaleNotification(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID_STALE)
    }

    fun cancelBatteryAlert(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID_ALERT)
    }
}
