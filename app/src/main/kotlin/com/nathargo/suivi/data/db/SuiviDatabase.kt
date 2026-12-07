package com.nathargo.suivi.data.db

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "daily_stats")
data class DailyStatsEntity(
    @PrimaryKey val date: String,
    val steps: Int,
    val distanceKm: Double,
    val grossKcal: Double,
    val netKcal: Double,
    val bmrKcal: Double,
    val provenance: String,
    val updatedAtMillis: Long,
)

@Dao
interface DailyStatsDao {

    @Upsert
    suspend fun upsert(item: DailyStatsEntity)

    @Upsert
    suspend fun upsertAll(items: List<DailyStatsEntity>)

    @Query("SELECT * FROM daily_stats WHERE date BETWEEN :from AND :to ORDER BY date")
    suspend fun between(from: String, to: String): List<DailyStatsEntity>

    @Query("SELECT * FROM daily_stats WHERE date BETWEEN :from AND :to ORDER BY date")
    fun observeBetween(from: String, to: String): Flow<List<DailyStatsEntity>>

    @Query("SELECT * FROM daily_stats WHERE date = :date")
    suspend fun byDate(date: String): DailyStatsEntity?

    @Query("DELETE FROM daily_stats WHERE date = :date")
    suspend fun deleteByDate(date: String)
}

/** Session d'activité importée de Health Connect (course, vélo, muscu…). */
@Entity(tableName = "activity_sessions")
data class ActivitySessionEntity(
    /** metadata.id Health Connect : clé d'idempotence de l'import. */
    @PrimaryKey val id: String,
    val dataOrigin: String,
    val typeName: String,
    val title: String,
    val startMillis: Long,
    val endMillis: Long,
    val day: String,
    val distanceKm: Double,
    val activeKcal: Double,
    val totalKcal: Double,
    val steps: Int,
    val avgSpeedKmh: Double,
)

@Dao
interface ActivitySessionDao {

    @Upsert
    suspend fun upsertAll(items: List<ActivitySessionEntity>)

    @Query("SELECT * FROM activity_sessions WHERE day = :day ORDER BY startMillis")
    fun observeDay(day: String): Flow<List<ActivitySessionEntity>>

    @Query("SELECT * FROM activity_sessions WHERE day BETWEEN :fromDay AND :toDay ORDER BY startMillis")
    fun observeBetweenDays(fromDay: String, toDay: String): Flow<List<ActivitySessionEntity>>

    @Query("SELECT * FROM activity_sessions ORDER BY startMillis DESC")
    fun observeAll(): Flow<List<ActivitySessionEntity>>

    @Query("SELECT * FROM activity_sessions WHERE id = :id")
    fun observeById(id: String): Flow<ActivitySessionEntity?>

    @Query("SELECT DISTINCT dataOrigin FROM activity_sessions ORDER BY dataOrigin")
    fun observeDataOrigins(): Flow<List<String>>
}

/**
 * Journal de synchro : une ligne par donnée synchronisée depuis Health Connect
 * (par type et par journée, provenance tracée — CDC §0.1).
 */
@Entity(tableName = "sync_records")
data class SyncRecordEntity(
    /** Clé d'idempotence : type + journée (agrégats) ou type + id de session. */
    @PrimaryKey val uid: String,
    val type: String,
    val day: String,
    val startMillis: Long,
    val endMillis: Long,
    val valueText: String,
    val dataOrigin: String,
)

@Dao
interface SyncRecordDao {

    @Upsert
    suspend fun upsertAll(items: List<SyncRecordEntity>)

    @Query(
        "SELECT * FROM sync_records " +
            "WHERE (:type IS NULL OR type = :type) " +
            "AND (:day IS NULL OR day = :day) " +
            "AND (:dataOrigin IS NULL OR dataOrigin = :dataOrigin) " +
            "ORDER BY startMillis DESC LIMIT 300",
    )
    fun observe(type: String?, day: String?, dataOrigin: String?): Flow<List<SyncRecordEntity>>

    @Query("SELECT DISTINCT day FROM sync_records ORDER BY day DESC LIMIT 90")
    fun observeDays(): Flow<List<String>>

    @Query("SELECT DISTINCT dataOrigin FROM sync_records ORDER BY dataOrigin")
    fun observeDataOrigins(): Flow<List<String>>

    @Query("DELETE FROM sync_records")
    suspend fun clear()
}

/**
 * Mesure de composition corporelle saisie dans l'app (bouton + de l'écran
 * Données corporelles) : horodatée, modifiable, historisée — alimente les
 * évolutions (type Basic-Fit) et l'en-tête (dernière mesure). Les types
 * officiels Santé Connect sont aussi écrits chez Santé Connect (poids, taille,
 * masse grasse, masse osseuse) ; muscle % et eau % restent locaux (pas de
 * conversion inventée vers un type officiel).
 */
@Entity(tableName = "body_measurements")
data class BodyMeasurementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMillis: Long,
    val weightKg: Double?,
    val heightCm: Double?,
    val bodyFatPercent: Double?,
    val musclePercent: Double?,
    val boneMassKg: Double?,
    val waterPercent: Double?,
    /** Vrai si les types officiels ont été écrits dans Santé Connect. */
    val writtenToHealthConnect: Boolean = false,
)

@Dao
interface BodyMeasurementDao {

    @Upsert
    suspend fun upsert(item: BodyMeasurementEntity): Long

    @Query("SELECT * FROM body_measurements ORDER BY timestampMillis DESC")
    fun observeAll(): Flow<List<BodyMeasurementEntity>>

    @Query("SELECT * FROM body_measurements WHERE id = :id")
    suspend fun byId(id: Long): BodyMeasurementEntity?

    @Query("DELETE FROM body_measurements WHERE id = :id")
    suspend fun delete(id: Long)
}

/**
 * Objectifs de l'utilisateur (ligne unique, id = 1) : journaliers d'activités
 * (pas, distance, énergie), jours de sport par semaine et cibles corporelles
 * (poids, masse grasse). Valeur 0 = objectif non défini (pas de rappel).
 */
@Entity(tableName = "objectives")
data class ObjectiveEntity(
    @PrimaryKey val id: Int = 1,
    val dailySteps: Int = 0,
    val dailyDistanceKm: Double = 0.0,
    val dailyKcal: Double = 0.0,
    val weeklySportDays: Int = 0,
    val targetWeightKg: Double = 0.0,
    val targetBodyFatPercent: Double = 0.0,
    val updatedAtMillis: Long = 0,
)

@Dao
interface ObjectiveDao {

    @Query("SELECT * FROM objectives WHERE id = 1")
    fun observe(): Flow<ObjectiveEntity?>

    @Query("SELECT * FROM objectives WHERE id = 1")
    suspend fun get(): ObjectiveEntity?

    @Upsert
    suspend fun upsert(item: ObjectiveEntity)
}

/**
 * Correction manuelle d'une ligne d'activité (laps de marche quotidienne ou
 * session importée) : l'utilisateur corrige horaire début/fin et distance,
 * l'app recalcule les calories avec la formule (fonctions pures du domaine).
 * Clé d'idempotence : uid stable de la ligne (SESSION|<id> ou LAP|<début>|<fin>).
 */
@Entity(tableName = "activity_overrides")
data class ActivityOverrideEntity(
    @PrimaryKey val uid: String,
    val day: String,
    val startMillis: Long,
    val endMillis: Long,
    val distanceKm: Double,
    val updatedAtMillis: Long,
)

@Dao
interface ActivityOverrideDao {

    @Upsert
    suspend fun upsert(item: ActivityOverrideEntity)

    @Query("SELECT * FROM activity_overrides WHERE day = :day")
    fun observeByDay(day: String): Flow<List<ActivityOverrideEntity>>

    @Query("DELETE FROM activity_overrides WHERE uid = :uid")
    suspend fun deleteByUid(uid: String)
}

@Database(
    entities = [
        DailyStatsEntity::class,
        ActivitySessionEntity::class,
        SyncRecordEntity::class,
        BodyMeasurementEntity::class,
        ObjectiveEntity::class,
        ActivityOverrideEntity::class,
    ],
    version = 5,
    exportSchema = false,
)
abstract class SuiviDatabase : RoomDatabase() {
    abstract fun dailyStatsDao(): DailyStatsDao
    abstract fun activitySessionDao(): ActivitySessionDao
    abstract fun syncRecordDao(): SyncRecordDao
    abstract fun bodyMeasurementDao(): BodyMeasurementDao
    abstract fun objectiveDao(): ObjectiveDao
    abstract fun activityOverrideDao(): ActivityOverrideDao
}
