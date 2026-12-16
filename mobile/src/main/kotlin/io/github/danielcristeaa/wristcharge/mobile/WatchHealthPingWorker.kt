package io.github.danielcristeaa.wristcharge.mobile

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.danielcristeaa.wristcharge.shared.WatchStalenessEvaluator
import kotlinx.coroutines.delay
import java.util.concurrent.TimeUnit

/**
 * Periodically pings connected watches over the Wearable MessageClient so Play Services wakes
 * the watch app even if OEM Sleeping Apps or Doze deferred the watch's own WorkManager job.
 * When a connected watch stops responding past the staleness window, posts a rate-limited phone
 * notification with recovery guidance.
 */
class WatchHealthPingWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val nodes = runCatching {
            MobileSettingsSync.pingWatch(applicationContext)
        }.getOrElse { emptyList() }

        if (nodes.isEmpty()) {
            return Result.success()
        }

        delay(PING_RESPONSE_WAIT_MS)
        runCatching { MobileSettingsSync.syncWatchHealthFromDataLayer(applicationContext) }

        var state = MobilePreferences.getState(applicationContext)
        val nowMs = System.currentTimeMillis()
        if (state.watchLastCheckTimestampMs == null) {
            MobilePreferences.recordUnansweredPingIfAbsent(applicationContext, nowMs)
            state = MobilePreferences.getState(applicationContext)
        }

        val effectiveLastCheck = state.watchLastCheckTimestampMs ?: state.firstUnansweredPingAtMs
        val evaluation = WatchStalenessEvaluator.evaluate(
            watchConnected = true,
            watchMonitoringEnabled = state.watchMonitoringEnabled,
            watchLastCheckTimestampMs = effectiveLastCheck,
            lastStalenessNotifiedAtMs = state.lastStalenessNotifiedAtMs,
            nowMs = nowMs,
        )

        if (evaluation.shouldNotify) {
            NotificationHelper.showWatchStaleNotification(
                context = applicationContext,
                watchName = nodes.firstOrNull()?.displayName,
                hoursSinceLastCheck = evaluation.hoursSinceLastCheck ?: 2,
            )
            MobilePreferences.recordStalenessNotified(applicationContext, nowMs)
        } else if (!evaluation.isStale) {
            NotificationHelper.cancelWatchStaleNotification(applicationContext)
        }

        return Result.success()
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "wristcharge_watch_health_ping"
        private const val PING_INTERVAL_MINUTES = 30L
        private const val PING_RESPONSE_WAIT_MS = 5_000L

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<WatchHealthPingWorker>(
                PING_INTERVAL_MINUTES,
                TimeUnit.MINUTES,
            ).build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
    }
}
