package net.hordeslop.studio.domain

import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GenerationUrlParserTest {

    @Test
    fun parsesAiHordeQueryUrl() {
        val result = GenerationUrlParser.parseString(
            "https://aihorde.net/?prompt=retro%20robot%20painting&model=Deliberate&steps=25&cfg_scale=7.5&sampler_name=k_euler&seed=55555&size=512x768&clip_skip=2",
        )
        assertNotNull(result)
        result!!
        assertTrue(result.hasMetadata)
        assertEquals("AI Horde", result.metadata.generatorSource)
        assertEquals("retro robot painting", result.metadata.prompt)
        assertEquals("Deliberate", result.metadata.model)
        assertEquals(25, result.metadata.steps)
        assertEquals(7.5f, result.metadata.cfg ?: 0f, 0.01f)
        assertEquals("k_euler", result.metadata.sampler)
        assertEquals("55555", result.metadata.seed)
        assertEquals(512, result.metadata.width)
        assertEquals(768, result.metadata.height)
        assertEquals(2, result.metadata.clipSkip)
    }

    @Test
    fun parsesArtBotUrlWithHashNegativeAndKarras() {
        val result = GenerationUrlParser.parseString(
            "https://artbot.site?prompt=neon%20city%20skyline###blurry,%20lowres&model=ICBINP&steps=30&cfg_scale=6.0&sampler=k_dpmpp_2m&karras=true",
        )
        assertNotNull(result)
        result!!
        assertTrue(result.hasMetadata)
        assertEquals("ArtBot", result.metadata.generatorSource)
        assertEquals("neon city skyline", result.metadata.prompt)
        assertEquals("blurry, lowres", result.metadata.negativePrompt)
        assertEquals("ICBINP", result.metadata.model)
        assertEquals(30, result.metadata.steps)
        assertEquals(6.0f, result.metadata.cfg ?: 0f, 0.01f)
        assertEquals("k_dpmpp_2m", result.metadata.sampler)
        assertEquals("karras", result.metadata.scheduler)
    }

    @Test
    fun parsesStableUiUrlsAndBase64Payloads() {
        val payload = """
            {
              "prompt": "alpine cabin at dawn ### fog, low quality",
              "models": ["Juggernaut XL"],
              "params": {
                "steps": 28,
                "cfg_scale": 5.5,
                "sampler_name": "k_dpmpp_2m",
                "karras": true,
                "seed": "987654",
                "width": 1024,
                "height": 1024,
                "clip_skip": 2,
                "loras": [{"name": "detail_tweaker", "model": 0.65}]
              }
            }
        """.trimIndent()
        val encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(payload.toByteArray(Charsets.UTF_8))

        val stableUiHosted = GenerationUrlParser.parseString(
            "https://aqualxx.github.io/stable-ui/?request=$encoded",
        )
        assertNotNull(stableUiHosted)
        stableUiHosted!!
        assertTrue(stableUiHosted.hasMetadata)
        assertEquals("StableUI", stableUiHosted.metadata.generatorSource)
        assertEquals("alpine cabin at dawn", stableUiHosted.metadata.prompt)
        assertEquals("fog, low quality", stableUiHosted.metadata.negativePrompt)
        assertEquals("Juggernaut XL", stableUiHosted.metadata.model)
        assertEquals(28, stableUiHosted.metadata.steps)
        assertEquals(5.5f, stableUiHosted.metadata.cfg ?: 0f, 0.01f)
        assertEquals("k_dpmpp_2m", stableUiHosted.metadata.sampler)
        assertEquals("karras", stableUiHosted.metadata.scheduler)
        assertEquals("987654", stableUiHosted.metadata.seed)
        assertEquals(1024, stableUiHosted.metadata.width)
        assertEquals(1024, stableUiHosted.metadata.height)
        assertEquals(2, stableUiHosted.metadata.clipSkip)
        assertEquals(listOf("detail_tweaker (0.65)"), stableUiHosted.metadata.loras)

        val stableUiHosted2 = GenerationUrlParser.parseString(
            "https://efreak.github.io/stable-ui/?prompt=cozy%20library&steps=20&width=768&height=512",
        )
        assertNotNull(stableUiHosted2)
        assertTrue(stableUiHosted2!!.hasMetadata)
        assertEquals("StableUI", stableUiHosted2.metadata.generatorSource)
        assertEquals("cozy library", stableUiHosted2.metadata.prompt)
    }

    private fun createCompressedShareQuery(
        queryStr: String,
        urlSafe: Boolean = false,
        nowrap: Boolean = true,
    ): String {
        val deflater = java.util.zip.Deflater(java.util.zip.Deflater.DEFAULT_COMPRESSION, nowrap)
        val input = queryStr.toByteArray(Charsets.UTF_8)
        deflater.setInput(input)
        deflater.finish()
        val buffer = ByteArray(1024)
        val baos = java.io.ByteArrayOutputStream()
        while (!deflater.finished()) {
            val count = deflater.deflate(buffer)
            baos.write(buffer, 0, count)
        }
        deflater.end()
        return if (urlSafe) {
            Base64.getUrlEncoder().withoutPadding().encodeToString(baos.toByteArray())
        } else {
            // StableUI ImageActions.vue uses browser btoa(deflateRaw(...)) -> standard Base64 with + / =
            Base64.getEncoder().encodeToString(baos.toByteArray())
        }
    }

    @Test
    fun parsesStableUiCompressedShareQueryString() {
        // Includes prompt with ### negative prompt, model_name, post_processing, hires_fix, tiling, clip_skip
        val queryStr = "prompt=a%20cute%20kitten%20%23%23%23%20blurry%2C%20lowres&width=512&height=768&steps=25&cfg_scale=7.0&sampler_name=k_euler&karras=true&model_name=ICBINP&seed=42&clip_skip=2&hires_fix=true&tiling=false&post_processing=[\"GFPGAN\"]"
        val shareStandardB64 = createCompressedShareQuery(queryStr, urlSafe = false, nowrap = true)
        val result = GenerationUrlParser.parseString("https://aqualxx.github.io/stable-ui/?share=$shareStandardB64")
        assertNotNull(result)
        result!!
        assertTrue(result.hasMetadata)
        assertEquals("StableUI", result.metadata.generatorSource)
        assertEquals("a cute kitten", result.metadata.prompt)
        assertEquals("blurry, lowres", result.metadata.negativePrompt)
        assertEquals(512, result.metadata.width)
        assertEquals(768, result.metadata.height)
        assertEquals(25, result.metadata.steps)
        assertEquals(7.0f, result.metadata.cfg ?: 0f, 0.01f)
        assertEquals("k_euler", result.metadata.sampler)
        assertEquals("karras", result.metadata.scheduler)
        assertEquals("ICBINP", result.metadata.model)
        assertEquals("42", result.metadata.seed)
        assertEquals(2, result.metadata.clipSkip)

        // Also verify efreak.github.io/stable-ui with URL-safe Base64 and standard Base64
        val shareUrlSafe = createCompressedShareQuery(queryStr, urlSafe = true, nowrap = true)
        val efreakRes = GenerationUrlParser.parseString("https://efreak.github.io/stable-ui/?share=$shareUrlSafe")
        assertNotNull(efreakRes)
        assertTrue(efreakRes!!.hasMetadata)
        assertEquals("StableUI", efreakRes.metadata.generatorSource)
        assertEquals("ICBINP", efreakRes.metadata.model)

        val efreakImagesRes = GenerationUrlParser.parseString("https://efreak.github.io/stable-ui/images?share=$shareStandardB64")
        assertNotNull(efreakImagesRes)
        assertTrue(efreakImagesRes!!.hasMetadata)
        assertEquals("StableUI", efreakImagesRes.metadata.generatorSource)
        assertEquals("ICBINP", efreakImagesRes.metadata.model)
    }

    @Test
    fun parsesArtBotCompressedShareHashAndQueryLinks() {
        // ArtBot imageViewActions.tsx builds: ${baseUrl}/create#share=${encodeURIComponent(btoa(pako.deflate(JSON.stringify(imageRequest))))}
        val artBotRequestJson = """
            {
              "prompt": "sunlit forest temple with mossy statues",
              "negative": "ugly, watermark, deformed",
              "models": ["AlbedoBase XL (SDXL)"],
              "steps": 28,
              "cfg_scale": 6.5,
              "sampler": "k_euler_a",
              "karras": true,
              "seed": "778899",
              "width": 1024,
              "height": 1024,
              "clipskip": 2,
              "loras": [{"name": "pixel_art_xl", "strength": 0.75, "clip": 1}]
            }
        """.trimIndent()
        val zlibStandardB64 = createCompressedShareQuery(artBotRequestJson, urlSafe = false, nowrap = false)
        val urlEncodedB64 = java.net.URLEncoder.encode(zlibStandardB64, "UTF-8")
        val artBotShareUrl = "https://artbot.site/create#share=$urlEncodedB64"

        val result = GenerationUrlParser.parseString(artBotShareUrl)
        assertNotNull(result)
        result!!
        assertTrue(result.hasMetadata)
        assertEquals("ArtBot", result.metadata.generatorSource)
        assertEquals("sunlit forest temple with mossy statues", result.metadata.prompt)
        assertEquals("ugly, watermark, deformed", result.metadata.negativePrompt)
        assertEquals("AlbedoBase XL (SDXL)", result.metadata.model)
        assertEquals(28, result.metadata.steps)
        assertEquals(6.5f, result.metadata.cfg ?: 0f, 0.01f)
        assertEquals("k_euler_a", result.metadata.sampler)
        assertEquals("karras", result.metadata.scheduler)
        assertEquals("778899", result.metadata.seed)
        assertEquals(1024, result.metadata.width)
        assertEquals(1024, result.metadata.height)
        assertEquals(2, result.metadata.clipSkip)
        assertEquals(listOf("pixel_art_xl (0.75)"), result.metadata.loras)

        // ArtBot useCustomQueryParams format (?model=...&steps=...&cfg_scale=...&clip=...)
        val queryResult = GenerationUrlParser.parseString(
            "https://artbot.site/create?model=Deliberate&steps=24&cfg_scale=6.0&clip=2",
        )
        assertNotNull(queryResult)
        assertTrue(queryResult!!.hasMetadata)
        assertEquals("ArtBot", queryResult.metadata.generatorSource)
        assertEquals("Deliberate", queryResult.metadata.model)
        assertEquals(24, queryResult.metadata.steps)
        assertEquals(6.0f, queryResult.metadata.cfg ?: 0f, 0.01f)
        assertEquals(2, queryResult.metadata.clipSkip)
    }

    @Test
    fun nonMetadataLinksReportHasMetadataFalseAndFragmentParamsParse() {
        val news = GenerationUrlParser.parseString("https://aihorde.net/news")
        assertNotNull(news)
        assertFalse(news!!.hasMetadata)
        assertEquals("", news.metadata.prompt)

        val workers = GenerationUrlParser.parseString("https://aqualxx.github.io/stable-ui/?tab=workers")
        assertNotNull(workers)
        assertFalse(workers!!.hasMetadata)

        val fragment = GenerationUrlParser.parseString("https://aihorde.net/#create?prompt=space%20explorer&model=SDXL_base")
        assertNotNull(fragment)
        assertTrue(fragment!!.hasMetadata)
        assertEquals("space explorer", fragment.metadata.prompt)
        assertEquals("SDXL_base", fragment.metadata.model)
    }

    @Test
    fun extractsUrlFromSharedTextAndRejectsPlainPrompts() {
        val extracted = GenerationUrlParser.parseString("Look at this: https://aihorde.net/?prompt=golden%20cat&steps=22")
        assertNotNull(extracted)
        assertTrue(extracted!!.hasMetadata)
        assertEquals("golden cat", extracted.metadata.prompt)
        assertEquals(22, extracted.metadata.steps)

        assertNull(GenerationUrlParser.parseString("just a regular prompt ### blurry"))
        assertNull(GenerationUrlParser.parseString(""))
        assertNull(GenerationUrlParser.parseString("ftp://aihorde.net/?prompt=golden%20cat"))
    }

    @Test
    fun parsesPaddedAndUnpaddedBase64JsonPayloads() {
        val jsonPayload = """{"prompt":"cyberpunk alley","params":{"steps":35,"cfg_scale":7.0}}"""
        val rawBytes = jsonPayload.toByteArray(Charsets.UTF_8)

        // Padded standard Base64
        val padded = Base64.getEncoder().encodeToString(rawBytes)
        val resPadded = GenerationUrlParser.parseString("https://aihorde.net/?share=$padded")
        assertNotNull(resPadded)
        assertTrue(resPadded!!.hasMetadata)
        assertEquals("cyberpunk alley", resPadded.metadata.prompt)
        assertEquals(35, resPadded.metadata.steps)

        // Unpadded URL-safe Base64
        val unpadded = Base64.getUrlEncoder().withoutPadding().encodeToString(rawBytes)
        val resUnpadded = GenerationUrlParser.parseString("https://aihorde.net/?share=$unpadded")
        assertNotNull(resUnpadded)
        assertTrue(resUnpadded!!.hasMetadata)
        assertEquals("cyberpunk alley", resUnpadded.metadata.prompt)
        assertEquals(35, resUnpadded.metadata.steps)
    }

    @Test
    fun parsesUrlEncodedJsonWithNestedPercentSequences() {
        // Contains % character inside prompt: "oil painting 100% detailed"
        val directUrlEncoded = "https://aihorde.net/?share=%7B%22prompt%22%3A%22oil%20painting%20100%25%20detailed%22%2C%22model%22%3A%22Deliberate%22%7D"
        val resDirect = GenerationUrlParser.parseString(directUrlEncoded)
        assertNotNull(resDirect)
        assertTrue(resDirect!!.hasMetadata)
        assertEquals("oil painting 100% detailed", resDirect.metadata.prompt)
        assertEquals("Deliberate", resDirect.metadata.model)

        // Double encoded: %257B = {
        val doubleEncoded = "https://aihorde.net/?share=%257B%2522prompt%2522%253A%2522double%2520encoded%2522%257D"
        val resDouble = GenerationUrlParser.parseString(doubleEncoded)
        assertNotNull(resDouble)
        assertTrue(resDouble!!.hasMetadata)
        assertEquals("double encoded", resDouble.metadata.prompt)
    }

    @Test
    fun handlesMalformedInputsGracefullyWithoutThrowing() {
        // Incomplete percent sequence
        val badPercent = GenerationUrlParser.parseString("https://aihorde.net/?prompt=hello%2")
        assertNotNull(badPercent)
        assertTrue(badPercent!!.hasMetadata)
        assertEquals("hello%2", badPercent.metadata.prompt)

        // Malformed base64 (length % 4 == 1)
        val badLength = GenerationUrlParser.parseString("https://aihorde.net/?share=abcde")
        assertNotNull(badLength)
        assertFalse(badLength!!.hasMetadata)

        // Base64 of non-JSON plain text: should not treat as metadata
        val plainTextBase64 = Base64.getEncoder().encodeToString("just some random text".toByteArray())
        val resPlain = GenerationUrlParser.parseString("https://aihorde.net/?share=$plainTextBase64")
        assertNotNull(resPlain)
        assertFalse(resPlain!!.hasMetadata)

        // Malformed JSON inside valid Base64
        val malformedJsonBase64 = Base64.getEncoder().encodeToString("{not valid json".toByteArray())
        val resMalformed = GenerationUrlParser.parseString("https://aihorde.net/?share=$malformedJsonBase64")
        assertNotNull(resMalformed)
        assertFalse(resMalformed!!.hasMetadata)
    }

    @Test
    fun normalNonMetadataPagesOnSupportedHostsReportHasMetadataFalseForBrowserFallback() {
        val pages = listOf(
            "https://aihorde.net/faq",
            "https://aihorde.net/news",
            "https://artbot.site/about",
            "https://artbot.site/privacy",
            "https://efreak.github.io/stable-ui/docs",
            "https://aqualxx.github.io/stable-ui/workers",
        )
        for (page in pages) {
            val result = GenerationUrlParser.parseString(page)
            assertNotNull("Failed for $page", result)
            assertFalse("Expected hasMetadata=false for $page", result!!.hasMetadata)
        }
    }

    @Test
    fun parsesVariousFragmentFormatsConsistently() {
        // Bare fragment with parameters
        val bare = GenerationUrlParser.parseString("https://aihorde.net/#prompt=mystic%20forest&steps=30&model=Deliberate")
        assertNotNull(bare)
        assertTrue(bare!!.hasMetadata)
        assertEquals("mystic forest", bare.metadata.prompt)
        assertEquals(30, bare.metadata.steps)
        assertEquals("Deliberate", bare.metadata.model)

        // Chained hash fragment
        val chained = GenerationUrlParser.parseString("https://artbot.site/#create#prompt=steampunk%20airship&steps=20")
        assertNotNull(chained)
        assertTrue(chained!!.hasMetadata)
        assertEquals("steampunk airship", chained.metadata.prompt)
        assertEquals(20, chained.metadata.steps)

        // Percent-encoded query in fragment
        val encodedFragment = GenerationUrlParser.parseString("https://aihorde.net/#%70%72%6F%6D%70%74%3D%65%6E%63%6F%64%65%64%20%76%61%6C%75%65")
        assertNotNull(encodedFragment)
        assertTrue(encodedFragment!!.hasMetadata)
        assertEquals("encoded value", encodedFragment.metadata.prompt)
    }

    private fun createPackedStudioLink(jsonPayload: String): String {
        val deflater = java.util.zip.Deflater(java.util.zip.Deflater.DEFAULT_COMPRESSION, true)
        val input = jsonPayload.toByteArray(Charsets.UTF_8)
        deflater.setInput(input)
        deflater.finish()
        val buffer = ByteArray(1024)
        val baos = java.io.ByteArrayOutputStream()
        while (!deflater.finished()) {
            val count = deflater.deflate(buffer)
            baos.write(buffer, 0, count)
        }
        deflater.end()
        return Base64.getUrlEncoder().withoutPadding().encodeToString(baos.toByteArray())
    }

    @Test
    fun parsesAiHordeFrontpageStudioLinkWithPackedR() {
        val payload = """
            {
              "v": 1,
              "request": {
                "prompt": "futuristic flying car ### cartoon, blurry",
                "models": ["AlbedoBase XL (SDXL)"],
                "params": {
                  "steps": 30,
                  "cfg_scale": 6.5,
                  "sampler_name": "k_dpmpp_2m",
                  "karras": true,
                  "seed": "424242",
                  "width": 1024,
                  "height": 1024,
                  "clip_skip": 1,
                  "loras": [{"name": "cyberpunk_style", "model": 0.8}]
                }
              },
              "style": "Sci-Fi",
              "overridesStyleLoras": true
            }
        """.trimIndent()
        val packedR = createPackedStudioLink(payload)
        val url = "https://aihorde.net/generate/image?r=$packedR"

        val result = GenerationUrlParser.parseString(url)
        assertNotNull(result)
        result!!
        assertTrue(result.hasMetadata)
        assertEquals("AI Horde", result.metadata.generatorSource)
        assertEquals("futuristic flying car", result.metadata.prompt)
        assertEquals("cartoon, blurry", result.metadata.negativePrompt)
        assertEquals("AlbedoBase XL (SDXL)", result.metadata.model)
        assertEquals(30, result.metadata.steps)
        assertEquals(6.5f, result.metadata.cfg ?: 0f, 0.01f)
        assertEquals("k_dpmpp_2m", result.metadata.sampler)
        assertEquals("karras", result.metadata.scheduler)
        assertEquals("424242", result.metadata.seed)
        assertEquals(1024, result.metadata.width)
        assertEquals(1024, result.metadata.height)
        assertEquals(1, result.metadata.clipSkip)
        assertEquals(listOf("cyberpunk_style (0.8)"), result.metadata.loras)
        assertEquals("curated:Sci-Fi", result.metadata.rawFields["styleKey"])
        assertEquals("Sci-Fi", result.metadata.rawFields["style"])
        assertEquals("true", result.metadata.rawFields["overridesStyleLoras"])
    }

    @Test
    fun parsesAiHordeFrontpageStudioLinkWithOpenOverridesAndTitle() {
        val payload = """{"v":1,"request":{"prompt":"ancient ruins","models":["DefaultModel"]},"style":"Fantasy"}"""
        val packedR = createPackedStudioLink(payload)
        val url = "https://aihorde.net/generate/image?r=$packedR&model=OverriddenModel&styleId=12345&title=Ancient+Wonders"

        val result = GenerationUrlParser.parseString(url)
        assertNotNull(result)
        result!!
        assertTrue(result.hasMetadata)
        assertEquals("ancient ruins", result.metadata.prompt)
        assertEquals("OverriddenModel", result.metadata.model)
        assertEquals("native:12345", result.metadata.rawFields["styleKey"])
        assertEquals("Ancient Wonders", result.metadata.rawFields["title"])
    }

    @Test
    fun parsesAiHordeSimpleModelAndStyleLinkWithoutR() {
        val url = "https://aihorde.net/generate/image?model=Deliberate&style=Anime"
        val result = GenerationUrlParser.parseString(url)
        assertNotNull(result)
        result!!
        assertTrue(result.hasMetadata)
        assertEquals("AI Horde", result.metadata.generatorSource)
        assertEquals("Deliberate", result.metadata.model)
        assertEquals("curated:Anime", result.metadata.rawFields["styleKey"])
        assertEquals("Anime", result.metadata.rawFields["style"])
    }

    @Test
    fun parsesStableUiAndArtBotPayloadsIndependentlyOfHost() {
        val stableUiQuery = "prompt=ocean%20lighthouse&width=640&height=896&steps=22&cfg_scale=6.5&sampler_name=k_euler&karras=true&model_name=Deliberate&seed=99"
        val stableUiShare = createCompressedShareQuery(stableUiQuery, urlSafe = false, nowrap = true)
        val stableUiUnrelated = GenerationUrlParser.parseString("https://unrelated.example.org/custom/view?share=$stableUiShare")
        assertNotNull(stableUiUnrelated)
        stableUiUnrelated!!
        assertTrue(stableUiUnrelated.hasMetadata)
        assertEquals("StableUI", stableUiUnrelated.metadata.generatorSource)
        assertEquals("ocean lighthouse", stableUiUnrelated.metadata.prompt)
        assertEquals("Deliberate", stableUiUnrelated.metadata.model)
        assertEquals(640, stableUiUnrelated.metadata.width)
        assertEquals(896, stableUiUnrelated.metadata.height)
        assertEquals(22, stableUiUnrelated.metadata.steps)
        assertEquals("karras", stableUiUnrelated.metadata.scheduler)
        assertEquals("99", stableUiUnrelated.metadata.seed)

        val artBotJson = """{"prompt":"autumn bridge","negative":"lowres","models":["AlbedoBase XL (SDXL)"],"steps":26,"cfg_scale":7.0,"sampler":"k_euler_a","karras":true,"clipskip":2,"loras":[{"name":"watercolor","strength":0.6}]}"""
        val artBotShare = java.net.URLEncoder.encode(createCompressedShareQuery(artBotJson, urlSafe = false, nowrap = false), "UTF-8")
        val artBotUnrelated = GenerationUrlParser.parseString("https://mirror-host.example.net/any/path#share=$artBotShare")
        assertNotNull(artBotUnrelated)
        artBotUnrelated!!
        assertTrue(artBotUnrelated.hasMetadata)
        assertEquals("ArtBot", artBotUnrelated.metadata.generatorSource)
        assertEquals("autumn bridge", artBotUnrelated.metadata.prompt)
        assertEquals("lowres", artBotUnrelated.metadata.negativePrompt)
        assertEquals("AlbedoBase XL (SDXL)", artBotUnrelated.metadata.model)
        assertEquals(2, artBotUnrelated.metadata.clipSkip)
        assertEquals(listOf("watercolor (0.6)"), artBotUnrelated.metadata.loras)

        val studioPayload = """{"v":1,"request":{"prompt":"mountain observatory","models":["SDXL_base"],"params":{"steps":30}}}"""
        val packedR = createPackedStudioLink(studioPayload)
        val studioUnrelated = GenerationUrlParser.parseString("https://unknown-frontpage.example.com/studio?r=$packedR")
        assertNotNull(studioUnrelated)
        studioUnrelated!!
        assertTrue(studioUnrelated.hasMetadata)
        assertEquals("AI Horde", studioUnrelated.metadata.generatorSource)
        assertEquals("mountain observatory", studioUnrelated.metadata.prompt)
        assertEquals("SDXL_base", studioUnrelated.metadata.model)
        assertEquals(30, studioUnrelated.metadata.steps)
    }

    @Test
    fun rejectsCorruptAndOversizedCompressedPayloadsGracefully() {
        // Corrupt/truncated deflate stream inside valid base64
        val corruptDeflate = Base64.getEncoder().encodeToString(byteArrayOf(0x78, 0x9c.toByte(), 0x01, 0x02))
        val corruptShare = GenerationUrlParser.parseString("https://efreak.github.io/stable-ui/?share=$corruptDeflate")
        assertNotNull(corruptShare)
        assertFalse(corruptShare!!.hasMetadata)

        val corruptStudio = GenerationUrlParser.parseString("https://aihorde.net/generate/image?r=not-valid-deflate")
        assertNotNull(corruptStudio)
        assertFalse(corruptStudio!!.hasMetadata)

        // Oversized payload exceeding MAX_UNPACKED_BYTES (32KB)
        val hugePayload = "prompt=" + "a".repeat(40000)
        val hugeCompressed = createCompressedShareQuery(hugePayload, urlSafe = true, nowrap = true)
        assertNull(StudioLinkDecoder.decodeSharePayload(hugeCompressed))
    }

    @Test
    fun strictBase64ValidationRejectsMalformedAlphabetsPaddingAndNonCanonicalBits() {
        // Valid canonical controls (padded standard & unpadded URL-safe)
        assertEquals("A", String(StudioLinkDecoder.decodeBase64Any("QQ==")!!, Charsets.US_ASCII))
        assertEquals("AB", String(StudioLinkDecoder.decodeBase64Any("QUI=")!!, Charsets.US_ASCII))
        assertEquals("A", String(StudioLinkDecoder.fromBase64Url("QQ")!!, Charsets.US_ASCII))
        assertEquals("AB", String(StudioLinkDecoder.fromBase64Url("QUI")!!, Charsets.US_ASCII))

        // Invalid characters & internal whitespace
        assertNull(StudioLinkDecoder.decodeBase64Any(""))
        assertNull(StudioLinkDecoder.decodeBase64Any("ab*c"))
        assertNull(StudioLinkDecoder.decodeBase64Any("YWJj ZGVm"))
        assertNull(StudioLinkDecoder.decodeBase64Any("YWJj\nZGVm"))

        // Mixed standard (+/) and URL-safe (-_) alphabets must fail strictly
        assertNull(StudioLinkDecoder.decodeBase64Any("ab+c-d=="))
        assertNull(StudioLinkDecoder.decodeBase64Any("ab/c_d=="))

        // URL-safe r= decoder must reject standard (+/), padding (=), and whitespace
        assertNull(StudioLinkDecoder.fromBase64Url("ab+c"))
        assertNull(StudioLinkDecoder.fromBase64Url("ab/c"))
        assertNull(StudioLinkDecoder.fromBase64Url("QQ=="))
        assertNull(StudioLinkDecoder.fromBase64Url("ab cd"))

        // Invalid length and malformed padding positions / counts
        assertNull(StudioLinkDecoder.decodeBase64Any("abcde")) // length % 4 == 1
        assertNull(StudioLinkDecoder.decodeBase64Any("==="))
        assertNull(StudioLinkDecoder.decodeBase64Any("===="))
        assertNull(StudioLinkDecoder.decodeBase64Any("a==="))
        assertNull(StudioLinkDecoder.decodeBase64Any("ab="))
        assertNull(StudioLinkDecoder.decodeBase64Any("abc=="))
        assertNull(StudioLinkDecoder.decodeBase64Any("ab=c"))
        assertNull(StudioLinkDecoder.decodeBase64Any("ab==cdef"))

        // Non-canonical trailing unused bits (RFC 4648 section 3.5)
        assertNull(StudioLinkDecoder.decodeBase64Any("QR==")) // c1 low 4 bits != 0
        assertNull(StudioLinkDecoder.decodeBase64Any("QR"))
        assertNull(StudioLinkDecoder.fromBase64Url("QR"))
        assertNull(StudioLinkDecoder.decodeBase64Any("QUJ=")) // c2 low 2 bits != 0
        assertNull(StudioLinkDecoder.decodeBase64Any("QUJ"))
        assertNull(StudioLinkDecoder.fromBase64Url("QUJ"))

        // Malformed share=, request=, and r= URLs must fail cleanly with hasMetadata = false
        val malformedUrls = listOf(
            "https://efreak.github.io/stable-ui/?share=YWJj%20ZGVm",
            "https://efreak.github.io/stable-ui/?share=ab%2Bc-d%3D%3D",
            "https://artbot.site/create#share=ab%3D%3Dcdef",
            "https://efreak.github.io/stable-ui/?request=QR%3D%3D",
            "https://aihorde.net/studio?r=ab%2Bc",
            "https://aihorde.net/studio?r=QQ%3D%3D",
            "https://aihorde.net/studio?r=QUJ",
        )
        for (url in malformedUrls) {
            val parsed = GenerationUrlParser.parseString(url)
            assertNotNull("Expected non-null fallback for $url", parsed)
            assertFalse("Expected malformed Base64 to yield hasMetadata=false for $url", parsed!!.hasMetadata)
        }
        assertNull(StudioLinkDecoder.readLink { key -> if (key == "r") "QUJ" else null })
        assertNull(StudioLinkDecoder.decodeJsonObject("ab==cdef"))
    }

    @Test
    fun parsesSanitizedAiHordeNetStudioLinkFixture() {
        // Real sanitized https://aihorde.net/studio?r=... v1 studio-link fixture (raw DEFLATE + Base64URL)
        val fixtureUrl =
            "https://aihorde.net/studio?r=PZBPb8IwDMW_SmQumxRNULHR9bZpR24choRQFFqvzZp_c1IQQv3uc2HsZsvPv_fsCxyhWkgg_BkwZaguECm4yBWkwVuTxSFk7U2trWgJ0XdhSChOJneitTol0QSHYjabiYMdiM5SnHRGcpp6kOBCgzZBtYM3e8AmvGte3q7Fw-Zju36EvYSoSbs0GSftokVSXjtk-1410cWoCsec-qtViTPw4OXpWULKGHmpKLlEbFheLlfF64KlJ9Pkjo-aF0sJHZq2y_eutiaq1Jt4vbnXRJohmQaUYMO12V3gz3-xLG9Ak9QRKZng79rrVVDNn8obcypXLPTfWGeVybQtEiO0P8O4H8cp73nKDp_Tb-rAZgwOjCXTYNpM03X4TzP-Ag&title=Botanical+Glasshouse"

        val result = GenerationUrlParser.parseString(fixtureUrl)
        assertNotNull(result)
        result!!
        assertTrue(result.hasMetadata)
        assertEquals("AI Horde", result.metadata.generatorSource)
        assertEquals("sunlit botanical greenhouse with glass dome", result.metadata.prompt)
        assertEquals("blurry, watermark", result.metadata.negativePrompt)
        assertEquals("AlbedoBase XL (SDXL)", result.metadata.model)
        assertEquals("k_dpmpp_2m", result.metadata.sampler)
        assertEquals(6.5f, result.metadata.cfg ?: 0f, 0.01f)
        assertEquals(28, result.metadata.steps)
        assertEquals("847291", result.metadata.seed)
        assertEquals(1024, result.metadata.width)
        assertEquals(1024, result.metadata.height)
        assertEquals(1, result.metadata.clipSkip)
        assertEquals("karras", result.metadata.scheduler)
        assertEquals(listOf("148291 (0.8)"), result.metadata.loras)
        assertEquals(1, result.metadata.loraSpecs.size)
        assertEquals("148291", result.metadata.loraSpecs[0].name)
        assertEquals(0.8f, result.metadata.loraSpecs[0].strengthModel, 0.01f)
        assertEquals(0.7f, result.metadata.loraSpecs[0].strengthClip, 0.01f)
        assertEquals(true, result.metadata.loraSpecs[0].isVersion)
        assertEquals("any", result.metadata.loraSpecs[0].injectTrigger)
        assertEquals("curated:Watercolor", result.metadata.rawFields["styleKey"])
        assertEquals("true", result.metadata.rawFields["overridesStyleLoras"])
        assertEquals("Botanical Glasshouse", result.metadata.rawFields["title"])
    }

    @Test
    fun resolvesConflictingDirectFragmentAndNestedFieldPrecedenceDeterministically() {
        val packedR = createPackedStudioLink(
            """{"v":1,"request":{"prompt":"from-r","negative_prompt":"neg-r","models":["ModelFromR"],"params":{"steps":15,"cfg_scale":5.0,"width":512,"height":512}}}""",
        )
        val stableUiShare = createCompressedShareQuery(
            "prompt=from-share&steps=25&cfg_scale=6.0&model_name=ModelFromShare&seed=777",
            urlSafe = false,
            nowrap = true,
        )
        val shareJson = Base64.getUrlEncoder().withoutPadding().encodeToString(
            """{"prompt":"from-share-json","models":["ModelFromShareJson"],"steps":22,"seed":"888"}""".toByteArray(Charsets.UTF_8),
        )
        val requestJson = Base64.getUrlEncoder().withoutPadding().encodeToString(
            """{"prompt":"from-request","models":["ModelFromRequest"],"steps":18,"seed":"999"}""".toByteArray(Charsets.UTF_8),
        )

        // 1. Direct query > fragment > packed r=, repeated query keeps first key, size= beats width/height
        val conflictUrl =
            "https://aihorde.net/studio?r=$packedR&prompt=from-query&steps=21&steps=99&width=512&height=512&size=768x1024#prompt=from-fragment&steps=44&seed=frag-seed"
        val results = List(3) { GenerationUrlParser.parseString(conflictUrl)!! }
        results.forEach { res ->
            assertTrue(res.hasMetadata)
            assertEquals("from-query", res.metadata.prompt) // query beats fragment and r=
            assertEquals("neg-r", res.metadata.negativePrompt) // inherited from r=
            assertEquals("ModelFromR", res.metadata.model) // inherited from r=
            assertEquals(21, res.metadata.steps) // first query key wins over duplicate steps=99 & fragment steps=44
            assertEquals(5.0f, res.metadata.cfg ?: 0f, 0.01f) // inherited from r=
            assertEquals("frag-seed", res.metadata.seed) // fragment wins where query omitted seed
            assertEquals(768, res.metadata.width) // size= beats width=/height=
            assertEquals(1024, res.metadata.height)
        }

        // 2. Direct query overrides StableUI decompressed share= query
        val shareConflict = GenerationUrlParser.parseString(
            "https://efreak.github.io/stable-ui/?share=${java.net.URLEncoder.encode(stableUiShare, "UTF-8")}&steps=42",
        )!!
        assertEquals("from-share", shareConflict.metadata.prompt)
        assertEquals(42, shareConflict.metadata.steps)
        assertEquals(6.0f, shareConflict.metadata.cfg ?: 0f, 0.01f)
        assertEquals("ModelFromShare", shareConflict.metadata.model)

        // 3. Nested JSON precedence: r= > share= JSON > request=
        val allThree = GenerationUrlParser.parseString(
            "https://example.org/?r=$packedR&share=$shareJson&request=$requestJson",
        )!!
        assertEquals("from-r", allThree.metadata.prompt)
        assertEquals("ModelFromR", allThree.metadata.model)

        val shareVsRequest = GenerationUrlParser.parseString(
            "https://example.org/?share=$shareJson&request=$requestJson",
        )!!
        assertEquals("from-share-json", shareVsRequest.metadata.prompt)
        assertEquals("ModelFromShareJson", shareVsRequest.metadata.model)
    }

    @Test
    fun allSupportedProviderOrdinaryPagesFallBackToBrowser() {
        val nonMetadataProviderPages = listOf(
            "https://aihorde.net/",
            "https://www.aihorde.net/",
            "https://aihorde.net/faq",
            "https://aihorde.net/news",
            "https://aihorde.net/workers",
            "https://artbot.site",
            "https://artbot.site/",
            "https://www.artbot.site/about",
            "https://artbot.site/settings",
            "https://artbot.site/privacy",
            "https://artbot.site/about",
            "https://aqualxx.github.io/stable-ui/",
            "https://aqualxx.github.io/stable-ui/?tab=workers",
            "https://efreak.github.io/stable-ui/faq",
        )
        for (page in nonMetadataProviderPages) {
            val result = GenerationUrlParser.parseString(page)
            assertNotNull("Expected parsed result for $page", result)
            assertFalse("Expected hasMetadata=false for browser fallback on $page", result!!.hasMetadata)
        }
    }

    @Test
    fun handlesZlibRawDeflateAndRejectsTruncatedTrailingOversizedAndBombs() {
        // Explicit valid raw-DEFLATE (nowrap=true) & zlib (nowrap=false)
        val rawBytes = compressBytes("prompt=raw_ok&steps=20".toByteArray(Charsets.UTF_8), nowrap = true)
        val zlibBytes = compressBytes("""{"prompt":"zlib_ok","steps":22}""".toByteArray(Charsets.UTF_8), nowrap = false)
        assertEquals("prompt=raw_ok&steps=20", String(StudioLinkDecoder.inflateDeflateBytes(rawBytes)!!, Charsets.UTF_8))
        assertEquals("""{"prompt":"zlib_ok","steps":22}""", String(StudioLinkDecoder.inflateDeflateBytes(zlibBytes)!!, Charsets.UTF_8))

        // Trailing garbage bytes after valid DEFLATE stream must fail (remaining > 0)
        val rawWithGarbage = rawBytes + byteArrayOf(0x01, 0x02, 0x03)
        val zlibWithGarbage = zlibBytes + byteArrayOf(0x7F, 0x00)
        assertNull(StudioLinkDecoder.inflateDeflateBytes(rawWithGarbage))
        assertNull(StudioLinkDecoder.inflateDeflateBytes(zlibWithGarbage))

        // Truncated raw-DEFLATE and truncated zlib streams must fail cleanly
        assertNull(StudioLinkDecoder.inflateDeflateBytes(rawBytes.copyOf(rawBytes.size - 3)))
        assertNull(StudioLinkDecoder.inflateDeflateBytes(zlibBytes.copyOf(zlibBytes.size - 3)))

        // Oversized encoded share= (>16384 chars) and r= (>4096 chars)
        val oversizedShare = "A".repeat(16385)
        assertNull(StudioLinkDecoder.decodeSharePayload(oversizedShare))
        assertFalse(GenerationUrlParser.parseString("https://efreak.github.io/stable-ui/?share=$oversizedShare")!!.hasMetadata)

        val oversizedR = "A".repeat(StudioLinkDecoder.STUDIO_LINK_MAX_PARAM_CHARS + 1)
        assertNull(StudioLinkDecoder.fromBase64Url(oversizedR))
        assertNull(StudioLinkDecoder.readLink { key -> if (key == "r") oversizedR else null })

        // Decompression bombs: small compressed payload expanding past 32 KB (MAX_UNPACKED_BYTES)
        val bombInput = "a".repeat(120_000).toByteArray(Charsets.US_ASCII)
        val rawBomb = compressBytes(bombInput, nowrap = true)
        val zlibBomb = compressBytes(bombInput, nowrap = false)
        assertTrue(rawBomb.size < 512 && zlibBomb.size < 512)
        assertNull(StudioLinkDecoder.inflateDeflateBytes(rawBomb))
        assertNull(StudioLinkDecoder.inflateDeflateBytes(zlibBomb))
        val bombShare = Base64.getEncoder().encodeToString(zlibBomb)
        val bombR = Base64.getUrlEncoder().withoutPadding().encodeToString(rawBomb)
        assertFalse(GenerationUrlParser.parseString("https://artbot.site/create#share=$bombShare")!!.hasMetadata)
        assertFalse(GenerationUrlParser.parseString("https://aihorde.net/studio?r=$bombR")!!.hasMetadata)
    }

    @Test
    fun parsingPerformsZeroNetworkOrHttpRequests() {
        val connectionAttempted = java.util.concurrent.atomic.AtomicBoolean(false)
        val server = java.net.ServerSocket(0, 1, java.net.InetAddress.getLoopbackAddress())
        server.soTimeout = 300
        val acceptThread = Thread {
            runCatching {
                server.accept().use {
                    connectionAttempted.set(true)
                }
            }
        }
        acceptThread.start()
        try {
            val base = "http://127.0.0.1:${server.localPort}"
            val direct = GenerationUrlParser.parseString("$base/?prompt=offline_only&steps=20")
            val share = createCompressedShareQuery("prompt=compressed_local&steps=25", urlSafe = false, nowrap = true)
            val compressed = GenerationUrlParser.parseString("$base/?share=${java.net.URLEncoder.encode(share, "UTF-8")}")
            val fallback = GenerationUrlParser.parseString("$base/short/abc123")

            assertTrue(direct!!.hasMetadata)
            assertTrue(compressed!!.hasMetadata)
            assertFalse(fallback!!.hasMetadata)
            Thread.sleep(60)
            assertFalse("Parser must never initiate HTTP/TCP connections", connectionAttempted.get())
        } finally {
            server.close()
            acceptThread.join(500)
        }
    }

    @Test
    fun parsesPercentEncodingForPlusHashPercentFragmentsAndDoubleEncodedShares() {
        // + as space in normal query params, %2B as literal '+', %23 as '#', %25 as '%'
        val queryUrl =
            "https://aihorde.net/?prompt=golden+cat+C%2B%2B+100%25+%23tag&negative_prompt=%23blur+50%25&steps=24"
        val queryRes = GenerationUrlParser.parseString(queryUrl)!!
        assertTrue(queryRes.hasMetadata)
        assertEquals("golden cat C++ 100% #tag", queryRes.metadata.prompt)
        assertEquals("#blur 50%", queryRes.metadata.negativePrompt)
        assertEquals(24, queryRes.metadata.steps)

        // + and %2B / %23 / %25 in fragment parameters
        val fragUrl =
            "https://aihorde.net/#prompt=100%25+neon%2Bsign+%23v1&negative_prompt=bad%231&steps=30"
        val fragRes = GenerationUrlParser.parseString(fragUrl)!!
        assertTrue(fragRes.hasMetadata)
        assertEquals("100% neon+sign #v1", fragRes.metadata.prompt)
        assertEquals("bad#1", fragRes.metadata.negativePrompt)
        assertEquals(30, fragRes.metadata.steps)

        // Raw '+' preserved inside Base64-friendly keys (share=) alongside single & double encoding
        val artBotPayload = """{"prompt":"crimson+dawn","negative":"blurry","models":["Deliberate"],"steps":28,"cfg_scale":7.0,"sampler":"k_euler","karras":true}"""
        val zlibBytes = compressBytes(artBotPayload.toByteArray(Charsets.UTF_8), nowrap = false)
        val stdB64 = Base64.getEncoder().encodeToString(zlibBytes)
        assertTrue(stdB64.contains('+') && stdB64.contains('/') && stdB64.contains('='))

        val rawPlusQueryRes = GenerationUrlParser.parseString("https://artbot.site/create?share=$stdB64")!!
        assertTrue(rawPlusQueryRes.hasMetadata)
        assertEquals("crimson+dawn", rawPlusQueryRes.metadata.prompt)

        val doubleEncodedB64 = java.net.URLEncoder.encode(java.net.URLEncoder.encode(stdB64, "UTF-8"), "UTF-8")

        val doubleQueryRes = GenerationUrlParser.parseString("https://artbot.site/create?share=$doubleEncodedB64")!!
        assertTrue(doubleQueryRes.hasMetadata)
        assertEquals("ArtBot", doubleQueryRes.metadata.generatorSource)
        assertEquals("crimson+dawn", doubleQueryRes.metadata.prompt)
        assertEquals(28, doubleQueryRes.metadata.steps)

        val doubleFragRes = GenerationUrlParser.parseString("https://artbot.site/create#share=$doubleEncodedB64")!!
        assertTrue(doubleFragRes.hasMetadata)
        assertEquals("ArtBot", doubleFragRes.metadata.generatorSource)
        assertEquals("crimson+dawn", doubleFragRes.metadata.prompt)
        assertEquals("Deliberate", doubleFragRes.metadata.model)
    }

    @Test
    fun parsesRealWorldArtBotStableUiAndAiHordeFixtures() {
        val artBotFixture =
            "https://artbot.site/create#share=eJx1U8tu2zAQ%2FBWBZyGw5PgR39r04qBIe2jQAEFAUNJK3ooiCT5sB4b%2FvUuZUeCgvciiZmc4uzs%2BMRxEBz8sgvLCo1Zsw4y23gr0vDzOWc4G3YD8Bl6gdGxzYpVwIFEBVTovKgm8wbYNjsj8KImwB%2BsuSlspg%2FMWdXBZcTNj55wp7YFkGNUZCw4827ycmBJD1MO6QmWyUYUgj6obrzRWD4Yq2cmcT8qcCT5g43dss56XOdsBdjuCi7JYEtGDIdZ8lrO67birhSTtec56Ya0gxNsAhEk03PVo2KZMTUbH91%2B3jz%2Bz5%2B%2FRgRiMBMuTuZ43ZjCGlwM7n1%2BvxBcXuUmt1spbLbl%2FM3DptQGl0VE%2FnOYBqoveZzcrIjb2jdtA02qFdOQLjjR87umHrKogZc5aUUOLR7LymTx1Pitv6YQ2zjYJjSdOPP7vy5fEH7fP0fHkeCKPwK%2FJ%2Fh9dpUM0VuLQsc%2FzlHo8vLymYcZ39qj3IvuicIA4UoIUdBSzfZJVYdjGi6i2oDwIMucfdLVtUkC085x2X4OL7i%2FiUxZ2ug9eZ0pnPag8Phy1rEOeiTomOSM6kIoFH6x675APwkxdpg2Py4UQdy3G5EE0UJTz28Vytb6bxW862BquzLw7mRJXUuI8yhFMF3hMI6GdKndp8AO02HX0X7lUBDOGqZnglPDVjDZ70LZvpT6k2uvs%2Fj%2BnORPWV9pzjA092eXTw324q34Xb8%2BExY9FsVif%2FwIVhVta"
        val artBotRes = GenerationUrlParser.parseString(artBotFixture)!!
        assertTrue(artBotRes.hasMetadata)
        assertEquals("ArtBot", artBotRes.metadata.generatorSource)
        assertEquals("hokuto no ken, kenshirou, action pose", artBotRes.metadata.prompt)
        assertEquals("", artBotRes.metadata.negativePrompt)
        assertEquals("Nova Anime XL", artBotRes.metadata.model)
        assertEquals(20, artBotRes.metadata.steps)
        assertEquals(5.0f, artBotRes.metadata.cfg ?: 0f, 0.01f)
        assertEquals("k_dpmpp_2m", artBotRes.metadata.sampler)
        assertEquals("karras", artBotRes.metadata.scheduler)
        assertEquals("1234567890", artBotRes.metadata.seed)
        assertEquals(704, artBotRes.metadata.width)
        assertEquals(1024, artBotRes.metadata.height)
        assertEquals(2, artBotRes.metadata.clipSkip)

        val stableUiFixture =
            "https://efreak.github.io/stable-ui/?share=JcpLDsIwDADR23hNUEVh4VuwQyhKE6e1mo8Vu+L6FLF7I42MXsXwSWrw4WQb3ibYiNfNflIjUXQQ8+o1hkKnNVQpNHwLlXD3dJwB0tW8jB5JlduKrzfUnqj8L7WwFPKJcz6UewMlSjjN7uLuj+sMsbB43VnQfQE="
        val stableUiRes = GenerationUrlParser.parseString(stableUiFixture)!!
        assertTrue(stableUiRes.hasMetadata)
        assertEquals("StableUI", stableUiRes.metadata.generatorSource)
        assertEquals("Test", stableUiRes.metadata.prompt)
        assertEquals("stable_diffusion", stableUiRes.metadata.model)
        assertEquals(1, stableUiRes.metadata.steps)
        assertEquals(1.0f, stableUiRes.metadata.cfg ?: 0f, 0.01f)
        assertEquals("k_euler", stableUiRes.metadata.sampler)
        assertEquals("471018927", stableUiRes.metadata.seed)
        assertEquals(64, stableUiRes.metadata.width)
        assertEquals(64, stableUiRes.metadata.height)
        assertEquals(1, stableUiRes.metadata.clipSkip)

        val aiHordeFixture =
            "https://aihorde.net/generate/image?r=VVFbbsNACLzLfluVW_Uh-Rz9q6oV8WIbeV-FdRwpyt3LOonT_iAYBg0DZ3M03XNjGH8WlGK6s8mcQtbMfFagMRkYgtSOFMyaKD1uURCdPQITFEoVatu2MRRgREti-xQLJ2-6Abxg1SgLxztsA-S9JRCyR7YRAqrybHHRUsX7YbTSg1dUBR3GREJRscIYxzKZrn36eGvMhDROuvT7a2NWcrVR05ykWDXUo9Qx0319N2YGZlAfd-1-QrfJdSYmDuBVt5Df-DfORIxiBzrtSO8pW5lJPehihSGKHgqj7rAxLnokGdYHH6MkNbhhhReFNOpFnV0Tz8h_FvJpfYBXLp5Uwv7v3Oh7Xb1dC3vw0M-e6kNvrJAc-krSL8LBo3U0DIvUv-kYv9yFZFIXbh9zJBv7AKWfHhe5XH4B"
        val aiHordeRes = GenerationUrlParser.parseString(aiHordeFixture)!!
        assertTrue(aiHordeRes.hasMetadata)
        assertEquals("AI Horde", aiHordeRes.metadata.generatorSource)
        assertEquals("Test", aiHordeRes.metadata.prompt)
        assertEquals("stable_diffusion", aiHordeRes.metadata.model)
        assertEquals(1, aiHordeRes.metadata.steps)
        assertEquals(1.0f, aiHordeRes.metadata.cfg ?: 0f, 0.01f)
        assertEquals("k_euler", aiHordeRes.metadata.sampler)
        assertEquals("normal", aiHordeRes.metadata.scheduler)
        assertEquals(64, aiHordeRes.metadata.width)
        assertEquals(64, aiHordeRes.metadata.height)
        assertEquals(1, aiHordeRes.metadata.clipSkip)

        val horndogcopAiHorde = aiHordeFixture.replace(
            "https://aihorde.net/generate/image",
            "https://horndogcop.github.io/HordeSlop-Studio/inspector/",
        )
        val horndogcopRes = GenerationUrlParser.parseString(horndogcopAiHorde)!!
        assertTrue(horndogcopRes.hasMetadata)
        assertEquals("Test", horndogcopRes.metadata.prompt)
        assertEquals("stable_diffusion", horndogcopRes.metadata.model)

        val horndogcopPlain = GenerationUrlParser.parseString(
            "https://horndogcop.github.io/HordeSlop-Studio/inspector/?prompt=cobalt%20fox&steps=20",
        )!!
        assertTrue(horndogcopPlain.hasMetadata)
        assertEquals("HordeSlop Studio", horndogcopPlain.metadata.generatorSource)
        assertEquals("cobalt fox", horndogcopPlain.metadata.prompt)
        assertEquals(20, horndogcopPlain.metadata.steps)
    }

    private fun compressBytes(input: ByteArray, nowrap: Boolean): ByteArray {
        val deflater = java.util.zip.Deflater(java.util.zip.Deflater.DEFAULT_COMPRESSION, nowrap)
        deflater.setInput(input)
        deflater.finish()
        val buffer = ByteArray(1024)
        val baos = java.io.ByteArrayOutputStream()
        while (!deflater.finished()) {
            val count = deflater.deflate(buffer)
            baos.write(buffer, 0, count)
        }
        deflater.end()
        return baos.toByteArray()
    }
}
