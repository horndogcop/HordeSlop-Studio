package net.hordeslop.studio.data.remote

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.descriptors.element
import kotlinx.serialization.encoding.CompositeDecoder
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import net.hordeslop.studio.domain.stringOrNull
import kotlin.math.roundToInt
import kotlinx.serialization.json.put
import net.hordeslop.studio.domain.GenerationStatusSnapshot
import net.hordeslop.studio.domain.HordeConstants
import net.hordeslop.studio.domain.HordeNsfwDetector
import net.hordeslop.studio.domain.doubleOrNull
import net.hordeslop.studio.domain.intOrNull
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

@Serializable
data class AsyncRequestResponseDto(
    val id: String,
    val kudos: Double = 0.0,
    val message: String? = null,
    val warnings: List<RequestWarningDto> = emptyList(),
)

@Serializable
data class RequestWarningDto(
    val code: String = "",
    val message: String = "",
)

interface GenerationProgressDto {
    val finished: Int
    val processing: Int
    val restarted: Int
    val waiting: Int
    val done: Boolean
    val faulted: Boolean
    val waitTime: Int
    val queuePosition: Int
    val kudos: Double
    val isPossible: Boolean
    val eligibleWorkers: Int
    val eligibleWorkerThreads: Int
    val mightStall: Boolean

    fun toSnapshot(): GenerationStatusSnapshot = GenerationStatusSnapshot(
        finished = finished,
        processing = processing,
        restarted = restarted,
        waiting = waiting,
        done = done,
        faulted = faulted,
        isPossible = isPossible,
        waitTimeSeconds = waitTime,
        queuePosition = queuePosition,
        kudos = kudos,
        eligibleWorkers = eligibleWorkers,
        eligibleWorkerThreads = eligibleWorkerThreads,
        mightStall = mightStall,
    )
}

@Serializable
data class GenerationCheckDto(
    override val finished: Int = 0,
    override val processing: Int = 0,
    override val restarted: Int = 0,
    override val waiting: Int = 0,
    override val done: Boolean = false,
    override val faulted: Boolean = false,
    @SerialName("wait_time") override val waitTime: Int = 0,
    @SerialName("queue_position") override val queuePosition: Int = 0,
    override val kudos: Double = 0.0,
    @SerialName("is_possible") override val isPossible: Boolean = true,
    @SerialName("eligible_workers") override val eligibleWorkers: Int = 0,
    @SerialName("eligible_worker_threads") override val eligibleWorkerThreads: Int = 0,
    @SerialName("might_stall") override val mightStall: Boolean = false,
) : GenerationProgressDto

@Serializable
data class GenerationStatusDto(
    override val finished: Int = 0,
    override val processing: Int = 0,
    override val restarted: Int = 0,
    override val waiting: Int = 0,
    override val done: Boolean = false,
    override val faulted: Boolean = false,
    @SerialName("wait_time") override val waitTime: Int = 0,
    @SerialName("queue_position") override val queuePosition: Int = 0,
    override val kudos: Double = 0.0,
    @SerialName("is_possible") override val isPossible: Boolean = true,
    @SerialName("eligible_workers") override val eligibleWorkers: Int = 0,
    @SerialName("eligible_worker_threads") override val eligibleWorkerThreads: Int = 0,
    @SerialName("might_stall") override val mightStall: Boolean = false,
    val generations: List<GeneratedImageDto> = emptyList(),
) : GenerationProgressDto

@Serializable
data class GenerationMetadataStableDto(
    val type: String = "",
    val value: String = "",
    val ref: String = "",
)

@Serializable
data class GeneratedImageDto(
    val id: String = "",
    val img: String = "",
    val seed: String = "",
    val model: String = "",
    @SerialName("worker_id") val workerId: String = "",
    @SerialName("worker_name") val workerName: String = "",
    val censored: Boolean = false,
    /** Generation state from the worker: ok, censored, faulted, or csam. Prefer gen_metadata when present. */
    val state: String = "ok",
    @SerialName("gen_metadata") val genMetadata: List<GenerationMetadataStableDto> = emptyList(),
    @OptIn(ExperimentalSerializationApi::class)
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("nsfw") val nsfw: Boolean? = null,
) {
    /**
     * Classifies whether this generation is NSFW according to the API result metadata/fields,
     * ignoring [censored] and `type == "censorship"` placeholder tags.
     */
    fun isApiNsfw(): Boolean {
        if (nsfw == true) return true
        return genMetadata.any { entry ->
            HordeNsfwDetector.isNsfwGenMetadataEntry(entry.type, entry.value)
        }
    }

    /**
     * Classifies whether this generation is a discarded safety placeholder.
     *
     * Detection (case-insensitive, tolerant of missing/malformed metadata):
     * - CSAM blocked: state == "csam", or gen_metadata type=="censorship" & value=="csam"
     * - Censored NSFW: state == "censored", gen_metadata type=="censorship" & value=="nsfw",
     *   or [censored] == true paired with API NSFW metadata (e.g., type=="information" & value=="nsfw").
     *
     * [censored] alone is not enough to decide the reason, and uncensored NSFW (censored == false
     * with information/nsfw) returns null so the image saves normally. CSAM takes precedence over NSFW.
     */
    fun galleryBlockReason(): String? {
        val stateNorm = state.trim().lowercase()
        var metaNsfw = false
        var metaCsam = false
        for (entry in genMetadata) {
            val type = entry.type.trim().lowercase()
            if (type != "censorship") continue
            when (entry.value.trim().lowercase()) {
                "csam" -> metaCsam = true
                "nsfw" -> metaNsfw = true
            }
        }
        if (stateNorm == "csam" || metaCsam) return "CSAM blocked"
        if (stateNorm == "censored" || metaNsfw || (censored && isApiNsfw())) return "Censored NSFW"
        return null
    }
}

@Serializable(with = ActiveModelDtoSerializer::class)
data class ActiveModelDto(
    val name: String = "",
    val count: Int = 0,
    val queued: Double = 0.0,
    val eta: Int = 0,
    val performance: Double = 0.0,
    val type: String = "image",
)

object ActiveModelDtoSerializer : KSerializer<ActiveModelDto> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("ActiveModelDto") {
        element<String>("name", isOptional = true)
        element<Int>("count", isOptional = true)
        element<Double>("queued", isOptional = true)
        element<Int>("eta", isOptional = true)
        element<Double>("performance", isOptional = true)
        element<String>("type", isOptional = true)
    }

    override fun serialize(encoder: Encoder, value: ActiveModelDto) {
        val jsonObj = buildJsonObject {
            put("name", value.name)
            put("count", value.count)
            put("queued", value.queued)
            put("eta", value.eta)
            put("performance", value.performance)
            put("type", value.type)
        }
        if (encoder is JsonEncoder) {
            encoder.encodeJsonElement(jsonObj)
        } else {
            val composite = encoder.beginStructure(descriptor)
            composite.encodeStringElement(descriptor, 0, value.name)
            composite.encodeIntElement(descriptor, 1, value.count)
            composite.encodeDoubleElement(descriptor, 2, value.queued)
            composite.encodeIntElement(descriptor, 3, value.eta)
            composite.encodeDoubleElement(descriptor, 4, value.performance)
            composite.encodeStringElement(descriptor, 5, value.type)
            composite.endStructure(descriptor)
        }
    }

    override fun deserialize(decoder: Decoder): ActiveModelDto {
        if (decoder is JsonDecoder) {
            val obj = decoder.decodeJsonElement() as? JsonObject ?: return ActiveModelDto()
            return ActiveModelDto(
                name = obj.stringOrNull("name")?.trim().orEmpty(),
                count = (obj.intOrNull("count") ?: obj.doubleOrNull("count")?.roundToInt() ?: 0).coerceAtLeast(0),
                queued = (obj.doubleOrNull("queued") ?: 0.0).coerceAtLeast(0.0),
                eta = (obj.intOrNull("eta") ?: obj.doubleOrNull("eta")?.roundToInt() ?: 0).coerceAtLeast(0),
                performance = (obj.doubleOrNull("performance") ?: 0.0).coerceAtLeast(0.0),
                type = obj.stringOrNull("type")?.trim()?.lowercase()?.ifEmpty { "image" } ?: "image",
            )
        }
        val composite = decoder.beginStructure(descriptor)
        var name = ""
        var count = 0
        var queued = 0.0
        var eta = 0
        var performance = 0.0
        var type = "image"
        while (true) {
            when (val index = composite.decodeElementIndex(descriptor)) {
                0 -> name = composite.decodeStringElement(descriptor, 0)
                1 -> count = composite.decodeIntElement(descriptor, 1)
                2 -> queued = composite.decodeDoubleElement(descriptor, 2)
                3 -> eta = composite.decodeIntElement(descriptor, 3)
                4 -> performance = composite.decodeDoubleElement(descriptor, 4)
                5 -> type = composite.decodeStringElement(descriptor, 5)
                CompositeDecoder.DECODE_DONE -> break
                else -> error("Unexpected index: $index")
            }
        }
        composite.endStructure(descriptor)
        return ActiveModelDto(
            name = name.trim(),
            count = count.coerceAtLeast(0),
            queued = queued.coerceAtLeast(0.0),
            eta = eta.coerceAtLeast(0),
            performance = performance.coerceAtLeast(0.0),
            type = type.trim().lowercase().ifEmpty { "image" },
        )
    }
}

@Serializable
data class StyleExampleDto(
    val id: String = "",
    val url: String? = null,
    val primary: Boolean = false,
)

object StyleExampleListSerializer : KSerializer<List<StyleExampleDto>> {
    private val delegate = ListSerializer(StyleExampleDto.serializer())
    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun serialize(encoder: Encoder, value: List<StyleExampleDto>) {
        delegate.serialize(encoder, value)
    }

    override fun deserialize(decoder: Decoder): List<StyleExampleDto> {
        val jsonDecoder = decoder as? JsonDecoder ?: return delegate.deserialize(decoder)
        return when (val elem = jsonDecoder.decodeJsonElement()) {
            is JsonArray -> elem.mapNotNull { item ->
                runCatching {
                    jsonDecoder.json.decodeFromJsonElement(StyleExampleDto.serializer(), item)
                }.getOrNull()
            }
            is JsonObject -> listOfNotNull(
                runCatching {
                    jsonDecoder.json.decodeFromJsonElement(StyleExampleDto.serializer(), elem)
                }.getOrNull(),
            )
            else -> emptyList()
        }
    }
}

@Serializable
data class HordeStyleDto(
    val id: String = "",
    val name: String = "",
    val prompt: String = "{p}###{np}",
    val models: List<String> = emptyList(),
    @Serializable(with = StyleExampleListSerializer::class)
    val examples: List<StyleExampleDto> = emptyList(),
    @Serializable(with = StyleExampleListSerializer::class)
    val previews: List<StyleExampleDto> = emptyList(),
    val creator: String? = null,
    val tags: List<String> = emptyList(),
    @SerialName("parameter_policy") val parameterPolicy: JsonObject? = null,
    @SerialName("shared_key") val sharedKey: String? = null,
    val params: JsonObject? = null,
)

@Serializable
data class HordePerformanceDto(
    @SerialName("queued_requests") val queuedRequests: Int = 0,
    @SerialName("worker_count") val workerCount: Int = 0,
    @SerialName("thread_count") val threadCount: Int = 0,
    @SerialName("queued_megapixelsteps") val queuedMegapixelsteps: Double = 0.0,
    @SerialName("past_minute_megapixelsteps") val pastMinuteMegapixelsteps: Double = 0.0,
    @SerialName("queued_text_requests") val queuedTextRequests: Int = 0,
    @SerialName("text_worker_count") val textWorkerCount: Int = 0,
    @SerialName("text_thread_count") val textThreadCount: Int = 0,
    @SerialName("queued_tokens") val queuedTokens: Double = 0.0,
    @SerialName("past_minute_tokens") val pastMinuteTokens: Double = 0.0,
)

@Serializable
data class HordeNewsItemDto(
    @SerialName("date_published") val datePublished: String = "",
    val title: String = "",
    val newspiece: String = "",
    val importance: String = "",
    val tags: List<String?>? = null,
    @SerialName("more_info_urls") val moreInfoUrls: List<String?>? = null,
)

@Serializable
data class UserActiveGenerationsDto(
    val image: List<String>? = null,
    val text: List<String>? = null,
    val alchemy: List<String>? = null,
)

@Serializable
data class UserKudosDetailsDto(
    val accumulated: Double? = null,
    val gifted: Double? = null,
    val donated: Double? = null,
    val admin: Double? = null,
    val received: Double? = null,
    val recurring: Double? = null,
    val awarded: Double? = null,
    val styled: Double? = null,
)

@Serializable
data class MonthlyKudosDto(
    val amount: Int? = null,
    @SerialName("last_received") val lastReceived: String? = null,
)

@Serializable
data class UserStyleRefDto(
    val id: String = "",
    val name: String = "",
    val type: String = "image",
)

@Serializable
data class HordeUserDto(
    val id: Long = 0,
    val username: String = "",
    val kudos: Double? = null,
    val concurrency: Int? = null,
    @SerialName("worker_invited") val workerInvited: Int? = null,
    val moderator: Boolean? = null,
    @SerialName("kudos_details") val kudosDetails: UserKudosDetailsDto? = null,
    @SerialName("worker_count") val workerCount: Int? = null,
    @SerialName("worker_ids") val workerIds: List<String>? = null,
    val styles: List<UserStyleRefDto>? = null,
    @SerialName("sharedkey_ids") val sharedkeyIds: List<String>? = null,
    @SerialName("active_generations") val activeGenerations: UserActiveGenerationsDto? = null,
    @SerialName("monthly_kudos") val monthlyKudos: MonthlyKudosDto? = null,
    val trusted: Boolean? = null,
    val service: Boolean? = null,
    val education: Boolean? = null,
    val customizer: Boolean? = null,
    val deleted: Boolean? = null,
    val pseudonymous: Boolean? = null,
    val contact: String? = null,
    @SerialName("account_age") val accountAge: Int? = null,
    val usage: UserUsageDto? = null,
    val contributions: UserContributionDto? = null,
    val records: UserRecordsDto? = null,
    @SerialName("evaluating_kudos") val evaluatingKudos: Double? = null,
    val flagged: Boolean? = null,
    val vpn: Boolean? = null,
    val special: Boolean? = null,
    val suspicious: Int? = null,
    @SerialName("admin_comment") val adminComment: String? = null,
    @SerialName("proxy_passkey") val proxyPasskey: String? = null,
    @SerialName("usage_multiplier") val usageMultiplier: Double? = null,
    @SerialName("proxied_concurrency") val proxiedConcurrency: Int? = null,
    @SerialName("public_workers") val publicWorkers: Boolean? = null,
)

@Serializable
data class ModifyUserDto(
    @SerialName("new_kudos") val newKudos: Double? = null,
    val concurrency: Int? = null,
    @SerialName("proxied_concurrency") val proxiedConcurrency: Int? = null,
    @SerialName("usage_multiplier") val usageMultiplier: Double? = null,
    @SerialName("worker_invited") val workerInvited: Int? = null,
    val moderator: Boolean? = null,
    @SerialName("public_workers") val publicWorkers: Boolean? = null,
    val username: String? = null,
    @SerialName("monthly_kudos") val monthlyKudos: Int? = null,
    val trusted: Boolean? = null,
    val flagged: Boolean? = null,
    val customizer: Boolean? = null,
    val vpn: Boolean? = null,
    val service: Boolean? = null,
    val education: Boolean? = null,
    val special: Boolean? = null,
    @SerialName("new_suspicion") val newSuspicion: Int? = null,
    val contact: String? = null,
    @SerialName("admin_comment") val adminComment: String? = null,
    @SerialName("proxy_passkey") val proxyPasskey: String? = null,
)

@Serializable
data class UserRecordsDto(
    val usage: UserThingRecordsDto? = null,
    val contribution: UserThingRecordsDto? = null,
    val fulfillment: UserAmountRecordsDto? = null,
    val request: UserAmountRecordsDto? = null,
    val style: UserAmountRecordsDto? = null,
)

@Serializable
data class UserThingRecordsDto(
    val megapixelsteps: Double? = null,
    val tokens: Long? = null,
    val requests: Long? = null,
)

@Serializable
data class UserAmountRecordsDto(
    val image: Long? = null,
    val text: Long? = null,
    val interrogation: Long? = null,
)

@Serializable
data class UserUsageDto(
    val megapixelsteps: Double? = null,
    val requests: Long? = null,
)

@Serializable
data class UserContributionDto(
    val megapixelsteps: Double? = null,
    val fulfillments: Long? = null,
)

@Serializable
data class KudosTransferredDto(
    val transferred: Double = 0.0,
)

@Serializable
data class SharedKeyActiveUsageByTypeDto(
    val requests: Int = 0,
    val queued: Int = 0,
    val processing: Int = 0,
    val finished: Int = 0,
    @SerialName("oldest_queued_age") val oldestQueuedAge: Int = 0,
)

@Serializable
data class SharedKeyActiveUsageDto(
    val image: SharedKeyActiveUsageByTypeDto? = null,
    val text: SharedKeyActiveUsageByTypeDto? = null,
)

@Serializable
data class SharedKeyDto(
    val id: String = "",
    val username: String = "",
    val name: String = "",
    val kudos: Long = 0,
    val expiry: String? = null,
    val utilized: Long = 0,
    @SerialName("max_image_pixels") val maxImagePixels: Long = -1,
    @SerialName("max_image_steps") val maxImageSteps: Int = -1,
    @SerialName("max_text_tokens") val maxTextTokens: Int = -1,
    @SerialName("active_usage") val activeUsage: SharedKeyActiveUsageDto? = null,
)

@Serializable
data class SimpleResponseDto(
    val message: String = "OK",
)

@Serializable
data class TeamDetailsLiteDto(
    val id: String = "",
    val name: String = "",
)

@Serializable
data class ActiveModelLiteDto(
    val name: String = "",
    val count: Int = 0,
)

@Serializable
data class WorkerDetailsLiteDto(
    val id: String = "",
    val name: String = "",
    val type: String = "image",
    val online: Boolean = false,
)

@Serializable
data class TeamDetailsDto(
    val id: String = "",
    val name: String = "",
    val info: String? = null,
    @SerialName("requests_fulfilled") val requestsFulfilled: Long = 0,
    val kudos: Double = 0.0,
    val uptime: Long = 0,
    val creator: String? = null,
    @SerialName("worker_count") val workerCount: Int = 0,
    val workers: List<WorkerDetailsLiteDto> = emptyList(),
    val models: List<ActiveModelLiteDto> = emptyList(),
)

@Serializable
data class ModifyTeamDto(
    val id: String = "",
    val name: String = "",
    val info: String? = null,
)

@Serializable
data class DeletedTeamDto(
    @SerialName("deleted_id") val deletedId: String = "",
    @SerialName("deleted_name") val deletedName: String = "",
)

@Serializable
data class WorkerKudosDetailsDto(
    val generated: Double = 0.0,
    val uptime: Long = 0,
)

@Serializable
data class WorkerChatLimitsDto(
    @SerialName("max_context_length") val maxContextLength: Int? = null,
    @SerialName("max_length") val maxLength: Int? = null,
    @SerialName("tools_max_temperature") val toolsMaxTemperature: Double? = null,
)

@Serializable
data class WorkerChatDetailsDto(
    @SerialName("model_id") val modelId: String = "",
    val features: List<String> = emptyList(),
    val limits: WorkerChatLimitsDto? = null,
    @SerialName("image_transports") val imageTransports: List<String> = emptyList(),
)

@Serializable(with = WorkerMessageDtoSerializer::class)
data class WorkerMessageDto(
    val id: String = "",
    @SerialName("worker_id") val workerId: String? = null,
    val message: String = "",
    val origin: String? = null,
    val expiry: String? = null,
    val created: String? = null,
)

object WorkerMessageDtoSerializer : KSerializer<WorkerMessageDto> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("WorkerMessageDto") {
        element<String>("id", isOptional = true)
        element<String?>("worker_id", isOptional = true)
        element<String>("message", isOptional = true)
        element<String?>("origin", isOptional = true)
        element<String?>("expiry", isOptional = true)
        element<String?>("created", isOptional = true)
    }

    override fun serialize(encoder: Encoder, value: WorkerMessageDto) {
        val jsonObj = buildJsonObject {
            put("id", value.id)
            value.workerId?.let { put("worker_id", it) }
            put("message", value.message)
            value.origin?.let { put("origin", it) }
            value.expiry?.let { put("expiry", it) }
            value.created?.let { put("created", it) }
        }
        if (encoder is JsonEncoder) {
            encoder.encodeJsonElement(jsonObj)
        } else {
            val composite = encoder.beginStructure(descriptor)
            composite.encodeStringElement(descriptor, 0, value.id)
            if (value.workerId != null) composite.encodeStringElement(descriptor, 1, value.workerId)
            composite.encodeStringElement(descriptor, 2, value.message)
            if (value.origin != null) composite.encodeStringElement(descriptor, 3, value.origin)
            if (value.expiry != null) composite.encodeStringElement(descriptor, 4, value.expiry)
            if (value.created != null) composite.encodeStringElement(descriptor, 5, value.created)
            composite.endStructure(descriptor)
        }
    }

    override fun deserialize(decoder: Decoder): WorkerMessageDto {
        if (decoder is JsonDecoder) {
            return fromJsonElement(decoder.decodeJsonElement())
        }
        val composite = decoder.beginStructure(descriptor)
        var id = ""
        var workerId: String? = null
        var message = ""
        var origin: String? = null
        var expiry: String? = null
        var created: String? = null
        while (true) {
            when (val index = composite.decodeElementIndex(descriptor)) {
                0 -> id = composite.decodeStringElement(descriptor, 0)
                1 -> workerId = composite.decodeStringElement(descriptor, 1)
                2 -> message = composite.decodeStringElement(descriptor, 2)
                3 -> origin = composite.decodeStringElement(descriptor, 3)
                4 -> expiry = composite.decodeStringElement(descriptor, 4)
                5 -> created = composite.decodeStringElement(descriptor, 5)
                CompositeDecoder.DECODE_DONE -> break
                else -> error("Unexpected index: $index")
            }
        }
        composite.endStructure(descriptor)
        return WorkerMessageDto(
            id = id,
            workerId = workerId,
            message = message,
            origin = origin,
            expiry = expiry,
            created = created,
        )
    }

    internal fun fromJsonElement(element: JsonElement): WorkerMessageDto = when (element) {
        is JsonNull -> WorkerMessageDto()
        is JsonPrimitive -> WorkerMessageDto(
            message = element.contentOrNull.orEmpty(),
        )
        is JsonObject -> WorkerMessageDto(
            id = element.stringOrNull("id").orEmpty(),
            workerId = element.stringOrNull("worker_id"),
            message = element.stringOrNull("message").orEmpty(),
            origin = element.stringOrNull("origin"),
            expiry = element.stringOrNull("expiry"),
            created = element.stringOrNull("created"),
        )
        else -> WorkerMessageDto()
    }

}

object WorkerMessageListSerializer : KSerializer<List<WorkerMessageDto>> {
    private val delegate = ListSerializer(WorkerMessageDtoSerializer)
    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun serialize(encoder: Encoder, value: List<WorkerMessageDto>) {
        delegate.serialize(encoder, value)
    }

    override fun deserialize(decoder: Decoder): List<WorkerMessageDto> {
        if (decoder !is JsonDecoder) {
            return delegate.deserialize(decoder)
        }
        return when (val element = decoder.decodeJsonElement()) {
            is JsonNull -> emptyList()
            is JsonArray -> element.mapNotNull { item ->
                when (item) {
                    is JsonNull -> null
                    is JsonPrimitive -> item.contentOrNull?.takeIf { it.isNotBlank() }?.let {
                        WorkerMessageDto(message = it)
                    }
                    is JsonObject -> WorkerMessageDtoSerializer.fromJsonElement(item)
                    else -> null
                }
            }
            is JsonObject -> listOf(WorkerMessageDtoSerializer.fromJsonElement(element))
            is JsonPrimitive -> element.contentOrNull?.takeIf { it.isNotBlank() }?.let {
                listOf(WorkerMessageDto(message = it))
            } ?: emptyList()
        }
    }
}

@Serializable
data class WorkerDetailsDto(
    val id: String = "",
    val name: String = "",
    val type: String = "image",
    val online: Boolean = false,
    @SerialName("requests_fulfilled") val requestsFulfilled: Long = 0,
    @SerialName("kudos_rewards") val kudosRewards: Double = 0.0,
    @SerialName("kudos_details") val kudosDetails: WorkerKudosDetailsDto? = null,
    val performance: String = "",
    val threads: Int = 0,
    val uptime: Long = 0,
    @SerialName("maintenance_mode") val maintenanceMode: Boolean = false,
    val paused: Boolean = false,
    val info: String? = null,
    val nsfw: Boolean = false,
    val owner: String? = null,
    val trusted: Boolean = false,
    @SerialName("uncompleted_jobs") val uncompletedJobs: Int = 0,
    @SerialName("nonconformant_replies") val nonconformantReplies: Int = 0,
    val models: List<String> = emptyList(),
    val forms: List<String> = emptyList(),
    @SerialName("annotation_types") val annotationTypes: List<String> = emptyList(),
    val team: TeamDetailsLiteDto? = null,
    @SerialName("bridge_agent") val bridgeAgent: String = "",
    @SerialName("max_pixels") val maxPixels: Long? = null,
    @SerialName("megapixelsteps_generated") val megapixelstepsGenerated: Double? = null,
    val img2img: Boolean? = null,
    val painting: Boolean? = null,
    @SerialName("post-processing") val postProcessing: Boolean? = null,
    val lora: Boolean? = null,
    val controlnet: Boolean? = null,
    @SerialName("extended_controlnet") val extendedControlnet: Boolean? = null,
    @SerialName("sdxl_controlnet") val sdxlControlnet: Boolean? = null,
    @SerialName("accepts_chat_jobs") val acceptsChatJobs: Boolean? = null,
    @SerialName("accepts_prompt_jobs") val acceptsPromptJobs: Boolean? = null,
    val chat: WorkerChatDetailsDto? = null,
    @SerialName("max_length") val maxLength: Int? = null,
    @SerialName("max_context_length") val maxContextLength: Int? = null,
    @SerialName("tokens_generated") val tokensGenerated: Double? = null,
    @Serializable(with = WorkerMessageListSerializer::class)
    val messages: List<WorkerMessageDto> = emptyList(),
    // Admin/privileged fields (ipaddr, flagged, suspicious, contact) omitted from normal UI.
)

@Serializable
data class WorkerPageDto(
    val workers: List<WorkerDetailsDto> = emptyList(),
    @SerialName("next_cursor") val nextCursor: String? = null,
    val total: Int = 0,
)

@Serializable
data class ModifyWorkerDto(
    val maintenance: Boolean? = null,
    val paused: Boolean? = null,
    val info: String? = null,
    val name: String? = null,
    val team: String? = null,
)

@Serializable
data class DeletedWorkerDto(
    @SerialName("deleted_id") val deletedId: String = "",
    @SerialName("deleted_name") val deletedName: String = "",
)

@Serializable
data class TransferKudosRequestDto(
    val username: String,
    val amount: Long,
)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class UpdateUserRequestDto(
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val username: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val contact: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("public_workers") val publicWorkers: Boolean? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val kudos: Double? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val concurrency: Int? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("proxied_concurrency") val proxiedConcurrency: Int? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("usage_multiplier") val usageMultiplier: Double? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("worker_invited") val workerInvited: Int? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("monthly_kudos") val monthlyKudos: Int? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val trusted: Boolean? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val moderator: Boolean? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val customizer: Boolean? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val vpn: Boolean? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val service: Boolean? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val education: Boolean? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val special: Boolean? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val flagged: Boolean? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val filtered: Boolean? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("reset_suspicion") val resetSuspicion: Boolean? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("generate_proxy_passkey") val generateProxyPasskey: Boolean? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("admin_comment") val adminComment: String? = null,
)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class SharedKeyUpsertRequestDto(
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val name: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val kudos: Long? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val expiry: Int? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("max_image_pixels") val maxImagePixels: Long? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("max_image_steps") val maxImageSteps: Int? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("max_text_tokens") val maxTextTokens: Int? = null,
)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class UpdateWorkerRequestDto(
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val maintenance: Boolean? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("maintenance_msg") val maintenanceMsg: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val info: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val name: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val team: String? = null,
)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class PostWorkerMessageRequestDto(
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("worker_id") val workerId: String? = null,
    val message: String,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val expiry: Int? = null,
)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class TeamUpsertRequestDto(
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val name: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val info: String? = null,
)

interface HordeApiService {
    @POST("generate/async")
    suspend fun submitAsync(@Body payload: JsonObject): AsyncRequestResponseDto

    @GET("generate/check/{id}")
    suspend fun checkGeneration(@Path("id") id: String): GenerationCheckDto

    @GET("generate/status/{id}")
    suspend fun getGenerationStatus(@Path("id") id: String): GenerationStatusDto

    @GET("generate/request/{id}")
    suspend fun getImageRequestParameters(@Path("id") id: String): JsonObject

    @DELETE("generate/status/{id}")
    suspend fun cancelGeneration(@Path("id") id: String): GenerationStatusDto

    @POST("generate/async")
    suspend fun submitAsyncWithKey(
        @Body payload: JsonObject,
        @Header("apikey") apiKey: String,
    ): AsyncRequestResponseDto

    @GET("generate/check/{id}")
    suspend fun checkGenerationWithKey(
        @Path("id") id: String,
        @Header("apikey") apiKey: String,
    ): GenerationCheckDto

    @GET("generate/status/{id}")
    suspend fun getGenerationStatusWithKey(
        @Path("id") id: String,
        @Header("apikey") apiKey: String,
    ): GenerationStatusDto

    @DELETE("generate/status/{id}")
    suspend fun cancelGenerationWithKey(
        @Path("id") id: String,
        @Header("apikey") apiKey: String,
    ): GenerationStatusDto

    @GET("status/models")
    suspend fun getModels(@Query("type") type: String = "image"): List<ActiveModelDto>

    @GET("styles/image")
    suspend fun getImageStyles(@Query("page") page: Int = 1): List<HordeStyleDto>

    @GET("status/sampler_constraints")
    suspend fun getSamplerConstraints(): JsonObject

    @GET("status/performance")
    suspend fun getPerformance(): HordePerformanceDto

    @GET("status/news")
    suspend fun getNews(
        @Header(HordeEndpointClassifier.HEADER_BYPASS_CACHE) bypassCache: String? = null,
    ): List<HordeNewsItemDto>

    @GET("find_user")
    suspend fun findUser(): HordeUserDto

    @GET("users/{id}")
    suspend fun getUser(@Path("id") id: Long): HordeUserDto

    @GET("users/{id}")
    suspend fun getPublicUser(
        @Path("id") id: Long,
        @Header("apikey") apiKey: String = HordeConstants.ANONYMOUS_KEY,
    ): HordeUserDto

    @PUT("users/{id}")
    suspend fun updateUser(@Path("id") id: Long, @Body body: UpdateUserRequestDto): ModifyUserDto

    @DELETE("users/{id}")
    suspend fun deleteUser(@Path("id") id: Long): SimpleResponseDto

    @POST("kudos/transfer")
    suspend fun transferKudos(@Body body: TransferKudosRequestDto): KudosTransferredDto

    @PUT("sharedkeys")
    suspend fun createSharedKey(@Body body: SharedKeyUpsertRequestDto): SharedKeyDto

    @GET("sharedkeys/{id}")
    suspend fun getSharedKey(@Path("id") id: String): SharedKeyDto

    @GET("sharedkeys/{id}")
    suspend fun getSharedKeyWithKey(
        @Path("id") id: String,
        @Header("apikey") apiKey: String,
        @Header(HordeEndpointClassifier.HEADER_BYPASS_CACHE) bypassCache: String? = null,
    ): SharedKeyDto

    @PATCH("sharedkeys/{id}")
    suspend fun updateSharedKey(@Path("id") id: String, @Body body: SharedKeyUpsertRequestDto): SharedKeyDto

    @DELETE("sharedkeys/{id}")
    suspend fun deleteSharedKey(@Path("id") id: String): SimpleResponseDto

    @GET("workers/mine")
    suspend fun getMyWorkers(
        @Query("limit") limit: Int? = 50,
        @Query("cursor") cursor: String? = null,
    ): WorkerPageDto

    @GET("workers/page")
    suspend fun getWorkersPage(
        @Query("limit") limit: Int? = 50,
        @Query("cursor") cursor: String? = null,
        @Query("type") type: String? = null,
        @Query("name_contains") nameContains: String? = null,
        @Query("online") online: Boolean? = null,
        @Query("owner_id") ownerId: Long? = null,
        @Query("team_id") teamId: String? = null,
        @Query("model") model: String? = null,
        @Query("sort") sort: String? = null,
    ): WorkerPageDto

    @GET("workers")
    suspend fun getWorkers(
        @Query("type") type: String? = null,
        @Query("name") name: String? = null,
    ): List<WorkerDetailsDto>

    @GET("workers/{id}")
    suspend fun getWorker(@Path("id") id: String): WorkerDetailsDto

    @PUT("workers/{id}")
    suspend fun updateWorker(@Path("id") id: String, @Body body: UpdateWorkerRequestDto): ModifyWorkerDto

    @DELETE("workers/{id}")
    suspend fun deleteWorker(@Path("id") id: String): DeletedWorkerDto

    @GET("workers/messages")
    suspend fun getWorkerMessages(
        @Query("user_id") userId: Long? = null,
        @Query("worker_id") workerId: String? = null,
        @Query("validity") validity: String? = null,
        @Query("page") page: Int? = null,
    ): List<WorkerMessageDto>

    @POST("workers/messages")
    suspend fun postWorkerMessage(@Body body: PostWorkerMessageRequestDto): WorkerMessageDto

    @DELETE("workers/messages/{id}")
    suspend fun deleteWorkerMessage(@Path("id") id: String): SimpleResponseDto

    @GET("teams")
    suspend fun getTeams(): List<TeamDetailsDto>

    @GET("teams/{id}")
    suspend fun getTeam(@Path("id") id: String): TeamDetailsDto

    @POST("teams")
    suspend fun createTeam(@Body body: TeamUpsertRequestDto): ModifyTeamDto

    @PATCH("teams/{id}")
    suspend fun updateTeam(@Path("id") id: String, @Body body: TeamUpsertRequestDto): ModifyTeamDto

    @DELETE("teams/{id}")
    suspend fun deleteTeam(@Path("id") id: String): DeletedTeamDto
}

interface ConditionalHordeStylesService {
    @GET("styles/image")
    suspend fun getImageStylesWithResponse(
        @Query("page") page: Int = 1,
        @Header("If-None-Match") ifNoneMatch: String? = null,
    ): Response<List<HordeStyleDto>>
}

interface HordeModelStatusService {
    @GET("status/models")
    suspend fun getModels(
        @Query("type") type: String = "image",
        @Query("model_state") modelState: String = "all",
    ): List<ActiveModelDto>
}
