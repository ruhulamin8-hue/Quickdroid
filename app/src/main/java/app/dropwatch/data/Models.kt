package app.dropwatch.data

/** One store's current offer for an item. */
data class StorePrice(
    val store: String,
    val price: Int,
    val inStock: Boolean,
    val url: String,
)

/** All store offers for one tracked item at one moment. */
data class Quote(
    val itemId: String,
    val prices: List<StorePrice>,
) {
    /** Cheapest in-stock offer, or null when nothing is in stock. */
    val best: StorePrice? get() = prices.filter { it.inStock }.minByOrNull { it.price }
}

/** An item the person is watching. A targetPrice of 0 means "not set yet". */
data class TrackedItem(
    val id: String,
    val name: String,
    val targetPrice: Int,
    val dropAlerts: Boolean = true,
)

enum class AlertKind { TARGET, DROP }

data class PriceAlert(
    val id: String,
    val itemId: String,
    val itemName: String,
    val kind: AlertKind,
    val store: String,
    val from: Int,
    val to: Int,
    val timestamp: Long,
)
