package io.github.danielcristeaa.wristcharge.mobile

import android.app.Activity
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import io.github.danielcristeaa.wristcharge.shared.WatchStalenessEvaluator

enum class OverallHealth {
    HEALTHY,
    ATTENTION_RECOMMENDED,
    ACTION_NEEDED,
}

enum class PermissionStatus {
    GOOD,
    WARNING,
    ERROR,
    OPTIONAL,
}

data class PermissionsHealthState(
    val notificationsGranted: Boolean,
    val batteryUnrestricted: Boolean,
    val dndAccessGranted: Boolean,
    val watchBatteryUnrestricted: Boolean? = null,
    val isWatchStale: Boolean = false,
    val watchManufacturer: String? = null,
) {
    val watchBackgroundStatus: PermissionStatus
        get() = when {
            isWatchStale -> PermissionStatus.WARNING
            WatchStalenessEvaluator.isSamsungManufacturer(watchManufacturer) ->
                if (watchBatteryUnrestricted != null) PermissionStatus.GOOD else PermissionStatus.OPTIONAL
            watchBatteryUnrestricted == false -> PermissionStatus.WARNING
            watchBatteryUnrestricted == true -> PermissionStatus.GOOD
            else -> PermissionStatus.OPTIONAL
        }

    val overallHealth: OverallHealth
        get() = when {
            !notificationsGranted -> OverallHealth.ACTION_NEEDED
            !batteryUnrestricted || watchBackgroundStatus == PermissionStatus.WARNING ->
                OverallHealth.ATTENTION_RECOMMENDED
            else -> OverallHealth.HEALTHY
        }

    val requiredReadyCount: Int
        get() = (if (notificationsGranted) 1 else 0) + (if (batteryUnrestricted) 1 else 0)

    val requiredTotalCount: Int
        get() = 2

    val notificationsStatus: PermissionStatus
        get() = if (notificationsGranted) PermissionStatus.GOOD else PermissionStatus.ERROR

    val batteryStatus: PermissionStatus
        get() = if (batteryUnrestricted) PermissionStatus.GOOD else PermissionStatus.WARNING

    fun dndStatus(criticalDndBypassEnabled: Boolean): PermissionStatus = when {
        dndAccessGranted -> PermissionStatus.GOOD
        criticalDndBypassEnabled -> PermissionStatus.ERROR
        else -> PermissionStatus.OPTIONAL
    }

    fun issuesToFixCount(criticalDndBypassEnabled: Boolean): Int {
        val statuses = listOf(
            notificationsStatus,
            batteryStatus,
            dndStatus(criticalDndBypassEnabled),
            watchBackgroundStatus,
        )
        return statuses.count { it == PermissionStatus.WARNING || it == PermissionStatus.ERROR }
    }

    fun readySummary(criticalDndBypassEnabled: Boolean): Pair<Int, Int> {
        val includeDnd = dndAccessGranted || criticalDndBypassEnabled
        val includeWatch = watchBackgroundStatus != PermissionStatus.OPTIONAL
        val ready = requiredReadyCount +
            (if (includeDnd && dndAccessGranted) 1 else 0) +
            (if (includeWatch && watchBackgroundStatus == PermissionStatus.GOOD) 1 else 0)
        val total = requiredTotalCount +
            (if (includeDnd) 1 else 0) +
            (if (includeWatch) 1 else 0)
        return ready to total
    }
}

object PermissionsHealthChecker {
    fun check(context: Context): PermissionsHealthState = PermissionsHealthState(
        notificationsGranted = NotificationHelper.hasNotificationPermission(context) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled(),
        batteryUnrestricted = isIgnoringBatteryOptimizations(context),
        dndAccessGranted = isNotificationPolicyAccessGranted(context),
    )

    fun watchBatteryGuidance(manufacturer: String?, isStale: Boolean): String {
        val base = if (WatchStalenessEvaluator.isSamsungManufacturer(manufacturer)) {
            "Galaxy Wearable → Watch settings → Battery → Background usage limits → Never sleeping apps → WristCharge"
        } else {
            "On watch: Settings → Apps → WristCharge → Battery → Unrestricted"
        }
        return if (isStale) {
            "Watch hasn't checked in recently. $base"
        } else {
            base
        }
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return powerManager.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun isNotificationPolicyAccessGranted(context: Context): Boolean {
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return false
        return notificationManager.isNotificationPolicyAccessGranted
    }
}

object PermissionsDeepLinks {
    fun openNotificationSettings(context: Context) {
        val primary = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
        startActivitySafely(context, primary, appDetailsIntent(context))
    }

    fun openBatterySettings(context: Context) {
        openAppDetails(context)
    }

    fun openDndAccessSettings(context: Context) {
        val primary = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
        startActivitySafely(context, primary, appDetailsIntent(context))
    }

    fun openAppDetails(context: Context) {
        startActivitySafely(context, appDetailsIntent(context), null)
    }

    private fun appDetailsIntent(context: Context): Intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null),
    )

    private fun startActivitySafely(context: Context, primary: Intent, fallback: Intent?) {
        if (tryStartActivity(context, primary)) return
        if (fallback != null) {
            tryStartActivity(context, fallback)
        }
    }

    private fun tryStartActivity(context: Context, intent: Intent): Boolean {
        val launchIntent = Intent(intent).apply {
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        return try {
            context.startActivity(launchIntent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }
}
