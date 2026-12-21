package com.trackfetch.android.data

import android.content.Context
import com.trackfetch.android.engine.PythonEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Dynamic settings built from `trackfetch.bridge.config_schema()`.
 *
 * Non-secret values live in a trackfetch-compatible `config.ini`
 * (`[trackfetch]` section) inside `filesDir`; secret values are kept in
 * [SecretStore] (Android Keystore) and injected only when a run starts.
 */
class SettingsRepository(
    private val context: Context,
    private val engine: PythonEngine,
    private val secrets: SecretStore,
    private val prefs: android.content.SharedPreferences,
) {

    private val _schema = MutableStateFlow<ConfigSchema?>(null)
    val schema: StateFlow<ConfigSchema?> = _schema

    private val _values = MutableStateFlow<Map<String, String>>(emptyMap())
    val values: StateFlow<Map<String, String>> = _values

    private val _loadError = MutableStateFlow<String?>(null)
    val loadError: StateFlow<String?> = _loadError

    private val _unknownKeys = MutableStateFlow<List<String>>(emptyList())
    val unknownKeys: StateFlow<List<String>> = _unknownKeys

    private val configFile: File get() = File(context.filesDir, CONFIG_NAME)

    private val _outputTreeUri = MutableStateFlow(prefs.getString(KEY_OUTPUT_TREE, null))
    val outputTreeUri: StateFlow<String?> = _outputTreeUri.asStateFlow()
    val outputTreeUriValue: String? get() = _outputTreeUri.value

    fun setOutputTreeUri(uri: String?) {
        prefs.edit().apply {
            if (uri == null) remove(KEY_OUTPUT_TREE) else putString(KEY_OUTPUT_TREE, uri)
        }.apply()
        _outputTreeUri.value = uri
    }

    val stagingDir: File get() = File(context.filesDir, "staging").apply { mkdirs() }

    suspend fun load() = withContext(Dispatchers.IO) {
        val result = engine.schema()
        result.onFailure { error ->
            _loadError.value = error.message ?: "Could not read config schema"
        }
        result.onSuccess { json ->
            val schema = ConfigSchema.fromJson(json)
            _schema.value = schema
            val stored = readIni()
            val merged = LinkedHashMap<String, String>()
            val unknown = mutableListOf<String>()
            for (key in schema.keys) {
                val text = when {
                    key.secret -> secrets.get(key.name).orEmpty()
                    stored.containsKey(key.name) -> stored.getValue(key.name)
                    else -> key.defaultText()
                }
                merged[key.name] = text
            }
            for (storedKey in stored.keys) {
                if (schema.key(storedKey) == null) unknown += storedKey
            }
            _unknownKeys.value = unknown
            _values.value = merged
            _loadError.value = null
        }
    }

    fun update(name: String, text: String) {
        _values.value = _values.value.toMutableMap().apply { put(name, text) }
    }

    fun resetToDefaults() {
        val schema = _schema.value ?: return
        _values.value = schema.keys.associate { key ->
            key.name to if (key.secret) secrets.get(key.name).orEmpty() else key.defaultText()
        }
    }

    /** Validate with the engine, then persist. */
    suspend fun save(values: Map<String, String>): Result<Unit> = withContext(Dispatchers.IO) {
        val schema = _schema.value ?: return@withContext Result.failure(IllegalStateException("Schema not loaded"))
        val config = buildConfig(schema, values, stagingDir.absolutePath)
        engine.validate(config).mapCatching {
            writeIni(schema, values)
            for (key in schema.keys.filter { it.secret }) {
                secrets.put(key.name, values[key.name].orEmpty())
            }
            _values.value = values
        }
    }

    /**
     * Build the dict handed to `trackfetch.bridge`.
     *
     * `output` is always the app's staging directory: finished files are
     * imported into MediaStore/SAF by [OutputRepository] afterwards.
     */
    fun buildConfig(
        schema: ConfigSchema,
        values: Map<String, String> = _values.value,
        outputPath: String = stagingDir.absolutePath,
    ): JSONObject {
        val config = JSONObject()
        config.put("output", outputPath)

        for (key in schema.keys) {
            if (key.name == "output") continue
            val raw = (values[key.name] ?: key.defaultText()).trim()
            if (raw.isEmpty()) continue

            when {
                key.isBoolean -> config.put(key.name, raw.equals("true", ignoreCase = true))
                key.type == "integer" -> raw.toLongOrNull()?.let { config.put(key.name, it) }
                key.type == "number" -> raw.toDoubleOrNull()?.let { config.put(key.name, it) }
                key.isList -> {
                    val items = raw.split('\n', ',').map { it.trim() }.filter { it.isNotEmpty() }
                    config.put(key.name, JSONArray(items))
                }
                else -> config.put(key.name, raw)
            }
        }
        return config
    }

    private fun readIni(): Map<String, String> {
        if (!configFile.isFile) return emptyMap()
        val result = LinkedHashMap<String, String>()
        var inSection = true
        for (line in configFile.readLines()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith(";")) continue
            if (trimmed.startsWith("[")) {
                inSection = trimmed.equals("[$SECTION]", ignoreCase = true)
                continue
            }
            if (!inSection) continue
            val index = trimmed.indexOf('=')
            if (index <= 0) continue
            result[trimmed.substring(0, index).trim()] = trimmed.substring(index + 1).trim()
        }
        return result
    }

    private fun writeIni(schema: ConfigSchema, values: Map<String, String>) {
        val builder = StringBuilder()
        builder.append("# Managed by trackfetch-android. Secrets are stored in the Android Keystore.\n")
        builder.append("[$SECTION]\n")
        for (key in schema.keys) {
            if (key.secret) continue
            val raw = (values[key.name] ?: "").trim()
            val text = if (key.isList) {
                raw.split('\n', ',').map { it.trim() }.filter { it.isNotEmpty() }.joinToString(",")
            } else {
                raw.replace("\n", " ")
            }
            builder.append(key.name).append(" = ").append(text).append('\n')
        }
        val temporary = File(configFile.parentFile, "$CONFIG_NAME.tmp")
        temporary.writeText(builder.toString())
        if (!temporary.renameTo(configFile)) {
            configFile.writeText(builder.toString())
            temporary.delete()
        }
    }

    private companion object {
        const val CONFIG_NAME = "config.ini"
        const val SECTION = "trackfetch"
        const val KEY_OUTPUT_TREE = "output_tree_uri"
    }
}
