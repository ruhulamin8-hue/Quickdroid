package app.dropwatch.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Small on-device store: the watchlist, the last best price seen per item, and the alert log. */
class WatchStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("dropwatch", Context.MODE_PRIVATE)

    fun items(): List<TrackedItem> = readArray("items") { o ->
        TrackedItem(
            id = o.getString("id"),
            name = o.getString("name"),
            targetPrice = o.optInt("target", 0),
            dropAlerts = o.optBoolean("dropAlerts", true),
        )
    }

    fun saveItems(items: List<TrackedItem>) {
        val arr = JSONArray()
        items.forEach {
            arr.put(
                JSONObject().put("id", it.id).put("name", it.name)
                    .put("target", it.targetPrice).put("dropAlerts", it.dropAlerts)
            )
        }
        prefs.edit().putString("items", arr.toString()).apply()
    }

    fun lastBest(): Map<String, Int> {
        val o = runCatching { JSONObject(prefs.getString("lastBest", "{}") ?: "{}") }
            .getOrDefault(JSONObject())
        return o.keys().asSequence().associateWith { o.getInt(it) }
    }

    fun saveLastBest(map: Map<String, Int>) {
        // Merge so a partial response doesn't forget other items.
        val merged = lastBest() + map
        val o = JSONObject()
        merged.forEach { (k, v) -> o.put(k, v) }
        prefs.edit().putString("lastBest", o.toString()).apply()
    }

    fun alerts(): List<PriceAlert> = readArray("alerts") { o ->
        PriceAlert(
            id = o.getString("id"),
            itemId = o.getString("itemId"),
            itemName = o.getString("itemName"),
            kind = AlertKind.valueOf(o.getString("kind")),
            store = o.getString("store"),
            from = o.getInt("from"),
            to = o.getInt("to"),
            timestamp = o.getLong("ts"),
        )
    }

    fun addAlerts(new: List<PriceAlert>) {
        val all = (new + alerts()).take(50)
        val arr = JSONArray()
        all.forEach {
            arr.put(
                JSONObject().put("id", it.id).put("itemId", it.itemId).put("itemName", it.itemName)
                    .put("kind", it.kind.name).put("store", it.store)
                    .put("from", it.from).put("to", it.to).put("ts", it.timestamp)
            )
        }
        prefs.edit().putString("alerts", arr.toString()).apply()
    }

    private fun <T> readArray(key: String, parse: (JSONObject) -> T): List<T> {
        val arr = runCatching { JSONArray(prefs.getString(key, "[]") ?: "[]") }.getOrDefault(JSONArray())
        return (0 until arr.length()).mapNotNull { runCatching { parse(arr.getJSONObject(it)) }.getOrNull() }
    }
}
