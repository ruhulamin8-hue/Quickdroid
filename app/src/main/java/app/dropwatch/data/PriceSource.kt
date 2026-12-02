package app.dropwatch.data

import app.dropwatch.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import kotlin.math.abs
import kotlin.random.Random

/**
 * Where prices come from. The app only talks to this interface.
 *
 * Retail sites don't offer one public "price of everything" API, so the real implementation
 * calls a small service you run (see README) that pulls prices from each store's official
 * affiliate or partner feed.
 */
interface PriceSource {
    suspend fun quotes(items: List<TrackedItem>): List<Quote>

    /** Turns a shared product link into an item to track, or null if the link isn't recognised. */
    suspend fun resolve(url: String): TrackedItem?

    companion object {
        fun create(): PriceSource =
            if (BuildConfig.PRICE_API_URL.isBlank()) FakePriceSource()
            else HttpPriceSource(BuildConfig.PRICE_API_URL)

        private val HOSTS = mapOf(
            "amazon" to "Amazon",
            "flipkart" to "Flipkart",
            "myntra" to "Myntra",
            "ajio" to "Ajio",
            "croma" to "Croma",
            "reliancedigital" to "Reliance Digital",
        )

        /** "https://www.myntra.com/..." -> "Myntra", or null for an unknown store. */
        fun storeFromUrl(url: String): String? {
            val host = runCatching { URI(url).host }.getOrNull()?.lowercase() ?: return null
            return HOSTS.entries.firstOrNull { host.contains(it.key) }?.value
        }
    }
}

/** Talks to your price service. Contract is documented in README.md. */
class HttpPriceSource(private val baseUrl: String) : PriceSource {

    override suspend fun quotes(items: List<TrackedItem>): List<Quote> = withContext(Dispatchers.IO) {
        if (items.isEmpty()) return@withContext emptyList()
        val ids = items.joinToString(",") { URLEncoder.encode(it.id, "UTF-8") }
        val root = JSONObject(request("$baseUrl/v1/quotes?ids=$ids", null))
        val quotes = root.getJSONArray("quotes")
        (0 until quotes.length()).map { i ->
            val q = quotes.getJSONObject(i)
            val prices = q.getJSONArray("prices")
            Quote(
                itemId = q.getString("itemId"),
                prices = (0 until prices.length()).map { j ->
                    val p = prices.getJSONObject(j)
                    StorePrice(
                        store = p.getString("store"),
                        price = p.getInt("price"),
                        inStock = p.optBoolean("inStock", true),
                        url = p.optString("url"),
                    )
                },
            )
        }
    }

    override suspend fun resolve(url: String): TrackedItem? = withContext(Dispatchers.IO) {
        val body = JSONObject().put("url", url).toString()
        val reply = runCatching { JSONObject(request("$baseUrl/v1/items", body)) }.getOrNull()
            ?: return@withContext null
        TrackedItem(id = reply.getString("id"), name = reply.getString("name"), targetPrice = 0)
    }

    private fun request(url: String, jsonBody: String?): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 8_000
            conn.readTimeout = 8_000
            conn.setRequestProperty("Accept", "application/json")
            if (jsonBody != null) {
                conn.requestMethod = "POST"
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                conn.outputStream.use { it.write(jsonBody.toByteArray()) }
            }
            if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}

/** Simulated market so the app runs end to end without a backend. */
class FakePriceSource : PriceSource {

    override suspend fun quotes(items: List<TrackedItem>): List<Quote> =
        items.map { item ->
            val prices = STORES.map { store ->
                val current = market.getOrPut(item.id to store) { startingPrice(item.id, store) }
                val roll = Random.nextDouble()
                val change = if (roll < 0.10) -(0.02 + Random.nextDouble() * 0.045)
                else (Random.nextDouble() - 0.5) * 0.012
                val next = (current * (1 + change)).toInt().coerceAtLeast(99)
                market[item.id to store] = next
                StorePrice(store, next, inStock = true, url = "https://www.google.com/search?q=$store+${URLEncoder.encode(item.name, "UTF-8")}")
            }
            Quote(item.id, prices)
        }

    override suspend fun resolve(url: String): TrackedItem? {
        val store = PriceSource.storeFromUrl(url) ?: return null
        return TrackedItem(id = "item-${abs(url.hashCode())}", name = "Item from $store", targetPrice = 0)
    }

    private fun startingPrice(itemId: String, store: String): Int {
        val base = 999 + abs(itemId.hashCode() % 40) * 1000
        val spread = 0.96 + (abs((itemId + store).hashCode()) % 80) / 1000.0
        return (base * spread).toInt()
    }

    private companion object {
        val STORES = listOf("Amazon", "Flipkart", "Myntra", "Croma")
        // Shared across instances so the worker and the screen see the same market.
        val market = HashMap<Pair<String, String>, Int>()
    }
}
