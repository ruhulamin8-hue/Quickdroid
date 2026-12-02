package app.dropwatch.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.dropwatch.data.PriceEvaluator
import app.dropwatch.data.PriceSource
import app.dropwatch.data.WatchStore
import java.util.concurrent.TimeUnit

/**
 * Checks prices while the app is closed and posts a notification for any drop.
 * Android won't run periodic work more often than every 15 minutes. For faster alerts,
 * have your server send a push message (see README, "Faster alerts").
 */
class PriceCheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val store = WatchStore(applicationContext)
        val items = store.items()
        if (items.isEmpty()) return Result.success()

        val quotes = try {
            PriceSource.create().quotes(items)
        } catch (e: Exception) {
            return Result.retry()
        }

        val alerts = PriceEvaluator.evaluate(items, quotes, store.lastBest())
        store.saveLastBest(PriceEvaluator.bestMap(quotes))
        if (alerts.isNotEmpty()) {
            store.addAlerts(alerts)
            alerts.forEach { Notifier.show(applicationContext, it) }
        }
        return Result.success()
    }

    companion object {
        private const val UNIQUE_NAME = "price-check"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<PriceCheckWorker>(15, TimeUnit.MINUTES)
                .setConstraints(
                    Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
                )
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(UNIQUE_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
