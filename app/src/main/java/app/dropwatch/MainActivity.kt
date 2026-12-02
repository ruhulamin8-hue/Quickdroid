package app.dropwatch

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import app.dropwatch.ui.App
import app.dropwatch.ui.DropwatchTheme
import app.dropwatch.ui.DropwatchViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: DropwatchViewModel by viewModels()
    private var openItemId by mutableStateOf<String?>(null)

    private val askNotifications =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* nothing to do */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        handle(intent)

        setContent {
            DropwatchTheme {
                App(viewModel = viewModel, openItemId = openItemId, onOpened = { openItemId = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        if (intent == null) return
        intent.getStringExtra(EXTRA_ITEM_ID)?.let { openItemId = it }
        if (intent.action == Intent.ACTION_SEND) {
            val shared = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
            URL_PATTERN.find(shared)?.value?.let { viewModel.addFromLink(it) }
        }
    }

    companion object {
        const val EXTRA_ITEM_ID = "item_id"
        private val URL_PATTERN = Regex("https?://\\S+")
    }
}
