package com.trackfetch.android.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.documentfile.provider.DocumentFile
import com.trackfetch.android.R
import com.trackfetch.android.engine.TrackStatus
import com.trackfetch.android.job.DownloadState
import com.trackfetch.android.job.JobPhase
import com.trackfetch.android.job.TrackItem
import com.trackfetch.android.ui.components.AppCard
import com.trackfetch.android.ui.components.ScreenHeader
import com.trackfetch.android.ui.components.SectionHeader
import com.trackfetch.android.ui.components.StatTile

@Composable
fun DownloadScreen(viewModel: AppViewModel, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val songText = viewModel.songField.text.toString()
    val state by viewModel.downloadState.collectAsState()
    val treeUri by viewModel.outputTreeUri.collectAsState()
    var showLog by rememberSaveable { mutableStateOf(false) }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val outcome = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("The selected file could not be opened")
            }
            outcome
                .onSuccess { viewModel.appendSongs(it) }
                .onFailure { viewModel.reportMessage("Could not import file: ${it.message ?: "unknown error"}") }
        }
    }

    val folderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }.onFailure { /* The picker may already have granted access. */ }
            viewModel.setOutputFolder(uri.toString())
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.startDownload()
    }

    val running = state.phase == JobPhase.Preparing || state.phase == JobPhase.Running || state.phase == JobPhase.Stopping
    val songCount = songText.lines().count { it.isNotBlank() && !it.trim().startsWith("#") }
    val progress by animateFloatAsState(
        targetValue = if (state.total == 0) 0f else state.completed.toFloat() / state.total,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 320f),
        label = "progress",
    )

    LazyColumn(
        modifier = modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "header") {
            ScreenHeader(
                title = "trackfetch",
                subtitle = "Paste a set list, get tagged MP3s.",
                trailing = {
                    Image(
                        painter = painterResource(R.drawable.ic_brand),
                        contentDescription = null,
                        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)),
                    )
                },
            )
        }

        item(key = "composer") {
            AppCard(modifier = Modifier.animateItem()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Set list", style = MaterialTheme.typography.titleMedium)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (songCount > 0) {
                                Text(
                                    "$songCount ${if (songCount == 1) "song" else "songs"}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (!running && songText.isNotEmpty()) {
                                TextButton(
                                    onClick = viewModel::clearSongs,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                ) {
                                    Text("Clear", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        state = viewModel.songField,
                        placeholder = {
                            Text(
                                "Daft Punk - One More Time\nКукрынсы - Жизнь бывает разная",
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !running,
                        lineLimits = TextFieldLineLimits.MultiLine(
                            minHeightInLines = 4,
                            maxHeightInLines = 8,
                        ),
                        shape = MaterialTheme.shapes.medium,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        ),
                    )
                    Text(
                        "One song per line as Artist - Title.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FilledTonalButton(
                            onClick = { importLauncher.launch(arrayOf("text/*")) },
                            enabled = !running,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.weight(1f).height(46.dp),
                        ) {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Import .txt", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                if (treeUri != null) viewModel.setOutputFolder(null)
                                else folderLauncher.launch(null)
                            },
                            enabled = !running,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.weight(1f).height(46.dp),
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (treeUri == null) "Choose folder" else "Reset folder",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Saving to " + outputLabel(context, treeUri),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        item(key = "action") {
            AnimatedContent(
                targetState = running,
                transitionSpec = {
                    (fadeIn(tween(180)) + scaleIn(initialScale = 0.98f))
                        .togetherWith(fadeOut(tween(120)) + scaleOut(targetScale = 0.98f))
                },
                label = "actionButton",
            ) { isRunning ->
                if (isRunning) {
                    Button(
                        onClick = viewModel::cancelDownload,
                        enabled = state.phase != JobPhase.Stopping,
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        ),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                    ) {
                        if (state.phase == JobPhase.Stopping) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        } else {
                            Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            if (state.phase == JobPhase.Stopping) "Stopping after this track…" else "Stop download",
                            style = MaterialTheme.typography.titleSmall,
                        )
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
                        shape = MaterialTheme.shapes.medium,
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("Download songs", style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }

        if (state.phase != JobPhase.Idle) {
            item(key = "progress") {
                AppCard(modifier = Modifier.animateItem()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                progressLabel(state),
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                if (state.total > 0) "${state.completed} / ${state.total}" else "—",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { if (state.total == 0) 0f else progress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            strokeCap = StrokeCap.Round,
                        )
                    }
                }
            }
        }

        state.summary?.let { summary ->
            item(key = "summary") {
                AppCard(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.animateItem().animateContentSize(),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            if (summary.cancelled) "Run stopped" else "Run finished",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            StatTile(
                                "Saved",
                                "${summary.success}",
                                MaterialTheme.colorScheme.tertiaryContainer,
                                MaterialTheme.colorScheme.onTertiaryContainer,
                                Modifier.weight(1f),
                            )
                            StatTile(
                                "Skipped",
                                "${summary.skipped}",
                                MaterialTheme.colorScheme.surfaceContainerHighest,
                                MaterialTheme.colorScheme.onSurfaceVariant,
                                Modifier.weight(1f),
                            )
                            StatTile(
                                "Failed",
                                "${summary.failed}",
                                MaterialTheme.colorScheme.errorContainer,
                                MaterialTheme.colorScheme.onErrorContainer,
                                Modifier.weight(1f),
                            )
                        }
                        if (state.imported > 0) {
                            Text(
                                "${state.imported} file${if (state.imported == 1) "" else "s"} saved to your music library",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        state.message?.let { message ->
            item(key = "message") {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    modifier = Modifier.fillMaxWidth().animateItem(),
                ) {
                    Row(
                        modifier = Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Rounded.Error,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                        )
                        IconButton(onClick = viewModel::dismissMessage) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Dismiss",
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }
                }
            }
        }

        if (state.tracks.isEmpty()) {
            item(key = "empty") {
                AppCard(modifier = Modifier.animateItem()) {
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 26.dp, horizontal = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier.size(48.dp).background(
                                MaterialTheme.colorScheme.surfaceContainerHigh,
                                CircleShape,
                            ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        Text(
                            "Queue is empty",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.padding(top = 12.dp),
                        )
                        Text(
                            "Per-track progress and results will appear here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }
        } else {
            item(key = "tracks-title") {
                SectionHeader("Queue") {
                    Text(
                        "${state.tracks.size}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(state.tracks, key = { it.index }) { track ->
                TrackCard(track, modifier = Modifier.animateItem())
            }
        }

        if (state.log.isNotEmpty()) {
            item(key = "log-toggle") {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                    onClick = { showLog = !showLog },
                    modifier = Modifier.fillMaxWidth().animateItem(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Activity log",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            "${state.log.size} lines",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Icon(
                            if (showLog) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (showLog) "Hide activity" else "Show activity",
                            modifier = Modifier.padding(start = 6.dp).size(20.dp),
                        )
                    }
                }
            }
            item(key = "log") {
                AnimatedVisibility(
                    visible = showLog,
                    enter = expandVertically(tween(220)) + fadeIn(tween(180)),
                    exit = shrinkVertically(tween(180)) + fadeOut(tween(120)),
                ) {
                    AppCard(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        modifier = Modifier.animateItem(),
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            state.log.takeLast(40).forEach { line ->
                                Text(
                                    line,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackCard(track: TrackItem, modifier: Modifier = Modifier) {
    val accent by animateColorAsState(
        targetValue = when (track.status) {
            TrackStatus.Running -> MaterialTheme.colorScheme.primary
            TrackStatus.Done -> MaterialTheme.colorScheme.tertiary
            TrackStatus.Failed -> MaterialTheme.colorScheme.error
            TrackStatus.Skipped -> MaterialTheme.colorScheme.outline
            TrackStatus.Pending -> MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = tween(260),
        label = "trackAccent",
    )
    val badgeContent = when (track.status) {
        TrackStatus.Running -> MaterialTheme.colorScheme.onPrimary
        TrackStatus.Done -> MaterialTheme.colorScheme.onTertiary
        TrackStatus.Failed -> MaterialTheme.colorScheme.onError
        TrackStatus.Skipped -> MaterialTheme.colorScheme.onSurfaceVariant
        TrackStatus.Pending -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val container by animateColorAsState(
        targetValue = when (track.status) {
            TrackStatus.Running -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
            TrackStatus.Failed -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
            else -> MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = tween(260),
        label = "trackContainer",
    )

    AppCard(
        containerColor = container,
        modifier = modifier.animateContentSize(spring(dampingRatio = 0.88f, stiffness = 360f)),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier.size(34.dp).background(accent, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedContent(
                    targetState = track.status,
                    transitionSpec = {
                        (fadeIn(tween(180)) + scaleIn(initialScale = 0.7f))
                            .togetherWith(fadeOut(tween(120)) + scaleOut(targetScale = 0.7f))
                    },
                    label = "trackStatusIcon",
                ) { status ->
                    when (status) {
                        TrackStatus.Pending -> Icon(
                            Icons.Rounded.HourglassEmpty,
                            contentDescription = "Pending",
                            tint = badgeContent,
                            modifier = Modifier.size(18.dp),
                        )
                        TrackStatus.Running -> CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.2.dp,
                            color = badgeContent,
                        )
                        TrackStatus.Done -> Icon(
                            Icons.Rounded.Check,
                            contentDescription = "Done",
                            tint = badgeContent,
                            modifier = Modifier.size(18.dp),
                        )
                        TrackStatus.Skipped -> Icon(
                            Icons.Rounded.SkipNext,
                            contentDescription = "Skipped",
                            tint = badgeContent,
                            modifier = Modifier.size(18.dp),
                        )
                        TrackStatus.Failed -> Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Failed",
                            tint = badgeContent,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
            Column(Modifier.weight(1f)) {
                Text(
                    "${track.artist} — ${track.title}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val detail = when {
                    track.status == TrackStatus.Skipped && track.reason == "already_done" -> "Already in done.txt"
                    track.status == TrackStatus.Skipped && track.reason == "exists" -> "File already exists"
                    track.status == TrackStatus.Failed -> track.reason ?: "Download failed"
                    track.status == TrackStatus.Running -> "Downloading and tagging…"
                    track.status == TrackStatus.Pending -> "Waiting"
                    track.status == TrackStatus.Done -> "Tagged and saved"
                    else -> null
                }
                detail?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (track.status == TrackStatus.Failed) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
    }
}

private fun progressLabel(state: DownloadState): String = when (state.phase) {
    JobPhase.Preparing -> "Preparing queue…"
    JobPhase.Running -> "Downloading and tagging"
    JobPhase.Stopping -> "Finishing current track…"
    JobPhase.Finished -> when {
        state.summary?.cancelled == true -> "Run stopped"
        state.message != null -> "Run failed"
        else -> "All done"
    }
    JobPhase.Idle -> "Idle"
}

private fun outputLabel(context: android.content.Context, treeUri: String?): String {
    if (treeUri == null) return "Music/TrackFetch"
    return runCatching {
        val uri = Uri.parse(treeUri)
        val name = DocumentFile.fromTreeUri(context, uri)?.name
        if (name.isNullOrBlank()) "selected folder" else name
    }.getOrDefault("selected folder")
}
