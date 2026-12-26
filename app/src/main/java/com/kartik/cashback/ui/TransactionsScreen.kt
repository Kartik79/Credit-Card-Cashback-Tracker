package com.kartik.cashback.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kartik.cashback.data.db.TransactionEntity
import java.time.LocalDate

@Composable
fun TransactionsScreen(vm: MainViewModel) {
    val all = vm.transactions.collectAsStateWithLifecycle().value
    val cards = vm.cards.collectAsStateWithLifecycle().value
    var query by remember { mutableStateOf("") }
    var cardFilter by remember { mutableStateOf<Long?>(null) }
    var catFilter by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<TransactionEntity?>(null) }
    val cardNames = cards.associate { it.id to it.nickname }
    val usedCategories = all.map { it.category }.distinct().sorted()
    val shown = all.filter {
        (cardFilter == null || it.cardId == cardFilter) &&
            (catFilter == null || it.category == catFilter) &&
            (query.isBlank() || it.merchantNorm.contains(query, true) || it.merchantRaw.contains(query, true))
    }
    val total = shown.sumOf { if (it.type == "DEBIT") it.amountPaise else -it.amountPaise }
    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            query, { query = it }, placeholder = { Text("Search merchant") }, singleLine = true,
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        )
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { FilterChip(cardFilter == null, { cardFilter = null }, { Text("All cards") }) }
            items(cards) { c -> FilterChip(cardFilter == c.id, { cardFilter = if (cardFilter == c.id) null else c.id }, { Text(c.nickname) }) }
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { FilterChip(catFilter == null, { catFilter = null }, { Text("All") }) }
            items(usedCategories) { c ->
                FilterChip(
                    catFilter == c, { catFilter = if (catFilter == c) null else c }, { Text(categoryLabel(c)) },
                    leadingIcon = { Icon(categoryIcon(c), null, Modifier.size(18.dp)) },
                )
            }
        }
        Text(
            "${shown.size} transactions · ${rupees(total)}",
            Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            shown.groupBy { it.txnEpochDay }.forEach { (day, txns) ->
                item(key = "h$day") { DateHeader(LocalDate.ofEpochDay(day)) }
                items(txns, key = { it.id }) { t -> TxnRow(t, null, cardNames[t.cardId]) { editing = t } }
            }
            if (shown.isEmpty()) item { Text("No transactions", Modifier.padding(16.dp)) }
        }
    }
    editing?.let { TxnEditDialog(it, vm) { editing = null } }
}
