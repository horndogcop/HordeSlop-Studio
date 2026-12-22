package net.hordeslop.studio.data.remote

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path
import retrofit2.http.Query

@Serializable
data class CivitaiSearchResponseDto(
    val items: List<CivitaiModelDto> = emptyList(),
)

@Serializable
data class CivitaiModelDto(
    val id: Long = 0,
    val name: String = "",
    val description: String? = null,
    val type: String = "",
    val nsfw: Boolean = false,
    val modelVersions: List<CivitaiModelVersionDto> = emptyList(),
)

@Serializable
data class CivitaiModelVersionDto(
    val id: Long = 0,
    val modelId: Long? = null,
    val name: String = "",
    val description: String? = null,
    val baseModel: String = "SDXL 1.0",
    val trainedWords: List<String> = emptyList(),
    val files: List<CivitaiModelFileDto> = emptyList(),
    val images: List<CivitaiImageDto> = emptyList(),
    val model: CivitaiVersionParentModelDto? = null,
)

@Serializable
data class CivitaiModelFileDto(
    val sizeKB: Double? = null,
    val type: String? = null,
    val primary: Boolean? = null,
)

@Serializable
data class CivitaiVersionParentModelDto(
    val name: String? = null,
    val type: String? = null,
    val nsfw: Boolean? = null,
)

@Serializable
data class CivitaiImageDto(
    val id: Long? = null,
    val url: String = "",
    val nsfwLevel: Int? = null,
    val nsfw: String? = null,
    val width: Int? = null,
    val height: Int? = null,
    val meta: JsonElement? = null,
) {
    fun isMature(modelNsfw: Boolean = false): Boolean =
        modelNsfw ||
            (nsfwLevel ?: 0) > 2 ||
            nsfw.equals("Soft", ignoreCase = true) ||
            nsfw.equals("Mature", ignoreCase = true) ||
            nsfw.equals("X", ignoreCase = true)
}

@Serializable
data class CivitaiImagesMetadataDto(
    val nextCursor: String? = null,
    val nextPage: String? = null,
)

@Serializable
data class CivitaiImagesResponseDto(
    val items: List<CivitaiImageDto> = emptyList(),
    val metadata: CivitaiImagesMetadataDto? = null,
)

interface CivitaiApiService {
    @GET("api/v1/models")
    suspend fun searchModels(
        @Header("Authorization") authHeader: String?,
        @Query("query") query: String?,
        @Query("types") type: String,
        @Query("baseModels") baseModels: List<String>?,
        @Query("limit") limit: Int = 20,
        @Query("sort") sort: String = "Most Downloaded",
        @Query("nsfw") nsfw: Boolean = true,
    ): CivitaiSearchResponseDto

    @GET("api/v1/models/{id}")
    suspend fun getModelById(
        @Header("Authorization") authHeader: String?,
        @Path("id") id: Long,
    ): CivitaiModelDto

    @GET("api/v1/model-versions/{id}")
    suspend fun getModelVersionById(
        @Header("Authorization") authHeader: String?,
        @Path("id") id: Long,
    ): CivitaiModelVersionDto

    @GET("api/v1/images")
    suspend fun getImages(
        @Header("Authorization") authHeader: String?,
        @Query("imageId") imageId: Long? = null,
        @Query("modelVersionId") modelVersionId: Long? = null,
        @Query("limit") limit: Int = 100,
        @Query("nsfw") nsfw: String? = null,
        @Query("browsingLevel") browsingLevel: Int? = 31,
        @Query("withMeta") withMeta: Boolean? = true,
        @Query("cursor") cursor: String? = null,
    ): CivitaiImagesResponseDto
}
