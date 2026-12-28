package net.hordeslop.studio.domain

import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.data.local.DatabaseBackupCodec
import net.hordeslop.studio.data.local.toBackupDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationConfigPolicyTest {

    @Test
    fun navLayoutModeLabelsRenamedAndStorageKeysPreserved() {
        assertEquals("Bottom", NavLayoutMode.BOTTOM.label)
        assertEquals("bottom", NavLayoutMode.BOTTOM.storageKey)
        assertEquals("Drawer", NavLayoutMode.MENU.label)
        assertEquals("menu", NavLayoutMode.MENU.storageKey)
        assertEquals("Adaptive", NavLayoutMode.ADAPTIVE.label)
        assertEquals("adaptive", NavLayoutMode.ADAPTIVE.storageKey)
    }

    @Test
    fun navItemStyleFromKeyAndLabels() {
        assertEquals(NavItemStyle.IMAGES_AND_TEXT, NavItemStyle.fromKey(null))
        assertEquals(NavItemStyle.IMAGES_AND_TEXT, NavItemStyle.fromKey("unknown"))
        assertEquals(NavItemStyle.IMAGES_ONLY, NavItemStyle.fromKey("images_only"))
        assertEquals(NavItemStyle.TEXT_ONLY, NavItemStyle.fromKey("text_only"))
        assertEquals("Images & Text", NavItemStyle.IMAGES_AND_TEXT.label)
        assertEquals("Images Only", NavItemStyle.IMAGES_ONLY.label)
        assertEquals("Text Only", NavItemStyle.TEXT_ONLY.label)
    }

    @Test
    fun normalizeEnforcesCanonicalOrderDefaultsAndAnchorRule() {
        assertEquals(
            NavigationBarPolicy.DEFAULT_DESTINATIONS,
            NavigationBarPolicy.normalizeDestinations(null),
        )
        assertEquals(
            NavigationBarPolicy.DEFAULT_DESTINATIONS,
            NavigationBarPolicy.normalizeDestinations(emptyList()),
        )
        // Out of order + optional destination
        assertEquals(
            listOf(ActivityDestination.MAIN, ActivityDestination.MODELS, ActivityDestination.WORKERS),
            NavigationBarPolicy.normalizeDestinations(
                listOf(ActivityDestination.WORKERS, ActivityDestination.MAIN, ActivityDestination.MODELS),
            ),
        )
        // Missing both Home and Settings restores Settings anchor
        val withoutAnchors = NavigationBarPolicy.normalizeDestinations(
            listOf(ActivityDestination.GALLERY, ActivityDestination.MODELS),
        )
        assertTrue(ActivityDestination.SETTINGS in withoutAnchors)
        assertTrue(ActivityDestination.GALLERY in withoutAnchors)
        assertTrue(ActivityDestination.MODELS in withoutAnchors)
    }

    @Test
    fun togglePreventsRemovingLastRequiredAnchor() {
        val onlyHome = listOf(ActivityDestination.MAIN, ActivityDestination.GALLERY)
        assertFalse(NavigationBarPolicy.canRemove(onlyHome, ActivityDestination.MAIN))
        assertTrue(NavigationBarPolicy.canRemove(onlyHome, ActivityDestination.GALLERY))
        assertEquals(onlyHome, NavigationBarPolicy.toggle(onlyHome, ActivityDestination.MAIN))

        val bothAnchors = listOf(ActivityDestination.MAIN, ActivityDestination.SETTINGS)
        assertTrue(NavigationBarPolicy.canRemove(bothAnchors, ActivityDestination.MAIN))
        val afterRemovingHome = NavigationBarPolicy.toggle(bothAnchors, ActivityDestination.MAIN)
        assertEquals(listOf(ActivityDestination.SETTINGS), afterRemovingHome)
        assertFalse(NavigationBarPolicy.canRemove(afterRemovingHome, ActivityDestination.SETTINGS))
    }

    @Test
    fun backupRoundTripsNavDestinationsAndItemStyle() {
        val custom = AppSettings(
            navLayout = NavLayoutMode.ADAPTIVE,
            navDestinations = listOf(
                ActivityDestination.IMAGE_GEN,
                ActivityDestination.MODELS,
                ActivityDestination.SETTINGS,
                ActivityDestination.WORKERS,
            ),
            navItemStyle = NavItemStyle.TEXT_ONLY,
        )
        val dto = custom.toBackupDto(includeApiKeys = false)
        val merged = DatabaseBackupCodec.mergeSettings(dto, AppSettings())

        assertEquals(NavLayoutMode.ADAPTIVE, merged.navLayout)
        assertEquals(
            listOf(
                ActivityDestination.IMAGE_GEN,
                ActivityDestination.SETTINGS,
                ActivityDestination.MODELS,
                ActivityDestination.WORKERS,
            ),
            merged.navDestinations,
        )
        assertEquals(NavItemStyle.TEXT_ONLY, merged.navItemStyle)
    }
}
