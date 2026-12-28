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
    fun studioJsonSyncParsesPresentFieldsAndTracksOmittedFields() {
        val raw = """{
          "prompt": "a quiet forest",
          "nsfw": false,
          "params": {
            "steps": 32,
            "cfg_scale": 5.5,
            "sampler_name": "k_euler_a",
            "karras": true,
            "post_processing": ["strip_background"]
          }
        }"""

        val edits = StudioJsonSync.parseEdits(raw).getOrThrow()
        assertEquals("a quiet forest", edits.prompt)
        assertEquals(32, edits.steps)
        assertEquals(5.5f, edits.cfg!!, 0.001f)
        assertEquals("k_euler_a", edits.sampler)
        assertEquals("karras", edits.scheduler)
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
        assertFalse("steps" in edits.omittedFields)
        assertFalse("prompt" in edits.omittedFields)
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
