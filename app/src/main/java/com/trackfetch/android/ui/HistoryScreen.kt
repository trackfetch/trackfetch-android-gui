package com.trackfetch.android.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.trackfetch.android.data.RunRecord
import java.text.DateFormat
import java.util.Date

@Composable
fun HistoryScreen(viewModel: AppViewModel, modifier: Modifier = Modifier) {
    val runs by viewModel.history.collectAsState()

    if (runs.isEmpty()) {
        Text("No runs yet.", modifier = modifier.fillMaxSize().padding(24.dp))
        return
    }

    LazyColumn(modifier = modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        items(runs) { run ->
            RunCard(run)
        }
    }
}

@Composable
private fun RunCard(run: RunRecord) {
    var expanded by remember { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(Modifier.fillMaxWidth().clickable { expanded = !expanded }.padding(12.dp)) {
            Text(DateFormat.getDateTimeInstance().format(Date(run.startedAt)), style = MaterialTheme.typography.bodyMedium)
            Text(
                buildString {
                    append("${run.success} ok · ${run.skipped} skipped · ${run.failed} failed")
                    if (run.cancelled) append(" · cancelled")
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            run.error?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            if (expanded) {
                run.doneFile?.let { Text("done.txt: $it", style = MaterialTheme.typography.bodySmall) }
                run.failedFile?.let { Text("failed.txt: $it", style = MaterialTheme.typography.bodySmall) }
                run.log.takeLast(80).forEach { line ->
                    Text(line, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                }
            }
        }
    }
}
