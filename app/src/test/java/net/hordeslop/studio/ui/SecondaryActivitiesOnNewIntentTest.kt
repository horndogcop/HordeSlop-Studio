package net.hordeslop.studio.ui

import android.content.Intent
import android.net.Uri
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.domain.GenerationUrlParser
import net.hordeslop.studio.ui.activities.AlchemistActivity
import net.hordeslop.studio.ui.activities.BaseHordeActivity
import net.hordeslop.studio.ui.activities.GalleryActivity
import net.hordeslop.studio.ui.activities.ImageGenActivity
import net.hordeslop.studio.ui.activities.ModelsActivity
import net.hordeslop.studio.ui.activities.SettingsActivity
import net.hordeslop.studio.ui.activities.StylesActivity
import net.hordeslop.studio.ui.activities.TextGenActivity
import net.hordeslop.studio.ui.activities.TextStylesActivity
import net.hordeslop.studio.ui.activities.UserActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Ignore
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SecondaryActivitiesOnNewIntentTest {

    @Ignore("Temporarily disabled, test is broken")
    @Test
    fun galleryActivityHandlesSetWallpaperOnNewIntent() {
        val app = ApplicationProvider.getApplicationContext<HordecraftApp>()
        val previousSettings = app.container.currentSettings.get()
        app.container.currentSettings.set(previousSettings.copy(useSeparateActivities = true))
        app.container.sharedStudioState.value = net.hordeslop.studio.ui.StudioUiState(prompt = "sentinel-wallpaper-test")
        val controller = Robolectric.buildActivity(GalleryActivity::class.java, Intent(Intent.ACTION_VIEW))
        try {
            val activity = controller.create().get()
            val wallpaperIntent = Intent(Intent.ACTION_SET_WALLPAPER)
            controller.newIntent(wallpaperIntent)

            assertSame(wallpaperIntent, activity.intent)
            assertEquals(
                "Open an image \u2192 More \u2192 Set as wallpaper",
                app.container.sharedStudioState.value.toastMessage,
            )
            shadowOf(Looper.getMainLooper()).idle()
        } finally {
            controller.destroy()
            shadowOf(Looper.getMainLooper()).idle()
            app.container.sharedStudioState.value = net.hordeslop.studio.ui.StudioUiState()
            app.container.currentSettings.set(previousSettings)
        }
    }

    @Test
    fun secondaryActivitiesHandleDeepLinkOnNewIntent() {
        val app = ApplicationProvider.getApplicationContext<HordecraftApp>()
        runBlocking {
            app.container.awaitInitialSettingsLoaded()
        }
        val previousSettings = app.container.currentSettings.get()
        runBlocking {
            app.container.mutateSettingsAndPersistAndAwait(
                transform = { it.copy(useSeparateActivities = true) },
                persist = { app.container.settingsStore.setUseSeparateActivities(true) },
            )
        }
        val deepLinkUri = Uri.parse(
            "https://aihorde.net/studio?r=PZBPb8IwDMW_SmQumxRNULHR9bZpR24choRQFFqvzZp_c1IQQv3uc2HsZsvPv_fsCxyhWkgg_BkwZaguECm4yBWkwVuTxSFk7U2trWgJ0XdhSChOJneitTol0QSHYjabiYMdiM5SnHRGcpp6kOBCgzZBtYM3e8AmvGte3q7Fw-Zju36EvYSoSbs0GSftokVSXjtk-1410cWoCsec-qtViTPw4OXpWULKGHmpKLlEbFheLlfF64KlJ9Pkjo-aF0sJHZq2y_eutiaq1Jt4vbnXRJohmQaUYMO12V3gz3-xLG9Ak9QRKZng79rrVVDNn8obcypXLPTfWGeVybQtEiO0P8O4H8cp73nKDp_Tb-rAZgwOjCXTYNpM03X4TzP-Ag",
        )
        val parsedLink = GenerationUrlParser.parse(deepLinkUri)
        assertTrue("Deep-link URI must contain metadata", parsedLink.hasMetadata)
        assertEquals("sunlit botanical greenhouse with glass dome", parsedLink.metadata.prompt)

        val sentinelPrompt = "deterministic-sentinel-prompt"
        val expectedPrompt = "sunlit botanical greenhouse with glass dome"
        val secondaryActivities: List<Class<out BaseHordeActivity>> = listOf(
            GalleryActivity::class.java,
            UserActivity::class.java,
            SettingsActivity::class.java,
            ModelsActivity::class.java,
            StylesActivity::class.java,
            TextStylesActivity::class.java,
            TextGenActivity::class.java,
            AlchemistActivity::class.java,
        )

        try {
            secondaryActivities.forEach { activityClass ->
                app.container.sharedStudioState.value = net.hordeslop.studio.ui.StudioUiState(prompt = sentinelPrompt)
                val controller = Robolectric.buildActivity(activityClass, Intent(Intent.ACTION_VIEW))
                try {
                    val activity = controller.create().get()
                    val newIntent = Intent(Intent.ACTION_VIEW, deepLinkUri)
                    controller.newIntent(newIntent)

                    assertSame(newIntent, activity.intent)
                    assertEquals(
                        expectedPrompt,
                        app.container.sharedStudioState.value.prompt,
                    )
                    assertEquals(
                        ImageGenActivity::class.java.name,
                        shadowOf(activity).nextStartedActivity?.component?.className,
                    )
                    shadowOf(Looper.getMainLooper()).idle()
                } finally {
                    controller.destroy()
                    shadowOf(Looper.getMainLooper()).idle()
                }
            }
        } finally {
            app.container.sharedStudioState.value = net.hordeslop.studio.ui.StudioUiState()
            runBlocking {
                app.container.mutateSettingsAndPersistAndAwait(
                    transform = { previousSettings },
                    persist = {
                        app.container.settingsStore.setUseSeparateActivities(previousSettings.useSeparateActivities)
                    },
                )
            }
        }
    }
}
