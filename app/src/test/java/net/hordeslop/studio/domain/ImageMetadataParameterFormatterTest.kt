package net.hordeslop.studio.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageMetadataParameterFormatterTest {
    @Test
    fun formatParametersIncludesStyleLorasTisAndAllSentServerParamsInHumanReadableForm() {
        val hordeJson = """
            {
              "generator": "HordeSlop Studio",
              "request_id": "req_12345",
              "generation_id": "gen_67890",
              "prompt": "sunlit temple, cinematic lighting ### ugly, blurry",
              "style": "cinematic-v2",
              "studio_style": {
                "id": "cinematic-v2",
                "name": "Cinematic Lighting",
                "raw_prompt": "sunlit temple",
                "raw_negative_prompt": "blurry"
              },
              "models": ["AlbedoBase XL (SDXL)", "Juggernaut XL"],
              "model": "Juggernaut XL",
              "nsfw": true,
              "censor_nsfw": false,
              "trusted_workers": true,
              "slow_workers": false,
              "shared": true,
              "r2": true,
              "replacement_filter": false,
              "allow_downgrade": true,
              "source_processing": "img2img",
              "params": {
                "n": 2,
                "steps": 30,
                "cfg_scale": 6.5,
                "clip_skip": 2,
                "sampler_name": "k_dpmpp_2m",
                "scheduler": "karras",
                "width": 832,
                "height": 1216,
                "seed": "555444",
                "hires_fix": true,
                "tiling": true,
                "denoising_strength": 0.55,
                "post_processing": ["GFPGAN", "RealESRGAN_x4plus"],
                "seed_variation": 7,
                "custom_tuning": {"detail_boost": 1.2, "preserve_edges": true},
                "loras": [
                  {
                    "name": "9901",
                    "is_version": true,
                    "model": 0.85,
                    "clip": 0.75,
                    "inject_trigger": "temple_glow",
                    "inject_trigger_target": "prompt"
                  },
                  {
                    "name": "noise_offset",
                    "is_version": false,
                    "model": 0.5,
                    "clip": 0.5
                  }
                ],
                "tis": [
                  {
                    "name": "7701",
                    "strength": 1.0,
                    "inject_ti": "negprompt"
                  }
                ]
              },
              "generation_response": {
                "worker_name": "fast-gpu-worker",
                "kudos": 18
              }
            }
        """.trimIndent()

        val meta = ImageMetadataExtractor.interpretFields("WebP", mapOf("UserComment" to hordeJson))
        val formatted = ImageMetadataParameterFormatter.formatParameters(meta)
        val byLabel = formatted.associateBy { it.label }

        assertEquals("Cinematic Lighting (ID: cinematic-v2)", byLabel["Style"]?.value)
        assertEquals("sunlit temple", byLabel["Prompt (Before Style)"]?.value)
        assertEquals("blurry", byLabel["Negative (Before Style)"]?.value)
        assertEquals("AlbedoBase XL (SDXL), Juggernaut XL", byLabel["Models Sent"]?.value)
        assertEquals("Juggernaut XL", byLabel["Generated With"]?.value)
        assertEquals("832 × 1216", byLabel["Size"]?.value)
        assertEquals("2", byLabel["Images"]?.value)
        assertEquals("30", byLabel["Steps"]?.value)
        assertEquals("6.5", byLabel["CFG Scale"]?.value)
        assertEquals("k_dpmpp_2m", byLabel["Sampler"]?.value)
        assertEquals("karras", byLabel["Scheduler"]?.value)
        assertEquals("555444", byLabel["Seed"]?.value)
        assertEquals("2", byLabel["Clip Skip"]?.value)
        assertEquals("Enabled", byLabel["Hires Fix"]?.value)
        assertEquals("Enabled", byLabel["Tiling"]?.value)
        assertEquals("0.55", byLabel["Denoising Strength"]?.value)
        assertEquals("GFPGAN, RealESRGAN_x4plus", byLabel["Post-Processing"]?.value)
        assertEquals("img2img", byLabel["Source Processing"]?.value)
        assertEquals("Allowed", byLabel["NSFW"]?.value)
        assertEquals("Disabled", byLabel["Censor NSFW"]?.value)
        assertEquals("Yes", byLabel["Trusted Workers Only"]?.value)
        assertEquals("Disabled", byLabel["Slow Workers"]?.value)
        assertEquals("Yes", byLabel["Shared"]?.value)
        assertEquals("Enabled", byLabel["R2 Storage"]?.value)
        assertEquals("Disabled", byLabel["Replacement Filter"]?.value)
        assertEquals("Yes", byLabel["Allow Model Downgrade"]?.value)

        // LoRAs formatted cleanly inside Parameters
        val lorasParam = byLabel["LoRAs"]!!
        assertEquals(2, lorasParam.entries.size)
        assertTrue(lorasParam.entries[0].contains("9901 — Model 0.85, CLIP 0.75 · Version ID · Trigger: temple_glow"))
        assertTrue(lorasParam.entries[1].contains("noise_offset — Strength 0.5"))

        // TIs formatted cleanly inside Parameters
        val tisParam = byLabel["Embedding (TI)"]!!
        assertEquals(listOf("7701 — Strength 1 · Inject: Negative Prompt"), tisParam.entries)

        // Unknown / custom params in params are humanized without raw JSON
        assertEquals("7", byLabel["Seed Variation"]?.value)
        val customTuning = byLabel["Custom Tuning"]!!
        assertEquals(listOf("Detail Boost: 1.2", "Preserve Edges: Yes"), customTuning.entries)

        // Internal storage / server response fields must NOT leak as sent parameters
        assertFalse(byLabel.containsKey("Generation Response"))
        assertFalse(byLabel.containsKey("Request ID"))

        // No raw JSON brackets/braces anywhere in formatted values or copy summary
        for (item in formatted) {
            assertFalse("Raw JSON brace in ${item.label}: ${item.value}", item.value.contains("{"))
            assertFalse("Raw JSON bracket in ${item.label}: ${item.value}", item.value.contains("["))
        }
        val summary = ImageMetadataParameterFormatter.formatSummaryText(meta)
        assertTrue(summary.contains("Style: Cinematic Lighting (ID: cinematic-v2)"))
        assertTrue(summary.contains("9901 — Model 0.85, CLIP 0.75"))
        assertTrue(summary.contains("7701 — Strength 1 · Inject: Negative Prompt"))
        assertFalse(summary.contains("{"))
        assertFalse(summary.contains("["))
    }

    @Test
    fun formatParametersExtractsExtraA1111FieldsAndPromptLoras() {
        val a1111Text = """
            cyberpunk neon cat <lora:mech_suit_v2:0.8>
            Negative prompt: blurry
            Steps: 28, Sampler: Euler a, Schedule type: Karras, CFG scale: 7.5, Seed: 987654321, Size: 768x1024, Model: dreamshaper_8, Clip skip: 2, Denoising strength: 0.45, Hires upscale: 2, Model hash: deadbeef
        """.trimIndent()
        val meta = ImageMetadataExtractor.interpretFields("PNG", mapOf("parameters" to a1111Text))
        val byLabel = ImageMetadataParameterFormatter.formatParameters(meta).associateBy { it.label }

        assertEquals("dreamshaper_8", byLabel["Model"]?.value)
        assertEquals("768 × 1024", byLabel["Size"]?.value)
        assertEquals("0.45", byLabel["Denoising Strength"]?.value)
        assertEquals("2", byLabel["Hires Upscale"]?.value)
        assertEquals("deadbeef", byLabel["Model Hash"]?.value)
        assertEquals(listOf("mech_suit_v2 — Strength 0.8"), byLabel["LoRA"]?.entries)
    }

    @Test
    fun mergeSavedImageFallbackEnrichesPre198MetadataWithoutBypassingStrippedDetection() {
        val stripped = ParsedImageMetadata(format = "WebP", generatorSource = "None")
        val afterStripped = ImageMetadataExtractor.mergeSavedImageFallback(
            extracted = stripped,
            requestJson = """{"prompt":"cat","style":"cinematic","params":{"steps":25}}""",
            styleId = "cinematic",
            styleName = "Cinematic",
            rawPrompt = "cat",
            rawNegativePrompt = "",
        )
        assertFalse(afterStripped.hasMeaningfulMetadata)
        assertNull(afterStripped.styleId)

        val legacyEmbedded = ParsedImageMetadata(
            format = "WebP",
            generatorSource = "HordeSlop Studio (WebP Exif)",
            prompt = "cat with cinematic look",
            model = "Deliberate",
            steps = 25,
            rawPayloadJson = """{"prompt":"cat with cinematic look","model":"Deliberate","steps":25}""",
        )
        val enriched = ImageMetadataExtractor.mergeSavedImageFallback(
            extracted = legacyEmbedded,
            requestJson = """{"prompt":"cat with cinematic look","style":"cinematic-id","params":{"n":2,"steps":25,"hires_fix":true,"loras":[{"name":"4242","model":0.7}]}}""",
            styleId = "cinematic-id",
            styleName = "Cinematic",
            rawPrompt = "cat",
            rawNegativePrompt = "",
        )
        assertEquals("Cinematic", enriched.styleName)
        assertEquals("cinematic-id", enriched.styleId)
        assertEquals(true, enriched.hiresFix)
        assertEquals(2, enriched.imageCount)
        assertEquals(1, enriched.loraSpecs.size)
        val formatted = ImageMetadataParameterFormatter.formatParameters(enriched).associateBy { it.label }
        assertEquals("Cinematic (ID: cinematic-id)", formatted["Style"]?.value)
        assertEquals("Enabled", formatted["Hires Fix"]?.value)
    }
}
