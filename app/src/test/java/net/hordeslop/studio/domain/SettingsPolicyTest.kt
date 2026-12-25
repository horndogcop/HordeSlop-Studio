package net.hordeslop.studio.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsPolicyTest {

    @Test
    fun enumFromStorageKeyAndNameHandleExactCaseInsensitiveAndFallback() {
        assertEquals(NavLayoutMode.MENU, enumFromStorageKey("menu", NavLayoutMode.BOTTOM))
        assertEquals(NavLayoutMode.BOTTOM, enumFromStorageKey("MENU", NavLayoutMode.BOTTOM))
        assertEquals(NavLayoutMode.BOTTOM, enumFromStorageKey(null, NavLayoutMode.BOTTOM))
        assertEquals(NavLayoutMode.BOTTOM, enumFromStorageKey("unknown", NavLayoutMode.BOTTOM))

        assertEquals(
            CivitaiLinkOpenPreference.WEBVIEW,
            CivitaiLinkOpenPreference.fromKey("WEBVIEW"),
        )
        assertEquals(
            CivitaiLinkOpenPreference.ASK,
            CivitaiLinkOpenPreference.fromKey("missing"),
        )

        assertEquals(AssetFavoriteType.TEXTUAL_INVERSION, AssetFavoriteType.fromStorage("textual_inversion"))
        assertEquals(AssetFavoriteType.LORA, AssetFavoriteType.fromStorage("unknown"))
        assertEquals(JobStatus.PROCESSING, JobStatus.fromStorage("PROCESSING"))
        assertEquals(JobStatus.QUEUED, JobStatus.fromStorage("processing"))
    }

    @Test
    fun settingsPolicyClampsBoundsAndNormalizesStylesRepoUrls() {
        assertEquals(1, SettingsPolicy.clampRateLimit(0))
        assertEquals(15, SettingsPolicy.clampRateLimit(15))
        assertEquals(30, SettingsPolicy.clampRateLimit(99))

        assertEquals(1, SettingsPolicy.clampGalleryColumns(-2))
        assertEquals(4, SettingsPolicy.clampGalleryColumns(4))
        assertEquals(6, SettingsPolicy.clampGalleryColumns(10))

        assertEquals(
            listOf("https://a.example", "https://b.example"),
            SettingsPolicy.normalizeStylesRepoUrls(
                listOf("  https://a.example ", "", "   ", "https://a.example", "https://b.example"),
            ),
        )
        assertEquals(
            listOf(HordeConstants.DEFAULT_STYLES_REPO_URL),
            SettingsPolicy.parseStylesRepoUrls(null),
        )
        assertEquals(emptyList<String>(), SettingsPolicy.parseStylesRepoUrls("  \n  "))
        assertEquals(
            listOf("https://a.example", "https://b.example"),
            SettingsPolicy.parseStylesRepoUrls(" https://a.example \n\nhttps://b.example\nhttps://a.example "),
        )
    }
}
