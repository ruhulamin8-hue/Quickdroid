package app.dropwatch.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.material3.AlertDialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.dropwatch.data.AlertKind
import app.dropwatch.data.PriceAlert
import app.dropwatch.data.Quote
import app.dropwatch.data.TrackedItem
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.util.Date

@Composable
fun App(viewModel: DropwatchViewModel, openItemId: String?, onOpened: () -> Unit) {
    val ui by viewModel.ui.collectAsState()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var detailId by rememberSaveable { mutableStateOf<String?>(null) }
    var showAdd by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    // Opening from a notification jumps straight to that item.
    LaunchedEffect(openItemId) {
        if (openItemId != null) {
            detailId = openItemId
            onOpened()
        }
    }

    // Foreground polling: refresh every 10 seconds while the screen is visible.
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                viewModel.refresh()
                delay(10_000)
            }
        }
    }

    LaunchedEffect(ui.message) {
        ui.message?.let {
            snackbar.showSnackbar(it)
            viewModel.consumeMessage()
        }
    }

    BackHandler(enabled = detailId != null) { detailId = null }

    val detail = detailId?.let { id -> ui.items.firstOrNull { it.id == id } }
    if (detail != null) {
        DetailScreen(
            item = detail,
            quote = ui.quotes[detail.id],
            onBack = { detailId = null },
            onTarget = { viewModel.setTarget(detail.id, it) },
            onDropAlerts = { viewModel.setDropAlerts(detail.id, it) },
            onRemove = { viewModel.remove(detail.id); detailId = null },
        )
        return
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == 0, onClick = { tab = 0 },
                    icon = { Icon(Icons.Default.Visibility, contentDescription = null) },
                    label = { Text("Watchlist") },
                )
                NavigationBarItem(
                    selected = tab == 1, onClick = { tab = 1 },
                    icon = { Icon(Icons.Default.Notifications, contentDescription = null) },
                    label = { Text("Alerts") },
                )
            }
        },
        floatingActionButton = {
            if (tab == 0) {
                ExtendedFloatingActionButton(
                    onClick = { showAdd = true },
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text("Add item") },
                )
            }
        },
    ) { padding ->
        Surface(Modifier.fillMaxSize().padding(padding), color = MaterialTheme.colorScheme.background) {
            when (tab) {
                0 -> WatchlistScreen(ui.items, ui.quotes, ui.lastChecked) { detailId = it }
                else -> AlertsScreen(ui.alerts) { detailId = it }
            }
        }
    }

    if (showAdd) {
        AddDialog(
            onDismiss = { showAdd = false },
            onAdd = { viewModel.addFromLink(it); showAdd = false },
        )
    }
}

@Composable
private fun WatchlistScreen(
    items: List<TrackedItem>,
    quotes: Map<String, Quote>,
    lastChecked: Long,
    onOpen: (String) -> Unit,
) {
    if (items.isEmpty()) {
        EmptyState(
            "Nothing on your watchlist",
            "Share a product link from Amazon, Flipkart or Myntra to Dropwatch, or tap Add item.",
        )
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            val checked = if (lastChecked == 0L) "Checking prices…"
            else "Checked ${DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(lastChecked))}"
            Text(
                "${items.size} watched · $checked",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        items(items, key = { it.id }) { item ->
            ItemCard(item, quotes[item.id], onClick = { onOpen(item.id) })
        }
    }
}

@Composable
private fun ItemCard(item: TrackedItem, quote: Quote?, onClick: () -> Unit) {
    val best = quote?.best
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(item.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (best != null) "Best at ${best.store}" else "Waiting for prices",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (best != null) {
                    Text(formatInr(best.price), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
            }
            if (best != null && item.targetPrice > 0) {
                val hit = best.price <= item.targetPrice
                // Progress runs from "20% above target" down to the target itself.
                val ceiling = item.targetPrice * 1.2f
                val progress = ((ceiling - best.price) / (ceiling - item.targetPrice)).coerceIn(0f, 1f)
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (hit) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                        Text("Target reached", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    } else {
                        Text(
                            "${formatInr(best.price - item.targetPrice)} above ${formatInr(item.targetPrice)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DetailScreen(
    item: TrackedItem,
    quote: Quote?,
    onBack: () -> Unit,
    onTarget: (Int) -> Unit,
    onDropAlerts: (Boolean) -> Unit,
    onRemove: () -> Unit,
) {
    val context = LocalContext.current
    var targetText by remember(item.id) { mutableStateOf(item.targetPrice.takeIf { it > 0 }?.toString().orEmpty()) }
    val best = quote?.best

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(item.name, maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                if (best != null) {
                    Text(formatInr(best.price), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                    Text("Lowest at ${best.store}", style = MaterialTheme.typography.bodyMedium)
                } else {
                    Text("Waiting for prices…")
                }
            }
            item { Text("Compare stores", style = MaterialTheme.typography.titleMedium) }
            val rows = quote?.prices.orEmpty().sortedWith(compareBy({ !it.inStock }, { it.price }))
            items(rows, key = { it.store }) { offer ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(offer.store, fontWeight = FontWeight.SemiBold)
                        if (!offer.inStock) Text("Out of stock", style = MaterialTheme.typography.bodySmall)
                    }
                    if (offer.inStock) {
                        if (offer == best) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = "Lowest price", modifier = Modifier.padding(end = 4.dp))
                        }
                        Text(formatInr(offer.price), fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.width(12.dp))
                    OutlinedButton(
                        enabled = offer.inStock && offer.url.isNotBlank(),
                        onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(offer.url))) },
                    ) { Text("Visit") }
                }
            }
            item {
                Text("Your alert", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = targetText,
                    onValueChange = { text -> targetText = text.filter(Char::isDigit).take(8) },
                    label = { Text("Alert me at or below (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    enabled = targetText.toIntOrNull()?.let { it > 0 } == true,
                    onClick = { targetText.toIntOrNull()?.let(onTarget) },
                ) { Text("Save target") }
            }
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Also alert on drops of 3% or more", Modifier.weight(1f))
                    Switch(checked = item.dropAlerts, onCheckedChange = onDropAlerts)
                }
            }
            item {
                TextButton(onClick = onRemove) {
                    Text("Remove from watchlist", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun AlertsScreen(alerts: List<PriceAlert>, onOpen: (String) -> Unit) {
    if (alerts.isEmpty()) {
        EmptyState("No alerts yet", "When a watched item hits your target or gets cheaper, it appears here.")
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(alerts, key = { it.id }) { alert ->
            val title = when (alert.kind) {
                AlertKind.TARGET -> "Target reached on ${alert.itemName}"
                AlertKind.DROP -> "${alert.store} dropped ${alert.itemName}"
            }
            Card(Modifier.fillMaxWidth().clickable { onOpen(alert.itemId) }) {
                Column(Modifier.padding(14.dp)) {
                    Text(title, fontWeight = FontWeight.SemiBold)
                    Text(
                        "${formatInr(alert.from)} → ${formatInr(alert.to)} at ${alert.store}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(alert.timestamp)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyState(title: String, body: String) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun AddDialog(onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    var link by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add an item") },
        text = {
            Column {
                Text("Paste a product link from Amazon, Flipkart, Myntra, Ajio, Croma or Reliance Digital.")
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = link,
                    onValueChange = { link = it },
                    label = { Text("Product link") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(enabled = link.startsWith("http"), onClick = { onAdd(link.trim()) }) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
