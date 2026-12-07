package com.nathargo.suivi.data.sync

import com.nathargo.suivi.data.db.ActivitySessionDao
import com.nathargo.suivi.data.db.ActivitySessionEntity
import com.nathargo.suivi.data.healthconnect.ExerciseTypeMapper
import com.nathargo.suivi.data.healthconnect.HealthConnectRepository
import com.nathargo.suivi.domain.activity.ActivityType
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/** Lecture / écriture des sessions d'activité importées (Room). */
@Singleton
class ActivitySessionRepository @Inject constructor(
    private val dao: ActivitySessionDao,
) {
    fun observeDay(day: LocalDate): Flow<List<ActivitySessionEntity>> =
        dao.observeDay(day.toString())

    fun observeBetweenDays(from: LocalDate, to: LocalDate): Flow<List<ActivitySessionEntity>> =
        dao.observeBetweenDays(from.toString(), to.toString())

    fun observeAll(): Flow<List<ActivitySessionEntity>> = dao.observeAll()

    fun observeById(id: String): Flow<ActivitySessionEntity?> = dao.observeById(id)

    fun observeDataOrigins(): Flow<List<String>> = dao.observeDataOrigins()

    suspend fun upsertAll(items: List<ActivitySessionEntity>) = dao.upsertAll(items)

    fun typeOf(entity: ActivitySessionEntity): ActivityType =
        runCatching { ActivityType.valueOf(entity.typeName) }.getOrDefault(ActivityType.OTHER)

    /** Mapping session brute Health Connect → entité (jour en heure locale). */
    fun toEntity(
        session: HealthConnectRepository.SessionRaw,
        zone: ZoneId = ZoneId.systemDefault(),
    ): ActivitySessionEntity {
        val type = ExerciseTypeMapper.fromCode(session.exerciseTypeCode)
        return ActivitySessionEntity(
            id = session.id,
            dataOrigin = session.dataOrigin,
            typeName = type.name,
            title = session.title,
            startMillis = session.startMillis,
            endMillis = session.endMillis,
            day = Instant.ofEpochMilli(session.startMillis).atZone(zone).toLocalDate().toString(),
            distanceKm = session.distanceKm,
            activeKcal = session.activeKcal,
            totalKcal = session.totalKcal,
            steps = session.steps,
            avgSpeedKmh = session.avgSpeedKmh,
        )
    }
}
