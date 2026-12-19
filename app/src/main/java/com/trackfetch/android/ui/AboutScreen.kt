package com.trackfetch.android.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.trackfetch.android.BuildConfig
import com.trackfetch.android.R
import com.trackfetch.android.engine.NativeToolInfo
import com.trackfetch.android.engine.ToolReport
import com.trackfetch.android.engine.YtDlpInfo
import com.trackfetch.android.ui.components.AppCard
import com.trackfetch.android.ui.components.ScreenHeader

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
    val spin = rememberInfiniteTransition(label = "refreshSpin")
    val spinAngle by spin.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
        label = "refreshAngle",
    )

    LazyColumn(
        modifier = modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "header") {
            ScreenHeader(
                title = "About",
                subtitle = "Versions, bundled tools and runtime status.",
            )
        }

        item(key = "hero") {
            AppCard(modifier = Modifier.animateItem()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(R.drawable.ic_brand),
                            contentDescription = null,
                            modifier = Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)),
                        )
                        Column(Modifier.padding(start = 12.dp)) {
                            Text(
                                "trackfetch for Android",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                "Version ${BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPill(
                            label = "Client ${BuildConfig.VERSION_NAME.substringBefore('-')}",
                            container = MaterialTheme.colorScheme.surfaceContainerHigh,
                            content = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        StatusPill(
                            label = "Engine ${BuildConfig.TRACKFETCH_VERSION}",
                            container = MaterialTheme.colorScheme.surfaceContainerHigh,
                            content = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        "Runtime code updates are " +
                            if (BuildConfig.ALLOW_RUNTIME_CODE_UPDATE) "enabled: only the pure-Python yt-dlp package can update at runtime."
                            else "disabled in this build.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item(key = "tools") {
            AboutSection(
                title = "Native tools",
                subtitle = "Bundled arm64-v8a binaries inside the APK.",
                modifier = Modifier.animateItem(),
                trailing = {
                    IconButton(onClick = { viewModel.refreshAbout() }, enabled = !busy) {
                        Icon(
                            Icons.Rounded.Refresh,
                            contentDescription = "Refresh tool status",
                            modifier = Modifier.graphicsLayer { rotationZ = if (busy) spinAngle else 0f },
                        )
                    }
                },
            ) {
                Crossfade(targetState = tools, animationSpec = tween(280), label = "toolsReport") { report ->
                    if (report == null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                            Text(
                                "Checking ffmpeg, ffprobe and deno…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 10.dp),
                            )
                        }
                    } else {
                        ToolStatus(report)
                    }
                }
            }
        }

        item(key = "ytdlp") {
            AboutSection(
                title = "yt-dlp",
                subtitle = "Audio search and downloads run in-process through yt_dlp.main.",
                modifier = Modifier.animateItem(),
            ) {
                YtDlpStatus(ytdlp)
                FilledTonalButton(
                    onClick = { viewModel.updateYtdlp() },
                    enabled = !busy && BuildConfig.ALLOW_RUNTIME_CODE_UPDATE,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.padding(top = 12.dp).height(44.dp),
                ) {
                    AnimatedContent(
                        targetState = busy,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "ytdlpBusy",
                    ) { isBusy ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                Icon(Icons.Rounded.SystemUpdateAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(if (isBusy) "Checking PyPI…" else "Check yt-dlp update")
                        }
                    }
                }
                AnimatedVisibility(visible = message != null) {
                    message?.let {
                        val failed = it.startsWith("Update failed")
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = if (failed) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer,
                            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                        ) {
                            Text(
                                it,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (failed) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    }
                }
                Text(
                    "Updates download the pure-Python yt-dlp wheel from PyPI, verify its SHA-256 and keep the bundled copy as a fallback. ffmpeg, ffprobe and deno never change at runtime.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
        }

        item(key = "log") {
            AboutSection(
                title = "Last run log",
                subtitle = if (log.isEmpty()) "No runs yet." else "The most recent ${log.size} lines.",
                modifier = Modifier.animateItem(),
            ) {
                if (log.isNotEmpty()) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            log.forEach { line ->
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
private fun StatusPill(label: String, container: Color, content: Color) {
    com.trackfetch.android.ui.components.StatusPill(text = label, container = container, content = content)
}

@Composable
private fun AboutSection(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    AppCard(modifier = modifier) {
        Column(Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                trailing?.invoke()
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun ToolStatus(report: ToolReport) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ToolRow(report.ffmpeg)
        ToolRow(report.ffprobe)
        ToolRow(report.deno)
    }
}

@Composable
private fun ToolRow(tool: NativeToolInfo) {
    val good = tool.present
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (good) MaterialTheme.colorScheme.surfaceContainerHigh
        else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                if (good) Icons.Rounded.CheckCircle else Icons.Rounded.Error,
                contentDescription = if (good) "Ready" else "Missing",
                tint = if (good) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp),
            )
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        tool.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        if (good) " · ready" else " · missing",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (good) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
                    )
                }
                tool.version?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                tool.path?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                tool.error?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

@Composable
private fun YtDlpStatus(info: YtDlpInfo?) {
    if (info == null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
            Text(
                "Checking yt-dlp…",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(start = 10.dp),
            )
        }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                Icons.Rounded.Terminal,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Text(
                info.version ?: "unknown version",
                style = MaterialTheme.typography.titleSmall,
                fontFamily = FontFamily.Monospace,
            )
            com.trackfetch.android.ui.components.StatusPill(
                text = if (info.updated) "updated copy" else "bundled",
                container = if (info.updated) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                content = if (info.updated) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        info.modulePath?.let {
            Text(
                it,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        info.error?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}
