package net.hordeslop.studio.domain

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import net.hordeslop.studio.data.local.StyleCacheBundleDto
import net.hordeslop.studio.data.local.StyleCacheManager
import net.hordeslop.studio.data.remote.HordeStyleDto
import net.hordeslop.studio.data.remote.ModelReferenceRepository
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class StyleInfoAssetsAndCacheTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    private fun repoWithResponses(responses: Map<String, String>): ModelReferenceRepository {
        val interceptor = Interceptor { chain ->
            val url = chain.request().url.toString()
            val body = responses[url]
            if (body != null) {
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(body.toResponseBody("application/json".toMediaType()))
                    .build()
            } else {
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(404)
                    .message("Not Found")
                    .body("{}".toResponseBody("application/json".toMediaType()))
                    .build()
            }
        }
        val client = OkHttpClient.Builder().addInterceptor(interceptor).build()
        return ModelReferenceRepository(rawOkHttpClient = client, json = json)
    }

    @Test
    fun mapApiStyleDecodesLorasAndTisFromNestedParamsAndIgnoresPromptSubstrings() {
        val dto = HordeStyleDto(
            id = "api-both",
            name = "API Both",
            prompt = "{p} <lora:999999:1.0> (embedding:888888:1.2)###{np}",
            models = listOf("Deliberate"),
            params = buildJsonObject {
                put("steps", 28)
                put("cfg_scale", 7.0)
                put("loras", buildJsonArray {
                    add(buildJsonObject {
                        put("name", "12345")
                        put("is_version", false)
                        put("model", 0.8)
                        put("clip", 0.6)
                        put("inject_trigger", "all")
                        put("inject_trigger_target", "prompt")
                    })
                    add(buildJsonObject {
                        put("name", "67890")
                        put("is_version", true)
                        put("model", 0.5)
                    })
                    // Duplicate entry preserved in array order
                    add(buildJsonObject {
                        put("name", "67890")
                        put("is_version", true)
                        put("model", 0.9)
                    })
                    // Missing is_version preserved with null
                    add(buildJsonObject {
                        put("name", "54321")
                        put("strength", 0.7)
                    })
                    // Malformed entries skipped
                    add(buildJsonObject { put("name", "   ") })
                    add(buildJsonObject { put("model", 0.4) })
                })
                put("tis", buildJsonArray {
                    add(buildJsonObject {
                        put("name", "22222")
                        put("strength", 0.85)
                        put("inject_ti", "negprompt")
                    })
                    add(buildJsonObject {
                        put("name", "bad_embedding_name")
                        put("strength", 1.1)
                    })
                    add(buildJsonObject { put("name", " ") })
                })
            },
        )

        val style = ModelReferenceRepository.mapApiStyle(dto)
        assertEquals(4, style.loras.size)
        assertEquals(
            HordeStyleLoraParam(
                name = "12345",
                modelStrength = 0.8f,
                clipStrength = 0.6f,
                isVersion = false,
                injectTrigger = "all",
                injectTriggerTarget = "prompt",
            ),
            style.loras[0],
        )
        assertEquals("67890", style.loras[1].name)
        assertEquals(0.5f, style.loras[1].modelStrength)
        assertNull(style.loras[1].clipStrength)
        assertEquals(true, style.loras[1].isVersion)
        // Duplicate kept in order
        assertEquals("67890", style.loras[2].name)
        assertEquals(0.9f, style.loras[2].modelStrength)
        assertEquals("54321", style.loras[3].name)
        assertNull(style.loras[3].isVersion)
        assertEquals(0.7f, style.loras[3].modelStrength)

        assertEquals(2, style.tis.size)
        assertEquals(
            HordeStyleTiParam(name = "22222", strength = 0.85f, injectTi = "negprompt"),
            style.tis[0],
        )
        assertEquals(
            HordeStyleTiParam(name = "bad_embedding_name", strength = 1.1f, injectTi = null),
            style.tis[1],
        )
        // Substrings inside prompt text must never create assets
        assertFalse(style.loras.any { it.name == "999999" })
        assertFalse(style.tis.any { it.name == "888888" })
    }

    @Test
    fun mapApiStyleHandlesLoraOnlyTiOnlyNeitherAndMalformedValues() {
        val loraOnly = ModelReferenceRepository.mapApiStyle(
            HordeStyleDto(
                id = "lora-only",
                name = "Lora Only",
                params = buildJsonObject {
                    put("loras", buildJsonArray {
                        add(buildJsonObject {
                            put("name", "111")
                            put("model", "not-a-number")
                            put("clip", Double.NaN)
                            put("is_version", "yes")
                        })
                    })
                },
            ),
        )
        assertEquals(1, loraOnly.loras.size)
        assertEquals("111", loraOnly.loras[0].name)
        assertNull(loraOnly.loras[0].modelStrength)
        assertNull(loraOnly.loras[0].clipStrength)
        assertNull(loraOnly.loras[0].isVersion)
        assertTrue(loraOnly.tis.isEmpty())

        val tiOnly = ModelReferenceRepository.mapApiStyle(
            HordeStyleDto(
                id = "ti-only",
                name = "TI Only",
                params = buildJsonObject {
                    put("tis", buildJsonArray {
                        add(buildJsonObject {
                            put("name", "333")
                            put("strength", 1.2)
                        })
                    })
                },
            ),
        )
        assertTrue(tiOnly.loras.isEmpty())
        assertEquals(listOf(HordeStyleTiParam(name = "333", strength = 1.2f)), tiOnly.tis)

        val neither = ModelReferenceRepository.mapApiStyle(
            HordeStyleDto(id = "none-assets", name = "None", params = null),
        )
        assertTrue(neither.loras.isEmpty())
        assertTrue(neither.tis.isEmpty())
    }

    @Test
    fun parseRepoStylesJsonAndLoadPrimaryAndSecondaryReposPreserveAssetsAndCacheRoundTrip() = runBlocking {
        val primaryUrl = "https://example.com/primary/styles.json"
        val secondaryUrl = "https://example.com/secondary/styles.json"
        val primaryJson = """
            {
              "Primary Both": {
                "prompt": "{p}###{np}",
                "steps": 25,
                "loras": [
                  {"name": "1001", "is_version": false, "model": 0.8, "clip": 0.7},
                  {"name": "   "},
                  "ignored-primitive"
                ],
                "tis": [
                  {"name": "2002", "strength": 0.9, "inject_ti": "prompt"}
                ]
              },
              "Primary Plain": {
                "prompt": "{p}"
              }
            }
        """.trimIndent()
        val secondaryJson = """
            {
              "Secondary LoRA": {
                "prompt": "{p}, cinematic###{np}, ugly",
                "loras": [
                  {"name": "3003", "is_version": true, "model": 0.65, "inject_trigger": "cinematic", "inject_trigger_target": "prompt"}
                ]
              },
              "Secondary Malformed": {
                "prompt": "{p}",
                "loras": [{"name": "0", "is_version": true}, {"name": "-5", "is_version": false}],
                "tis": [{"name": "0"}, {"name": "text_only_ti"}]
              }
            }
        """.trimIndent()

        val repo = repoWithResponses(
            mapOf(
                primaryUrl to primaryJson,
                secondaryUrl to secondaryJson,
            ),
        )
        val cacheDir = File(tempFolder.root, "styles")
        val cacheManager = StyleCacheManager(json = json, baseCacheDir = cacheDir, defaultTtlMs = 60_000L)

        val (liveStyles, _) = repo.loadRepoStylesFromUrls(
            repoUrls = listOf(primaryUrl, secondaryUrl),
            previewsMap = emptyMap(),
            styleCacheManager = cacheManager,
            forceRefresh = true,
        )
        assertEquals(4, liveStyles.size)

        val primaryBoth = liveStyles.first { it.name == "Primary Both" }
        assertEquals(primaryUrl, primaryBoth.repositoryUrl)
        assertEquals(1, primaryBoth.loras.size)
        assertEquals("1001", primaryBoth.loras[0].name)
        assertEquals(false, primaryBoth.loras[0].isVersion)
        assertEquals(1, primaryBoth.tis.size)
        assertEquals("2002", primaryBoth.tis[0].name)

        val secondaryLora = liveStyles.first { it.name == "Secondary LoRA" }
        assertEquals(secondaryUrl, secondaryLora.repositoryUrl)
        assertEquals(1, secondaryLora.loras.size)
        assertEquals("3003", secondaryLora.loras[0].name)
        assertEquals(true, secondaryLora.loras[0].isVersion)
        assertEquals("cinematic", secondaryLora.loras[0].injectTrigger)

        val secondaryMalformed = liveStyles.first { it.name == "Secondary Malformed" }
        assertEquals(2, secondaryMalformed.loras.size)
        assertEquals(2, secondaryMalformed.tis.size)

        // Reload from cache (fresh repo that would 404 on network)
        val offlineRepo = repoWithResponses(emptyMap())
        val (cachedStyles, _) = offlineRepo.loadRepoStylesFromUrls(
            repoUrls = listOf(primaryUrl, secondaryUrl),
            previewsMap = emptyMap(),
            styleCacheManager = cacheManager,
            forceRefresh = false,
        )
        val cachedPrimary = cachedStyles.first { it.name == "Primary Both" }
        assertEquals(primaryBoth.loras, cachedPrimary.loras)
        assertEquals(primaryBoth.tis, cachedPrimary.tis)
        val cachedSecondary = cachedStyles.first { it.name == "Secondary LoRA" }
        assertEquals(secondaryLora.loras, cachedSecondary.loras)
        assertEquals(secondaryLora.tis, cachedSecondary.tis)

        // Legacy cached JSON without loras/tis still deserializes cleanly
        val legacyJson = """
            {
              "schema_version": ${StyleCacheManager.SCHEMA_VERSION},
              "source_type": "api",
              "styles": [
                {"id": "legacy", "name": "Legacy", "source": "Styles API"}
              ]
            }
        """.trimIndent()
        val decodedLegacy = json.decodeFromString(StyleCacheBundleDto.serializer(), legacyJson)
        val restoredLegacy = decodedLegacy.styles.single().toHordeStyle()
        assertTrue(restoredLegacy.loras.isEmpty())
        assertTrue(restoredLegacy.tis.isEmpty())
    }

    @Test
    fun styleAssetResolverEnforcesVersionSemanticsAndRejectsInvalidOrNameOnlyEntries() {
        val attachedLora = AttachedLora(
            id = "attached_1",
            modelId = 1001L,
            modelVersionId = 5001L,
            name = "Cyber Detail",
            versionName = "v1.0",
            baseModel = "SDXL 1.0",
            versions = listOf(
                CivitaiVersion(id = 5001L, name = "v1.0", baseModel = "SDXL 1.0"),
                CivitaiVersion(id = 5002L, name = "v2.0", baseModel = "SDXL 1.0"),
            ),
        )
        val catalogTi = AttachedTi(
            id = "cat_ti",
            modelId = 2002L,
            modelVersionId = 8002L,
            name = "BadHands",
            versionLabel = "v1",
            baseModel = "SD 1.5",
        )

        val modelRef = StyleAssetResolver.resolveLoraTarget(
            param = HordeStyleLoraParam(name = "1001", isVersion = false, modelStrength = 0.7f, clipStrength = 0.5f),
            index = 0,
            attachedLoras = listOf(attachedLora),
            catalogLoras = emptyList(),
        )
        assertNotNull(modelRef.detailTarget)
        assertTrue(modelRef.useModelId)
        assertEquals(1001L, modelRef.detailTarget!!.modelId)
        assertEquals(0L, modelRef.detailTarget!!.modelVersionId)
        assertEquals("Cyber Detail", modelRef.title)
        assertTrue(modelRef.metadata.contains("Model ID 1001"))
        assertTrue(modelRef.metadata.contains("model 0.7"))
        assertTrue(modelRef.metadata.contains("clip 0.5"))

        val versionRef = StyleAssetResolver.resolveLoraTarget(
            param = HordeStyleLoraParam(name = "5002", isVersion = true, modelStrength = 0.9f),
            index = 1,
            attachedLoras = listOf(attachedLora),
            catalogLoras = emptyList(),
        )
        assertNotNull(versionRef.detailTarget)
        assertFalse(versionRef.useModelId)
        assertEquals(1001L, versionRef.detailTarget!!.modelId)
        assertEquals(5002L, versionRef.detailTarget!!.modelVersionId)
        assertEquals("v2.0", versionRef.detailTarget!!.versionName)
        assertTrue(versionRef.metadata.contains("Version ID 5002"))

        // Name-only, zero, and negative IDs must remain unresolved even if display name matches!
        listOf("Cyber Detail", "0", "-42", "abc").forEach { raw ->
            val unresolved = StyleAssetResolver.resolveLoraTarget(
                param = HordeStyleLoraParam(name = raw, isVersion = true, modelStrength = 0.5f),
                index = 2,
                attachedLoras = listOf(attachedLora),
                catalogLoras = emptyList(),
            )
            assertNull("Expected $raw to stay unresolved", unresolved.detailTarget)
            assertEquals(raw, unresolved.title)
        }

        val tiResolved = StyleAssetResolver.resolveTiTarget(
            param = HordeStyleTiParam(name = "2002", strength = 0.8f, injectTi = "negprompt"),
            index = 0,
            attachedTis = emptyList(),
            catalogTis = listOf(catalogTi),
        )
        assertNotNull(tiResolved.detailTarget)
        assertEquals(2002L, tiResolved.detailTarget!!.modelId)
        assertEquals("BadHands", tiResolved.title)
        assertTrue(tiResolved.metadata.contains("Model ID 2002"))
        assertTrue(tiResolved.metadata.contains("strength 0.8"))
        assertTrue(tiResolved.metadata.contains("inject negprompt"))

        val tiUnresolved = StyleAssetResolver.resolveTiTarget(
            param = HordeStyleTiParam(name = "BadHands", strength = 1.0f),
            index = 1,
            attachedTis = emptyList(),
            catalogTis = listOf(catalogTi),
        )
        assertNull(tiUnresolved.detailTarget)
    }
}
