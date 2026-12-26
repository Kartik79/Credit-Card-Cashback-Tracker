package com.kartik.cashback.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AddCard
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Composable
fun DashboardScreen(vm: MainViewModel, nav: NavHostController) {
    val state = vm.dashboard.collectAsStateWithLifecycle().value
    val scan = vm.scan.collectAsStateWithLifecycle().value
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { CycleSwitcher(state.cycleOffset, vm::previousCycle, vm::nextCycle) }
        if (scan.running) item {
            Column {
                Text(if (scan.total > 0) "Scanning SMS ${scan.done}/${scan.total}" else "Scanning SMS…", style = MaterialTheme.typography.bodySmall)
                LinearProgressIndicator(
                    progress = { if (scan.total > 0) scan.done / scan.total.toFloat() else 0f },
                    modifier = Modifier.fillMaxWidth().clip(CircleShape),
                )
            }
        }
        item { TotalHero(state) }
        items(state.pending) { p ->
            Card(
                Modifier.fillMaxWidth().clickable { nav.navigate("cardEdit?bank=${p.bank}&last4=${p.last4}") },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.AddCard, null)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("New card: ${p.bank} ····${p.last4}", style = MaterialTheme.typography.titleSmall)
                        Text("Tap to add it so its transactions count.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        if (state.summaries.isEmpty() && state.pending.isEmpty()) item {
            Text("No cards yet. Add one from the Cards tab.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(state.summaries, key = { it.card.id }) { s -> CardSummaryCard(s) { nav.navigate("card/${s.card.id}") } }
    }
}

@Composable
fun CycleSwitcher(offset: Int, onPrev: () -> Unit, onNext: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        FilledTonalIconButton(onClick = onPrev) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous cycle") }
        Text(
            when (offset) { 0 -> "Current cycle"; -1 -> "Last cycle"; else -> "${-offset} cycles ago" },
            Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.titleMedium,
        )
        FilledTonalIconButton(onClick = onNext, enabled = offset < 0) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next cycle") }
    }
}

@Composable
private fun TotalHero(state: DashboardState) {
    Box(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)
            .background(Brush.linearGradient(listOf(TealLight, TealDark)))
            .padding(20.dp),
    ) {
        Column {
            Text("Estimated cashback", color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelLarge)
            Text(rupees(state.totalCashbackPaise), color = Color.White, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text("on ${rupees(state.totalSpendPaise, decimals = false)} spent across ${state.summaries.size} cards", color = Color.White.copy(alpha = 0.9f))
            Text("Estimate. Your statement is the source of truth.", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun CardSummaryCard(s: CardSummary, onClick: () -> Unit) {
    val today = LocalDate.now()
    val current = today in s.period
    val daysLeft = ChronoUnit.DAYS.between(today, s.period.end)
    val accent = bankColor(s.card.bank)
    ElevatedCard(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row {
            Box(Modifier.width(6.dp).height(IntrinsicSize.Max).fillMaxHeight().background(accent))
            Column(Modifier.padding(16.dp).weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(s.card.nickname, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            "····${s.card.last4}  ·  ${s.period.start.short()} – ${s.period.end.short()}",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (current) AssistChip(onClick = onClick, label = { Text("$daysLeft days left") })
                }
                if (s.error != null) {
                    Text("Rules error: ${s.error}", color = MaterialTheme.colorScheme.error)
                } else s.result?.let { r ->
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(rupees(r.cashbackPaise), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("back on ${rupees(r.spendPaise, decimals = false)}", Modifier.padding(bottom = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("${s.txns.size} transactions", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    r.capUsage.forEach { cap ->
                        val frac = (cap.usedPaise / cap.capPaise.toFloat()).coerceIn(0f, 1f)
                        Spacer(Modifier.height(4.dp))
                        Row {
                            Text("${categoryLabel(cap.key)} cap", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
                            Text(
                                if (frac >= 1f) "Reached" else "${rupees(cap.capPaise - cap.usedPaise, false)} left",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (frac >= 1f) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { frac },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                            color = if (frac >= 1f) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                        )
                        Text("${rupees(cap.usedPaise, false)} of ${rupees(cap.capPaise, false)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (!r.minSpendMet) Text("Minimum cycle spend not met yet", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
