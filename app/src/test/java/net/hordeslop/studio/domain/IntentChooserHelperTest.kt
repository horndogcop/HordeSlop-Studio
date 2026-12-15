package net.hordeslop.studio.domain

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import androidx.core.content.IntentCompat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class IntentChooserHelperTest {
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
    }

    private fun webViewIntent(): Intent =
        Intent(Intent.ACTION_VIEW, Uri.parse("https://aihorde.net/workers")).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
        }

    private fun registerBrowsableActivity(component: ComponentName) {
        val shadowPm = shadowOf(context.packageManager)
        shadowPm.addActivityIfNotPresent(component)
        shadowPm.addIntentFilterForActivity(
            component,
            IntentFilter(Intent.ACTION_VIEW).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
                addCategory(Intent.CATEGORY_BROWSABLE)
                addDataScheme("https")
                addDataScheme("http")
            },
        )
    }

    @Test
    fun buildExternalChooserReturnsNullWhenNoExternalHandlersExist() {
        assertNull(
            IntentChooserHelper.buildExternalChooser(
                context = context,
                targetIntent = webViewIntent(),
                title = "Open with",
            ),
        )

        val ownComponent = ComponentName(context.packageName, "${context.packageName}.OwnBrowser")
        registerBrowsableActivity(ownComponent)

        assertNull(
            IntentChooserHelper.buildExternalChooser(
                context = context,
                targetIntent = webViewIntent(),
                title = "Open with",
            ),
        )
    }

    @Test
    fun buildExternalChooserExcludesOwnComponentsAndCopiesFlags() {
        val ownComponent = ComponentName(context.packageName, "${context.packageName}.OwnBrowser")
        val externalComponent = ComponentName("org.example.browser", "org.example.browser.MainActivity")
        registerBrowsableActivity(ownComponent)
        registerBrowsableActivity(externalComponent)

        val chooser = IntentChooserHelper.buildExternalChooser(
            context = context,
            targetIntent = webViewIntent(),
            title = "Open with",
            extraChooserFlags = Intent.FLAG_ACTIVITY_NEW_TASK,
        )

        assertNotNull(chooser)
        assertEquals(Intent.ACTION_CHOOSER, chooser!!.action)
        assertTrue((chooser.flags and Intent.FLAG_ACTIVITY_NEW_TASK) != 0)
        assertEquals("Open with", chooser.getCharSequenceExtra(Intent.EXTRA_TITLE))

        val excluded = IntentCompat.getParcelableArrayExtra(
            chooser,
            Intent.EXTRA_EXCLUDE_COMPONENTS,
            ComponentName::class.java,
        )?.filterIsInstance<ComponentName>().orEmpty()
        assertTrue(excluded.contains(ownComponent))
        assertTrue(excluded.all { it.packageName == context.packageName })
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.S])
    fun buildExternalChooserWorksOnPreTiramisuApiLevel() {
        val ownComponent = ComponentName(context.packageName, "${context.packageName}.LegacyOwnHandler")
        val externalComponent = ComponentName("org.example.viewer", "org.example.viewer.ViewActivity")
        registerBrowsableActivity(ownComponent)
        registerBrowsableActivity(externalComponent)

        val chooser = IntentChooserHelper.buildExternalChooser(
            context = context,
            targetIntent = webViewIntent(),
            title = "Open in...",
            extraChooserFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION,
        )

        assertNotNull(chooser)
        assertTrue((chooser!!.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)
        val excluded = IntentCompat.getParcelableArrayExtra(
            chooser,
            Intent.EXTRA_EXCLUDE_COMPONENTS,
            ComponentName::class.java,
        )?.filterIsInstance<ComponentName>().orEmpty()
        assertTrue(excluded.contains(ownComponent))
    }

    @Test
    fun launchExternalChooserReturnsFalseWithoutExternalAppsAndStartsChooserWhenPresent() {
        assertFalse(
            IntentChooserHelper.launchExternalChooser(
                context = context,
                targetIntent = webViewIntent(),
                title = "Open with",
            ),
        )

        val externalComponent = ComponentName("org.example.browser", "org.example.browser.MainActivity")
        registerBrowsableActivity(externalComponent)

        assertTrue(
            IntentChooserHelper.launchExternalChooser(
                context = context,
                targetIntent = webViewIntent(),
                title = "Open with",
            ),
        )
        val started = shadowOf(RuntimeEnvironment.getApplication()).nextStartedActivity
        assertNotNull(started)
        assertEquals(Intent.ACTION_CHOOSER, started.action)
    }
}
