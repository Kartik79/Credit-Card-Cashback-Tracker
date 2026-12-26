package com.kartik.cashback.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.kartik.cashback.data.db.CardEntity
import com.kartik.cashback.domain.cashback.DefaultRules
import com.kartik.cashback.domain.cashback.DraftResult
import com.kartik.cashback.domain.cashback.RuleDrafts
import com.kartik.cashback.domain.cashback.RuleSet
import com.kartik.cashback.domain.cashback.RuleSetDraft

@Composable
fun CardsScreen(vm: MainViewModel, nav: NavHostController) {
    val cards = vm.cards.collectAsStateWithLifecycle().value
    Scaffold(floatingActionButton = {
        FloatingActionButton({ nav.navigate("cardEdit") }) { Icon(Icons.Filled.Add, "Add card") }
    }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(cards, key = { it.id }) { c ->
                Card(Modifier.fillMaxWidth().clickable { nav.navigate("cardEdit?id=${c.id}") }) {
                    Column(Modifier.padding(16.dp)) {
                        Text("${c.nickname} ····${c.last4}", style = MaterialTheme.typography.titleMedium)
                        Text("${c.bank} · statement day ${c.statementDay}")
                    }
                }
            }
            if (cards.isEmpty()) item { Text("Add your HSBC and ICICI cards with the + button.") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardEditScreen(vm: MainViewModel, nav: NavHostController, id: Long, bankArg: String, last4Arg: String) {
    var loaded by remember { mutableStateOf(id == 0L) }
    var bank by remember { mutableStateOf(bankArg) }
    var nickname by remember { mutableStateOf("") }
    var last4 by remember { mutableStateOf(last4Arg) }
    var day by remember { mutableStateOf("26") }
    var draft by remember { mutableStateOf<RuleSetDraft?>(null) }
    var active by remember { mutableStateOf(true) }
    var errors by remember { mutableStateOf<List<String>>(emptyList()) }
    var showJson by remember { mutableStateOf(false) }
    var jsonText by remember { mutableStateOf("") }

    fun template(b: String) = RuleDrafts.fromRuleSet(if (b == "HSBC") DefaultRules.HSBC_LIVE_PLUS else DefaultRules.ICICI_AMAZON_PAY)

    LaunchedEffect(id) {
        if (id != 0L) {
            vm.repo.getCard(id)?.let {
                bank = it.bank; nickname = it.nickname; last4 = it.last4
                day = it.statementDay.toString(); active = it.active
                draft = runCatching { RuleDrafts.fromRuleSet(RuleSet.fromJson(it.rulesJson)) }.getOrElse { _ -> template(it.bank) }
            }
            loaded = true
        } else {
            nickname = if (bank == "HSBC") "HSBC Live+" else "ICICI Amazon Pay"
            draft = template(bank)
        }
    }
    val current = draft
    if (!loaded || current == null) return

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(if (id == 0L) "Add card" else "Edit card", style = MaterialTheme.typography.headlineSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("HSBC", "ICICI").forEach { b ->
                FilterChip(bank == b, {
                    bank = b
                    if (id == 0L) { draft = template(b); nickname = if (b == "HSBC") "HSBC Live+" else "ICICI Amazon Pay" }
                }, { Text(b) }, enabled = id == 0L)
            }
        }
        OutlinedTextField(nickname, { nickname = it }, label = { Text("Nickname") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(last4, { last4 = it.filter(Char::isDigit).take(4) }, label = { Text("Last 4 digits") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(day, { day = it.filter(Char::isDigit).take(2) }, label = { Text("Statement day (1-31)") }, modifier = Modifier.fillMaxWidth())
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) { Switch(active, { active = it }); Spacer(Modifier.width(8.dp)); Text("Active") }

        HorizontalDivider()
        RuleSetFormEditor(current) { draft = it }
        TextButton({ draft = template(bank) }) { Text("Reset rules to $bank template") }

        TextButton({
            showJson = !showJson
            if (showJson) (RuleDrafts.toRuleSet(current) as? DraftResult.Valid)?.let { jsonText = it.ruleSet.toJson() }
        }) { Text(if (showJson) "Hide JSON import/export" else "JSON import/export") }
        if (showJson) {
            OutlinedTextField(jsonText, { jsonText = it }, modifier = Modifier.fillMaxWidth().heightIn(min = 200.dp), textStyle = MaterialTheme.typography.bodySmall)
            OutlinedButton({
                runCatching { RuleSet.fromJson(jsonText) }
                    .onSuccess { draft = RuleDrafts.fromRuleSet(it); errors = emptyList() }
                    .onFailure { errors = listOf("JSON invalid: ${it.message}") }
            }) { Text("Load JSON into form") }
        }

        errors.forEach { Text(it, color = MaterialTheme.colorScheme.error) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({
                val d = day.toIntOrNull()
                val problems = mutableListOf<String>()
                if (last4.length != 4) problems += "Last 4 digits must be 4 numbers"
                if (d == null || d !in 1..31) problems += "Statement day must be 1 to 31"
                when (val r = RuleDrafts.toRuleSet(current)) {
                    is DraftResult.Invalid -> problems += r.errors
                    is DraftResult.Valid -> if (problems.isEmpty()) {
                        vm.saveCard(CardEntity(id, bank, nickname.ifBlank { bank }, last4, d!!, r.ruleSet.toJson(), active)) { nav.popBackStack() }
                    }
                }
                errors = problems
            }) { Text("Save") }
            if (id != 0L) OutlinedButton({ vm.deleteCard(id); nav.popBackStack("cards", false) }) { Text("Delete") }
        }
    }
}
