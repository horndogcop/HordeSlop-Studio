package net.hordeslop.studio.testing

import net.hordeslop.studio.data.remote.CivitaiApiService
import net.hordeslop.studio.data.remote.CivitaiImagesResponseDto
import net.hordeslop.studio.data.remote.CivitaiModelDto
import net.hordeslop.studio.data.remote.CivitaiModelVersionDto
import net.hordeslop.studio.data.remote.CivitaiSearchResponseDto

/**
 * Shared no-op/default [CivitaiApiService] test double so repository and metadata tests only
 * override the endpoints they exercise.
 */
open class FakeCivitaiApiService : CivitaiApiService {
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
    ): CivitaiSearchResponseDto = CivitaiSearchResponseDto()

    override suspend fun getModelById(authHeader: String?, id: Long): CivitaiModelDto =
        CivitaiModelDto()

    override suspend fun getModelVersionById(authHeader: String?, id: Long): CivitaiModelVersionDto =
        CivitaiModelVersionDto()

    override suspend fun getImages(
        authHeader: String?,
        imageId: Long?,
        modelVersionId: Long?,
        limit: Int,
        nsfw: String?,
        browsingLevel: Int?,
        withMeta: Boolean?,
        cursor: String?,
    ): CivitaiImagesResponseDto = CivitaiImagesResponseDto()
}
