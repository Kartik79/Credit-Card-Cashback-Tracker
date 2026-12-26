package com.kartik.cashback.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kartik.cashback.data.db.TransactionEntity
import com.kartik.cashback.data.repo.effectiveDay
import com.kartik.cashback.domain.cashback.TxnLine
import com.kartik.cashback.domain.model.Categories
import java.time.LocalDate

@Composable
fun TxnRow(t: TransactionEntity, line: TxnLine?, cardLabel: String? = null, onClick: () -> Unit) {
    val isRefund = t.type != "DEBIT"
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CategoryAvatar(t.category)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                t.merchantNorm.ifBlank { t.merchantRaw }, style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            val tags = buildList {
                add(categoryLabel(t.category))
                cardLabel?.let(::add)
                if (isRefund) add("Refund")
                if (t.international) add("Intl")
                if (t.excluded) add("Excluded")
                if (t.categorySource == "USER") add("Edited")
            }
            Text(tags.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            if (line != null && line.note.startsWith("Capped")) {
                Text("Cap reached", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                (if (isRefund) "+" else "") + rupees(t.amountPaise),
                style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold,
                color = if (isRefund) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
            if (line != null && line.earnedPaise != 0L) {
                val neg = line.earnedPaise < 0
                Surface(
                    color = if (neg) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.small,
                ) {
                    Text(
                        (if (neg) "" else "+") + rupees(line.earnedPaise) + " back",
                        Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (neg) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            } else if (line != null) {
                Text("no cashback", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun DateHeader(date: LocalDate) {
    Text(
        date.header(),
        Modifier.fillMaxWidth().padding(start = 16.dp, top = 14.dp, bottom = 2.dp),
        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TxnEditDialog(t: TransactionEntity, vm: MainViewModel, onDismiss: () -> Unit) {
    var category by remember { mutableStateOf(t.category) }
    var applyAll by remember { mutableStateOf(true) }
    var expanded by remember { mutableStateOf(false) }
    var excluded by remember { mutableStateOf(t.excluded) }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { CategoryAvatar(category, 48) },
        title = { Text(t.merchantNorm.ifBlank { t.merchantRaw }) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${rupees(t.amountPaise)} on ${LocalDate.ofEpochDay(t.txnEpochDay).pretty()}", style = MaterialTheme.typography.titleMedium)
                Text("As in SMS: ${t.merchantRaw}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                ExposedDropdownMenuBox(expanded, { expanded = it }) {
                    OutlinedTextField(
                        categoryLabel(category), {}, readOnly = true, label = { Text("Category") },
                        leadingIcon = { Icon(categoryIcon(category), null) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth(),
                    )
                    ExposedDropdownMenu(expanded, { expanded = false }) {
                        Categories.ALL.forEach { c ->
                            DropdownMenuItem(
                                text = { Text(categoryLabel(c)) },
                                leadingIcon = { Icon(categoryIcon(c), null, tint = categoryColor(c)) },
                                onClick = { category = c; expanded = false },
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(applyAll, { applyAll = it }); Text("Apply to all transactions from this merchant", style = MaterialTheme.typography.bodyMedium)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(excluded, { excluded = it; vm.setExcluded(t.id, it) }); Spacer(Modifier.width(8.dp)); Text("Exclude from cashback")
                }
                HorizontalDivider()
                val eff = t.effectiveDay()
                Text("Counted in the cycle containing ${eff.pretty()}", style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ vm.setAnchor(t.id, eff.minusMonths(1)); onDismiss() }) { Text("Earlier") }
                    OutlinedButton({ vm.setAnchor(t.id, eff.plusMonths(1)); onDismiss() }) { Text("Later") }
                    if (t.cycleAnchorEpochDay != null) TextButton({ vm.setAnchor(t.id, null); onDismiss() }) { Text("Reset") }
                }
            }
        },
        confirmButton = {
            Button({
                if (category != t.category) vm.changeCategory(t, category, applyAll)
                onDismiss()
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Close") } },
    )
}
