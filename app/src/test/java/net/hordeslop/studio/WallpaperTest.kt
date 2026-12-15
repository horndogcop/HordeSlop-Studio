package net.hordeslop.studio

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowWallpaperManager

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WallpaperTest {
    @Test
    fun setsSystemWallpaper() {
        val context: Context = RuntimeEnvironment.getApplication()
        val manager = WallpaperManager.getInstance(context)
        val bitmap = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)

        val id = manager.setBitmap(
            bitmap,
            null,
            true,
            WallpaperManager.FLAG_SYSTEM,
        )

        val shadow: ShadowWallpaperManager = Shadows.shadowOf(manager)
        assertEquals(1, id)
        assertSame(bitmap, shadow.getBitmap(WallpaperManager.FLAG_SYSTEM))
    }

    @Test
    fun setsLockWallpaper() {
        val context: Context = RuntimeEnvironment.getApplication()
        val manager = WallpaperManager.getInstance(context)
        val bitmap = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)

        val id = manager.setBitmap(
            bitmap,
            null,
            true,
            WallpaperManager.FLAG_LOCK,
        )

        val shadow: ShadowWallpaperManager = Shadows.shadowOf(manager)
        assertEquals(1, id)
        assertSame(bitmap, shadow.getBitmap(WallpaperManager.FLAG_LOCK))
    }
}
