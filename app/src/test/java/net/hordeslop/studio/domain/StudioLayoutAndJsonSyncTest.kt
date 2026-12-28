package net.hordeslop.studio.domain

import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.data.local.DatabaseBackupCodec
import net.hordeslop.studio.data.local.toBackupDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioLayoutAndJsonSyncTest {

    @Test
    fun promptExpandModeCyclesAndRoundTripsThroughBackup() {
        assertEquals(PromptExpandMode.WHEN_FOCUSED, PromptExpandMode.fromKey(null))
        assertEquals(PromptExpandMode.WHEN_FOCUSED, PromptExpandMode.fromKey("unknown"))
        assertEquals(PromptExpandMode.ALWAYS, PromptExpandMode.WHEN_FOCUSED.next())
        assertEquals(PromptExpandMode.NEVER, PromptExpandMode.ALWAYS.next())
        assertEquals(PromptExpandMode.WHEN_FOCUSED, PromptExpandMode.NEVER.next())

        val settings = AppSettings(
            promptExpandMode = PromptExpandMode.ALWAYS,
            promptExpandTipShown = true,
        )
        val merged = DatabaseBackupCodec.mergeSettings(settings.toBackupDto(), AppSettings())
        assertEquals(PromptExpandMode.ALWAYS, merged.promptExpandMode)
        assertTrue(merged.promptExpandTipShown)
    }

    @Test
    fun studioJsonSyncParsesPresentFieldsIncludingWidthHeightSchedulerAndNegativePrompt() {
        val raw = """{
          "prompt": "a quiet forest ### blurry, low quality",
          "models": ["Juggernaut XL", "Pony Diffusion V6 XL"],
          "nsfw": false,
          "params": {
            "steps": 32,
            "cfg_scale": 5.5,
            "sampler_name": "k_euler_a",
            "scheduler": "simple",
            "width": 832,
            "height": 1216,
            "post_processing": ["strip_background"]
          }
        }"""

        val edits = StudioJsonSync.parseEdits(raw).getOrThrow()
        assertEquals("a quiet forest", edits.prompt)
        assertEquals("blurry, low quality", edits.negativePrompt)
        assertEquals(listOf("Juggernaut XL", "Pony Diffusion V6 XL"), edits.models)
        assertEquals(32, edits.steps)
        assertEquals(5.5f, edits.cfg!!, 0.001f)
        assertEquals("k_euler_a", edits.sampler)
        assertEquals("simple", edits.scheduler)
        assertEquals(832, edits.width)
        assertEquals(1216, edits.height)
        assertEquals(false, edits.nsfw)
        assertTrue(edits.hasFaceFixer)
        assertNull(edits.faceFixer)
        assertTrue(edits.hasUpscaler)
        assertNull(edits.upscaler)
        assertEquals(true, edits.stripBackground)
        assertTrue("clip_skip" in edits.omittedFields)
        assertTrue("seed" in edits.omittedFields)
        assertTrue("hires_fix" in edits.omittedFields)
        assertTrue("censor_nsfw" in edits.omittedFields)
        assertFalse("scheduler" in edits.omittedFields)
        assertFalse("karras" in edits.omittedFields)
        assertFalse("width" in edits.omittedFields)
        assertFalse("height" in edits.omittedFields)
        assertFalse("models" in edits.omittedFields)
        assertFalse("steps" in edits.omittedFields)
        assertFalse("prompt" in edits.omittedFields)
    }

    @Test
    fun studioJsonSyncSupportsLegacyKarrasAndMarksOmittedWhenParamsMissing() {
        val legacy = """{
          "prompt": "sunlit lake",
          "params": {
            "karras": true
          }
        }"""
        val legacyEdits = StudioJsonSync.parseEdits(legacy).getOrThrow()
        assertEquals("sunlit lake", legacyEdits.prompt)
        assertEquals("", legacyEdits.negativePrompt)
        assertEquals("karras", legacyEdits.scheduler)
        assertFalse("scheduler" in legacyEdits.omittedFields)
        assertFalse("karras" in legacyEdits.omittedFields)

        val noParams = """{
          "prompt": "no params object"
        }"""
        val noParamsEdits = StudioJsonSync.parseEdits(noParams).getOrThrow()
        assertTrue("post_processing" in noParamsEdits.omittedFields)
        assertTrue("width" in noParamsEdits.omittedFields)
        assertTrue("height" in noParamsEdits.omittedFields)
        assertTrue("scheduler" in noParamsEdits.omittedFields)
        assertTrue("models" in noParamsEdits.omittedFields)
    }

    @Test
    fun studioJsonSyncRejectsInvalidJson() {
        assertTrue(StudioJsonSync.parseEdits("not json").isFailure)
        assertTrue(StudioJsonSync.parseEdits("[1, 2, 3]").isFailure)
    }

    @Test
    fun imageGenDestinationLabelStaysImageForNavButtons() {
        assertEquals("Image", ActivityDestination.IMAGE_GEN.label)
    }
}
