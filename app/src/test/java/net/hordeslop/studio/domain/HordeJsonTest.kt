package net.hordeslop.studio.domain

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HordeJsonTest {

    @Test
    fun parseObjectOrNull_handlesValidInvalidAndNonObjectInputs() {
        assertNull(HordeJson.parseObjectOrNull(null))
        assertNull(HordeJson.parseObjectOrNull("   "))
        assertNull(HordeJson.parseObjectOrNull("[1, 2, 3]"))
        assertNull(HordeJson.parseObjectOrNull("{not valid"))

        val parsed = HordeJson.parseObjectOrNull("  { \"prompt\": \"sunset\", \"steps\": 25 }  ")
        assertEquals("sunset", parsed?.stringOrNull("prompt"))
        assertEquals(25, parsed?.intOrNull("steps"))
    }

    @Test
    fun jsonObjectAndElementExtractorsHandleNullsBlanksAndPrimitivesSafely() {
        val obj = buildJsonObject {
            put("text", "  hello  ")
            put("blank", "   ")
            put("nullVal", JsonNull)
            put("intVal", 42)
            put("longVal", 9_000_000_000L)
            put("floatVal", 7.5f)
            put("doubleVal", 12.25)
            put("boolVal", true)
            put("nested", buildJsonObject { put("k", "v") })
            put("arr", buildJsonArray { add(JsonPrimitive("a")) })
        }

        assertEquals("  hello  ", obj.stringOrNull("text"))
        assertEquals("hello", obj.nonBlankStringOrNull("text"))
        assertEquals("   ", obj.stringOrNull("blank"))
        assertNull(obj.nonBlankStringOrNull("blank"))
        assertNull(obj.stringOrNull("nullVal"))
        assertNull(obj.nonBlankStringOrNull("nullVal"))
        assertNull(obj.intOrNull("nullVal"))
        assertNull(obj.boolOrNull("nullVal"))
        assertEquals(42, obj.intOrNull("intVal"))
        assertEquals(9_000_000_000L, obj.longOrNull("longVal"))
        assertEquals(7.5f, obj.floatOrNull("floatVal"))
        assertEquals(12.25, obj.doubleOrNull("doubleVal")!!, 0.0001)
        assertEquals(true, obj.boolOrNull("boolVal"))
        assertEquals("v", obj.objectOrNull("nested")?.stringOrNull("k"))
        assertEquals(1, obj.arrayOrNull("arr")?.size)

        val arrElem = JsonArray(listOf(JsonPrimitive("x")))
        assertNull(arrElem.jsonPrimitiveOrNull())
        assertNull(arrElem.jsonObjectOrNull())
        assertEquals(1, arrElem.jsonArrayOrNull()?.size)
        assertNull((null as JsonObject?).jsonObjectOrNull())
        assertFalse(HordeJson.prettyBackup.encodeToString(JsonObject.serializer(), obj).isBlank())
        assertTrue(HordeJson.pretty.encodeToString(JsonObject.serializer(), obj).contains("\n"))
    }
}
