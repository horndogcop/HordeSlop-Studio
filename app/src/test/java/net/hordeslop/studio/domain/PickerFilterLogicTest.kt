package net.hordeslop.studio.domain

import net.hordeslop.studio.data.local.AppSettings
import net.hordeslop.studio.data.local.AppSettingsBackupDto
import net.hordeslop.studio.data.local.DatabaseBackupCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PickerFilterLogicTest {

    private val rawPrompt = HordeStyle(id = "none", name = "Raw Prompt", source = "None")
    private val apiStyle = HordeStyle(
        id = "api_1",
        name = "Cinematic Photo",
        source = "Styles API",
        model = "Juggernaut XL",
        categories = listOf("photography", "realism"),
        inApi = true,
        inRepo = false,
    )
    private val repoStyle = HordeStyle(
        id = "repo_1",
        name = "Watercolor Wash",
        source = "Styles repo",
        model = "DreamShaper",
        categories = listOf("painting"),
        inApi = false,
        inRepo = true,
    )
    private val bothStyle = HordeStyle(
        id = "both_1",
        name = "Anime Glow",
        source = "Styles API",
        model = "Illustrious-XL",
        categories = listOf("anime"),
        inApi = true,
        inRepo = true,
    )
    private val pseudoStyle = PseudoModels.toStyle(PseudoModel.SDXL_ANIME)
    private val allStyles = listOf(rawPrompt, apiStyle, repoStyle, bothStyle, pseudoStyle)

    @Test
    fun defaultStylesFilterStateHasNoFiltersActiveAndMatchesAllChecked() {
        val defaultState = StylesPickerFilterState()
        assertFalse(defaultState.showApiStyles)
        assertFalse(defaultState.showRepoStyles)
        assertFalse(defaultState.showPseudoStyles)
        assertEquals(StylesPickerFilterState.ALL_CATEGORY, defaultState.selectedCategory)
        assertEquals("", defaultState.query)
        assertFalse(defaultState.hasActiveFilters)

        val defaultResults = StylePickerFilter.filter(allStyles, defaultState)
        val allCheckedState = StylesPickerFilterState(
            showApiStyles = true,
            showRepoStyles = true,
            showPseudoStyles = true,
        )
        val allCheckedResults = StylePickerFilter.filter(allStyles, allCheckedState)

        assertEquals(allStyles.map { it.id }, defaultResults.map { it.id })
        assertEquals(allCheckedResults.map { it.id }, defaultResults.map { it.id })
    }

    @Test
    fun checkingSingleSourceFilterImmediatelyFiltersDownToThatSource() {
        val apiOnly = StylePickerFilter.filter(allStyles, StylesPickerFilterState(showApiStyles = true))
        assertEquals(listOf("none", "api_1", "both_1"), apiOnly.map { it.id })

        val repoOnly = StylePickerFilter.filter(allStyles, StylesPickerFilterState(showRepoStyles = true))
        assertEquals(listOf("none", "repo_1", "both_1"), repoOnly.map { it.id })

        val pseudoOnly = StylePickerFilter.filter(allStyles, StylesPickerFilterState(showPseudoStyles = true))
        assertEquals(listOf("none", PseudoModel.SDXL_ANIME.styleId), pseudoOnly.map { it.id })
    }

    @Test
    fun categoryAndQueryCombineWithSourceFiltersAndResetRestoresDefaults() {
        val active = StylesPickerFilterState(
            query = "glow",
            showApiStyles = true,
            selectedCategory = "anime",
        )
        assertTrue(active.hasActiveFilters)
        assertEquals(listOf("both_1"), StylePickerFilter.filter(allStyles, active).map { it.id })

        val reset = active.reset()
        assertFalse(reset.hasActiveFilters)
        assertEquals(allStyles.map { it.id }, StylePickerFilter.filter(allStyles, reset).map { it.id })
    }

    @Test
    fun modelPickerFilterFiltersPseudoAndRegularModelsAndResets() {
        val models = HordeConstants.FALLBACK_SEED_MODELS
        val defaultState = ModelsPickerFilterState()
        assertFalse(defaultState.hasActiveFilters)
        assertEquals(PseudoModel.entries.size, ModelPickerFilter.filterPseudoModels(defaultState).size)
        assertEquals(models.size, ModelPickerFilter.filterModels(models, defaultState).size)

        val animeFilter = ModelsPickerFilterState(query = "anime")
        assertTrue(animeFilter.hasActiveFilters)
        val matchedPseudos = ModelPickerFilter.filterPseudoModels(animeFilter)
        assertTrue(matchedPseudos.all { it.displayName.contains("Anime", ignoreCase = true) || it.subtitle.contains("anime", ignoreCase = true) })
        assertEquals(emptyList<HordeModel>(), ModelPickerFilter.filterModels(models, animeFilter))

        val juggFilter = ModelsPickerFilterState(query = "Juggernaut")
        assertEquals(listOf("Juggernaut XL"), ModelPickerFilter.filterModels(models, juggFilter).map { it.name })
        assertEquals(emptyList<PseudoModel>(), ModelPickerFilter.filterPseudoModels(juggFilter))

        assertFalse(juggFilter.reset().hasActiveFilters)
    }

    @Test
    fun backupRoundTripsTwoColumnSettingsWithFalseDefaultForOlderBackups() {
        val bundle = DatabaseBackupCodec.buildBundle(
            promptHistory = emptyList(),
            modelDefaults = emptyList(),
            savedImages = emptyList(),
            activeJobs = emptyList(),
            settings = AppSettings(
                stylesPickerTwoColumns = true,
                modelsPickerTwoColumns = true,
            ),
        )
        val encoded = DatabaseBackupCodec.encodeJson(bundle)
        val decoded = DatabaseBackupCodec.decodeJson(encoded)
        val dto = requireNotNull(decoded.appSettings)
        assertTrue(dto.stylesPickerTwoColumns)
        assertTrue(dto.modelsPickerTwoColumns)

        val legacyMerged = DatabaseBackupCodec.mergeSettings(
            AppSettingsBackupDto(),
            AppSettings(stylesPickerTwoColumns = true, modelsPickerTwoColumns = true),
        )
        assertFalse(legacyMerged.stylesPickerTwoColumns)
        assertFalse(legacyMerged.modelsPickerTwoColumns)
    }
}
