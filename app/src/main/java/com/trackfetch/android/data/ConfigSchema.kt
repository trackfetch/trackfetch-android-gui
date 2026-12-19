package com.trackfetch.android.data

import org.json.JSONObject

/** One key of `trackfetch.bridge.config_schema()["keys"]`. */
data class ConfigKeySpec(
    val name: String,
    val type: String,
    val group: String,
    val description: String,
    val default: Any?,
    val choices: List<String>,
    val minimum: Double?,
    val maximum: Double?,
    val pattern: String?,
    val secret: Boolean,
) {
    val isBoolean: Boolean get() = type == "boolean"
    val isEnum: Boolean get() = type == "enum"
    val isList: Boolean get() = type == "string_list"
    val isNumber: Boolean get() = type == "number" || type == "integer"

    fun defaultText(): String = when {
        default == null -> ""
        isBoolean -> if (default == true || default == "true") "true" else "false"
        default is List<*> -> (default as List<*>).joinToString(", ") { it.toString() }
        default is Number -> {
            val number = default as Number
            val double = number.toDouble()
            if (double.isFinite() && double % 1.0 == 0.0) double.toLong().toString() else number.toString()
        }
        else -> default.toString()
    }

    companion object {
        fun fromJson(name: String, json: JSONObject): ConfigKeySpec {
            val choices = json.optJSONArray("choices")?.let { array ->
                (0 until array.length()).map { array.getString(it) }
            }.orEmpty()
            val default = when (val raw = json.opt("default")) {
                null, JSONObject.NULL -> null
                is org.json.JSONArray -> (0 until raw.length()).map { raw.get(it) }
                else -> raw
            }
            return ConfigKeySpec(
                name = name,
                type = json.optString("type", "string"),
                group = json.optString("group", "other"),
                description = json.optString("description"),
                default = default,
                choices = choices,
                minimum = json.optDouble("minimum").takeUnless { it.isNaN() },
                maximum = json.optDouble("maximum").takeUnless { it.isNaN() },
                pattern = json.optString("pattern").takeIf { it.isNotEmpty() },
                secret = json.optBoolean("secret", false),
            )
        }
    }
}

data class ConfigSchema(val keys: List<ConfigKeySpec>) {
    private val byName = keys.associateBy { it.name }

    val groups: List<Pair<String, List<ConfigKeySpec>>>
        get() = keys.groupBy { it.group }.toList().sortedBy { it.first }

    fun key(name: String): ConfigKeySpec? = byName[name]

    companion object {
        fun fromJson(json: JSONObject): ConfigSchema {
            val keysJson = json.getJSONObject("keys")
            val keys = keysJson.keys().asSequence()
                .map { ConfigKeySpec.fromJson(it, keysJson.getJSONObject(it)) }
                .toList()
            return ConfigSchema(keys)
        }
    }
}
