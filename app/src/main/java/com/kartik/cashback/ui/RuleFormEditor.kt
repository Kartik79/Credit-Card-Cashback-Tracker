package com.kartik.cashback.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import com.kartik.cashback.domain.cashback.CapPeriod
import com.kartik.cashback.domain.cashback.RoundingMode
import com.kartik.cashback.domain.cashback.RuleDraft
import com.kartik.cashback.domain.cashback.RuleSetDraft
import com.kartik.cashback.domain.model.Categories

private val NUMBER = KeyboardOptions(keyboardType = KeyboardType.Decimal)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RuleSetFormEditor(draft: RuleSetDraft, onChange: (RuleSetDraft) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Cashback rules", style = MaterialTheme.typography.titleMedium)

        Text("Caps reset on", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(draft.capPeriod == CapPeriod.CYCLE, { onChange(draft.copy(capPeriod = CapPeriod.CYCLE)) }, { Text("Statement cycle") })
            FilterChip(draft.capPeriod == CapPeriod.CALENDAR_MONTH, { onChange(draft.copy(capPeriod = CapPeriod.CALENDAR_MONTH)) }, { Text("Calendar month") })
        }

        Text("Cashback rounding (per transaction)", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                RoundingMode.FLOOR_PER_TXN to "Exact",
                RoundingMode.FLOOR_RUPEE_PER_TXN to "Floor to ₹",
                RoundingMode.CEIL_RUPEE_PER_TXN to "Ceil to ₹",
                RoundingMode.ROUND_PER_CYCLE to "Round per cycle",
            ).forEach { (mode, label) ->
                FilterChip(draft.rounding == mode, { onChange(draft.copy(rounding = mode)) }, { Text(label) })
            }
        }
        Text(
            when (draft.rounding) {
                RoundingMode.FLOOR_PER_TXN -> "Exact: ₹7.95 stays ₹7.95 (down to the paisa)."
                RoundingMode.FLOOR_RUPEE_PER_TXN -> "Floor: ₹7.95 becomes ₹7."
                RoundingMode.CEIL_RUPEE_PER_TXN -> "Ceil: ₹7.05 becomes ₹8. Never goes past a cap."
                RoundingMode.ROUND_PER_CYCLE -> "Adds exact amounts, then rounds the cycle total once."
            },
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        OutlinedTextField(
            draft.overallCapRupees, { onChange(draft.copy(overallCapRupees = it)) },
            label = { Text("Overall cap per cycle, ₹ (blank = none)") }, keyboardOptions = NUMBER, singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            draft.minCycleSpendRupees, { onChange(draft.copy(minCycleSpendRupees = it)) },
            label = { Text("Minimum spend in cycle to earn, ₹ (blank = none)") }, keyboardOptions = NUMBER, singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            draft.minTxnRupees, { onChange(draft.copy(minTxnRupees = it)) },
            label = { Text("Minimum transaction amount, ₹ (blank = none)") }, keyboardOptions = NUMBER, singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Text("No cashback on these categories", style = MaterialTheme.typography.labelLarge)
        CategoryChips(draft.excludedCategories, includeAny = false) { onChange(draft.copy(excludedCategories = it)) }

        HorizontalDivider()
        Text("Rules (lowest priority number is checked first)", style = MaterialTheme.typography.labelLarge)
        draft.rules.forEachIndexed { index, rule ->
            RuleCard(
                rule,
                onChange = { updated -> onChange(draft.copy(rules = draft.rules.toMutableList().also { it[index] = updated })) },
                onDelete = { onChange(draft.copy(rules = draft.rules.filterIndexed { i, _ -> i != index })) },
            )
        }
        OutlinedButton({
            val nextPriority = (draft.rules.maxOfOrNull { it.priority.toIntOrNull() ?: 0 } ?: 0) + 1
            onChange(
                draft.copy(
                    rules = draft.rules + RuleDraft(
                        id = "rule-${draft.rules.size + 1}", priority = nextPriority.toString(), enabled = true,
                        ratePercent = "1", capRupees = "", capGroup = "", categories = emptySet(), merchants = "", international = null,
                    ),
                ),
            )
        }) { Text("Add rule") }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RuleCard(rule: RuleDraft, onChange: (RuleDraft) -> Unit, onDelete: () -> Unit) {
    var showCats by remember { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(rule.id, { onChange(rule.copy(id = it)) }, label = { Text("Rule id") }, singleLine = true, modifier = Modifier.weight(1f))
                Switch(rule.enabled, { onChange(rule.copy(enabled = it)) }, Modifier.padding(start = 8.dp))
                IconButton(onDelete) { Icon(Icons.Filled.Delete, "Delete rule") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(rule.ratePercent, { onChange(rule.copy(ratePercent = it)) }, label = { Text("Rate %") }, keyboardOptions = NUMBER, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(rule.priority, { onChange(rule.copy(priority = it.filter(Char::isDigit))) }, label = { Text("Priority") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(rule.capRupees, { onChange(rule.copy(capRupees = it)) }, label = { Text("Cap ₹/cycle") }, keyboardOptions = NUMBER, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(rule.capGroup, { onChange(rule.copy(capGroup = it)) }, label = { Text("Shared cap group") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            OutlinedTextField(
                rule.merchants, { onChange(rule.copy(merchants = it)) },
                label = { Text("Merchant names containing (comma separated)") }, modifier = Modifier.fillMaxWidth(),
            )
            Text("…or categories (a rule matches a merchant OR a category)", style = MaterialTheme.typography.bodySmall)
            val summary = if (rule.categories.isEmpty()) "none" else rule.categories.sorted().joinToString(", ")
            Text(summary, style = MaterialTheme.typography.bodyMedium)
            TextButton({ showCats = !showCats }) { Text(if (showCats) "Hide categories" else "Choose categories") }
            if (showCats) CategoryChips(rule.categories, includeAny = true) { onChange(rule.copy(categories = it)) }
            Text("International only?", style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(rule.international == null, { onChange(rule.copy(international = null)) }, { Text("Either") })
                FilterChip(rule.international == true, { onChange(rule.copy(international = true)) }, { Text("Yes") })
                FilterChip(rule.international == false, { onChange(rule.copy(international = false)) }, { Text("No") })
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryChips(selected: Set<String>, includeAny: Boolean, onChange: (Set<String>) -> Unit) {
    val options = (if (includeAny) listOf("*") else emptyList()) + Categories.ALL
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { c ->
            FilterChip(
                selected = c in selected,
                onClick = { onChange(if (c in selected) selected - c else selected + c) },
                label = { Text(if (c == "*") "* (everything)" else c) },
            )
        }
    }
}
