package net.hordeslop.studio.data.remote

import java.util.Locale
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Deserializes Civitai image `nsfwLevel` / `nsfw` values across endpoint shapes:
 * `/api/v1/images` returns text enum names (`None`, `Soft`, `Mature`, `X`, `Blocked`) and boolean
 * `nsfw`, while embedded preview images inside `/api/v1/models` return numeric bitmasks (`1`, `2`,
 * `4`, `8`, `16`, `32`).
 */
object CivitaiImageNsfwLevelSerializer : KSerializer<String?> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("CivitaiImageNsfwLevel", PrimitiveKind.STRING)

    @OptIn(ExperimentalSerializationApi::class)
    override fun serialize(encoder: Encoder, value: String?) {
        if (value == null) encoder.encodeNull() else encoder.encodeString(value)
    }

    override fun deserialize(decoder: Decoder): String? {
        val jsonDecoder = decoder as? JsonDecoder ?: return decoder.decodeString()
        val element = jsonDecoder.decodeJsonElement()
        if (element is JsonNull) return null
        val primitive = element as? JsonPrimitive ?: return null
        return when {
            primitive.isString -> primitive.content.trim().ifBlank { null }
            primitive.booleanOrNull != null -> if (primitive.booleanOrNull == true) "Mature" else "None"
            primitive.intOrNull != null -> primitive.intOrNull.toString()
            else -> primitive.content.trim().ifBlank { null }
        }
    }
}

internal fun isCivitaiImageLevelMature(raw: String?): Boolean {
    val value = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return false
    val numeric = value.toIntOrNull()
    if (numeric != null) return numeric > 2
    return when (value.lowercase(Locale.US)) {
        "none", "soft", "pg", "pg-13", "pg13", "false" -> false
        "mature", "x", "xxx", "blocked", "r", "true" -> true
        else -> false
    }
}

@Serializable
data class CivitaiSearchMetadataDto(
    val nextCursor: String? = null,
    val nextPage: String? = null,
    val currentPage: Int? = null,
    val totalPages: Int? = null,
    val totalItems: Int? = null,
    val pageSize: Int? = null,
)

@Serializable
data class CivitaiSearchResponseDto(
    val items: List<CivitaiModelDto> = emptyList(),
    val metadata: CivitaiSearchMetadataDto? = null,
)

@Serializable
data class CivitaiModelDto(
    val id: Long = 0,
    val name: String = "",
    val description: String? = null,
    val type: String = "",
    val nsfw: Boolean = false,
    /** Numeric bitmask aggregate across preview images (1=PG, 2=PG-13, 4=R, 8=X, 16=XXX, 32=Blocked). */
    val nsfwLevel: Int? = null,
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
    val type: String? = null,
    @Serializable(with = CivitaiImageNsfwLevelSerializer::class)
    val nsfwLevel: String? = null,
    @Serializable(with = CivitaiImageNsfwLevelSerializer::class)
    val nsfw: String? = null,
    val width: Int? = null,
    val height: Int? = null,
    val meta: JsonElement? = null,
) {
    fun isVideo(): Boolean = net.hordeslop.studio.domain.CivitaiMediaHelper.isVideoPreview(url = url, type = type)

    /**
     * Classifies image maturity per Civitai's `NsfwLevel` enum:
     * `None` and `Soft` (plus numeric `0..2` / `PG` / `PG-13`) are SFW;
     * `Mature`, `X`, and `Blocked` (plus legacy `R` / `XXX` and numeric `> 2`) are NSFW.
     */
    fun isMature(modelNsfw: Boolean = false): Boolean {
        if (modelNsfw) return true
        val level = nsfwLevel?.trim()?.takeIf { it.isNotEmpty() }
        return if (level != null) {
            isCivitaiImageLevelMature(level)
        } else {
            isCivitaiImageLevelMature(nsfw)
        }
    }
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
        @Query("types") types: List<String>,
        @Query("baseModels") baseModels: List<String>?,
        @Query("limit") limit: Int = 20,
        @Query("sort") sort: String = "Most Downloaded",
        @Query("nsfw") nsfw: Boolean = true,
        @Query("cursor") cursor: String? = null,
        @Query("page") page: Int? = null,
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
