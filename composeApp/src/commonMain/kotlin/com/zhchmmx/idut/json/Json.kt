package com.zhchmmx.idut.json

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * org.json 风格的跨平台 JSON 包装，底层是 kotlinx.serialization。
 *
 * 原 Android 工程的数据层全部按 org.json 的 opt* 语义写成；这里保留同样的
 * API（opt 返回 Any?、optString 会把数字/布尔转成字符串、JSONObject.NULL 哨兵），
 * 让业务代码可以几乎原样迁移到 commonMain，降低移植出错的风险。
 */
class JSONObject {

    private val map: LinkedHashMap<String, JsonElement>

    constructor() {
        map = LinkedHashMap()
    }

    constructor(text: String) {
        val element = Json.parseToJsonElement(text)
        require(element is JsonObject) { "Not a JSON object: ${text.take(60)}" }
        map = LinkedHashMap(element)
    }

    internal constructor(source: Map<String, JsonElement>) {
        map = LinkedHashMap(source)
    }

    fun put(key: String, value: Any?): JSONObject {
        if (value == null) {
            map.remove(key)
        } else {
            map[key] = wrap(value)
        }
        return this
    }

    fun has(key: String): Boolean = map.containsKey(key)

    fun isNull(key: String): Boolean = !map.containsKey(key) || map[key] == null || map[key] === NULL

    fun getLong(key: String): Long = optLong(key, 0L)

    fun remove(key: String): JSONObject {
        map.remove(key)
        return this
    }

    fun keys(): Iterator<String> = map.keys.iterator()

    fun opt(key: String): Any? = map[key]?.let { unwrap(it) }

    fun optString(key: String, fallback: String = ""): String = when (val v = opt(key)) {
        is String -> v
        is Number -> v.toString()
        is Boolean -> v.toString()
        else -> fallback
    }

    fun optInt(key: String, fallback: Int = 0): Int = when (val v = opt(key)) {
        is Number -> v.toInt()
        is String -> v.trim().toIntOrNull() ?: v.trim().toDoubleOrNull()?.toInt() ?: fallback
        else -> fallback
    }

    fun optLong(key: String, fallback: Long = 0L): Long = when (val v = opt(key)) {
        is Number -> v.toLong()
        is String -> v.trim().toLongOrNull() ?: v.trim().toDoubleOrNull()?.toLong() ?: fallback
        else -> fallback
    }

    fun optBoolean(key: String, fallback: Boolean = false): Boolean = when (val v = opt(key)) {
        is Boolean -> v
        is String -> when {
            v.equals("true", ignoreCase = true) -> true
            v.equals("false", ignoreCase = true) -> false
            else -> fallback
        }
        else -> fallback
    }

    fun optJSONObject(key: String): JSONObject? = opt(key) as? JSONObject

    fun optJSONArray(key: String): JSONArray? = opt(key) as? JSONArray

    fun getString(key: String): String =
        opt(key) as? String ?: throw IllegalArgumentException("No string value for $key")

    fun getInt(key: String): Int = when (val v = opt(key)) {
        is Number -> v.toInt()
        is String -> v.trim().toInt()
        else -> throw IllegalArgumentException("No int value for $key")
    }

    fun getJSONArray(key: String): JSONArray =
        optJSONArray(key) ?: throw IllegalArgumentException("No array value for $key")

    fun getJSONObject(key: String): JSONObject =
        optJSONObject(key) ?: throw IllegalArgumentException("No object value for $key")

    internal fun element(): JsonObject = JsonObject(map)

    override fun toString(): String = JsonObject(map).toString()

    companion object {
        /** org.json 的 NULL 哨兵：opt 遇到 JSON null 时返回它而不是 Kotlin null。 */
        internal val NULL: Any = object {
            override fun toString(): String = "null"
        }
    }
}

class JSONArray {

    private val list: MutableList<JsonElement>

    constructor() {
        list = mutableListOf()
    }

    constructor(text: String) {
        val element = Json.parseToJsonElement(text)
        require(element is JsonArray) { "Not a JSON array: ${text.take(60)}" }
        list = element.toMutableList()
    }

    constructor(collection: Collection<*>) {
        list = collection.map { wrap(it) }.toMutableList()
    }

    internal constructor(source: List<JsonElement>) {
        list = source.toMutableList()
    }

    fun put(value: Any?): JSONArray {
        list.add(wrap(value))
        return this
    }

    fun length(): Int = list.size

    fun opt(index: Int): Any? = list.getOrNull(index)?.let { unwrap(it) }

    fun optString(index: Int, fallback: String = ""): String = when (val v = opt(index)) {
        is String -> v
        is Number -> v.toString()
        is Boolean -> v.toString()
        else -> fallback
    }

    fun optInt(index: Int, fallback: Int = 0): Int = when (val v = opt(index)) {
        is Number -> v.toInt()
        is String -> v.toIntOrNull() ?: fallback
        else -> fallback
    }

    fun getInt(index: Int): Int = when (val v = opt(index)) {
        is Number -> v.toInt()
        is String -> v.trim().toInt()
        else -> throw IllegalArgumentException("No int value at $index")
    }

    fun optJSONObject(index: Int): JSONObject? = opt(index) as? JSONObject

    fun getJSONObject(index: Int): JSONObject =
        optJSONObject(index) ?: throw IllegalArgumentException("No object value at $index")

    fun optJSONArray(index: Int): JSONArray? = opt(index) as? JSONArray

    internal fun element(): JsonArray = JsonArray(list)

    override fun toString(): String = JsonArray(list).toString()
}

/** 对应 org.json.JSONTokener：nextValue 可能返回 String / JSONObject / JSONArray / Number 等。 */
class JSONTokener(private val text: String) {
    fun nextValue(): Any? = unwrap(Json.parseToJsonElement(text))
}

internal fun wrap(value: Any?): JsonElement = when (value) {
    null -> JsonNull
    is JsonElement -> value
    is JSONObject -> value.element()
    is JSONArray -> value.element()
    is String -> JsonPrimitive(value)
    is Boolean -> JsonPrimitive(value)
    is Int -> JsonPrimitive(value)
    is Long -> JsonPrimitive(value)
    is Double -> JsonPrimitive(value)
    is Float -> JsonPrimitive(value.toDouble())
    is Number -> JsonPrimitive(value)
    is Collection<*> -> JsonArray(value.map { wrap(it) })
    else -> {
        if (value === JSONObject.NULL) JsonNull else JsonPrimitive(value.toString())
    }
}

internal fun unwrap(element: JsonElement): Any? = when (element) {
    is JsonNull -> JSONObject.NULL
    is JsonObject -> JSONObject(element)
    is JsonArray -> JSONArray(element)
    is JsonPrimitive -> when {
        element.isString -> element.content
        element.content == "true" -> true
        element.content == "false" -> false
        else -> element.content.toLongOrNull()
            ?: element.content.toDoubleOrNull()
            ?: element.content
    }
}