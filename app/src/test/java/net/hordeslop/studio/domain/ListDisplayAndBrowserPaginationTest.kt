package net.hordeslop.studio.domain

import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.data.local.AppSettingsBackupDto
import net.hordeslop.studio.data.local.DatabaseBackupCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ListDisplayAndBrowserPaginationTest {

    @Test
    fun listDisplayModeParsesKnownAndUnknownKeys() {
        assertEquals(ListDisplayMode.SCROLL, ListDisplayMode.fromKey(null))
        assertEquals(ListDisplayMode.SCROLL, ListDisplayMode.fromKey(""))
        assertEquals(ListDisplayMode.SCROLL, ListDisplayMode.fromKey("scroll"))
        assertEquals(ListDisplayMode.PAGED, ListDisplayMode.fromKey("paged"))
        assertEquals(ListDisplayMode.SCROLL, ListDisplayMode.fromKey("unknown_future_mode"))
        assertFalse(ListDisplayMode.SCROLL.isPaged)
        assertTrue(ListDisplayMode.PAGED.isPaged)
    }

    @Test
    fun browserPaginationEngineHandlesEmptyAndMultiPageBounds() {
        val emptyRange = BrowserPaginationEngine.paginateRange(totalItems = 0, page = 3, pageSize = 20)
        assertEquals(1, emptyRange.pageNumber)
        assertEquals(1, emptyRange.totalPages)
        assertEquals(0, emptyRange.totalItems)
        assertEquals(0, emptyRange.startIndex)
        assertEquals(0, emptyRange.endIndex)
        assertFalse(emptyRange.hasPrevious)
        assertFalse(emptyRange.hasNext)

        val emptyItems = BrowserPaginationEngine.paginate(emptyList<String>(), page = 2, pageSize = 10)
        assertTrue(emptyItems.items.isEmpty())
        assertEquals(1, emptyItems.pageNumber)

        val items = (1..25).map { "item-$it" }
        val page1 = BrowserPaginationEngine.paginate(items, page = 1, pageSize = 20)
        assertEquals(1, page1.pageNumber)
        assertEquals(2, page1.totalPages)
        assertEquals(20, page1.items.size)
        assertEquals("item-1", page1.items.first())
        assertEquals("item-20", page1.items.last())
        assertFalse(page1.hasPrevious)
        assertTrue(page1.hasNext)

        val page2 = BrowserPaginationEngine.paginate(items, page = 99, pageSize = 20)
        assertEquals(2, page2.pageNumber)
        assertEquals(2, page2.totalPages)
        assertEquals(5, page2.items.size)
        assertEquals("item-21", page2.items.first())
        assertEquals("item-25", page2.items.last())
        assertTrue(page2.hasPrevious)
        assertFalse(page2.hasNext)

        val clamped = BrowserPaginationEngine.paginate(items, page = 0, pageSize = 0)
        assertEquals(1, clamped.pageNumber)
        assertEquals(25, clamped.totalPages)
        assertEquals(listOf("item-1"), clamped.items)
    }

    @Test
    fun backupRoundTripsListDisplayModeAndMigratesLegacyFlag() {
        val bundle = DatabaseBackupCodec.buildBundle(
            promptHistory = emptyList(),
            modelDefaults = emptyList(),
            savedImages = emptyList(),
            activeJobs = emptyList(),
            settings = AppSettings(
                listDisplayMode = ListDisplayMode.PAGED,
                galleryPagedMode = true,
                workersPagedMode = true,
            ),
        )
        val encoded = DatabaseBackupCodec.encodeJson(bundle)
        val decoded = DatabaseBackupCodec.decodeJson(encoded)
        val dto = requireNotNull(decoded.appSettings)
        assertEquals(ListDisplayMode.PAGED.storageKey, dto.listDisplayMode)

        val mergedPaged = DatabaseBackupCodec.mergeSettings(dto, AppSettings())
        assertEquals(ListDisplayMode.PAGED, mergedPaged.listDisplayMode)

        // Legacy backup without listDisplayMode falls back to galleryPagedMode
        val legacyDto = AppSettingsBackupDto(
            listDisplayMode = null,
            galleryPagedMode = true,
        )
        val mergedLegacy = DatabaseBackupCodec.mergeSettings(legacyDto, AppSettings())
        assertEquals(ListDisplayMode.PAGED, mergedLegacy.listDisplayMode)

        // Explicit scroll mode takes precedence over stale legacy boolean
        val explicitScrollDto = AppSettingsBackupDto(
            listDisplayMode = ListDisplayMode.SCROLL.storageKey,
            galleryPagedMode = true,
        )
        val mergedExplicitScroll = DatabaseBackupCodec.mergeSettings(explicitScrollDto, AppSettings())
        assertEquals(ListDisplayMode.SCROLL, mergedExplicitScroll.listDisplayMode)
    }
}
