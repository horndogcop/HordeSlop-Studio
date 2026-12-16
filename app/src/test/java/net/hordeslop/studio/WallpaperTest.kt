package net.hordeslop.studio

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import android.net.Uri
import java.io.File
import kotlinx.coroutines.runBlocking
import net.hordeslop.studio.data.local.WebpStorageManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadow.api.Shadow

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], shadows = [WallpaperTest.CompatShadowWallpaperManager::class])
class WallpaperTest {
    /**
     * Robolectric 4.18.1's built-in ShadowWallpaperManager declares methods referencing
     * android.app.wallpaper.WallpaperDescription (API 36), which triggers a
     * NoClassDefFoundError during reflection when running under SDK 35 on JDK 17.
     */
    @Implements(WallpaperManager::class)
    class CompatShadowWallpaperManager {
        private var homeScreenBitmap: Bitmap? = null
        private var lockScreenBitmap: Bitmap? = null
        private var nextId = 1

        @Implementation
        protected fun setBitmap(
            fullImage: Bitmap?,
            visibleCropHint: Rect?,
            allowBackup: Boolean,
            which: Int,
        ): Int {
            if (fullImage == null || (which and (WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK)) == 0) {
                return 0
            }
            val id = nextId++
            if ((which and WallpaperManager.FLAG_SYSTEM) != 0) {
                homeScreenBitmap = fullImage
            }
            if ((which and WallpaperManager.FLAG_LOCK) != 0) {
                lockScreenBitmap = fullImage
            }
            return id
        }

        fun getBitmap(which: Int): Bitmap? = when (which) {
            WallpaperManager.FLAG_LOCK -> lockScreenBitmap
            else -> homeScreenBitmap
        }
    }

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

        val shadow: CompatShadowWallpaperManager = Shadow.extract(manager)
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

        val shadow: CompatShadowWallpaperManager = Shadow.extract(manager)
        assertEquals(1, id)
        assertSame(bitmap, shadow.getBitmap(WallpaperManager.FLAG_LOCK))
    }

    @Test
    fun webpStorageManagerSetsWallpaperFromFileUri() = runBlocking {
        val context: Context = RuntimeEnvironment.getApplication()
        val manager = WallpaperManager.getInstance(context)
        val storageManager = WebpStorageManager(context)
        val tempFile = File(context.cacheDir, "wallpaper_test.png")
        val sourceBitmap = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
        tempFile.outputStream().use { out ->
            assertTrue(sourceBitmap.compress(Bitmap.CompressFormat.PNG, 100, out))
        }
        sourceBitmap.recycle()

        try {
            val ok = storageManager.setAsWallpaper(
                uriString = Uri.fromFile(tempFile).toString(),
                whichFlags = WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK,
            )
            assertTrue(ok)
            val shadow: CompatShadowWallpaperManager = Shadow.extract(manager)
            assertNotNull(shadow.getBitmap(WallpaperManager.FLAG_SYSTEM))
            assertNotNull(shadow.getBitmap(WallpaperManager.FLAG_LOCK))
        } finally {
            tempFile.delete()
        }
    }
}
