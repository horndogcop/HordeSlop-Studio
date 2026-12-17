package net.hordeslop.studio.domain

import com.hordeslop.lzstring4kotlin.LZString
import java.io.ByteArrayOutputStream
import java.net.URI
import java.util.Base64
import java.util.zip.Inflater
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GenerationShareEncoderTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private fun sampleImage(
        prompt: String = "misty pine forest at dawn, volumetric light",
        negativePrompt: String = "blurry, watermark",
        model: String = "Juggernaut XL",
        seed: String = "987654321",
        steps: Int = 28,
        cfg: Float = 6.5f,
        clipSkip: Int = 2,
        sampler: String = "k_dpmpp_2m",
        scheduler: String = "karras",
        width: Int = 832,
        height: Int = 1216,
        requestJson: String = "",
    ): SavedImage = SavedImage(
        id = "img_1",
        requestId = "req_1",
        generationId = "gen_1",
        fileUri = "file:///tmp/sample.webp",
        prompt = prompt,
        negativePrompt = negativePrompt,
        model = model,
        seed = seed,
        steps = steps,
        cfg = cfg,
        clipSkip = clipSkip,
        sampler = sampler,
        scheduler = scheduler,
        width = width,
        height = height,
        destinationLabel = "App Storage/images",
        isFavorite = false,
        partialFromCancel = false,
        requestJson = requestJson,
        statusMetadataJson = "{}",
        createdAtMillis = 1_000L,
    )

    private fun inflateRaw(bytes: ByteArray): String {
        val inflater = Inflater(true)
        return try {
            inflater.setInput(bytes)
            val buffer = ByteArray(1024)
            val baos = ByteArrayOutputStream()
            while (!inflater.finished()) {
                val count = inflater.inflate(buffer)
                if (count == 0) {
                    if (inflater.needsInput() || inflater.needsDictionary()) break
                }
                baos.write(buffer, 0, count)
            }
            String(baos.toByteArray(), Charsets.UTF_8)
        } finally {
            inflater.end()
        }
    }

    @Test
    fun encodesArtBotV2UsingLzStringAndRoundTripsThroughUrlParser() {
        val image = sampleImage(
            requestJson = """
                {
                  "prompt": "misty pine forest at dawn, volumetric light ### blurry, watermark",
                  "style": "Cinematic",
                  "models": ["Juggernaut XL"],
                  "params": {
                    "steps": 28,
                    "cfg_scale": 6.5,
                    "sampler_name": "k_dpmpp_2m",
                    "karras": true,
                    "hires_fix": true,
                    "clip_skip": 2,
                    "width": 832,
                    "height": 1216,
                    "seed": "987654321",
                    "post_processing": ["GFPGAN"]
                  }
                }
            """.trimIndent(),
        )

        val result = GenerationShareEncoder.encode(image, ShareParameterFormat.ARTBOT_V2)
        assertTrue(result is ParameterShareEncodeResult.Success)
        val success = result as ParameterShareEncodeResult.Success
        assertTrue(success.url.startsWith("https://artbot.site/create?share="))

        val shareToken = success.url.substringAfter("?share=")
        val decompressed = LZString.decompressFromEncodedURIComponent(shareToken)
        assertNotNull(decompressed)
        val root = json.parseToJsonElement(decompressed!!).jsonObject
        assertEquals("misty pine forest at dawn, volumetric light", root["prompt"]?.jsonPrimitive?.contentOrNull)
        assertEquals("blurry, watermark", root["negative"]?.jsonPrimitive?.contentOrNull)

        val params = root["params"]?.jsonArray!!
        assertEquals("v1", params[0].jsonPrimitive.contentOrNull)
        assertEquals(1216, params[1].jsonPrimitive.intOrNull)
        assertEquals(832, params[2].jsonPrimitive.intOrNull)
        assertEquals("k_dpmpp_2m", params[3].jsonPrimitive.contentOrNull)
        assertEquals(28, params[4].jsonPrimitive.intOrNull)
        assertEquals(6.5f, params[5].jsonPrimitive.floatOrNull ?: 0f, 0.01f)
        assertEquals("987654321", params[6].jsonPrimitive.contentOrNull)
        assertEquals("Juggernaut XL", params[7].jsonPrimitive.contentOrNull)
        assertEquals(true, params[8].jsonPrimitive.booleanOrNull)
        assertEquals(listOf("GFPGAN"), params[9].jsonArray.map { it.jsonPrimitive.content })
        assertEquals("Cinematic", params[11].jsonPrimitive.contentOrNull)
        assertEquals("portrait", params[12].jsonPrimitive.contentOrNull)
        assertEquals(true, params[13].jsonPrimitive.booleanOrNull)
        assertEquals(2, params[14].jsonPrimitive.intOrNull)

        // Round-trip via GenerationUrlParser
        val parsed = GenerationUrlParser.parseString(success.url)
        assertNotNull(parsed)
        assertTrue(parsed!!.hasMetadata)
        assertEquals("ArtBot", parsed.metadata.generatorSource)
        assertEquals("misty pine forest at dawn, volumetric light", parsed.metadata.prompt)
        assertEquals("blurry, watermark", parsed.metadata.negativePrompt)
        assertEquals("Juggernaut XL", parsed.metadata.model)
        assertEquals(28, parsed.metadata.steps)
        assertEquals(6.5f, parsed.metadata.cfg ?: 0f, 0.01f)
        assertEquals("k_dpmpp_2m", parsed.metadata.sampler)
        assertEquals("karras", parsed.metadata.scheduler)
        assertEquals("987654321", parsed.metadata.seed)
        assertEquals(832, parsed.metadata.width)
        assertEquals(1216, parsed.metadata.height)
        assertEquals(2, parsed.metadata.clipSkip)
        assertEquals("curated:Cinematic", parsed.metadata.rawFields["styleKey"])
        assertEquals("true", parsed.metadata.rawFields["hires_fix"])
    }

    @Test
    fun encodesStableUiWithDeflateRawBase64AndRoundTripsThroughUrlParser() {
        val image = sampleImage(
            prompt = "cyberpunk alley 100% neon + rain #night",
            negativePrompt = "lowres, bad #1",
            requestJson = """
                {
                  "prompt": "cyberpunk alley 100% neon + rain #night ### lowres, bad #1",
                  "models": ["AlbedoBase XL"],
                  "params": {
                    "steps": 30,
                    "cfg_scale": 5.5,
                    "sampler_name": "k_euler",
                    "karras": true,
                    "hires_fix": true,
                    "tiling": true,
                    "clip_skip": 2,
                    "width": 1024,
                    "height": 768,
                    "seed": "424242",
                    "post_processing": ["GFPGAN", "strip_background"]
                  }
                }
            """.trimIndent(),
        )

        val result = GenerationShareEncoder.encode(image, ShareParameterFormat.STABLE_UI)
        assertTrue(result is ParameterShareEncodeResult.Success)
        val success = result as ParameterShareEncodeResult.Success
        assertTrue(success.url.startsWith("https://aqualxx.github.io/stable-ui/?share="))

        val encodedParam = success.url.substringAfter("?share=")
        val rawQuery = inflateRaw(Base64.getDecoder().decode(encodedParam))
        // StableUI JS encodeURIComponent uses %20 for spaces rather than '+'
        assertTrue("Expected %20 encoding in StableUI query: $rawQuery", rawQuery.contains("%20"))
        assertTrue(rawQuery.contains("model_name=AlbedoBase%20XL"))
        assertTrue(rawQuery.contains("karras=true"))
        assertTrue(rawQuery.contains("hires_fix=true"))
        assertTrue(rawQuery.contains("tiling=true"))
        assertTrue(rawQuery.contains("""post_processing=["GFPGAN","strip_background"]"""))

        val parsed = GenerationUrlParser.parseString(success.url)
        assertNotNull(parsed)
        assertTrue(parsed!!.hasMetadata)
        assertEquals("StableUI", parsed.metadata.generatorSource)
        assertEquals("cyberpunk alley 100% neon + rain #night", parsed.metadata.prompt)
        assertEquals("lowres, bad #1", parsed.metadata.negativePrompt)
        assertEquals("AlbedoBase XL", parsed.metadata.model)
        assertEquals(30, parsed.metadata.steps)
        assertEquals(5.5f, parsed.metadata.cfg ?: 0f, 0.01f)
        assertEquals("k_euler", parsed.metadata.sampler)
        assertEquals("karras", parsed.metadata.scheduler)
        assertEquals("424242", parsed.metadata.seed)
        assertEquals(1024, parsed.metadata.width)
        assertEquals(768, parsed.metadata.height)
        assertEquals(2, parsed.metadata.clipSkip)
        assertEquals("true", parsed.metadata.rawFields["hires_fix"])
        assertEquals("true", parsed.metadata.rawFields["tiling"])
    }

    @Test
    fun encodesAiHordeAngularUrlTreeWithSeparateStyleAndLorasAndRoundTrips() {
        val image = sampleImage(
            prompt = "sunlit observatory",
            negativePrompt = "cartoon, blurry",
            requestJson = """
                {
                  "prompt": "sunlit observatory ### cartoon, blurry",
                  "style": "Fantasy Glow",
                  "models": ["Flux.1-dev fp8"],
                  "nsfw": false,
                  "censor_nsfw": true,
                  "params": {
                    "n": 1,
                    "steps": 24,
                    "cfg_scale": 5.0,
                    "sampler_name": "k_dpmpp_2m",
                    "scheduler": "karras",
                    "karras": true,
                    "clip_skip": 1,
                    "width": 1024,
                    "height": 1024,
                    "seed": "777888",
                    "loras": [
                      {
                        "name": "148291",
                        "is_version": true,
                        "model": 0.8,
                        "clip": 0.7,
                        "inject_trigger": "any"
                      }
                    ],
                    "tis": [
                      {
                        "name": "9901",
                        "strength": 1.0,
                        "inject_ti": "negprompt"
                      }
                    ]
                  }
                }
            """.trimIndent(),
        )

        val result = GenerationShareEncoder.encode(image, ShareParameterFormat.AI_HORDE)
        assertTrue(result is ParameterShareEncodeResult.Success)
        val success = result as ParameterShareEncodeResult.Success
        assertTrue(success.warnings.isEmpty())
        assertTrue(success.url.startsWith("https://aihorde.net/generate/image?r="))

        val uri = URI.create(success.url)
        val queryParams = LinkedHashMap<String, String>()
        StudioLinkDecoder.collectQueryPairs(uri.rawQuery, queryParams)
        assertFalse(queryParams["r"].isNullOrBlank())
        assertTrue(queryParams["r"]!!.length <= StudioLinkDecoder.STUDIO_LINK_MAX_PARAM_CHARS)
        assertFalse("Url-safe r= must not use '+' or '/' or '='", queryParams["r"]!!.any { it == '+' || it == '/' || it == '=' })
        assertEquals("Fantasy Glow", queryParams["style"])

        val parsed = GenerationUrlParser.parseString(success.url)
        assertNotNull(parsed)
        assertTrue(parsed!!.hasMetadata)
        assertEquals("AI Horde", parsed.metadata.generatorSource)
        assertEquals("sunlit observatory", parsed.metadata.prompt)
        assertEquals("cartoon, blurry", parsed.metadata.negativePrompt)
        assertEquals("Flux.1-dev fp8", parsed.metadata.model)
        assertEquals(24, parsed.metadata.steps)
        assertEquals(5.0f, parsed.metadata.cfg ?: 0f, 0.01f)
        assertEquals("k_dpmpp_2m", parsed.metadata.sampler)
        assertEquals("karras", parsed.metadata.scheduler)
        assertEquals("777888", parsed.metadata.seed)
        assertEquals(1024, parsed.metadata.width)
        assertEquals(1024, parsed.metadata.height)
        assertEquals(1, parsed.metadata.clipSkip)
        assertEquals("curated:Fantasy Glow", parsed.metadata.rawFields["styleKey"])
        assertEquals(1, parsed.metadata.loraSpecs.size)
        assertEquals("148291", parsed.metadata.loraSpecs[0].name)
        assertEquals(0.8f, parsed.metadata.loraSpecs[0].strengthModel, 0.01f)
    }

    @Test
    fun emitsCompatibilityWarningsAndHandlesMissingOrOversizedDataGracefully() {
        val complexImage = sampleImage(
            scheduler = "ays",
            requestJson = """
                {
                  "prompt": "temple",
                  "style": "Anime Style",
                  "models": ["Model A", "Model B"],
                  "source_image": "base64payload",
                  "params": {
                    "tiling": true,
                    "loras": [{"name": "style_lora", "model": 0.9}],
                    "tis": [{"name": "bad_ti", "strength": 1.0}]
                  }
                }
            """.trimIndent(),
        )

        val artBot = GenerationShareEncoder.encode(complexImage, ShareParameterFormat.ARTBOT_V2) as ParameterShareEncodeResult.Success
        assertTrue(artBot.warnings.any { it.contains("one model", ignoreCase = true) })
        assertTrue(artBot.warnings.any { it.contains("LoRA", ignoreCase = true) })
        assertTrue(artBot.warnings.any { it.contains("Textual Inversion", ignoreCase = true) })
        assertTrue(artBot.warnings.any { it.contains("tiling", ignoreCase = true) })
        assertTrue(artBot.warnings.any { it.contains("ays", ignoreCase = true) })
        assertTrue(artBot.warnings.any { it.contains("Source image", ignoreCase = true) })

        val stableUi = GenerationShareEncoder.encode(complexImage, ShareParameterFormat.STABLE_UI) as ParameterShareEncodeResult.Success
        assertTrue(stableUi.warnings.any { it.contains("one model", ignoreCase = true) })
        assertTrue(stableUi.warnings.any { it.contains("LoRA", ignoreCase = true) })
        assertTrue(stableUi.warnings.any { it.contains("Textual Inversion", ignoreCase = true) })
        assertTrue(stableUi.warnings.any { it.contains("style", ignoreCase = true) })
        assertTrue(stableUi.warnings.any { it.contains("Source image", ignoreCase = true) })

        val aiHorde = GenerationShareEncoder.encode(complexImage, ShareParameterFormat.AI_HORDE) as ParameterShareEncodeResult.Success
        assertEquals(1, aiHorde.warnings.size)
        assertTrue(aiHorde.warnings[0].contains("Source image", ignoreCase = true))

        // Empty parameters fail cleanly without crashing
        val emptyImage = sampleImage(
            prompt = "",
            negativePrompt = "",
            model = "",
            seed = "",
            steps = 0,
            cfg = 0f,
            clipSkip = 0,
            sampler = "",
            scheduler = "",
            width = 0,
            height = 0,
            requestJson = "",
        )
        for (format in ShareParameterFormat.entries) {
            val failure = GenerationShareEncoder.encode(emptyImage, format)
            assertTrue("Expected failure for empty metadata in $format", failure is ParameterShareEncodeResult.Failure)
        }

        // Oversized random prompt exceeding aihorde.net 4096 char packed limit fails cleanly
        val random = java.util.Random(0)
        val randomBytes = CharArray(12_000) { '!' + random.nextInt(90) }.concatToString()
        val hugeImage = sampleImage(prompt = randomBytes)
        val hugeResult = GenerationShareEncoder.encode(hugeImage, ShareParameterFormat.AI_HORDE)
        assertTrue(hugeResult is ParameterShareEncodeResult.Failure)
    }

    @Test
    fun rejectsArbitraryNonJsonShareTokenInLzStringFallback() {
        val parsed = GenerationUrlParser.parseString("https://artbot.site/create?share=HelloWorld123")
        assertNotNull(parsed)
        assertFalse(parsed!!.hasMetadata)
    }

    @Test
    fun encodesHorndogcopInspectorUsingShortestSupportedRepresentationAndRoundTrips() {
        val image = sampleImage(
            prompt = "misty pine forest at dawn, volumetric light",
            negativePrompt = "blurry, watermark",
            requestJson = """
                {
                  "prompt": "misty pine forest at dawn, volumetric light ### blurry, watermark",
                  "models": ["Juggernaut XL"],
                  "params": {
                    "steps": 28,
                    "cfg_scale": 6.5,
                    "sampler_name": "k_dpmpp_2m",
                    "scheduler": "karras",
                    "karras": true,
                    "clip_skip": 2,
                    "width": 832,
                    "height": 1216,
                    "seed": "987654321"
                  }
                }
            """.trimIndent(),
        )

        val candidates = listOf(
            GenerationShareEncoder.encode(image, ShareParameterFormat.AI_HORDE) as ParameterShareEncodeResult.Success,
            GenerationShareEncoder.encode(image, ShareParameterFormat.STABLE_UI) as ParameterShareEncodeResult.Success,
            GenerationShareEncoder.encode(image, ShareParameterFormat.ARTBOT_V2) as ParameterShareEncodeResult.Success,
        )
        val expectedShortestQueryLength = candidates.minOf { it.url.substringAfter('?').length }

        val result = GenerationShareEncoder.encode(image, ShareParameterFormat.HORNDOGCOP_GITHUB_IO)
        assertTrue(result is ParameterShareEncodeResult.Success)
        val success = result as ParameterShareEncodeResult.Success
        assertEquals(ShareParameterFormat.HORNDOGCOP_GITHUB_IO, success.format)
        assertTrue(success.url.startsWith(GenerationShareEncoder.HORNDOGCOP_INSPECTOR_BASE_URL + "?"))
        assertEquals(expectedShortestQueryLength, success.url.substringAfter('?').length)

        val parsed = GenerationUrlParser.parseString(success.url)
        assertNotNull(parsed)
        assertTrue(parsed!!.hasMetadata)
        assertEquals("misty pine forest at dawn, volumetric light", parsed.metadata.prompt)
        assertEquals("blurry, watermark", parsed.metadata.negativePrompt)
        assertEquals("Juggernaut XL", parsed.metadata.model)
        assertEquals(28, parsed.metadata.steps)
        assertEquals(6.5f, parsed.metadata.cfg ?: 0f, 0.01f)
        assertEquals(832, parsed.metadata.width)
        assertEquals(1216, parsed.metadata.height)
    }

    @Test
    fun encodesHorndogcopInspectorFallsBackWhenAiHordeExceedsPackedLimit() {
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
        val random = java.util.Random(0)
        val randomPrompt = CharArray(7_500) { alphabet[random.nextInt(alphabet.length)] }.concatToString()
        val largeImage = sampleImage(prompt = randomPrompt, negativePrompt = "")
        val aiHorde = GenerationShareEncoder.encode(largeImage, ShareParameterFormat.AI_HORDE)
        assertTrue(aiHorde is ParameterShareEncodeResult.Failure)

        val horndogcop = GenerationShareEncoder.encode(largeImage, ShareParameterFormat.HORNDOGCOP_GITHUB_IO)
        assertTrue(horndogcop is ParameterShareEncodeResult.Success)
        val success = horndogcop as ParameterShareEncodeResult.Success
        assertTrue(success.url.startsWith(GenerationShareEncoder.HORNDOGCOP_INSPECTOR_BASE_URL + "?"))
        val parsed = GenerationUrlParser.parseString(success.url)
        assertNotNull(parsed)
        assertTrue(parsed!!.hasMetadata)
        assertEquals(randomPrompt, parsed.metadata.prompt)
    }

    @Test
    fun encodesHordeJobParametersAcrossFormatsForCensoredAndCsamEntries() {
        val payload = """
            {
              "prompt": "emerald canyon sunset ### watermark, blurry",
              "models": ["Juggernaut XL"],
              "nsfw": true,
              "censor_nsfw": true,
              "params": {
                "steps": 30,
                "cfg_scale": 7.0,
                "sampler_name": "k_dpmpp_2m",
                "scheduler": "karras",
                "width": 768,
                "height": 1024,
                "clip_skip": 2,
                "seed": "55667788"
              }
            }
        """.trimIndent()
        val censoredJob = HordeJob(
            id = "job_censored_1",
            requestId = "req_censored_1",
            prompt = "emerald canyon sunset",
            negativePrompt = "watermark, blurry",
            models = listOf("Juggernaut XL"),
            status = JobStatus.FAILED,
            waitTimeSeconds = 0,
            queuePosition = 0,
            finished = 0,
            processing = 0,
            total = 1,
            submittedPayloadJson = payload,
            errorMessage = "Censored NSFW",
            seed = "55667788",
        )

        ShareParameterFormat.entries.forEach { format ->
            val result = GenerationShareEncoder.encode(censoredJob, format)
            assertTrue("Expected Success for $format", result is ParameterShareEncodeResult.Success)
            val success = result as ParameterShareEncodeResult.Success
            val parsed = GenerationUrlParser.parseString(success.url)
            assertNotNull("Expected parseable URL for $format", parsed)
            assertEquals("emerald canyon sunset", parsed!!.metadata.prompt)
            assertEquals("watermark, blurry", parsed.metadata.negativePrompt)
            assertEquals("55667788", parsed.metadata.seed)
        }

        val emptyJob = HordeJob(
            id = "job_empty",
            requestId = "",
            prompt = "",
            negativePrompt = "",
            models = emptyList(),
            status = JobStatus.FAILED,
            waitTimeSeconds = 0,
            queuePosition = 0,
            finished = 0,
            processing = 0,
            total = 1,
            submittedPayloadJson = "",
            errorMessage = "CSAM blocked",
        )
        ShareParameterFormat.entries.forEach { format ->
            val failure = GenerationShareEncoder.encode(emptyJob, format)
            assertTrue(failure is ParameterShareEncodeResult.Failure)
        }
    }
}
