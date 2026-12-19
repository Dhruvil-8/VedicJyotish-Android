package com.example.vedicjyotish.data.astrology

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject

fun JsonObject?.obj(key: String): JsonObject? =
    if (this != null && has(key) && get(key).isJsonObject) getAsJsonObject(key) else null

fun JsonObject?.arr(key: String): JsonArray? =
    if (this != null && has(key) && get(key).isJsonArray) getAsJsonArray(key) else null

fun JsonObject?.str(key: String, default: String = "—"): String {
    if (this == null || !has(key)) return default
    val el: JsonElement = get(key)
    return if (el.isJsonPrimitive) el.asString else default
}

fun JsonObject?.num(key: String, default: Double = 0.0): Double {
    if (this == null || !has(key)) return default
    val el: JsonElement = get(key)
    return if (el.isJsonPrimitive && el.asJsonPrimitive.isNumber) el.asDouble else default
}

fun JsonObject?.intVal(key: String, default: Int = 0): Int {
    if (this == null || !has(key)) return default
    val el: JsonElement = get(key)
    return if (el.isJsonPrimitive && el.asJsonPrimitive.isNumber) el.asInt else default
}

fun JsonObject?.bool(key: String, default: Boolean = false): Boolean {
    if (this == null || !has(key)) return default
    val el: JsonElement = get(key)
    return if (el.isJsonPrimitive && el.asJsonPrimitive.isBoolean) el.asBoolean else default
}
