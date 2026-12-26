package com.kartik.cashback.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.kartik.cashback.domain.model.Categories as C

fun categoryIcon(category: String): ImageVector = when (category) {
    C.GROCERY -> Icons.Filled.LocalGroceryStore
    C.FOOD_DELIVERY -> Icons.Filled.DeliveryDining
    C.DINING -> Icons.Filled.Restaurant
    C.SHOPPING_ONLINE -> Icons.Filled.ShoppingBag
    C.TRAVEL, C.FLIGHTS -> Icons.Filled.Flight
    C.HOTELS -> Icons.Filled.Hotel
    C.CAB, C.LOCAL_TRANSIT -> Icons.Filled.LocalTaxi
    C.FUEL -> Icons.Filled.LocalGasStation
    C.UTILITIES -> Icons.Filled.Bolt
    C.TELECOM -> Icons.Filled.PhoneAndroid
    C.INSURANCE -> Icons.Filled.Shield
    C.RENT -> Icons.Filled.Home
    C.EDUCATION -> Icons.Filled.School
    C.WALLET_LOAD -> Icons.Filled.AccountBalanceWallet
    C.GOVT_TAX -> Icons.Filled.AccountBalance
    C.ENTERTAINMENT -> Icons.Filled.Movie
    C.EMI -> Icons.Filled.CalendarMonth
    C.INTERNATIONAL -> Icons.Filled.Public
    C.JEWELLERY -> Icons.Filled.Diamond
    C.HOSPITAL -> Icons.Filled.LocalHospital
    C.TOLLS -> Icons.Filled.Toll
    C.CHARITY -> Icons.Filled.VolunteerActivism
    else -> Icons.Filled.Payments
}

private val PALETTE = listOf(
    Color(0xFF0F766E), Color(0xFF2563EB), Color(0xFF9333EA), Color(0xFFDB2777),
    Color(0xFFEA580C), Color(0xFF65A30D), Color(0xFF0891B2), Color(0xFFCA8A04),
)

fun categoryColor(category: String): Color = PALETTE[Math.floorMod(category.hashCode(), PALETTE.size)]

fun categoryLabel(category: String): String =
    category.lowercase().split('_').joinToString(" ") { it.replaceFirstChar(Char::uppercase) }

@Composable
fun CategoryAvatar(category: String, size: Int = 40) {
    val c = categoryColor(category)
    Box(Modifier.size(size.dp).background(c.copy(alpha = 0.15f), CircleShape), contentAlignment = Alignment.Center) {
        Icon(categoryIcon(category), null, tint = c, modifier = Modifier.size((size * 0.55).dp))
    }
}
