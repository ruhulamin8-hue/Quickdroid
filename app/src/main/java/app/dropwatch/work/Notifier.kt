package app.dropwatch.work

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
import app.dropwatch.MainActivity
import app.dropwatch.R
import app.dropwatch.data.AlertKind
import app.dropwatch.data.PriceAlert
import app.dropwatch.ui.formatInr

object Notifier {
    const val CHANNEL = "price_drops"

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val channel = NotificationChannel(CHANNEL, "Price drops", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Alerts when a tracked item gets cheaper"
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun show(context: Context, alert: PriceAlert) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) return

        val open = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_ITEM_ID, alert.itemId)
        }
        val pending = PendingIntent.getActivity(
            context, alert.itemId.hashCode(), open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val title = when (alert.kind) {
            AlertKind.TARGET -> "Target reached: ${alert.itemName}"
            AlertKind.DROP -> "Price drop: ${alert.itemName}"
        }
        val text = "${alert.store} is now ${formatInr(alert.to)} (was ${formatInr(alert.from)})"

        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(alert.itemId.hashCode(), notification)
    }
}
