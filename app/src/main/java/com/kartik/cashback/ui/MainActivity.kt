package com.kartik.cashback.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CashbackTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { Root(vm) }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // Safety net: pick up anything the receiver missed (e.g. killed process).
        if (hasSmsPermission()) vm.scanNew()
    }

    private fun hasSmsPermission() =
        ContextCompat.checkSelfPermission(this, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED
}

@Composable
private fun Root(vm: MainViewModel) {
    val ctx = LocalContext.current
    fun granted() = ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED &&
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED
    var hasPermission by remember { mutableStateOf(granted()) }
    var onboarded by remember { mutableStateOf(vm.prefs.onboarded) }

    if (!hasPermission || !onboarded) {
        Onboarding(vm, hasPermission) {
            hasPermission = granted()
            if (hasPermission) { vm.prefs.onboarded = true; onboarded = true; vm.rescan() }
        }
    } else {
        AppScaffold(vm)
    }
}

@Composable
private fun Onboarding(vm: MainViewModel, hasPermission: Boolean, onResult: () -> Unit) {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { onResult() }
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        androidx.compose.foundation.Image(
            androidx.compose.ui.res.painterResource(com.kartik.cashback.R.mipmap.ic_launcher),
            null, Modifier.size(96.dp),
        )
        Spacer(Modifier.height(16.dp))
        Text("Cashback Tracker", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(16.dp))
        Text(
            "To estimate your cashback, the app reads your HSBC and ICICI card SMS and works out each card's rewards. " +
                "Everything stays on this phone. The app has no internet permission.",
            style = MaterialTheme.typography.bodyLarge,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = {
            launcher.launch(arrayOf(Manifest.permission.READ_SMS, Manifest.permission.RECEIVE_SMS))
        }) { Text(if (hasPermission) "Start scan" else "Allow SMS access") }
    }
}

private data class Tab(val route: String, val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppScaffold(vm: MainViewModel) {
    val nav = rememberNavController()
    val tabs = listOf(
        Tab("dashboard", "Home", Icons.Filled.Home),
        Tab("transactions", "Txns", Icons.AutoMirrored.Filled.List),
        Tab("cards", "Cards", Icons.Filled.CreditCard),
        Tab("unparsed", "Unparsed", Icons.Filled.ErrorOutline),
        Tab("settings", "Settings", Icons.Filled.Settings),
    )
    val entry by nav.currentBackStackEntryAsState()
    val unparsedCount = vm.unparsed.collectAsStateWithLifecycle().value.size
    val route = entry?.destination?.route.orEmpty()
    val title = when {
        route == "dashboard" -> "Cashback"
        route == "transactions" -> "Transactions"
        route == "cards" -> "Cards"
        route == "unparsed" -> "Unparsed SMS"
        route == "settings" -> "Settings"
        route.startsWith("card/") -> "Card"
        route.startsWith("cardEdit") -> "Card setup"
        else -> ""
    }
    val isTopLevel = tabs.any { it.route == route }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    if (!isTopLevel && route.isNotEmpty()) IconButton({ nav.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = entry?.destination?.route?.startsWith(tab.route) == true,
                        onClick = {
                            nav.navigate(tab.route) {
                                popUpTo("dashboard"); launchSingleTop = true
                            }
                        },
                        icon = {
                            if (tab.route == "unparsed" && unparsedCount > 0) {
                                BadgedBox(badge = { Badge { Text("$unparsedCount") } }) { Icon(tab.icon, tab.label) }
                            } else Icon(tab.icon, tab.label)
                        },
                        label = { Text(tab.label) },
                    )
                }
            }
        },
    ) { pad ->
        NavHost(nav, startDestination = "dashboard", modifier = Modifier.padding(pad)) {
            composable("dashboard") { DashboardScreen(vm, nav) }
            composable("transactions") { TransactionsScreen(vm) }
            composable("cards") { CardsScreen(vm, nav) }
            composable("unparsed") { UnparsedScreen(vm) }
            composable("settings") { SettingsScreen(vm) }
            composable("card/{id}", listOf(navArgument("id") { type = NavType.LongType })) {
                CardDetailScreen(vm, it.arguments!!.getLong("id"), nav)
            }
            composable(
                "cardEdit?id={id}&bank={bank}&last4={last4}",
                listOf(
                    navArgument("id") { type = NavType.LongType; defaultValue = 0L },
                    navArgument("bank") { type = NavType.StringType; defaultValue = "HSBC" },
                    navArgument("last4") { type = NavType.StringType; defaultValue = "" },
                ),
            ) {
                CardEditScreen(
                    vm, nav,
                    it.arguments!!.getLong("id"),
                    it.arguments!!.getString("bank")!!,
                    it.arguments!!.getString("last4")!!,
                )
            }
        }
    }
}
