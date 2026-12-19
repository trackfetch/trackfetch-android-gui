package com.trackfetch.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.trackfetch.android.BuildConfig
import com.trackfetch.android.engine.NativeToolInfo
import com.trackfetch.android.engine.ToolReport
import com.trackfetch.android.engine.YtDlpInfo

@Composable
fun AboutScreen(viewModel: AppViewModel, modifier: Modifier = Modifier) {
    val tools by viewModel.tools.collectAsState()
    val ytdlp by viewModel.ytdlp.collectAsState()
    val busy by viewModel.aboutBusy.collectAsState()
    val message by viewModel.aboutMessage.collectAsState()
    val lastRun by viewModel.lastRun.collectAsState()
    val history by viewModel.history.collectAsState()

    LaunchedEffect(Unit) { viewModel.refreshAbout() }

    val log = lastRun?.log?.takeLast(60) ?: history.firstOrNull()?.log?.takeLast(60).orEmpty()

    LazyColumn(modifier = modifier.fillMaxSize().padding(16.dp)) {
        item {
            Text("Versions", style = MaterialTheme.typography.titleMedium)
            Text("Client ${BuildConfig.VERSION_NAME.substringBefore('-')} · trackfetch ${BuildConfig.TRACKFETCH_VERSION}")
            Text(
                "Runtime code updates: " + if (BuildConfig.ALLOW_RUNTIME_CODE_UPDATE) "enabled" else "disabled in this build",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HorizontalDivider(Modifier.padding(vertical = 12.dp))
        }

        item {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Native tools", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = { viewModel.refreshAbout() }, enabled = !busy) { Text("Refresh") }
            }
            if (tools == null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(strokeWidth = 2.dp)
                    Text("Checking ffmpeg/ffprobe/deno…", modifier = Modifier.padding(start = 8.dp))
                }
            } else {
                tools?.let { ToolStatus(it) }
            }
            HorizontalDivider(Modifier.padding(vertical = 12.dp))
        }

        item {
            Text("yt-dlp", style = MaterialTheme.typography.titleMedium)
            YtDlpStatus(ytdlp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                Button(
                    onClick = { viewModel.updateYtdlp() },
                    enabled = !busy && BuildConfig.ALLOW_RUNTIME_CODE_UPDATE,
                ) {
                    Text(if (busy) "Working…" else "Check yt-dlp update")
                }
            }
            message?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (it.startsWith("Update failed")) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            Text(
                "Only the pure-Python yt-dlp package is updated (SHA-256 checked, extracted to app storage). " +
                    "ffmpeg, ffprobe and deno ship with the APK and never change at runtime.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
            HorizontalDivider(Modifier.padding(vertical = 12.dp))
        }

        item {
            Text("Last run log", style = MaterialTheme.typography.titleMedium)
            if (log.isEmpty()) {
                Text("No runs yet.", style = MaterialTheme.typography.bodySmall)
            }
        }
        items(log.size) { index ->
            Text(
                log[index],
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
            )
        }
    }
}

@Composable
private fun ToolStatus(report: ToolReport) {
    ToolRow(report.ffmpeg)
    ToolRow(report.ffprobe)
    ToolRow(report.deno)
}

@Composable
private fun ToolRow(tool: NativeToolInfo) {
    Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(Modifier.padding(10.dp)) {
            Text(
                "${tool.name}: " + if (tool.present) "ready" else "missing",
                fontWeight = FontWeight.SemiBold,
                color = if (tool.present) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            )
            tool.version?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
            }
            tool.path?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            tool.error?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun YtDlpStatus(info: YtDlpInfo?) {
    if (info == null) {
        Text("Checking bundled yt-dlp…", style = MaterialTheme.typography.bodySmall)
        return
    }
    Text(
        "Active version: ${info.version ?: "unknown"}" + if (info.updated) " (updated copy)" else " (bundled)",
        style = MaterialTheme.typography.bodyMedium,
    )
    info.modulePath?.let {
        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    info.error?.let {
        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }
}
