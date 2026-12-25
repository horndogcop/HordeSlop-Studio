package net.hordeslop.studio.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StylesCreatorSearchTest {

    private val apiStyleAlice = HordeStyle(
        id = "f1a2b3c4-5678-90ab-cdef-111111111111",
        name = "Neon Dreams",
        source = "api",
        model = "Juggernaut XL",
        categories = listOf("cyberpunk"),
        creator = "alice#12345",
        inApi = true,
    )

    private val apiStyleBob = HordeStyle(
        id = "a9b8c7d6-0000-0000-0000-222222222222",
        name = "Quiet Forest",
        source = "api",
        model = "DreamShaper",
        categories = listOf("nature"),
        creator = "bob#123456",
        inApi = true,
    )

    private val repoStyleNoCreator = HordeStyle(
        id = "repo-style-id-12345",
        name = "Classic Oil",
        source = "repo",
        model = "SDXL",
        categories = listOf("painting"),
        creator = null,
        inRepo = true,
    )

    private val noneStyle = HordeStyle(
        id = "none",
        name = "No style",
        source = "builtin",
    )

    @Test
    fun matchesStyleIdCaseInsensitively() {
        val filter = StylesPickerFilterState(query = "F1A2B3C4-5678")
        assertTrue(filter.matches(apiStyleAlice))
        assertFalse(filter.matches(apiStyleBob))
        assertFalse(filter.matches(repoStyleNoCreator))
    }

    @Test
    fun matchesBareNumericCreatorIdWithoutPartialFalsePositives() {
        val filter = StylesPickerFilterState(query = "12345", filterApi = true)
        assertTrue(filter.matches(apiStyleAlice))
        assertFalse(filter.matches(apiStyleBob))
        assertFalse(filter.matches(repoStyleNoCreator))
    }

    @Test
    fun matchesHashPrefixedCreatorIdExactly() {
        val filter = StylesPickerFilterState(query = "#12345")
        assertTrue(filter.matches(apiStyleAlice))
        assertFalse(filter.matches(apiStyleBob))
        assertFalse(filter.matches(repoStyleNoCreator))
        assertFalse(filter.matches(noneStyle))
    }

    @Test
    fun matchesCreatorUsernameAndFullHandle() {
        val usernameFilter = StylesPickerFilterState(query = "ALICE")
        assertTrue(usernameFilter.matches(apiStyleAlice))
        assertFalse(usernameFilter.matches(apiStyleBob))

        val fullHandleFilter = StylesPickerFilterState(query = "alice#12345")
        assertTrue(fullHandleFilter.matches(apiStyleAlice))
        assertFalse(fullHandleFilter.matches(apiStyleBob))
    }

    @Test
    fun filterStylesHandlesTrimmedQueriesAndNullCreators() {
        val filtered = StylesPickerFilterState(query = "  #12345  ", filterApi = true)
            .filterStyles(listOf(noneStyle, apiStyleAlice, apiStyleBob, repoStyleNoCreator))
        assertEquals(listOf(apiStyleAlice), filtered)
    }
}
