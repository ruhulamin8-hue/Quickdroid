package app.dropwatch

import android.app.Application
import app.dropwatch.work.Notifier
import app.dropwatch.work.PriceCheckWorker

class DropwatchApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Notifier.createChannel(this)
        PriceCheckWorker.schedule(this)
    }
}
