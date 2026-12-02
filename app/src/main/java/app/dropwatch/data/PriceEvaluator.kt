package app.dropwatch.data

import java.util.UUID

/**
 * Decides when a price change deserves a notification.
 * Used by both the foreground refresh loop and the background worker so they agree.
 */
object PriceEvaluator {

    /** Fraction of the previous best price a drop must reach to count, in percent. */
    private const val DROP_THRESHOLD_PERCENT = 3.0

    fun bestMap(quotes: List<Quote>): Map<String, Int> =
        quotes.mapNotNull { q -> q.best?.let { q.itemId to it.price } }.toMap()

    fun evaluate(
        items: List<TrackedItem>,
        quotes: List<Quote>,
        lastBest: Map<String, Int>,
        now: Long = System.currentTimeMillis(),
    ): List<PriceAlert> {
        val byId = quotes.associateBy { it.itemId }
        return items.mapNotNull { item ->
            val best = byId[item.id]?.best ?: return@mapNotNull null
            // No earlier price means this is the first sighting: remember it, don't alert.
            val prev = lastBest[item.id] ?: return@mapNotNull null

            val crossedTarget = item.targetPrice > 0 &&
                best.price <= item.targetPrice && prev > item.targetPrice
            val droppedEnough = item.dropAlerts && best.price < prev &&
                (prev - best.price) * 100.0 / prev >= DROP_THRESHOLD_PERCENT

            when {
                crossedTarget -> alert(item, AlertKind.TARGET, best, prev, now)
                droppedEnough -> alert(item, AlertKind.DROP, best, prev, now)
                else -> null
            }
        }
    }

    private fun alert(item: TrackedItem, kind: AlertKind, best: StorePrice, from: Int, now: Long) =
        PriceAlert(
            id = UUID.randomUUID().toString(),
            itemId = item.id,
            itemName = item.name,
            kind = kind,
            store = best.store,
            from = from,
            to = best.price,
            timestamp = now,
        )
}
