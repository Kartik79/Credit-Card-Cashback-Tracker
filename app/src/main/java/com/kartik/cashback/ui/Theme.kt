package com.kartik.cashback.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val Teal = Color(0xFF0F766E)
val TealDark = Color(0xFF115E59)
val TealLight = Color(0xFF14B8A6)
val Gold = Color(0xFFF59E0B)
val HsbcRed = Color(0xFFDB0011)
val IciciOrange = Color(0xFFF37021)

fun bankColor(bank: String) = when (bank) {
    "HSBC" -> HsbcRed
    "ICICI" -> IciciOrange
    else -> Teal
}

private val Light = lightColorScheme(
    primary = Teal, onPrimary = Color.White,
    primaryContainer = Color(0xFFCCFBF1), onPrimaryContainer = Color(0xFF042F2E),
    secondary = Color(0xFF475569), tertiary = Gold,
    tertiaryContainer = Color(0xFFFEF3C7), onTertiaryContainer = Color(0xFF451A03),
    background = Color(0xFFF6F7F9), surface = Color(0xFFF6F7F9),
    surfaceVariant = Color(0xFFE7ECEB), surfaceContainer = Color.White,
    surfaceContainerLow = Color.White, surfaceContainerHigh = Color(0xFFEFF3F2),
)

private val Dark = darkColorScheme(
    primary = TealLight, onPrimary = Color(0xFF042F2E),
    primaryContainer = Color(0xFF134E4A), onPrimaryContainer = Color(0xFFCCFBF1),
    secondary = Color(0xFF94A3B8), tertiary = Gold,
    tertiaryContainer = Color(0xFF451A03), onTertiaryContainer = Color(0xFFFEF3C7),
    background = Color(0xFF0F1115), surface = Color(0xFF0F1115),
    surfaceVariant = Color(0xFF232830), surfaceContainer = Color(0xFF181B21),
    surfaceContainerLow = Color(0xFF181B21), surfaceContainerHigh = Color(0xFF20242B),
)

@Composable
fun CashbackTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Dark else Light,
        shapes = Shapes(
            small = RoundedCornerShape(10.dp),
            medium = RoundedCornerShape(16.dp),
            large = RoundedCornerShape(24.dp),
        ),
        content = content,
    )
}
