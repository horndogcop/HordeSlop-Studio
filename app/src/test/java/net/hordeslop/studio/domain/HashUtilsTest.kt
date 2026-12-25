package net.hordeslop.studio.domain

import net.hordeslop.studio.data.local.StyleCacheManager
import net.hordeslop.studio.data.remote.ModelReferenceRepository
import org.junit.Assert.assertEquals
import org.junit.Test

class HashUtilsTest {

    @Test
    fun sha256HexMatchesStandardVectorsAndAllCallersMatch() {
        assertEquals(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            sha256Hex(""),
        )
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            sha256Hex("abc"),
        )
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            SharedKeyPolicy.sha256Fingerprint("  abc  "),
        )
        val url = "https://example.com/styles.json"
        val expected = sha256Hex(ModelReferenceRepository.normalizeStylesRepoUrl(url))
        assertEquals("repo_$expected.json", StyleCacheManager.repoCacheKey(url))
        assertEquals(
            "repo_${sha256Hex(url).take(8)}::",
            ModelReferenceRepository.secondaryRepoStyleIdPrefix(url),
        )
    }
}
