package app.dropwatch.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.dropwatch.data.PriceAlert
import app.dropwatch.data.PriceEvaluator
import app.dropwatch.data.PriceSource
import app.dropwatch.data.Quote
import app.dropwatch.data.TrackedItem
import app.dropwatch.data.WatchStore
import app.dropwatch.work.Notifier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class UiState(
    val items: List<TrackedItem> = emptyList(),
    val quotes: Map<String, Quote> = emptyMap(),
    val alerts: List<PriceAlert> = emptyList(),
    val lastChecked: Long = 0L,
    val message: String? = null,
)

class DropwatchViewModel(app: Application) : AndroidViewModel(app) {

    private val store = WatchStore(app)
    private val source = PriceSource.create()

    private val _ui = MutableStateFlow(UiState(items = store.items(), alerts = store.alerts()))
    val ui: StateFlow<UiState> = _ui.asStateFlow()

    /** Fetches fresh prices, raises alerts and updates the screen. Safe to call often. */
    fun refresh() {
        val items = _ui.value.items
        if (items.isEmpty()) return
        viewModelScope.launch {
            try {
                val quotes = source.quotes(items)
                val alerts = PriceEvaluator.evaluate(items, quotes, store.lastBest())
                store.saveLastBest(PriceEvaluator.bestMap(quotes))

                if (alerts.isNotEmpty()) {
                    store.addAlerts(alerts)
                    alerts.forEach { Notifier.show(getApplication(), it) }
                }

                val byId = quotes.associateBy { it.itemId }
                _ui.update { state ->
                    // Items added from a shared link start with no target: default to 10% under today's best.
                    // Applied to the current list so edits made during the fetch aren't overwritten.
                    val current = state.items.map { item ->
                        val best = byId[item.id]?.best
                        if (item.targetPrice <= 0 && best != null) item.copy(targetPrice = (best.price * 0.9).toInt())
                        else item
                    }
                    state.copy(
                        items = current,
                        quotes = byId,
                        alerts = store.alerts(),
                        lastChecked = System.currentTimeMillis(),
                        message = null,
                    )
                }
                store.saveItems(_ui.value.items)
            } catch (e: Exception) {
                _ui.update { it.copy(message = "Couldn't reach the price service. Will retry.") }
            }
        }
    }

    fun addFromLink(url: String) {
        viewModelScope.launch {
            val item = try { source.resolve(url) } catch (e: Exception) { null }
            if (item == null) {
                _ui.update { it.copy(message = "That link isn't from a store Dropwatch supports yet.") }
                return@launch
            }
            if (_ui.value.items.any { it.id == item.id }) {
                _ui.update { it.copy(message = "Already on your watchlist.") }
                return@launch
            }
            val items = _ui.value.items + item
            store.saveItems(items)
            _ui.update { it.copy(items = items, message = "Added ${item.name}.") }
            refresh()
        }
    }

    fun remove(id: String) {
        val items = _ui.value.items.filterNot { it.id == id }
        store.saveItems(items)
        _ui.update { it.copy(items = items) }
    }

    fun setTarget(id: String, price: Int) = edit(id) { it.copy(targetPrice = price) }

    fun setDropAlerts(id: String, enabled: Boolean) = edit(id) { it.copy(dropAlerts = enabled) }

    fun consumeMessage() = _ui.update { it.copy(message = null) }

    private fun edit(id: String, change: (TrackedItem) -> TrackedItem) {
        val items = _ui.value.items.map { if (it.id == id) change(it) else it }
        store.saveItems(items)
        _ui.update { it.copy(items = items) }
    }
}
