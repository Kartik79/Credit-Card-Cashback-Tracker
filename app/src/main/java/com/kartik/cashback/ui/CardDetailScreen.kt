package com.kartik.cashback.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.kartik.cashback.data.db.TransactionEntity
import com.kartik.cashback.data.repo.effectiveDay

@Composable
fun CardDetailScreen(vm: MainViewModel, cardId: Long, nav: NavHostController) {
    val state = vm.dashboard.collectAsStateWithLifecycle().value
    val s = state.summaries.firstOrNull { it.card.id == cardId }
    var editing by remember { mutableStateOf<TransactionEntity?>(null) }
    if (s == null) { Text("Card not found", Modifier.padding(16.dp)); return }
    val lines = s.result?.lines?.associateBy { it.txnId }.orEmpty()
    val byDay = s.txns.groupBy { it.effectiveDay() }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Column(Modifier.padding(horizontal = 16.dp)) {
                CycleSwitcher(state.cycleOffset, vm::previousCycle, vm::nextCycle)
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("${s.period.start.pretty()} – ${s.period.end.pretty()}", style = MaterialTheme.typography.bodySmall)
                        s.result?.let {
                            Text(rupees(it.cashbackPaise), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                            Text("back on ${rupees(it.spendPaise)} · ${s.txns.size} transactions")
                        }
                    }
                }
                TextButton({ nav.navigate("cardEdit?id=${s.card.id}") }) { Text("Edit card and rules") }
            }
        }
        byDay.forEach { (day, txns) ->
            item(key = "h$day") { DateHeader(day) }
            items(txns, key = { it.id }) { t -> TxnRow(t, lines[t.id]) { editing = t } }
        }
        if (s.txns.isEmpty()) item { Text("No transactions in this cycle.", Modifier.padding(16.dp)) }
    }
    editing?.let { TxnEditDialog(it, vm) { editing = null } }
}
