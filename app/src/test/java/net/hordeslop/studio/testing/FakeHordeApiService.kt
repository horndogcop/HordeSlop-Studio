package net.hordeslop.studio.testing

import kotlinx.serialization.json.JsonObject
import net.hordeslop.studio.data.remote.ActiveModelDto
import net.hordeslop.studio.data.remote.AsyncRequestResponseDto
import net.hordeslop.studio.data.remote.DeletedTeamDto
import net.hordeslop.studio.data.remote.DeletedWorkerDto
import net.hordeslop.studio.data.remote.GenerationCheckDto
import net.hordeslop.studio.data.remote.GenerationStatusDto
import net.hordeslop.studio.data.remote.HordeApiService
import net.hordeslop.studio.data.remote.HordeNewsItemDto
import net.hordeslop.studio.data.remote.HordePerformanceDto
import net.hordeslop.studio.data.remote.HordeStyleDto
import net.hordeslop.studio.data.remote.HordeUserDto
import net.hordeslop.studio.data.remote.KudosTransferredDto
import net.hordeslop.studio.data.remote.ModifyTeamDto
import net.hordeslop.studio.data.remote.ModifyUserDto
import net.hordeslop.studio.data.remote.ModifyWorkerDto
import net.hordeslop.studio.data.remote.SharedKeyDto
import net.hordeslop.studio.data.remote.SimpleResponseDto
import net.hordeslop.studio.data.remote.TeamDetailsDto
import net.hordeslop.studio.data.remote.WorkerDetailsDto
import net.hordeslop.studio.data.remote.WorkerMessageDto
import net.hordeslop.studio.data.remote.PostWorkerMessageRequestDto
import net.hordeslop.studio.data.remote.SharedKeyUpsertRequestDto
import net.hordeslop.studio.data.remote.TeamUpsertRequestDto
import net.hordeslop.studio.data.remote.TransferKudosRequestDto
import net.hordeslop.studio.data.remote.UpdateUserRequestDto
import net.hordeslop.studio.data.remote.UpdateWorkerRequestDto
import net.hordeslop.studio.data.remote.WorkerPageDto

/**
 * Shared no-op/default [HordeApiService] test double so repository and ViewModel unit tests only
 * override the endpoints they exercise.
 */
open class FakeHordeApiService : HordeApiService {
    override suspend fun submitAsync(payload: JsonObject): AsyncRequestResponseDto =
        error("Unexpected call to submitAsync")

    override suspend fun checkGeneration(id: String): GenerationCheckDto =
        error("Unexpected call to checkGeneration")

    override suspend fun getGenerationStatus(id: String): GenerationStatusDto =
        error("Unexpected call to getGenerationStatus")

    override suspend fun getImageRequestParameters(id: String): JsonObject =
        error("Unexpected call to getImageRequestParameters")

    override suspend fun cancelGeneration(id: String): GenerationStatusDto =
        error("Unexpected call to cancelGeneration")

    override suspend fun submitAsyncWithKey(payload: JsonObject, apiKey: String): AsyncRequestResponseDto =
        submitAsync(payload)

    override suspend fun checkGenerationWithKey(id: String, apiKey: String): GenerationCheckDto =
        checkGeneration(id)

    override suspend fun getGenerationStatusWithKey(id: String, apiKey: String): GenerationStatusDto =
        getGenerationStatus(id)

    override suspend fun cancelGenerationWithKey(id: String, apiKey: String): GenerationStatusDto =
        cancelGeneration(id)

    override suspend fun getModels(type: String): List<ActiveModelDto> = emptyList()

    override suspend fun getImageStyles(page: Int): List<HordeStyleDto> = emptyList()

    override suspend fun getSamplerConstraints(): JsonObject = JsonObject(emptyMap())

    override suspend fun getPerformance(): HordePerformanceDto = HordePerformanceDto()

    override suspend fun getNews(bypassCache: String?): List<HordeNewsItemDto> = emptyList()

    override suspend fun findUser(): HordeUserDto = HordeUserDto()

    override suspend fun getUser(id: Long): HordeUserDto = HordeUserDto(id = id)

    override suspend fun getPublicUser(id: Long, apiKey: String): HordeUserDto = getUser(id)

    override suspend fun updateUser(id: Long, body: UpdateUserRequestDto): ModifyUserDto = ModifyUserDto()

    override suspend fun deleteUser(id: Long): SimpleResponseDto = SimpleResponseDto()

    override suspend fun transferKudos(body: TransferKudosRequestDto): KudosTransferredDto = KudosTransferredDto()

    override suspend fun createSharedKey(body: SharedKeyUpsertRequestDto): SharedKeyDto = SharedKeyDto()

    override suspend fun getSharedKey(id: String): SharedKeyDto = SharedKeyDto(id = id)

    override suspend fun getSharedKeyWithKey(id: String, apiKey: String, bypassCache: String?): SharedKeyDto =
        getSharedKey(id)

    override suspend fun updateSharedKey(id: String, body: SharedKeyUpsertRequestDto): SharedKeyDto = SharedKeyDto(id = id)

    override suspend fun deleteSharedKey(id: String): SimpleResponseDto = SimpleResponseDto()

    override suspend fun getMyWorkers(limit: Int?, cursor: String?): WorkerPageDto = WorkerPageDto()

    override suspend fun getWorkersPage(
        limit: Int?,
        cursor: String?,
        type: String?,
        nameContains: String?,
        online: Boolean?,
        ownerId: Long?,
        teamId: String?,
        model: String?,
        sort: String?,
    ): WorkerPageDto = WorkerPageDto()

    override suspend fun getWorkers(type: String?, name: String?): List<WorkerDetailsDto> = emptyList()

    override suspend fun getWorker(id: String): WorkerDetailsDto = WorkerDetailsDto(id = id)

    override suspend fun updateWorker(id: String, body: UpdateWorkerRequestDto): ModifyWorkerDto = ModifyWorkerDto()

    override suspend fun deleteWorker(id: String): DeletedWorkerDto = DeletedWorkerDto(deletedId = id)

    override suspend fun getWorkerMessages(
        userId: Long?,
        workerId: String?,
        validity: String?,
        page: Int?,
    ): List<WorkerMessageDto> = emptyList()

    override suspend fun postWorkerMessage(body: PostWorkerMessageRequestDto): WorkerMessageDto = WorkerMessageDto()

    override suspend fun deleteWorkerMessage(id: String): SimpleResponseDto = SimpleResponseDto()

    override suspend fun getTeams(): List<TeamDetailsDto> = emptyList()

    override suspend fun getTeam(id: String): TeamDetailsDto = TeamDetailsDto(id = id)

    override suspend fun createTeam(body: TeamUpsertRequestDto): ModifyTeamDto = ModifyTeamDto()

    override suspend fun updateTeam(id: String, body: TeamUpsertRequestDto): ModifyTeamDto = ModifyTeamDto(id = id)

    override suspend fun deleteTeam(id: String): DeletedTeamDto = DeletedTeamDto(deletedId = id)
}
