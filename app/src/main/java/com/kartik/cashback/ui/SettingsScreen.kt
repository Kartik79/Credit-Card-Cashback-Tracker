package com.kartik.cashback.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.kartik.cashback.data.db.TransactionEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

@Composable
fun SettingsScreen(vm: MainViewModel) {
    val ctx = LocalContext.current
    val scan = vm.scan.collectAsStateWithLifecycle().value
    var patterns by remember { mutableStateOf(vm.prefs.senderPatterns.joinToString("\n")) }
    var confirmClear by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    val csv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) vm.viewModelScope.launch { write(ctx, uri, toCsv(vm.repo.allTransactions())); message = "CSV exported" }
    }
    val json = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.viewModelScope.launch { write(ctx, uri, toJson(vm.repo.allTransactions())); message = "JSON exported" }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {

        Text("Sender allowlist", style = MaterialTheme.typography.titleMedium)
        Text("One pattern per line, matched against the sender ID without the operator prefix (AX-, JM-). Example: HSBC, ICICI.", style = MaterialTheme.typography.bodySmall)
        OutlinedTextField(patterns, { patterns = it }, modifier = Modifier.fillMaxWidth())
        Button({
            vm.prefs.senderPatterns = patterns.lines().map { it.trim() }.filter { it.isNotEmpty() }
            message = "Allowlist saved. Use Re-scan to apply it to old messages."
        }) { Text("Save allowlist") }

        HorizontalDivider()
        Text("Inbox scan", style = MaterialTheme.typography.titleMedium)
        if (scan.running) {
            Text(if (scan.total > 0) "Scanning ${scan.done}/${scan.total}" else "Scanning...")
            LinearProgressIndicator(progress = { if (scan.total > 0) scan.done / scan.total.toFloat() else 0f }, modifier = Modifier.fillMaxWidth())
        }
        scan.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(vm::rescan, enabled = !scan.running) { Text("Re-scan whole inbox") }
        Text("Safe to repeat. Existing transactions and your category edits are kept.", style = MaterialTheme.typography.bodySmall)

        HorizontalDivider()
        Text("Export transactions", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ csv.launch("cashback-transactions.csv") }) { Text("CSV") }
            OutlinedButton({ json.launch("cashback-transactions.json") }) { Text("JSON") }
        }
        Text("Card rules can be copied from each card's edit screen.", style = MaterialTheme.typography.bodySmall)

        HorizontalDivider()
        OutlinedButton({ confirmClear = true }) { Text("Clear all transactions") }
        message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
    }
    if (confirmClear) AlertDialog(
        onDismissRequest = { confirmClear = false },
        title = { Text("Clear all data?") },
        text = { Text("Deletes every transaction, learned merchant category and unparsed message. Cards and rules are kept. Re-scan brings SMS transactions back, but your category edits are lost.") },
        confirmButton = { TextButton({ vm.clearData(); confirmClear = false; message = "Cleared" }) { Text("Clear") } },
        dismissButton = { TextButton({ confirmClear = false }) { Text("Cancel") } },
    )
}

private suspend fun write(ctx: Context, uri: Uri, text: String) = withContext(Dispatchers.IO) {
    ctx.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
}

private fun csvCell(s: String) = "\"" + s.replace("\"", "\"\"") + "\""

private fun toCsv(list: List<TransactionEntity>): String = buildString {
    appendLine("date,bank,last4,type,amount_inr,merchant,category,international,excluded")
    list.forEach {
        appendLine(
            listOf(
                LocalDate.ofEpochDay(it.txnEpochDay).toString(), it.bank, it.last4, it.type,
                "%d.%02d".format(it.amountPaise / 100, it.amountPaise % 100),
                csvCell(it.merchantRaw), it.category, it.international, it.excluded,
            ).joinToString(","),
        )
    }
}

private fun jsonStr(s: String) = "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\""

private fun toJson(list: List<TransactionEntity>): String = list.joinToString(",\n", "[\n", "\n]") {
    "{\"date\":${jsonStr(LocalDate.ofEpochDay(it.txnEpochDay).toString())},\"bank\":${jsonStr(it.bank)},\"last4\":${jsonStr(it.last4)}," +
        "\"type\":${jsonStr(it.type)},\"amountPaise\":${it.amountPaise},\"merchant\":${jsonStr(it.merchantRaw)}," +
        "\"category\":${jsonStr(it.category)},\"international\":${it.international},\"excluded\":${it.excluded}}"
}
