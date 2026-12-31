package net.hordeslop.studio.ui

import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import net.hordeslop.studio.HordecraftApp
import net.hordeslop.studio.data.remote.CivitaiModelDto
import net.hordeslop.studio.data.remote.CivitaiModelFileDto
import net.hordeslop.studio.data.remote.CivitaiModelVersionDto
import net.hordeslop.studio.data.remote.CivitaiSearchMetadataDto
import net.hordeslop.studio.data.remote.CivitaiSearchResponseDto
import net.hordeslop.studio.domain.CivitaiSearchPageCursor
import net.hordeslop.studio.domain.CivitaiSearchPaginationHelper
import net.hordeslop.studio.domain.TriStateNsfwFilter
import net.hordeslop.studio.testing.FakeCivitaiApiService
import net.hordeslop.studio.testing.TestRepositoryHarness
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CivitaiSearchPaginationTest {

    private data class RecordedCall(
        val query: String?,
        val types: List<String>,
        val cursor: String?,
        val page: Int?,
        val nsfw: Boolean,
    )

    private class PagedCivitaiApi : FakeCivitaiApiService() {
        val calls = mutableListOf<RecordedCall>()
        var failCursor: String? = null

        private fun modelDto(id: Long, name: String, type: String, nsfw: Boolean = false): CivitaiModelDto =
            CivitaiModelDto(
                id = id,
                name = name,
                type = type,
                nsfw = nsfw,
                modelVersions = listOf(
                    CivitaiModelVersionDto(
                        id = id * 10L,
                        modelId = id,
                        name = "v1",
                        baseModel = "SDXL 1.0",
                        files = listOf(CivitaiModelFileDto(sizeKB = 50_000.0, primary = true)),
                    ),
                ),
            )

        override suspend fun searchModels(
            authHeader: String?,
            query: String?,
            types: List<String>,
            baseModels: List<String>?,
            limit: Int,
            sort: String,
            nsfw: Boolean,
            cursor: String?,
            page: Int?,
        ): CivitaiSearchResponseDto {
            calls += RecordedCall(query = query, types = types, cursor = cursor, page = page, nsfw = nsfw)
            if (cursor != null && cursor == failCursor) {
                throw IllegalStateException("Temporary Civitai timeout")
            }
            if ("TextualInversion" in types) {
                return when (page ?: 1) {
                    1 -> CivitaiSearchResponseDto(
                        items = listOf(
                            modelDto(501L, "NegHands", "TextualInversion"),
                            modelDto(502L, "CrispDetail", "TextualInversion"),
                        ),
                        metadata = CivitaiSearchMetadataDto(
                            currentPage = 1,
                            totalPages = 2,
                            nextPage = "https://civitai.com/api/v1/models?page=2&types=TextualInversion",
                        ),
                    )
                    2 -> CivitaiSearchResponseDto(
                        items = listOf(
                            modelDto(502L, "CrispDetail", "TextualInversion"),
                            modelDto(503L, "CleanSkin", "TextualInversion"),
                        ),
                        metadata = CivitaiSearchMetadataDto(
                            currentPage = 2,
                            totalPages = 2,
                        ),
                    )
                    else -> CivitaiSearchResponseDto()
                }
            }
            if (query == "reset") {
                return CivitaiSearchResponseDto(
                    items = listOf(modelDto(901L, "FreshQueryLora", "LoCon")),
                    metadata = CivitaiSearchMetadataDto(),
                )
            }
            return when (cursor) {
                null -> CivitaiSearchResponseDto(
                    items = listOf(
                        modelDto(101L, "AlphaLora", "LORA"),
                        modelDto(102L, "BetaLocon", "LoCon"),
                    ),
                    metadata = CivitaiSearchMetadataDto(nextCursor = "cursor-2"),
                )
                "cursor-2" -> CivitaiSearchResponseDto(
                    items = listOf(
                        modelDto(102L, "BetaLocon", "LoCon"), // overlapping duplicate from Civitai boundary
                        modelDto(103L, "GammaDora", "DoRA", nsfw = true),
                        modelDto(104L, "DeltaLora", "LORA"),
                    ),
                    metadata = CivitaiSearchMetadataDto(nextCursor = null),
                )
                else -> CivitaiSearchResponseDto()
            }
        }
    }

    private lateinit var app: HordecraftApp
    private lateinit var harness: TestRepositoryHarness
    private lateinit var api: PagedCivitaiApi

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.container.catalogsLoadedOnce = true
        app.container.sharedStudioState.value = StudioUiState()
        api = PagedCivitaiApi()
        harness = TestRepositoryHarness(app = app, civitaiApi = api)
    }

    @After
    fun tearDown() {
        app.container.sharedStudioState.value = StudioUiState()
        harness.close()
    }

    private suspend fun awaitCondition(timeoutMs: Long = 3_000L, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            if (predicate()) return
            delay(15L)
        }
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue("Condition was not met within ${timeoutMs}ms", predicate())
    }

    @Test
    fun paginationHelperResolvesCursorNextPageUrlAndNumericFallback() {
        assertEquals(
            CivitaiSearchPageCursor(cursor = "abc-2"),
            CivitaiSearchPaginationHelper.resolveNextCursor(
                nextCursor = "abc-2",
                nextPageUrl = "https://civitai.com/api/v1/models?page=2",
                currentPage = 1,
                totalPages = 3,
            ),
        )
        assertNull(
            CivitaiSearchPaginationHelper.resolveNextCursor(
                nextCursor = "abc-2",
                nextPageUrl = null,
                currentPage = null,
                totalPages = null,
                currentToken = CivitaiSearchPageCursor(cursor = "abc-2"),
            ),
        )
        assertEquals(
            CivitaiSearchPageCursor(cursor = "cur:3"),
            CivitaiSearchPaginationHelper.resolveNextCursor(
                nextCursor = null,
                nextPageUrl = "https://civitai.com/api/v1/models?cursor=cur%3A3&limit=20",
                currentPage = null,
                totalPages = null,
            ),
        )
        assertEquals(
            CivitaiSearchPageCursor(page = 2),
            CivitaiSearchPaginationHelper.resolveNextCursor(
                nextCursor = null,
                nextPageUrl = "https://civitai.com/api/v1/models?query=cat&page=2",
                currentPage = 1,
                totalPages = 4,
            ),
        )
        assertEquals(
            CivitaiSearchPageCursor(page = 3),
            CivitaiSearchPaginationHelper.resolveNextCursor(
                nextCursor = null,
                nextPageUrl = null,
                currentPage = 2,
                totalPages = 5,
            ),
        )
        assertNull(
            CivitaiSearchPaginationHelper.resolveNextCursor(
                nextCursor = null,
                nextPageUrl = null,
                currentPage = 5,
                totalPages = 5,
            ),
        )
    }

    @Test
    fun repositoryPagedSearchPreservesLoraTypesNsfwFilterAndForwardsTokens() = runBlocking {
        val page1 = harness.repository.searchCivitaiLorasPaged(
            query = "",
            allModels = true,
            selectedGroupIds = emptySet(),
            nsfwFilter = TriStateNsfwFilter.SFW,
        )
        assertEquals(listOf(101L, 102L), page1.items.map { it.modelId })
        assertEquals(CivitaiSearchPageCursor(cursor = "cursor-2"), page1.nextPageToken)
        assertEquals(listOf("LORA", "LoCon", "DoRA"), api.calls.last().types)
        assertFalse(api.calls.last().nsfw)

        val page2 = harness.repository.searchCivitaiLorasPaged(
            query = "",
            allModels = true,
            selectedGroupIds = emptySet(),
            nsfwFilter = TriStateNsfwFilter.SFW,
            pageToken = page1.nextPageToken,
        )
        // Model 103 is NSFW so SFW client filter drops it while retaining 102 & 104
        assertEquals(listOf(102L, 104L), page2.items.map { it.modelId })
        assertEquals("cursor-2", api.calls.last().cursor)
        assertNull(page2.nextPageToken)
    }

    @Test
    fun viewModelLoraAndTiPaginationAppendsDeduplicatesRetriesAndResetsCleanly() = runBlocking {
        val vm = MainViewModel(app, harness.repository)
        shadowOf(Looper.getMainLooper()).idle()

        // 1. First LoRA search loads page 1 with nextCursor
        vm.searchCivitaiLoras("", allModels = true, groupIds = emptySet(), nsfwFilter = TriStateNsfwFilter.BOTH)
        awaitCondition { !vm.studio.value.civitaiLoading && vm.studio.value.civitaiResultsLoras.size == 2 }
        assertEquals(listOf(101L, 102L), vm.studio.value.civitaiResultsLoras.map { it.modelId })
        assertNotNull(vm.studio.value.civitaiLoraNextToken)

        // 2. Transient page-2 failure surfaces error while preserving retry token and page-1 results
        api.failCursor = "cursor-2"
        vm.loadMoreCivitaiLoras()
        awaitCondition { !vm.studio.value.civitaiLoraLoadingMore && vm.studio.value.civitaiLoraError != null }
        assertEquals(listOf(101L, 102L), vm.studio.value.civitaiResultsLoras.map { it.modelId })
        assertNotNull(vm.studio.value.civitaiLoraNextToken)

        // 3. Retry loadMore appends page 2 and deduplicates model 102
        api.failCursor = null
        vm.loadMoreCivitaiLoras()
        awaitCondition { !vm.studio.value.civitaiLoraLoadingMore && vm.studio.value.civitaiResultsLoras.size == 4 }
        assertEquals(listOf(101L, 102L, 103L, 104L), vm.studio.value.civitaiResultsLoras.map { it.modelId })
        assertNull(vm.studio.value.civitaiLoraError)
        assertNull(vm.studio.value.civitaiLoraNextToken)

        // 4. Changing query resets pagination & replaces results cleanly
        vm.searchCivitaiLoras("reset", allModels = true, groupIds = emptySet(), nsfwFilter = TriStateNsfwFilter.BOTH)
        awaitCondition { !vm.studio.value.civitaiLoading && vm.studio.value.civitaiResultsLoras.map { it.modelId } == listOf(901L) }
        assertNull(vm.studio.value.civitaiLoraNextToken)

        // 5. Embedding search paginates via nextPage=2 and deduplicates cleanly
        vm.searchCivitaiTis("hands", allModels = true, groupIds = emptySet(), nsfwFilter = TriStateNsfwFilter.BOTH)
        awaitCondition { !vm.studio.value.civitaiLoading && vm.studio.value.civitaiResultsTis.size == 2 }
        assertEquals(CivitaiSearchPageCursor(page = 2), vm.studio.value.civitaiTiNextToken)

        vm.loadMoreCivitaiTis()
        awaitCondition { !vm.studio.value.civitaiTiLoadingMore && vm.studio.value.civitaiResultsTis.size == 3 }
        assertEquals(listOf(501L, 502L, 503L), vm.studio.value.civitaiResultsTis.map { it.modelId })
        assertNull(vm.studio.value.civitaiTiNextToken)
    }
}
