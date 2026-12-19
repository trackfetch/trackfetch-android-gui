package com.trackfetch.android.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.trackfetch.android.data.ConfigKeySpec
import java.util.Locale
import kotlin.math.roundToInt

private val groupOrder = listOf(
    "output",
    "behavior",
    "metadata",
    "matching",
    "lyrics",
    "providers",
    "credentials",
    "appearance",
    "input",
)

private fun groupLabel(group: String): String = when (group) {
    "output" -> "Output"
    "behavior" -> "Behavior"
    "metadata" -> "Sources"
    "matching" -> "Matching"
    "lyrics" -> "Lyrics"
    "providers" -> "Providers"
    "credentials" -> "Credentials"
    "appearance" -> "Appearance"
    "input" -> "Input"
    else -> group.replaceFirstChar { it.uppercase() }
}

private fun keyLabel(name: String): String = name
    .replace('_', ' ')
    .replaceFirstChar { it.uppercase() }

private fun orderedGroups(schema: com.trackfetch.android.data.ConfigSchema): List<Pair<String, List<ConfigKeySpec>>> {
    val raw = schema.groups.toMap()
    val known = groupOrder.mapNotNull { name -> raw[name]?.let { name to it } }
    val extra = raw.filterKeys { it !in groupOrder }.toSortedMap().toList()
    return known + extra
}

@Composable
fun SettingsScreen(viewModel: AppViewModel, modifier: Modifier = Modifier) {
    val schema by viewModel.settings.schema.collectAsState()
    val stored by viewModel.settings.values.collectAsState()
    val loadError by viewModel.settings.loadError.collectAsState()
    val unknown by viewModel.settings.unknownKeys.collectAsState()
    val saving by viewModel.saving.collectAsState()
    val message by viewModel.settingsMessage.collectAsState()

    val current = schema
    if (current == null) {
        Column(
            modifier.fillMaxSize().statusBarsPadding().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (loadError == null) {
                CircularProgressIndicator()
                Text("Reading the engine config schema…", modifier = Modifier.padding(top = 12.dp))
            } else {
                Text("Could not load the config schema", style = MaterialTheme.typography.titleMedium)
                Text(loadError ?: "", color = MaterialTheme.colorScheme.error)
            }
        }
        return
    }

    val edited = remember(current, stored) { mutableStateMapOf<String, String>().apply { putAll(stored) } }
    var query by remember { mutableStateOf("") }
    var selectedGroup by remember { mutableStateOf("all") }
    val groups = orderedGroups(current)
    val normalizedQuery = query.trim().lowercase(Locale.ROOT)
    val filtered = groups.mapNotNull { (group, keys) ->
        if (selectedGroup != "all" && selectedGroup != group) return@mapNotNull null
        if (normalizedQuery.isEmpty()) return@mapNotNull group to keys
        val matches = keys.filter { key ->
            key.name.contains(normalizedQuery, ignoreCase = true) ||
                key.description.contains(normalizedQuery, ignoreCase = true) ||
                groupLabel(group).contains(normalizedQuery, ignoreCase = true)
        }
        if (matches.isEmpty()) null else group to matches
    }
    val matchCount = filtered.sumOf { it.second.size }
    val dirtyCount = current.keys.count { key ->
        (edited[key.name] ?: "") != (stored[key.name] ?: "")
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "header") {
            Column {
                Text(
                    "Settings",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    "Every engine option, validated by trackfetch before saving.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item(key = "toolbar") {
            Card(
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Search settings…") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = CircleShape,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.4f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.3f),
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = selectedGroup == "all",
                            onClick = { selectedGroup = "all" },
                            label = { Text("All") },
                            shape = CircleShape,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                        )
                        groups.forEach { (group, keys) ->
                            FilterChip(
                                selected = selectedGroup == group,
                                onClick = { selectedGroup = group },
                                label = { Text("${groupLabel(group)} · ${keys.size}") },
                                shape = CircleShape,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = { viewModel.saveSettings(edited.toMap()) },
                            enabled = !saving,
                            shape = CircleShape,
                            modifier = Modifier.weight(1f).height(48.dp),
                        ) {
                            if (saving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                            } else {
                                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(if (saving) "Validating…" else "Save")
                        }
                        OutlinedButton(
                            onClick = viewModel::resetSettings,
                            enabled = !saving,
                            shape = CircleShape,
                            modifier = Modifier.height(48.dp),
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Defaults")
                        }
                    }
                    AnimatedVisibility(
                        visible = dirtyCount > 0,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically(),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Text(
                                "$dirtyCount unsaved change${if (dirtyCount == 1) "" else "s"}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            )
                        }
                    }
                }
            }
        }

        message?.let { text ->
            item(key = "message") {
                val isError = !(text.startsWith("Settings saved") || text.startsWith("Defaults"))
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }
            }
        }

        if (unknown.isNotEmpty()) {
            item(key = "unknown") {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        "Ignored unknown keys from an older version: ${unknown.joinToString(", ")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }
            }
        }

        if (matchCount == 0) {
            item(key = "no-results") {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(32.dp),
                        )
                        Text(
                            "No settings match “$query”",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(top = 10.dp),
                        )
                    }
                }
            }
        } else {
            filtered.forEach { (group, keys) ->
                item(key = "group-$group") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp, start = 4.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            groupLabel(group),
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            "${keys.size}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                items(keys, key = { "${group}-${it.name}" }) { key ->
                    SettingCard(
                        spec = key,
                        value = edited[key.name] ?: "",
                        onChange = { edited[key.name] = it },
                    )
                }
            }
        }

        item(key = "footer-note") {
            Text(
                "Secret values are encrypted with the Android Keystore. The engine validates the whole configuration before anything is saved.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun SettingCard(spec: ConfigKeySpec, value: String, onChange: (String) -> Unit) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth().animateContentSize(),
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        keyLabel(spec.name),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        spec.name,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                spec.default?.let { default ->
                    val defaultText = remember(spec) { spec.defaultText() }
                    if (defaultText.isNotEmpty() && !spec.secret) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        ) {
                            Text(
                                "default $defaultText",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }
            Text(
                spec.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            when {
                spec.isBoolean -> Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        if (value.equals("true", ignoreCase = true)) "Enabled" else "Disabled",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (value.equals("true", ignoreCase = true)) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Switch(
                        checked = value.equals("true", ignoreCase = true),
                        onCheckedChange = { onChange(if (it) "true" else "false") },
                    )
                }

                spec.name == "output" -> Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                ) {
                    Text(
                        "Managed by the app: finished files are staged and then imported into Music/TrackFetch or the folder picked on the Songs screen.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(12.dp),
                    )
                }

                spec.isEnum -> SettingEnumField(spec, value, onChange)

                spec.isNumber && spec.minimum != null && spec.maximum != null ->
                    SettingSliderField(spec, value, onChange)

                else -> SettingTextField(spec, value, onChange)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingEnumField(spec: ConfigKeySpec, value: String, onChange: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            label = { Text("Value") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, true),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            spec.choices.forEach { choice ->
                DropdownMenuItem(
                    text = { Text(choice) },
                    onClick = {
                        expanded = false
                        onChange(choice)
                    },
                )
            }
        }
    }
}

@Composable
private fun SettingSliderField(spec: ConfigKeySpec, value: String, onChange: (String) -> Unit) {
    val min = spec.minimum ?: 0.0
    val max = spec.maximum ?: 1.0
    val parsed = value.toDoubleOrNull()
    val current = (parsed ?: spec.defaultText().toDoubleOrNull() ?: min).coerceIn(min, max)
    val isInteger = spec.type == "integer"
    val steps = if (isInteger) ((max - min).roundToInt() - 1).coerceAtLeast(0) else 0

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Slider(
            value = current.toFloat(),
            onValueChange = { raw ->
                val next = if (isInteger) raw.roundToInt().toString()
                else String.format(Locale.US, "%.2f", (Math.round(raw * 100f) / 100f))
                onChange(next)
            },
            valueRange = min.toFloat()..max.toFloat(),
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            ),
            modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            keyboardOptions = KeyboardOptions(
                keyboardType = if (isInteger) KeyboardType.Number else KeyboardType.Decimal,
                imeAction = ImeAction.Done,
            ),
            modifier = Modifier.width(92.dp),
        )
    }
}

@Composable
private fun SettingTextField(spec: ConfigKeySpec, value: String, onChange: (String) -> Unit) {
    var visible by remember { mutableStateOf(false) }
    val secret = spec.secret
    val list = spec.isList
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = {
            Text(
                when {
                    secret -> "Secret value"
                    list -> "Items (one per line or comma separated)"
                    else -> "Value"
                },
            )
        },
        placeholder = { if (secret) Text("Stored encrypted on this device") },
        singleLine = !list,
        minLines = if (list) 2 else 1,
        shape = RoundedCornerShape(16.dp),
        visualTransformation = if (secret && !visible) PasswordVisualTransformation() else VisualTransformation.None,
        trailingIcon = if (secret) {
            {
                IconButton(onClick = { visible = !visible }) {
                    Icon(
                        if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = if (visible) "Hide secret" else "Show secret",
                    )
                }
            }
        } else null,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (spec.isNumber) KeyboardType.Decimal else KeyboardType.Text,
            imeAction = if (list) ImeAction.Default else ImeAction.Done,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
    if (spec.pattern != null) {
        Text(
            "Matches pattern ${spec.pattern}",
            style = MaterialTheme.typography.labelSmall,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (spec.minimum != null || spec.maximum != null) {
        val range = listOfNotNull(
            spec.minimum?.let { "min ${formatBound(it)}" },
            spec.maximum?.let { "max ${formatBound(it)}" },
        ).joinToString(" · ")
        Text(
            range,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun formatBound(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()
