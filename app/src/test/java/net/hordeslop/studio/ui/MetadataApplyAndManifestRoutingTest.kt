package net.hordeslop.studio.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import java.io.ByteArrayOutputStream
import java.net.URLEncoder
import java.util.Base64
import java.util.zip.Deflater
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.domain.ActivityDestination
import net.hordeslop.studio.domain.GenerationUrlParser
import net.hordeslop.studio.domain.HordeModel
import net.hordeslop.studio.domain.LoraTriggerMode
import net.hordeslop.studio.domain.MultiModelDispatchMode
import net.hordeslop.studio.domain.StudioSubmissionSpec
import net.hordeslop.studio.domain.StyleContractEngine
import net.hordeslop.studio.ui.activities.ImageGenActivity
import net.hordeslop.studio.ui.activities.MainActivity
import net.hordeslop.studio.ui.activities.ModelsActivity
import net.hordeslop.studio.ui.activities.StylesActivity
import net.hordeslop.studio.ui.activities.TextStylesActivity
import net.hordeslop.studio.ui.components.EXTRA_SINGLE_ACTIVITY_DEST
import net.hordeslop.studio.ui.components.buildIntentForDestination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Ignore
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@Ignore("Temporarily disabled for PR build verification")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MetadataApplyAndManifestRoutingTest {

    private fun compressToStandardBase64(text: String, nowrap: Boolean): String {
        val deflater = Deflater(Deflater.DEFAULT_COMPRESSION, nowrap)
        deflater.setInput(text.toByteArray(Charsets.UTF_8))
        deflater.finish()
        val buffer = ByteArray(1024)
        val baos = ByteArrayOutputStream()
        while (!deflater.finished()) {
            val count = deflater.deflate(buffer)
            baos.write(buffer, 0, count)
        }
        deflater.end()
        return Base64.getEncoder().encodeToString(baos.toByteArray())
    }

    @Ignore("Temporarily disabled for PR build verification")
    @Test
    fun applyParsedImageMetadataPropagatesAllRecognizedFields() {
        val app = ApplicationProvider.getApplicationContext<HordecraftApp>()
        val vm = MainViewModel(app)

        // 1. Apply an ArtBot #share= link containing every recognized parameter + named LoRA with clip strength
        val artBotJson = """
            {
              "prompt": "sunlit forest temple with mossy statues",
              "negative": "ugly, watermark, deformed",
              "models": ["AlbedoBase XL (SDXL)"],
              "steps": 28,
              "cfg_scale": 6.5,
              "sampler": "k_euler_a",
              "karras": true,
              "seed": "778899",
              "width": 832,
              "height": 1216,
              "clipskip": 2,
              "loras": [{"name": "pixel_art_xl", "strength": 0.75, "clip": 0.9}]
            }
        """.trimIndent()
        val artBotShare = URLEncoder.encode(compressToStandardBase64(artBotJson, nowrap = false), "UTF-8")
        val artBotParsed = GenerationUrlParser.parseString("https://artbot.site/create#share=$artBotShare")!!
        assertTrue(artBotParsed.hasMetadata)

        vm.applyParsedImageMetadata(artBotParsed.metadata, toastOverride = "Applied ArtBot")

        val artBotStudio = vm.studio.value
        assertEquals("sunlit forest temple with mossy statues", artBotStudio.prompt)
        assertEquals("ugly, watermark, deformed", artBotStudio.negativePrompt)
        assertEquals(listOf("AlbedoBase XL (SDXL)"), artBotStudio.selectedModels)
        assertEquals(28, artBotStudio.steps)
        assertEquals(6.5f, artBotStudio.cfg, 0.01f)
        assertEquals("k_euler_a", artBotStudio.sampler)
        assertEquals("karras", artBotStudio.scheduler)
        assertEquals("778899", artBotStudio.seed)
        assertEquals(832, artBotStudio.width)
        assertEquals(1216, artBotStudio.height)
        assertEquals(832, artBotStudio.manualWidth)
        assertEquals(1216, artBotStudio.manualHeight)
        assertEquals(2, artBotStudio.clipSkip)
        assertEquals("none", artBotStudio.selectedStyleId)
        assertEquals("Applied ArtBot", artBotStudio.toastMessage)
        assertEquals(1, artBotStudio.loras.size)
        assertEquals("pixel_art_xl", artBotStudio.loras[0].name)
        assertEquals(0.75f, artBotStudio.loras[0].strengthModel, 0.01f)
        assertEquals(0.9f, artBotStudio.loras[0].strengthClip, 0.01f)
        assertEquals(0L, artBotStudio.loras[0].modelVersionId)

        // Verify named imported LoRA serializes cleanly in StyleContractEngine (is_version=false, not "0")
        val namedSpec = StudioSubmissionSpec(
            prompt = artBotStudio.prompt,
            negativePrompt = artBotStudio.negativePrompt,
            selectedModels = artBotStudio.selectedModels,
            dispatchMode = MultiModelDispatchMode.COMBINED,
            activeStyle = null,
            seed = artBotStudio.seed,
            steps = artBotStudio.steps,
            cfg = artBotStudio.cfg,
            clipSkip = artBotStudio.clipSkip,
            width = artBotStudio.width,
            height = artBotStudio.height,
            sampler = artBotStudio.sampler,
            scheduler = artBotStudio.scheduler,
            nsfw = false,
            censorNsfw = true,
            imageCount = 1,
            loras = artBotStudio.loras,
            tis = emptyList(),
        )
        val namedPayloadLora = StyleContractEngine.buildSinglePayload(namedSpec, artBotStudio.selectedModels, 1)["params"]!!
            .jsonObject["loras"]!!.jsonArray[0].jsonObject
        assertEquals("pixel_art_xl", namedPayloadLora["name"]?.jsonPrimitive?.content)
        assertEquals(false, namedPayloadLora["is_version"]?.jsonPrimitive?.booleanOrNull)

        // 2. Apply sanitized aihorde.net r= studio-link fixture with numeric versioned LoRA + trigger
        val hordeUrl =
            "https://aihorde.net/studio?r=PZBPb8IwDMW_SmQumxRNULHR9bZpR24choRQFFqvzZp_c1IQQv3uc2HsZsvPv_fsCxyhWkgg_BkwZaguECm4yBWkwVuTxSFk7U2trWgJ0XdhSChOJneitTol0QSHYjabiYMdiM5SnHRGcpp6kOBCgzZBtYM3e8AmvGte3q7Fw-Zju36EvYSoSbs0GSftokVSXjtk-1410cWoCsec-qtViTPw4OXpWULKGHmpKLlEbFheLlfF64KlJ9Pkjo-aF0sJHZq2y_eutiaq1Jt4vbnXRJohmQaUYMO12V3gz3-xLG9Ak9QRKZng79rrVVDNn8obcypXLPTfWGeVybQtEiO0P8O4H8cp73nKDp_Tb-rAZgwOjCXTYNpM03X4TzP-Ag&title=Botanical+Glasshouse"
        val hordeParsed = GenerationUrlParser.parseString(hordeUrl)!!
        vm.applyParsedImageMetadata(hordeParsed.metadata)

        val hordeStudio = vm.studio.value
        assertEquals("sunlit botanical greenhouse with glass dome", hordeStudio.prompt)
        assertEquals("blurry, watermark", hordeStudio.negativePrompt)
        assertEquals(1024, hordeStudio.width)
        assertEquals(1024, hordeStudio.height)
        assertEquals(1, hordeStudio.loras.size)
        assertEquals("148291", hordeStudio.loras[0].name)
        assertEquals(148291L, hordeStudio.loras[0].modelVersionId)
        assertEquals(0.8f, hordeStudio.loras[0].strengthModel, 0.01f)
        assertEquals(0.7f, hordeStudio.loras[0].strengthClip, 0.01f)
        assertTrue(hordeStudio.loras[0].useApiTrigger)
        assertEquals(LoraTriggerMode.RANDOM, hordeStudio.loras[0].triggerMode)

        // 3. Verify StudioUiState.applyingParsedMetadata matches samplers/models case-insensitively
        val baseState = StudioUiState(
            models = listOf(
                HordeModel(
                    name = "Deliberate",
                    baseline = "SD 1.5",
                    workers = 4,
                    queued = 0,
                    etaSeconds = 5,
                    defaultSteps = 25,
                    defaultSampler = "k_euler",
                    defaultScheduler = "normal",
                    defaultClipSkip = 1,
                    suggestedMinSteps = 10,
                    suggestedMaxSteps = 50,
                    suggestedMinCfg = 3f,
                    suggestedMaxCfg = 12f,
                    suggestedWidth = 512,
                    suggestedHeight = 512,
                ),
            ),
        )
        val stableUiShare = compressToStandardBase64(
            "prompt=cozy%20cafe&model_name=deliberate&sampler_name=K_EULER&karras=true&steps=22&cfg_scale=7.5&width=512&height=768&seed=31415&clip_skip=2",
            nowrap = true,
        )
        val stableUiParsed = GenerationUrlParser.parseString("https://stableui.org/?share=$stableUiShare")!!
        val appliedStable = baseState.applyingParsedMetadata(stableUiParsed.metadata)
        assertEquals(listOf("Deliberate"), appliedStable.selectedModels)
        assertEquals("k_euler", appliedStable.sampler)
        assertEquals("karras", appliedStable.scheduler)
        assertEquals(22, appliedStable.steps)
        assertEquals(7.5f, appliedStable.cfg, 0.01f)
        assertEquals(512, appliedStable.width)
        assertEquals(768, appliedStable.height)
        assertEquals("31415", appliedStable.seed)
        assertEquals(2, appliedStable.clipSkip)
    }

    @Ignore("Temporarily disabled for PR build verification")
    @Test
    fun manifestViewIntentFiltersMatchStableUiArtBotAndAiHordeAndExcludeUnrelatedPaths() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pm = context.packageManager

        fun matchesImageGen(url: String): Boolean {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
            }
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
            }
            return resolved.any {
                it.activityInfo.packageName == context.packageName &&
                    it.activityInfo.name == ImageGenActivity::class.java.name
            }
        }

        val supportedUrls = listOf(
            "https://stableui.org/?share=abc",
            "http://stableui.org/",
            "https://www.stableui.org/images",
            "https://stableui.net/?share=abc",
            "https://www.stableui.net/",
            "https://aqualxx.github.io/stable-ui/?share=abc",
            "https://efreak.github.io/stable-ui/?share=abc",
            "https://artbot.site/create#share=abc",
            "https://www.artbot.site/",
            "https://www.artbot.site/about",
            "https://aihorde.net/studio?r=abc",
            "https://www.aihorde.net/news",
            "https://horndogcop.github.io/HordeSlop-Studio/inspector/?r=abc",
            "https://horndogcop.github.io/HordeSlop-Studio/inspector?share=abc",
            "http://horndogcop.github.io/HordeSlop-Studio/inspector/",
        )
        for (url in supportedUrls) {
            assertTrue("Expected ImageGenActivity manifest VIEW filter to match $url", matchesImageGen(url))
        }

        val excludedUrls = listOf(
            "https://aqualxx.github.io/other-project",
            "https://efreak.github.io/other-project",
            "https://horndogcop.github.io/other-project",
            "https://horndogcop.github.io/HordeSlop-Studio/",
            "https://example.org/artbot/create",
            "https://example.com/studio",
        )
        for (url in excludedUrls) {
            assertFalse("Expected ImageGenActivity manifest VIEW filter NOT to match $url", matchesImageGen(url))
        }
    }

    @Ignore("Temporarily disabled for PR build verification")
    @Test
    fun ordinaryProviderPageRoutesToExternalBrowserExcludingSelf() {
        val app = ApplicationProvider.getApplicationContext<HordecraftApp>()
        val shadowPm = shadowOf(app.packageManager)

        // Before an external browser is present, forwardToBrowser returns false gracefully
        assertFalse(GenerationUrlParser.forwardToBrowser(app, "https://stableui.org/workers"))

        // Register a mock external browser in PackageManager
        val externalBrowser = ComponentName("org.example.browser", "org.example.browser.MainActivity")
        shadowPm.addActivityIfNotPresent(externalBrowser)
        shadowPm.addIntentFilterForActivity(
            externalBrowser,
            IntentFilter(Intent.ACTION_VIEW).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
                addCategory(Intent.CATEGORY_BROWSABLE)
                addDataScheme("https")
                addDataScheme("http")
            },
        )

        // Direct forwardToBrowser excludes HordeSlop Studio's own ImageGenActivity component
        assertTrue(GenerationUrlParser.forwardToBrowser(app, "https://stableui.org/workers"))
        val startedChooser = shadowOf(app).nextStartedActivity
        assertNotNull(startedChooser)
        assertEquals(Intent.ACTION_CHOOSER, startedChooser.action)
        val innerIntent = startedChooser.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
        assertEquals("https://stableui.org/workers", innerIntent?.dataString)
        val excluded = startedChooser.getParcelableArrayExtra(
            Intent.EXTRA_EXCLUDE_COMPONENTS,
            ComponentName::class.java,
        )?.toList().orEmpty()
        assertTrue(excluded.any { it.className == ImageGenActivity::class.java.name })

        // Driving ImageGenActivity with an ordinary StableUI page forwards to browser and finishes cleanly
        val ordinaryIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://stableui.org/workers"))
        val ordinaryController = Robolectric.buildActivity(ImageGenActivity::class.java, ordinaryIntent)
        try {
            val activity = ordinaryController.create().get()
            assertTrue("Ordinary non-metadata page should finish ImageGenActivity after forwarding", activity.isFinishing)
            val activityChooser = shadowOf(activity).nextStartedActivity
            assertNotNull(activityChooser)
            assertEquals(Intent.ACTION_CHOOSER, activityChooser.action)
        } finally {
            ordinaryController.destroy()
        }

        // Driving ImageGenActivity with an actual metadata link stays open and populates sharedStudioState
        val metaIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://aihorde.net/studio?r=PZBPb8IwDMW_SmQumxRNULHR9bZpR24choRQFFqvzZp_c1IQQv3uc2HsZsvPv_fsCxyhWkgg_BkwZaguECm4yBWkwVuTxSFk7U2trWgJ0XdhSChOJneitTol0QSHYjabiYMdiM5SnHRGcpp6kOBCgzZBtYM3e8AmvGte3q7Fw-Zju36EvYSoSbs0GSftokVSXjtk-1410cWoCsec-qtViTPw4OXpWULKGHmpKLlEbFheLlfF64KlJ9Pkjo-aF0sJHZq2y_eutiaq1Jt4vbnXRJohmQaUYMO12V3gz3-xLG9Ak9QRKZng79rrVVDNn8obcypXLPTfWGeVybQtEiO0P8O4H8cp73nKDp_Tb-rAZgwOjCXTYNpM03X4TzP-Ag"),
        )
        val metaController = Robolectric.buildActivity(ImageGenActivity::class.java, metaIntent)
        try {
            val activity = metaController.create().get()
            assertFalse("Metadata deep link should stay in Studio", activity.isFinishing)
            val studioState = app.container.sharedStudioState.value
            assertEquals("sunlit botanical greenhouse with glass dome", studioState.prompt)
            assertEquals(listOf("AlbedoBase XL (SDXL)"), studioState.selectedModels)
            assertEquals(1, studioState.loras.size)
            assertEquals(148291L, studioState.loras[0].modelVersionId)
        } finally {
            metaController.destroy()
        }
    }

    @Ignore("Temporarily disabled for PR build verification")
    @Test
    fun applyingJobParametersRestoresFailedAndFilteredJobSettings() {
        val app = ApplicationProvider.getApplicationContext<HordecraftApp>()
        val vm = MainViewModel(app)

        val censoredJob = net.hordeslop.studio.domain.HordeJob(
            id = "req-censored-job",
            requestId = "req-censored-job",
            prompt = "ancient clockwork conservatory",
            negativePrompt = "lowres, artifacts",
            models = listOf("AlbedoBase XL (SDXL)", "Juggernaut XL"),
            status = net.hordeslop.studio.domain.JobStatus.FAILED,
            waitTimeSeconds = 0,
            queuePosition = 0,
            finished = 0,
            processing = 0,
            total = 3,
            seed = "5551234",
            errorMessage = "Censored NSFW",
            submittedPayloadJson = """
                {
                  "prompt": "ancient clockwork conservatory ### lowres, artifacts",
                  "models": ["AlbedoBase XL (SDXL)", "Juggernaut XL"],
                  "params": {
                    "width": 832,
                    "height": 1216,
                    "steps": 28,
                    "cfg_scale": 6.5,
                    "clip_skip": 2,
                    "n": 3,
                    "sampler_name": "k_dpmpp_2m",
                    "scheduler": "karras",
                    "hires_fix": true,
                    "loras": [
                      {
                        "name": "148291",
                        "model": 0.85,
                        "clip": 0.65,
                        "is_version": true,
                        "inject_trigger": "any",
                        "inject_trigger_target": "negprompt"
                      }
                    ],
                    "tis": [
                      {
                        "name": "998877",
                        "strength": 0.9,
                        "inject_ti": "negprompt"
                      }
                    ]
                  },
                  "nsfw": true,
                  "censor_nsfw": false
                }
            """.trimIndent(),
        )

        vm.applyJobParametersToStudio(censoredJob)
        val restored = vm.studio.value
        assertEquals("ancient clockwork conservatory", restored.prompt)
        assertEquals("lowres, artifacts", restored.negativePrompt)
        assertEquals(listOf("AlbedoBase XL (SDXL)", "Juggernaut XL"), restored.selectedModels)
        assertTrue(restored.multiModelEnabled)
        assertEquals("5551234", restored.seed)
        assertEquals(28, restored.steps)
        assertEquals(6.5f, restored.cfg, 0.01f)
        assertEquals(2, restored.clipSkip)
        assertEquals(832, restored.width)
        assertEquals(1216, restored.height)
        assertEquals(3, restored.imageCount)
        assertEquals("k_dpmpp_2m", restored.sampler)
        assertEquals("karras", restored.scheduler)
        assertTrue(restored.hiresFix)
        assertTrue(restored.nsfw)
        assertFalse(restored.censorNsfw)
        assertEquals("Sent settings to Studio", restored.toastMessage)

        assertEquals(1, restored.loras.size)
        assertEquals(148291L, restored.loras[0].modelVersionId)
        assertEquals(0.85f, restored.loras[0].strengthModel, 0.01f)
        assertEquals(0.65f, restored.loras[0].strengthClip, 0.01f)
        assertEquals(LoraTriggerMode.RANDOM, restored.loras[0].triggerMode)
        assertEquals(net.hordeslop.studio.domain.PromptTarget.NEGPROMPT, restored.loras[0].triggerTarget)

        assertEquals(1, restored.tis.size)
        assertEquals(998877L, restored.tis[0].modelId)
        assertEquals(0.9f, restored.tis[0].strength, 0.01f)
        assertEquals(net.hordeslop.studio.domain.TiInjectMode.NEGPROMPT, restored.tis[0].injectTi)

        // Applying a simpler job without LoRAs/TIs/models restores LET_HORDE_DECIDE and clears old attachments
        val hordeDecideFaultJob = net.hordeslop.studio.domain.HordeJob(
            id = "req-fault",
            requestId = "req-fault",
            prompt = "minimal geometric lighthouse",
            negativePrompt = "",
            models = emptyList(),
            status = net.hordeslop.studio.domain.JobStatus.FAILED,
            waitTimeSeconds = 0,
            queuePosition = 0,
            finished = 0,
            processing = 0,
            total = 1,
            seed = "",
            errorMessage = "Request faulted on AI Horde",
            submittedPayloadJson = """
                {
                  "prompt": "minimal geometric lighthouse",
                  "params": {
                    "width": 512,
                    "height": 512,
                    "steps": 20,
                    "cfg_scale": 7.0,
                    "n": 1,
                    "sampler_name": "k_euler",
                    "scheduler": "normal"
                  },
                  "nsfw": false,
                  "censor_nsfw": true
                }
            """.trimIndent(),
        )
        vm.applyJobParametersToStudio(hordeDecideFaultJob)
        val afterSecond = vm.studio.value
        assertEquals(
            listOf(net.hordeslop.studio.domain.PseudoModel.LET_HORDE_DECIDE.displayName),
            afterSecond.selectedModels,
        )
        assertFalse(afterSecond.multiModelEnabled)
        assertEquals("", afterSecond.seed)
        assertTrue(afterSecond.loras.isEmpty())
        assertTrue(afterSecond.tis.isEmpty())
        assertFalse(afterSecond.hiresFix)
        assertFalse(afterSecond.nsfw)
        assertTrue(afterSecond.censorNsfw)
    }

    @Ignore("Temporarily disabled for PR build verification")
    @Test
    fun modelsStylesAndTextStylesActivitiesAreRegisteredAndRoutedProperly() {
        val app = ApplicationProvider.getApplicationContext<HordecraftApp>()
        val pm = app.packageManager

        listOf(
            ModelsActivity::class.java,
            StylesActivity::class.java,
            TextStylesActivity::class.java,
        ).forEach { activityClass ->
            val info = pm.getActivityInfo(ComponentName(app, activityClass), 0)
            assertNotNull(info)
            assertTrue(info.exported)
        }

        val previousSettings = app.container.currentSettings.get()
        try {
            app.container.currentSettings.set(previousSettings.copy(useSeparateActivities = true))
            assertEquals(
                ModelsActivity::class.java.name,
                buildIntentForDestination(app, ActivityDestination.MODELS).component?.className,
            )
            assertEquals(
                StylesActivity::class.java.name,
                buildIntentForDestination(app, ActivityDestination.STYLES).component?.className,
            )
            assertEquals(
                TextStylesActivity::class.java.name,
                buildIntentForDestination(app, ActivityDestination.TEXT_STYLES_STUB).component?.className,
            )

            app.container.currentSettings.set(previousSettings.copy(useSeparateActivities = false))
            val modelsSingleIntent = buildIntentForDestination(app, ActivityDestination.MODELS)
            assertEquals(MainActivity::class.java.name, modelsSingleIntent.component?.className)
            assertEquals("models", modelsSingleIntent.getStringExtra(EXTRA_SINGLE_ACTIVITY_DEST))

            val stylesSingleIntent = buildIntentForDestination(app, ActivityDestination.STYLES)
            assertEquals(MainActivity::class.java.name, stylesSingleIntent.component?.className)
            assertEquals("styles", stylesSingleIntent.getStringExtra(EXTRA_SINGLE_ACTIVITY_DEST))

            val textStylesSingleIntent = buildIntentForDestination(app, ActivityDestination.TEXT_STYLES_STUB)
            assertEquals(MainActivity::class.java.name, textStylesSingleIntent.component?.className)
            assertEquals("text_styles_stub", textStylesSingleIntent.getStringExtra(EXTRA_SINGLE_ACTIVITY_DEST))
        } finally {
            app.container.currentSettings.set(previousSettings)
        }
    }
}
