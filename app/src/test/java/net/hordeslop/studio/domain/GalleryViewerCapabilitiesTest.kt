package net.hordeslop.studio.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GalleryViewerCapabilitiesTest {

    private fun sampleImage(destinationLabel: String = "App Storage/images"): SavedImage = SavedImage(
        id = "img_1",
        requestId = "req_1",
        generationId = "gen_1",
        fileUri = "file:///tmp/sample.webp",
        prompt = "a quiet valley",
        negativePrompt = "blurry",
        model = "Juggernaut XL",
        seed = "12345",
        steps = 25,
        cfg = 7.0f,
        clipSkip = 1,
        sampler = "k_euler",
        scheduler = "normal",
        width = 512,
        height = 512,
        destinationLabel = destinationLabel,
        isFavorite = false,
        partialFromCancel = false,
        requestJson = """{"prompt":"a quiet valley"}""",
        statusMetadataJson = "{}",
        createdAtMillis = 1_000L,
    )

    private fun sampleJob(
        id: String = "job_1",
        requestId: String = "req_job_1",
        status: JobStatus = JobStatus.FAILED,
        errorMessage: String? = null,
        payloadJson: String = """{"prompt":"blocked prompt"}""",
    ): HordeJob = HordeJob(
        id = id,
        requestId = requestId,
        prompt = "blocked prompt",
        negativePrompt = "",
        models = listOf("Juggernaut XL"),
        status = status,
        waitTimeSeconds = 0,
        queuePosition = 0,
        finished = 0,
        processing = 0,
        total = 1,
        submittedPayloadJson = payloadJson,
        errorMessage = errorMessage,
        createdAtMillis = 1_000L,
    )

    @Test
    fun imageResultExposesAllImageAndFileCapabilities() {
        val internal = GalleryViewerCapabilities.forImage(sampleImage("App Storage/images"))
        assertEquals(GalleryViewerEntryKind.IMAGE, internal.entryKind)
        assertTrue(internal.canToggleFavorite)
        assertTrue(internal.canDirectReroll)
        assertFalse(internal.canResubmitWithSeedMenu)
        assertTrue(internal.canApplySettingsToStudio)
        assertTrue(internal.canToggleFullscreen)
        assertTrue(internal.canOpenMoreMenu)
        assertTrue(internal.canViewRequestInfo)
        assertTrue(internal.canViewServerResponse)
        assertTrue(internal.canShareParameters)
        assertTrue(internal.canCopyRequestJson)
        assertTrue(internal.canCopyCurl)
        assertTrue(internal.canOpenInExternalApp)
        assertTrue(internal.canSetWallpaper)
        assertTrue(internal.canInspectEmbeddedMetadata)
        assertTrue(internal.canMoveToExternalStorage)
        assertTrue(internal.canFilterSameRequest)
        assertTrue(internal.canViewDetails)
        assertTrue(internal.canCopyImage)
        assertTrue(internal.canOpenShareMenu)
        assertTrue(internal.canShareImage)
        assertTrue(internal.canDelete)
        assertTrue(internal.supportsNsfwOverride)

        val removableApp = GalleryViewerCapabilities.forImage(sampleImage("App Storage (SD Card)"))
        assertTrue(removableApp.canMoveToExternalStorage)

        val external = GalleryViewerCapabilities.forImage(sampleImage("Pictures/HordeSlop"))
        assertFalse(external.canMoveToExternalStorage)
    }

    @Test
    fun censoredNsfwAndCsamJobsExposeApplicableActionsAndExcludeFileActions() {
        val censoredSingle = GalleryViewerCapabilities.forJob(sampleJob(errorMessage = "Censored NSFW"))
        val censoredBatch = GalleryViewerCapabilities.forJob(sampleJob(errorMessage = "Censored NSFW (3)"))
        val csamSingle = GalleryViewerCapabilities.forJob(sampleJob(errorMessage = "CSAM blocked"))
        val csamMixed = GalleryViewerCapabilities.forJob(sampleJob(errorMessage = "CSAM blocked; Censored NSFW (2)"))

        assertEquals(GalleryViewerEntryKind.CENSORED_NSFW, censoredSingle.entryKind)
        assertEquals(GalleryViewerEntryKind.CENSORED_NSFW, censoredBatch.entryKind)
        assertEquals(GalleryViewerEntryKind.CSAM_BLOCKED, csamSingle.entryKind)
        assertEquals(GalleryViewerEntryKind.CENSORED_MIXED, csamMixed.entryKind)
        assertTrue(censoredSingle.entryKind.isCensoredOrBlocked)
        assertTrue(csamSingle.entryKind.isCensoredOrBlocked)
        assertTrue(csamMixed.entryKind.isCensoredOrBlocked)

        listOf(censoredSingle, censoredBatch, csamSingle, csamMixed).forEach { caps ->
            assertFalse(caps.canToggleFavorite)
            assertFalse(caps.canDirectReroll)
            assertTrue(caps.canResubmitWithSeedMenu)
            assertTrue(caps.canApplySettingsToStudio)
            assertTrue(caps.canToggleFullscreen)
            assertTrue(caps.canOpenMoreMenu)
            assertTrue(caps.canViewRequestInfo)
            assertTrue(caps.canViewServerResponse)
            assertTrue(caps.canShareParameters)
            assertTrue(caps.canCopyRequestJson)
            assertTrue(caps.canCopyCurl)
            assertTrue(caps.canFilterSameRequest)
            assertTrue(caps.canViewDetails)
            assertTrue(caps.canOpenShareMenu)
            assertTrue(caps.canDelete)

            // File-dependent & image-only actions remain excluded
            assertFalse(caps.canOpenInExternalApp)
            assertFalse(caps.canSetWallpaper)
            assertFalse(caps.canInspectEmbeddedMetadata)
            assertFalse(caps.canMoveToExternalStorage)
            assertFalse(caps.canCopyImage)
            assertFalse(caps.canShareImage)
            assertFalse(caps.supportsNsfwOverride)
        }
    }

    @Test
    fun generalErrorAndEmptyCapabilitiesHandleMissingFieldsSafely() {
        val expiredNoReqOrPayload = GalleryViewerCapabilities.forJob(
            sampleJob(
                requestId = "",
                status = JobStatus.EXPIRED,
                errorMessage = "Request expired or was removed from API",
                payloadJson = "",
            ),
        )
        assertEquals(GalleryViewerEntryKind.GENERAL_ERROR, expiredNoReqOrPayload.entryKind)
        assertFalse(expiredNoReqOrPayload.entryKind.isCensoredOrBlocked)
        assertFalse(expiredNoReqOrPayload.canFilterSameRequest)
        assertFalse(expiredNoReqOrPayload.canCopyRequestJson)
        assertFalse(expiredNoReqOrPayload.canCopyCurl)
        assertTrue(expiredNoReqOrPayload.canShareParameters)
        assertTrue(expiredNoReqOrPayload.canResubmitWithSeedMenu)

        val empty = GalleryViewerCapabilities.empty()
        assertEquals(GalleryViewerEntryKind.NONE, empty.entryKind)
        assertFalse(empty.canToggleFullscreen)
        assertFalse(empty.canOpenMoreMenu)
        assertFalse(empty.canOpenShareMenu)
        assertFalse(empty.canDelete)
        assertFalse(empty.supportsNsfwOverride)
    }
}
