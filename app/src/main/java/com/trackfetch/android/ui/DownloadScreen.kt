package com.trackfetch.android.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.documentfile.provider.DocumentFile
import com.trackfetch.android.engine.TrackStatus
import com.trackfetch.android.job.DownloadState
import com.trackfetch.android.job.JobPhase
import com.trackfetch.android.job.TrackItem

@Composable
fun DownloadScreen(viewModel: AppViewModel, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val songText by viewModel.songText.collectAsState()
    val state by viewModel.downloadState.collectAsState()
    val treeUri = viewModel.settings.outputTreeUri

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.onSuccess { text -> text?.let { viewModel.appendSongs(it) } }
        }
    }

    val folderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
            viewModel.setOutputFolder(uri.toString())
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.startDownload()
    }

    Column(modifier = modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        OutlinedTextField(
            value = songText,
            onValueChange = viewModel::updateSongText,
            label = { Text("Songs: Artist - Title, one per line") },
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            minLines = 4,
            maxLines = 8,
            enabled = !viewModel.downloads.isRunning,
        )

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(onClick = { importLauncher.launch(arrayOf("text/plain")) }) {
                Text("Import .txt")
            }
            OutlinedButton(
                onClick = {
                    if (treeUri != null) viewModel.setOutputFolder(null)
                    else folderLauncher.launch(null)
                },
            ) {
                Icon(Icons.Default.Folder, contentDescription = null)
                Text(if (treeUri == null) "Folder" else "Reset folder", modifier = Modifier.padding(start = 4.dp))
            }
        }

        Text(
            text = "Saving to: " + outputLabel(context, treeUri),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )

        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (state.phase == JobPhase.Running || state.phase == JobPhase.Preparing || state.phase == JobPhase.Stopping) {
                Button(onClick = viewModel::cancelDownload, enabled = state.phase != JobPhase.Stopping) {
                    Icon(Icons.Default.Stop, contentDescription = null)
                    Text(if (state.phase == JobPhase.Stopping) "Stopping…" else "Stop", modifier = Modifier.padding(start = 4.dp))
                }
            } else {
                Button(
                    onClick = {
                        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
                            ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.WRITE_EXTERNAL_STORAGE,
                            ) != PackageManager.PERMISSION_GRANTED
                        ) {
                            permissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                        } else {
                            viewModel.startDownload()
                        }
                    },
                ) {
                    Icon(Icons.Default.Download, contentDescription = null)
                    Text("Download", modifier = Modifier.padding(start = 4.dp))
                }
            }
            if (state.phase != JobPhase.Idle) {
                Text(
                    text = progressLabel(state),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        if (state.total > 0 && state.phase != JobPhase.Idle) {
            LinearProgressIndicator(
                progress = { if (state.total == 0) 0f else state.current.toFloat() / state.total },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        state.message?.let { message ->
            Card(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Column(Modifier.padding(12.dp)) {
                    Text(message, color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = viewModel::dismissMessage) { Text("Dismiss") }
                }
            }
        }

        state.summary?.let { summary ->
            Text(
                text = buildString {
                    append("Success ${summary.success} · skipped ${summary.skipped} · failed ${summary.failed}")
                    if (summary.cancelled) append(" · cancelled")
                    if (state.imported > 0) append(" · saved to Music ${state.imported}")
                },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }

        HorizontalDivider()
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(state.tracks, key = { it.index }) { track ->
                TrackRow(track)
            }
            if (state.log.isNotEmpty()) {
                item {
                    Text(
                        "Last events",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
                    )
                }
                items(state.log.takeLast(30)) { line ->
                    Text(
                        line,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 1.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun TrackRow(track: TrackItem) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        when (track.status) {
            TrackStatus.Pending -> Icon(Icons.Default.HourglassEmpty, contentDescription = "pending")
            TrackStatus.Running -> CircularProgressIndicator(modifier = Modifier.padding(2.dp), strokeWidth = 2.dp)
            TrackStatus.Done -> Icon(Icons.Default.CheckCircle, contentDescription = "done", tint = MaterialTheme.colorScheme.primary)
            TrackStatus.Skipped -> Icon(Icons.Default.SkipNext, contentDescription = "skipped")
            TrackStatus.Failed -> Icon(Icons.Default.Error, contentDescription = "error", tint = MaterialTheme.colorScheme.error)
        }
        Column(Modifier.weight(1f)) {
            Text("${track.artist} - ${track.title}", style = MaterialTheme.typography.bodyMedium)
            val detail = when {
                track.status == TrackStatus.Skipped && track.reason == "already_done" -> "already in done.txt"
                track.status == TrackStatus.Skipped && track.reason == "exists" -> "file already exists"
                track.status == TrackStatus.Failed -> track.reason ?: "failed"
                track.status == TrackStatus.Running -> "working…"
                else -> null
            }
            detail?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (track.status == TrackStatus.Failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun progressLabel(state: DownloadState): String = when (state.phase) {
    JobPhase.Preparing -> "Preparing…"
    JobPhase.Stopping -> "Stopping after the current track…"
    JobPhase.Finished -> "Finished"
    else -> "${state.current}/${state.total}"
}

private fun outputLabel(context: android.content.Context, treeUri: String?): String {
    if (treeUri == null) return "Music/TrackFetch"
    return runCatching {
        val uri = Uri.parse(treeUri)
        val name = DocumentFile.fromTreeUri(context, uri)?.name
        if (name.isNullOrBlank()) "selected folder" else name
    }.getOrDefault("selected folder")
}
