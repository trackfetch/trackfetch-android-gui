package com.trackfetch.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.trackfetch.android.data.ConfigKeySpec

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
        Column(modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
            if (loadError == null) {
                CircularProgressIndicator()
            } else {
                Text("Could not load the config schema", style = MaterialTheme.typography.titleMedium)
                Text(loadError ?: "", color = MaterialTheme.colorScheme.error)
            }
        }
        return
    }

    val edited = remember(current, stored) { mutableStateMapOf<String, String>().apply { putAll(stored) } }

    LazyColumn(modifier = modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(onClick = { viewModel.saveSettings(edited.toMap()) }, enabled = !saving) {
                    Text(if (saving) "Saving…" else "Save")
                }
                OutlinedButton(onClick = viewModel::resetSettings, enabled = !saving) {
                    Text("Defaults")
                }
            }
            message?.let {
                Text(
                    it,
                    color = if (it.startsWith("Settings saved") || it.startsWith("Defaults")) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (unknown.isNotEmpty()) {
                Text(
                    "Ignored unknown keys from an older version: ${unknown.joinToString(", ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 4.dp),
                )
            }
            Text(
                "Settings are validated by trackfetch before saving. Secret values are kept in the Android Keystore.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }

        current.groups.forEach { (group, keys) ->
            item(key = "header-$group") {
                Text(
                    group.replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
                )
            }
            items(keys, key = { it.name }) { key ->
                SettingField(
                    spec = key,
                    value = edited[key.name] ?: "",
                    onChange = { edited[key.name] = it },
                )
            }
        }
        item { Text("", modifier = Modifier.padding(bottom = 24.dp)) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingField(spec: ConfigKeySpec, value: String, onChange: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        when {
            spec.isBoolean -> Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(spec.name, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        spec.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = value.equals("true", ignoreCase = true),
                    onCheckedChange = { onChange(if (it) "true" else "false") },
                )
            }

            spec.isEnum -> {
                var expanded by remember { mutableStateOf(false) }
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                    OutlinedTextField(
                        value = value,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(spec.name) },
                        supportingText = { Text(spec.description) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(),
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

            spec.name == "output" -> {
                Text(spec.name, style = MaterialTheme.typography.bodyLarge)
                Text(
                    "Managed by the app: files are staged in app storage and imported into Music/TrackFetch " +
                        "or the folder selected on the download screen.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            else -> OutlinedTextField(
                value = value,
                onValueChange = onChange,
                label = { Text(spec.name) },
                supportingText = { Text(spec.description) },
                singleLine = !spec.isList,
                minLines = if (spec.isList) 2 else 1,
                visualTransformation = if (spec.secret) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
                keyboardOptions = KeyboardOptions(
                    keyboardType = when {
                        spec.isNumber -> KeyboardType.Number
                        else -> KeyboardType.Text
                    },
                    imeAction = ImeAction.Done,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
