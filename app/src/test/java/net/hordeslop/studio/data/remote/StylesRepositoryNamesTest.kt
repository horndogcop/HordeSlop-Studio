package net.hordeslop.studio.data.remote

import net.hordeslop.studio.domain.HordeConstants
import net.hordeslop.studio.domain.HordeStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StylesRepositoryNamesTest {
    private val official = HordeConstants.DEFAULT_STYLES_REPO_URL
    private val firstFork = "https://raw.githubusercontent.com/horndogcop/AI-Horde-Styles/other/styles.json"
    private val secondFork = "https://raw.githubusercontent.com/horn/stil/other/styles2.json"

    @Test
    fun `fallback retains only parts differing from the official repository path`() {
        assertEquals("horndogcop/other", StylesRepositoryNames.suggestName(firstFork))
        assertEquals("horn/stil/other/styles2", StylesRepositoryNames.suggestName(secondFork))
    }

    @Test
    fun `official repositories use the requested name`() {
        assertEquals(StylesRepositoryNames.OFFICIAL_REPOSITORY_NAME, StylesRepositoryNames.suggestName(official))
        assertEquals(
            StylesRepositoryNames.OFFICIAL_REPOSITORY_NAME,
            StylesRepositoryNames.suggestName(
                "https://raw.githubusercontent.com/Haidra-Org/AI-Horde-Styles/refs/heads/main/styles.json",
            ),
        )
    }

    @Test
    fun `official path parts are compared case-insensitively`() {
        val url = "https://raw.githubusercontent.com/horndogcop/AI-Horde-Styles/Other/styles.json"
        assertEquals("horndogcop/Other", StylesRepositoryNames.suggestName(url))
    }

    @Test
    fun `aliases are normalized for storage and explicit names win`() {
        val aliases = StylesRepositoryNames.normalizeNames(
            mapOf("https://github.com/horndogcop/AI-Horde-Styles/tree/other" to " My fork "),
        )
        val expectedKey = "https://raw.githubusercontent.com/horndogcop/AI-Horde-Styles/other/styles.json"
        assertEquals(mapOf(expectedKey to "My fork"), aliases)
        assertEquals("My fork", StylesRepositoryNames.resolveName(firstFork, aliases))
    }

    @Test
    fun `missing explicit name falls back instead of returning a generic source label`() {
        assertEquals("horndogcop/other", StylesRepositoryNames.resolveName(firstFork, emptyMap()))
        assertEquals("Official Repo", StylesRepositoryNames.resolveName(official, emptyMap()))
    }

    @Test
    fun `repository labels appear only when needed for differentiation`() {
        val style = HordeStyle(
            id = "fork::Example",
            name = "Example",
            source = "Styles repo",
            repositoryUrl = firstFork,
            inRepo = true,
        )
        val names = mapOf("https://raw.githubusercontent.com/horndogcop/AI-Horde-Styles/other/styles.json" to "Fork A")

        assertNull(StylesRepositoryNames.labelForStyle(style, listOf(firstFork), names))
        assertEquals(
            "Fork A",
            StylesRepositoryNames.labelForStyle(style, listOf(official, firstFork), names),
        )
        assertNull(
            StylesRepositoryNames.labelForStyle(
                style.copy(inRepo = false),
                listOf(official, firstFork),
                names,
            ),
        )
        assertNull(
            StylesRepositoryNames.labelForStyle(
                style.copy(repositoryUrl = null),
                listOf(official, firstFork),
                names,
            ),
        )
    }

    @Test
    fun `equivalent URL spellings count as one repository`() {
        val style = HordeStyle(
            id = "Example",
            name = "Example",
            source = "Styles repo",
            repositoryUrl = firstFork,
            inRepo = true,
        )
        val equivalents = listOf(firstFork, "https://github.com/horndogcop/AI-Horde-Styles/tree/other")
        assertEquals(1, StylesRepositoryNames.countRepositories(equivalents))
        assertNull(StylesRepositoryNames.labelForStyle(style, equivalents, emptyMap()))
    }

    @Test
    fun `alias lookup and pruning are case-insensitive and strip query or fragment`() {
        val mixedCase = "https://raw.githubusercontent.com/HorndogCop/AI-Horde-Styles/Other/styles.json"
        val aliases = mapOf(
            mixedCase to "Case Fork",
            "https://example.com/stale/styles.json" to "Stale",
        )
        assertEquals("Case Fork", StylesRepositoryNames.resolveName(mixedCase.lowercase(), aliases))
        assertEquals(
            mapOf(mixedCase to "Case Fork"),
            StylesRepositoryNames.pruneNames(aliases, listOf(mixedCase.lowercase())),
        )
        assertEquals(
            "horn/stil/other/styles2",
            StylesRepositoryNames.suggestName("$secondFork?v=1.2#section"),
        )
    }
}
