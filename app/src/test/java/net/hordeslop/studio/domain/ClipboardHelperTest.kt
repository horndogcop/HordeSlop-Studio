package net.hordeslop.studio.domain

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ClipboardHelperTest {
    private lateinit var context: Context
    private lateinit var clipboard: ClipboardManager

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            clipboard.clearPrimaryClip()
        }
    }

    @Test
    fun readPrimaryTextReturnsNullWhenEmptyOrHandlesRawAndTrimmedModes() {
        assertNull(ClipboardHelper.readPrimaryText(context))
        assertNull(ClipboardHelper.readPrimaryText(context, trim = true))

        clipboard.setPrimaryClip(ClipData.newPlainText("blank", "   \n\t  "))
        assertEquals("   \n\t  ", ClipboardHelper.readPrimaryText(context))
        assertNull(ClipboardHelper.readPrimaryText(context, trim = true))

        clipboard.setPrimaryClip(ClipData.newPlainText("url", "  https://aihorde.net/test \n"))
        assertEquals("  https://aihorde.net/test \n", ClipboardHelper.readPrimaryText(context))
        assertEquals("https://aihorde.net/test", ClipboardHelper.readPrimaryText(context, trim = true))
    }
}
