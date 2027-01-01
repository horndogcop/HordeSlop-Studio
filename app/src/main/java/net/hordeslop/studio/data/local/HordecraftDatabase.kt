package net.hordeslop.studio.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import net.hordeslop.studio.domain.AssetFavorite
import net.hordeslop.studio.domain.AssetFavoritePolicy
import net.hordeslop.studio.domain.AssetFavoriteType
import net.hordeslop.studio.domain.HordeJob
import net.hordeslop.studio.domain.HordeJson
import net.hordeslop.studio.domain.JobAuthSource
import net.hordeslop.studio.domain.JobStatus
import net.hordeslop.studio.domain.PromptRecord
import net.hordeslop.studio.domain.RequestWarning
import net.hordeslop.studio.domain.SavedImage
import net.hordeslop.studio.domain.StyleContractEngine

@Serializable
@Entity(tableName = "prompt_history")
data class PromptHistoryEntity(
    @PrimaryKey val id: String,
    val title: String? = null,
    val prompt: String,
    val negativePrompt: String = "",
    val model: String = "",
    val steps: Int = 30,
    val cfg: Float = 7.0f,
    val clipSkip: Int = 1,
    val sampler: String = "k_euler",
    val scheduler: String = "normal",
    val timestampMillis: Long = 0L,
    val isFavorite: Boolean = false,
    val requestJson: String = "{}",
    val styleId: String? = null,
    val rawPrompt: String? = null,
    val rawNegativePrompt: String? = null,
)

@Serializable
@Entity(tableName = "model_defaults")
data class ModelDefaultsEntity(
    @PrimaryKey val modelName: String,
    val steps: Int = 30,
    val sampler: String = "k_euler",
    val scheduler: String = "normal",
    val clipSkip: Int = 1,
)

@Serializable
@Entity(
    tableName = "saved_images",
    indices = [
        Index(value = ["createdAtMillis"]),
        Index(value = ["isFavorite", "createdAtMillis"]),
        Index(value = ["generationId"]),
    ]
)
data class SavedImageEntity(
    @PrimaryKey val id: String,
    val requestId: String,
    val generationId: String,
    val fileUri: String,
    val prompt: String,
    val negativePrompt: String = "",
    val model: String = "",
    val seed: String = "",
    val steps: Int = 30,
    val cfg: Float = 7.0f,
    val clipSkip: Int = 1,
    val sampler: String = "k_euler",
    val scheduler: String = "normal",
    val width: Int = 1024,
    val height: Int = 1024,
    val destinationLabel: String = "",
    val isFavorite: Boolean = false,
    val partialFromCancel: Boolean = false,
    val requestJson: String = "{}",
    val statusMetadataJson: String = "{}",
    val createdAtMillis: Long = 0L,
    val styleId: String? = null,
    val styleName: String? = null,
    val rawPrompt: String? = null,
    val rawNegativePrompt: String? = null,
    val apiNsfw: Boolean = false,
    val nsfwOverride: Boolean? = null,
)

@Serializable
@Entity(
    tableName = "active_jobs",
    indices = [
        Index(value = ["status", "dismissed"]),
        Index(value = ["createdAtMillis"]),
    ]
)
data class ActiveJobEntity(
    @PrimaryKey val id: String,
    val requestId: String,
    val prompt: String,
    val negativePrompt: String = "",
    val modelsJoined: String = "",
    val status: String = "COMPLETED",
    val waitTimeSeconds: Int = 0,
    val queuePosition: Int = 0,
    val finished: Int = 0,
    val processing: Int = 0,
    val total: Int = 0,
    val seed: String = "",
    val steps: Int = 30,
    val cfg: Float = 7.0f,
    val clipSkip: Int = 1,
    val sampler: String = "k_euler",
    val scheduler: String = "normal",
    val width: Int = 1024,
    val height: Int = 1024,
    val submittedPayloadJson: String = "{}",
    val errorMessage: String? = null,
    val createdAtMillis: Long = 0L,
    val dismissed: Boolean = false,
    val dismissedAtFinishedCount: Int = 0,
    val studioDismissed: Boolean = false,
    val warningsJson: String = "[]",
    val styleId: String? = null,
    val styleName: String? = null,
    val rawPrompt: String? = null,
    val rawNegativePrompt: String? = null,
    val authSource: String = JobAuthSource.USER.storageKey,
)

@Serializable
@Entity(tableName = "asset_favorites")
data class AssetFavoriteEntity(
    @PrimaryKey val id: String,
    val type: String,
    val modelId: Long,
    val modelVersionId: Long = 0L,
    val name: String,
    val assetName: String = "",
    val versionLabel: String = "",
    val baseModel: String = "",
    val strengthModel: Float = 1.0f,
    val strengthClip: Float = 1.0f,
    val triggerText: String = "",
    val sourceUrl: String = "",
    val createdAtMillis: Long = 0L,
    val sortOrder: Int = 0,
    val isAvailable: Boolean = true,
    val isNsfw: Boolean = false,
    val displayInStudio: Boolean = false,
)

fun PromptHistoryEntity.toDomain(): PromptRecord = PromptRecord(
    id = id,
    title = title,
    prompt = prompt,
    negativePrompt = negativePrompt,
    model = model,
    steps = steps,
    cfg = cfg,
    clipSkip = clipSkip,
    sampler = sampler,
    scheduler = scheduler,
    timestampMillis = timestampMillis,
    isFavorite = isFavorite,
    requestJson = requestJson,
    styleId = styleId,
    rawPrompt = rawPrompt,
    rawNegativePrompt = rawNegativePrompt,
)

fun SavedImageEntity.toDomain(): SavedImage = SavedImage(
    id = id,
    requestId = requestId,
    generationId = generationId,
    fileUri = fileUri,
    prompt = prompt,
    negativePrompt = negativePrompt,
    model = model,
    seed = seed,
    steps = steps,
    cfg = cfg,
    clipSkip = clipSkip,
    sampler = sampler,
    scheduler = scheduler,
    width = width,
    height = height,
    destinationLabel = destinationLabel,
    isFavorite = isFavorite,
    partialFromCancel = partialFromCancel,
    requestJson = requestJson,
    statusMetadataJson = statusMetadataJson,
    createdAtMillis = createdAtMillis,
    styleId = styleId,
    styleName = styleName,
    rawPrompt = rawPrompt,
    rawNegativePrompt = rawNegativePrompt,
    apiNsfw = apiNsfw,
    nsfwOverride = nsfwOverride,
)

fun ActiveJobEntity.toDomain(json: Json = HordeJson.lenient): HordeJob {
    val decodedWarnings = if (warningsJson.isBlank() || warningsJson == "[]") {
        emptyList()
    } else {
        runCatching {
            json.decodeFromString(ListSerializer(RequestWarning.serializer()), warningsJson)
        }.getOrDefault(emptyList())
    }
    return HordeJob(
        id = id,
        requestId = requestId,
        prompt = prompt,
        negativePrompt = negativePrompt,
        models = modelsJoined.split("||").filter { it.isNotBlank() },
        status = JobStatus.fromStorage(status),
        waitTimeSeconds = waitTimeSeconds,
        queuePosition = queuePosition,
        finished = finished,
        processing = processing,
        total = total,
        submittedPayloadJson = submittedPayloadJson,
        errorMessage = errorMessage,
        createdAtMillis = createdAtMillis,
        warnings = decodedWarnings,
        seed = seed.trim().ifBlank { StyleContractEngine.extractSeedFromPayload(submittedPayloadJson) },
        styleId = styleId,
        styleName = styleName,
        rawPrompt = rawPrompt,
        rawNegativePrompt = rawNegativePrompt,
        authSource = JobAuthSource.fromStorage(authSource),
    )
}

fun AssetFavoriteEntity.toDomain(): AssetFavorite {
    val safeName = name.trim().ifEmpty { assetName.trim().ifEmpty { "Favorite #$modelId" } }
    return when (AssetFavoriteType.fromStorage(type)) {
        AssetFavoriteType.LORA -> AssetFavorite.Lora(
            id = id,
            modelId = modelId,
            modelVersionId = modelVersionId,
            name = safeName,
            assetName = assetName,
            versionLabel = versionLabel,
            baseModel = baseModel,
            strengthModel = AssetFavoritePolicy.sanitizeStrength(strengthModel, 0.75f),
            strengthClip = AssetFavoritePolicy.sanitizeStrength(strengthClip, 0.75f),
            sourceUrl = sourceUrl,
            createdAtMillis = createdAtMillis,
            sortOrder = sortOrder,
            isAvailable = isAvailable && modelId > 0L,
            isNsfw = isNsfw,
            displayInStudio = displayInStudio,
        )
        AssetFavoriteType.TEXTUAL_INVERSION -> AssetFavorite.TextualInversion(
            id = id,
            modelId = modelId,
            modelVersionId = modelVersionId,
            name = safeName,
            assetName = assetName,
            versionLabel = versionLabel,
            baseModel = baseModel,
            triggerText = triggerText,
            strength = AssetFavoritePolicy.sanitizeStrength(strengthModel, 1.0f),
            sourceUrl = sourceUrl,
            createdAtMillis = createdAtMillis,
            sortOrder = sortOrder,
            isAvailable = isAvailable && modelId > 0L,
            isNsfw = isNsfw,
            displayInStudio = displayInStudio,
        )
    }
}

fun AssetFavorite.toEntity(): AssetFavoriteEntity = when (this) {
    is AssetFavorite.Lora -> AssetFavoriteEntity(
        id = id,
        type = AssetFavoriteType.LORA.name,
        modelId = modelId,
        modelVersionId = modelVersionId,
        name = name,
        assetName = assetName,
        versionLabel = versionLabel,
        baseModel = baseModel,
        strengthModel = strengthModel,
        strengthClip = strengthClip,
        triggerText = "",
        sourceUrl = sourceUrl,
        createdAtMillis = createdAtMillis,
        sortOrder = sortOrder,
        isAvailable = isAvailable,
        isNsfw = isNsfw,
        displayInStudio = displayInStudio,
    )
    is AssetFavorite.TextualInversion -> AssetFavoriteEntity(
        id = id,
        type = AssetFavoriteType.TEXTUAL_INVERSION.name,
        modelId = modelId,
        modelVersionId = modelVersionId,
        name = name,
        assetName = assetName,
        versionLabel = versionLabel,
        baseModel = baseModel,
        strengthModel = strength,
        strengthClip = 1.0f,
        triggerText = triggerText,
        sourceUrl = sourceUrl,
        createdAtMillis = createdAtMillis,
        sortOrder = sortOrder,
        isAvailable = isAvailable,
        isNsfw = isNsfw,
        displayInStudio = displayInStudio,
    )
}


data class SavedImageSummary(
    val id: String,
    val generationId: String,
    val requestId: String,
    val createdAtMillis: Long,
    val isFavorite: Boolean,
    val model: String,
)

data class ActiveJobSummary(
    val id: String,
    val requestId: String,
    val status: String,
    val dismissed: Boolean,
    val createdAtMillis: Long,
    val finished: Int,
    val total: Int,
    val authSource: String = JobAuthSource.USER.storageKey,
)

@Dao
interface AssetFavoriteDao {
    @Query("SELECT * FROM asset_favorites ORDER BY sortOrder ASC, createdAtMillis DESC")
    fun observeAll(): Flow<List<AssetFavoriteEntity>>

    @Query("SELECT * FROM asset_favorites ORDER BY sortOrder ASC, createdAtMillis DESC")
    suspend fun getAll(): List<AssetFavoriteEntity>

    @Query("SELECT * FROM asset_favorites WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): AssetFavoriteEntity?

    @Query("SELECT * FROM asset_favorites WHERE type = :type AND modelId = :modelId AND modelVersionId = :modelVersionId LIMIT 1")
    suspend fun findExisting(type: String, modelId: Long, modelVersionId: Long): AssetFavoriteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AssetFavoriteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<AssetFavoriteEntity>)

    @Query("DELETE FROM asset_favorites WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM asset_favorites")
    suspend fun deleteAll()
}

@Dao
interface PromptHistoryDao {
    @Query("SELECT * FROM prompt_history ORDER BY timestampMillis DESC")
    fun observeAll(): Flow<List<PromptHistoryEntity>>

    @Query("SELECT * FROM prompt_history ORDER BY timestampMillis DESC")
    suspend fun getAll(): List<PromptHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: PromptHistoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entries: List<PromptHistoryEntity>)

    @Query("UPDATE prompt_history SET isFavorite = :fav WHERE id = :id")
    suspend fun setFavorite(id: String, fav: Boolean)

    @Query("DELETE FROM prompt_history WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM prompt_history")
    suspend fun deleteAll()
}

@Dao
interface ModelDefaultsDao {
    @Query("SELECT * FROM model_defaults")
    fun observeAll(): Flow<List<ModelDefaultsEntity>>

    @Query("SELECT * FROM model_defaults")
    suspend fun getAll(): List<ModelDefaultsEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ModelDefaultsEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<ModelDefaultsEntity>)

    @Query("DELETE FROM model_defaults WHERE modelName = :modelName")
    suspend fun deleteByModelName(modelName: String)

    @Query("DELETE FROM model_defaults")
    suspend fun deleteAll()
}

@Dao
interface SavedImageDao {
    @Query("SELECT * FROM saved_images ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<SavedImageEntity>>

    @Query("SELECT id, generationId, requestId, createdAtMillis, isFavorite, model FROM saved_images ORDER BY createdAtMillis DESC")
    fun observeSummaries(): Flow<List<SavedImageSummary>>

    @Query("SELECT * FROM saved_images WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): SavedImageEntity?

    @Query("SELECT * FROM saved_images WHERE generationId = :generationId LIMIT 1")
    suspend fun findByGenerationId(generationId: String): SavedImageEntity?

    @Query("SELECT * FROM saved_images ORDER BY createdAtMillis DESC")
    suspend fun getAll(): List<SavedImageEntity>

    @Query("SELECT id, generationId, requestId, createdAtMillis, isFavorite, model FROM saved_images ORDER BY createdAtMillis DESC")
    suspend fun getSummaries(): List<SavedImageSummary>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(image: SavedImageEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(image: SavedImageEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(images: List<SavedImageEntity>)

    @Query("UPDATE saved_images SET isFavorite = :fav WHERE id = :id")
    suspend fun setFavorite(id: String, fav: Boolean)

    @Query("UPDATE saved_images SET nsfwOverride = :override WHERE id = :id")
    suspend fun setNsfwOverride(id: String, override: Boolean?)

    @Query("UPDATE saved_images SET fileUri = :fileUri, destinationLabel = :destinationLabel WHERE id = :id")
    suspend fun updateFileLocation(id: String, fileUri: String, destinationLabel: String): Int

    @Query("UPDATE saved_images SET fileUri = :fileUri, destinationLabel = :destinationLabel WHERE id = :id AND fileUri = :expectedFileUri")
    suspend fun updateFileLocationIfMatching(
        id: String,
        expectedFileUri: String,
        fileUri: String,
        destinationLabel: String,
    ): Int

    @Query("DELETE FROM saved_images WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM saved_images")
    suspend fun deleteAll()
}

@Dao
interface ActiveJobDao {
    @Query("SELECT * FROM active_jobs WHERE dismissed = 0 ORDER BY createdAtMillis DESC")
    fun observeVisible(): Flow<List<ActiveJobEntity>>

    @Query("SELECT * FROM active_jobs WHERE dismissed = 0 AND studioDismissed = 0 ORDER BY createdAtMillis DESC")
    fun observeStudioVisible(): Flow<List<ActiveJobEntity>>

    @Query("SELECT id, requestId, status, dismissed, createdAtMillis, finished, total, authSource FROM active_jobs WHERE dismissed = 0 ORDER BY createdAtMillis DESC")
    suspend fun getVisibleSummaries(): List<ActiveJobSummary>

    @Query("SELECT id, requestId, status, dismissed, createdAtMillis, finished, total, authSource FROM active_jobs WHERE dismissed = 0 ORDER BY createdAtMillis DESC")
    fun observeVisibleSummaries(): Flow<List<ActiveJobSummary>>

    @Query("SELECT * FROM active_jobs WHERE (dismissed = 0 AND status NOT IN ('COMPLETED', 'CANCELLED_PARTIAL', 'FAILED', 'EXPIRED')) OR dismissed = 1 ORDER BY createdAtMillis ASC")
    suspend fun getTrackedForPolling(): List<ActiveJobEntity>

    @Query("SELECT id, requestId, status, dismissed, createdAtMillis, finished, total, authSource FROM active_jobs WHERE (dismissed = 0 AND status NOT IN ('COMPLETED', 'CANCELLED_PARTIAL', 'FAILED', 'EXPIRED')) OR dismissed = 1 ORDER BY createdAtMillis ASC")
    suspend fun getTrackedForPollingSummaries(): List<ActiveJobSummary>

    @Query("SELECT * FROM active_jobs WHERE dismissed = 1")
    suspend fun getDismissed(): List<ActiveJobEntity>

    @Query("SELECT * FROM active_jobs WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): ActiveJobEntity?

    @Query("SELECT * FROM active_jobs WHERE id IN (:ids) OR requestId IN (:ids)")
    suspend fun findByIdsOrRequestIds(ids: List<String>): List<ActiveJobEntity>

    @Query("SELECT * FROM active_jobs ORDER BY createdAtMillis DESC")
    suspend fun getAll(): List<ActiveJobEntity>

    @Query("SELECT id, requestId, status, dismissed, createdAtMillis, finished, total, authSource FROM active_jobs")
    suspend fun getAllSummaries(): List<ActiveJobSummary>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(job: ActiveJobEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(jobs: List<ActiveJobEntity>)

    @Query("UPDATE active_jobs SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: String, status: String)

    @Query("UPDATE active_jobs SET status = 'PAUSED' WHERE status IN ('LOCAL_QUEUED', 'QUEUED', 'WAITING_IMPOSSIBLE', 'PROCESSING', 'UNOBSERVABLE') AND dismissed = 0")
    suspend fun pauseAllActive()

    @Query("UPDATE active_jobs SET status = 'LOCAL_QUEUED' WHERE status = 'PAUSED' AND requestId = '' AND dismissed = 0")
    suspend fun resumeAllLocalPaused()

    @Query("UPDATE active_jobs SET status = 'QUEUED' WHERE status = 'PAUSED' AND requestId != '' AND dismissed = 0")
    suspend fun resumeAllServerPaused()

    @Query("UPDATE active_jobs SET dismissed = 1, studioDismissed = 1, dismissedAtFinishedCount = :finishedAtDismiss WHERE id = :id")
    suspend fun dismissById(id: String, finishedAtDismiss: Int)

    @Query("UPDATE active_jobs SET studioDismissed = 1 WHERE id = :id")
    suspend fun dismissFromStudioById(id: String)

    @Query(
        """
        UPDATE active_jobs
        SET
            dismissed = CASE WHEN status IN ('COMPLETED', 'CANCELLED_PARTIAL') THEN 1 ELSE dismissed END,
            dismissedAtFinishedCount = CASE WHEN status IN ('COMPLETED', 'CANCELLED_PARTIAL') THEN finished ELSE dismissedAtFinishedCount END,
            studioDismissed = 1
        WHERE status IN ('COMPLETED', 'CANCELLED_PARTIAL', 'FAILED', 'EXPIRED') AND dismissed = 0
        """,
    )
    suspend fun dismissCompleted()

    @Query("DELETE FROM active_jobs WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM active_jobs")
    suspend fun deleteAll()
}

@Database(
    entities = [
        PromptHistoryEntity::class,
        ModelDefaultsEntity::class,
        SavedImageEntity::class,
        ActiveJobEntity::class,
        AssetFavoriteEntity::class,
    ],
    version = 12,
    exportSchema = true,
)
abstract class HordecraftDatabase : RoomDatabase() {
    abstract fun promptHistoryDao(): PromptHistoryDao
    abstract fun modelDefaultsDao(): ModelDefaultsDao
    abstract fun savedImageDao(): SavedImageDao
    abstract fun activeJobDao(): ActiveJobDao
    abstract fun assetFavoriteDao(): AssetFavoriteDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE active_jobs ADD COLUMN dismissed INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE active_jobs ADD COLUMN dismissedAtFinishedCount INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE active_jobs ADD COLUMN warningsJson TEXT NOT NULL DEFAULT '[]'")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS asset_favorites (
                        id TEXT NOT NULL PRIMARY KEY,
                        type TEXT NOT NULL,
                        modelId INTEGER NOT NULL,
                        modelVersionId INTEGER NOT NULL,
                        name TEXT NOT NULL,
                        assetName TEXT NOT NULL,
                        versionLabel TEXT NOT NULL,
                        baseModel TEXT NOT NULL,
                        strengthModel REAL NOT NULL,
                        strengthClip REAL NOT NULL,
                        triggerText TEXT NOT NULL,
                        sourceUrl TEXT NOT NULL,
                        createdAtMillis INTEGER NOT NULL,
                        sortOrder INTEGER NOT NULL DEFAULT 0,
                        isAvailable INTEGER NOT NULL DEFAULT 1
                    )
                    """.trimIndent(),
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE asset_favorites ADD COLUMN isNsfw INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE prompt_history ADD COLUMN requestJson TEXT NOT NULL DEFAULT '{}'")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE prompt_history ADD COLUMN styleId TEXT")
                db.execSQL("ALTER TABLE prompt_history ADD COLUMN rawPrompt TEXT")
                db.execSQL("ALTER TABLE prompt_history ADD COLUMN rawNegativePrompt TEXT")
                db.execSQL("ALTER TABLE saved_images ADD COLUMN styleId TEXT")
                db.execSQL("ALTER TABLE saved_images ADD COLUMN styleName TEXT")
                db.execSQL("ALTER TABLE saved_images ADD COLUMN rawPrompt TEXT")
                db.execSQL("ALTER TABLE saved_images ADD COLUMN rawNegativePrompt TEXT")
                db.execSQL("ALTER TABLE active_jobs ADD COLUMN styleId TEXT")
                db.execSQL("ALTER TABLE active_jobs ADD COLUMN styleName TEXT")
                db.execSQL("ALTER TABLE active_jobs ADD COLUMN rawPrompt TEXT")
                db.execSQL("ALTER TABLE active_jobs ADD COLUMN rawNegativePrompt TEXT")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS index_saved_images_createdAtMillis ON saved_images(createdAtMillis)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_saved_images_isFavorite_createdAtMillis ON saved_images(isFavorite, createdAtMillis)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_saved_images_generationId ON saved_images(generationId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_active_jobs_status_dismissed ON active_jobs(status, dismissed)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_active_jobs_createdAtMillis ON active_jobs(createdAtMillis)")
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE saved_images ADD COLUMN apiNsfw INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE saved_images ADD COLUMN nsfwOverride INTEGER")
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE active_jobs ADD COLUMN studioDismissed INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE active_jobs ADD COLUMN authSource TEXT NOT NULL DEFAULT 'user'")
            }
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE asset_favorites ADD COLUMN displayInStudio INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun build(context: Context): HordecraftDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                HordecraftDatabase::class.java,
                "hordeslop_studio.db",
            ).addMigrations(
                MIGRATION_1_2,
                MIGRATION_2_3,
                MIGRATION_3_4,
                MIGRATION_4_5,
                MIGRATION_5_6,
                MIGRATION_6_7,
                MIGRATION_7_8,
                MIGRATION_8_9,
                MIGRATION_9_10,
                MIGRATION_10_11,
                MIGRATION_11_12,
            )
                .fallbackToDestructiveMigration()
                .build()
    }
}
