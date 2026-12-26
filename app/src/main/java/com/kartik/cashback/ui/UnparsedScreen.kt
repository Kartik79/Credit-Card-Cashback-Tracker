package com.kartik.cashback.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun UnparsedScreen(vm: MainViewModel) {
    val items = vm.unparsed.collectAsStateWithLifecycle().value
    val clipboard = LocalClipboardManager.current
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("Messages that look like spends but did not match a known template. Send these to get a parser fix, then Re-scan from Settings.", style = MaterialTheme.typography.bodyMedium)
        }
        if (items.isNotEmpty()) item {
            Button({
                clipboard.setText(AnnotatedString(items.joinToString("\n\n") { "From ${it.sender}\n${it.body}" }))
            }) { Text("Copy all (${items.size})") }
        }
        items(items, key = { it.id }) { u ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${u.sender} · ${u.reason}", style = MaterialTheme.typography.labelLarge)
                    SelectionContainer { Text(u.body, style = MaterialTheme.typography.bodySmall) }
                    TextButton({ vm.dismissUnparsed(u.id) }) { Text("Dismiss") }
                }
            }
        }
        if (items.isEmpty()) item { Text("Nothing here. Every bank SMS was parsed or ignored.") }
    }
}
