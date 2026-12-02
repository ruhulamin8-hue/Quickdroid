package app.dropwatch.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import java.text.NumberFormat
import java.util.Locale

private val Light = lightColorScheme(
    primary = Color(0xFF14181A),
    onPrimary = Color(0xFFFFFFFF),
    background = Color(0xFFF5F7F5),
    surface = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD8F3DF),
    onSecondaryContainer = Color(0xFF0B5A1C),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFEEF1EF),
    onPrimary = Color(0xFF0F1211),
    background = Color(0xFF0F1211),
    surface = Color(0xFF171B1A),
    secondaryContainer = Color(0xFF133A1E),
    onSecondaryContainer = Color(0xFF7FE08C),
)

@Composable
fun DropwatchTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val scheme = when {
        Build.VERSION.SDK_INT >= 31 && dark -> dynamicDarkColorScheme(context)
        Build.VERSION.SDK_INT >= 31 -> dynamicLightColorScheme(context)
        dark -> Dark
        else -> Light
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

private val inr: NumberFormat = NumberFormat.getCurrencyInstance(Locale("en", "IN")).apply {
    maximumFractionDigits = 0
}

/** 26990 -> "₹26,990" */
fun formatInr(amount: Int): String = inr.format(amount)
