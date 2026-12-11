package net.hordeslop.studio.domain

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull

/**
 * Canonical [Json] instances and safe [JsonObject] / [JsonElement] primitive extractors shared
 * across `data/`, `domain/`, and `ui/`.
 */
object HordeJson {
    val app: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
        coerceInputValues = true
    }

    val lenient: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    val pretty: Json = Json {
        prettyPrint = true
    }

    val prettyBackup: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    fun parseObjectOrNull(raw: String?, json: Json = lenient): JsonObject? {
        val trimmed = raw?.trim()?.takeIf { it.startsWith("{") } ?: return null
        return runCatching { json.parseToJsonElement(trimmed) as? JsonObject }.getOrNull()
    }
}

fun JsonElement?.jsonPrimitiveOrNull(): JsonPrimitive? = this as? JsonPrimitive

fun JsonElement?.jsonObjectOrNull(): JsonObject? = this as? JsonObject

fun JsonElement?.jsonArrayOrNull(): JsonArray? = this as? JsonArray

fun JsonElement?.primitiveContentOrNull(): String? = (this as? JsonPrimitive)?.contentOrNull

fun JsonElement?.nonBlankContentOrNull(): String? =
    primitiveContentOrNull()?.trim()?.takeIf { it.isNotBlank() }

fun JsonElement?.primitiveIntOrNull(): Int? = (this as? JsonPrimitive)?.intOrNull

fun JsonElement?.primitiveLongOrNull(): Long? = (this as? JsonPrimitive)?.longOrNull

fun JsonElement?.primitiveFloatOrNull(): Float? = (this as? JsonPrimitive)?.floatOrNull

fun JsonElement?.primitiveDoubleOrNull(): Double? = (this as? JsonPrimitive)?.doubleOrNull

fun JsonElement?.primitiveBooleanOrNull(): Boolean? = (this as? JsonPrimitive)?.booleanOrNull

fun JsonObject.objectOrNull(key: String): JsonObject? = this[key] as? JsonObject

fun JsonObject.arrayOrNull(key: String): JsonArray? = this[key] as? JsonArray

fun JsonObject.stringOrNull(key: String): String? = this[key].primitiveContentOrNull()

fun JsonObject.nonBlankStringOrNull(key: String): String? = this[key].nonBlankContentOrNull()

fun JsonObject.intOrNull(key: String): Int? = this[key].primitiveIntOrNull()

fun JsonObject.longOrNull(key: String): Long? = this[key].primitiveLongOrNull()

fun JsonObject.floatOrNull(key: String): Float? = this[key].primitiveFloatOrNull()

fun JsonObject.doubleOrNull(key: String): Double? = this[key].primitiveDoubleOrNull()

fun JsonObject.boolOrNull(key: String): Boolean? = this[key].primitiveBooleanOrNull()
