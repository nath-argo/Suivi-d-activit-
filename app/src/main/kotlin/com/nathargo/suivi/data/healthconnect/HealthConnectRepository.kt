package com.nathargo.suivi.data.healthconnect

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.BasalMetabolicRateRecord
import androidx.health.connect.client.records.BloodGlucoseRecord
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.BoneMassRecord
import androidx.health.connect.client.records.BodyTemperatureRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ElevationGainedRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.records.HeightRecord
import androidx.health.connect.client.records.HydrationRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.PowerRecord
import androidx.health.connect.client.records.RespiratoryRateRecord
import androidx.health.connect.client.records.SpeedRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.units.Mass
import androidx.health.connect.client.units.Percentage
import androidx.health.connect.client.units.Length
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.nathargo.suivi.domain.history.DailyStats
import com.nathargo.suivi.domain.history.StatsProvenance
import com.nathargo.suivi.domain.history.TimedValue
import com.nathargo.suivi.domain.results.SourceHierarchy
import com.nathargo.suivi.log.SuiviLog
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/** Mesures corporelles les plus récentes de Health Connect (poids, taille, masse grasse). */
data class BodyMeasurements(
    val weightKg: Double?,
    val heightCm: Double?,
    val bodyFatPercent: Double?,
)

/**
 * Lecture seule Health Connect (V0.2, CDC §4.1) : historique pas / distance /
 * calories des autres apps du téléphone. Aucune écriture, aucune position GPS :
 * les données passées remplacent les estimations du téléphone sur les jours importés.
 */
@Singleton
class HealthConnectRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    /**
     * Périmètre de lecture validé par l'utilisateur (Activité, Constantes,
     * Données corporelles, Nutrition). Lecture seule ; les types non encore
     * exploités en V0.2 servent à la cartographie des sources (V1, CDC §4.6).
     */
    val requiredPermissions: Set<String> = setOf(
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(DistanceRecord::class),
        HealthPermission.getReadPermission(ExerciseSessionRecord::class),
        HealthPermission.getReadPermission(PowerRecord::class),
        HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class),
        HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class),
        HealthPermission.getReadPermission(SpeedRecord::class),
        HealthPermission.getReadPermission(ElevationGainedRecord::class),
        HealthPermission.getReadPermission(HeartRateRecord::class),
        HealthPermission.getReadPermission(RespiratoryRateRecord::class),
        HealthPermission.getReadPermission(BloodGlucoseRecord::class),
        HealthPermission.getReadPermission(OxygenSaturationRecord::class),
        HealthPermission.getReadPermission(BodyTemperatureRecord::class),
        HealthPermission.getReadPermission(BodyFatRecord::class),
        HealthPermission.getReadPermission(BasalMetabolicRateRecord::class),
        HealthPermission.getReadPermission(WeightRecord::class),
        HealthPermission.getReadPermission(HeightRecord::class),
        HealthPermission.getReadPermission(HydrationRecord::class),
    )

    fun isAvailable(): Boolean =
        HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE

    /**
     * Permissions essentielles au pipeline du jour (agrégats pas / distance /
     * calories, séances d'exercice, BMR) : la synchro ne doit être bloquée que
     * si l'une de celles-ci manque. Les autres (constantes vitales, puissance,
     * vitesse, altitude…) restent demandées mais sont optionnelles : certains
     * appareils ne les exposent pas comme types accorderables séparément, et
     * les exiger toutes produisait un faux « problème de synchro » alors que
     * tout ce qui est affichable côté Santé Connect est autorisé.
     */
    val essentialPermissions: Set<String> = setOf(
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(DistanceRecord::class),
        HealthPermission.getReadPermission(ExerciseSessionRecord::class),
        HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class),
        HealthPermission.getReadPermission(BasalMetabolicRateRecord::class),
    )

    /** Vrai si les permissions essentielles au pipeline du jour sont accordées. */
    suspend fun hasEssentialPermissions(): Boolean {
        if (!isAvailable()) return false
        return runCatching {
            HealthConnectClient.getOrCreate(context)
                .permissionController
                .getGrantedPermissions()
                .containsAll(essentialPermissions)
        }.onFailure {
            SuiviLog.e(TAG, "lecture des permissions Health Connect impossible", it)
        }.getOrDefault(false)
    }

    suspend fun hasAllPermissions(): Boolean {
        if (!isAvailable()) return false
        return runCatching {
            HealthConnectClient.getOrCreate(context)
                .permissionController
                .getGrantedPermissions()
                .containsAll(requiredPermissions)
        }.onFailure {
            SuiviLog.e(TAG, "lecture des permissions Health Connect impossible", it)
        }.getOrDefault(false)
    }

    /** Permissions réellement accordées (diagnostic affiché à l'utilisateur). */
    suspend fun grantedPermissions(): Set<String> {
        if (!isAvailable()) return emptySet()
        return runCatching {
            HealthConnectClient.getOrCreate(context)
                .permissionController
                .getGrantedPermissions()
        }.onFailure {
            SuiviLog.e(TAG, "lecture des permissions accordées impossible", it)
        }.getOrDefault(emptySet())
    }

    /**
     * Agrégats journaliers [from ; to] (inclus), une seule source de référence par
     * journée (D10 simplifié : Google Fit, puis hub Santé Connect, puis services
     * Google — jamais de somme de deux sources, jamais de double comptage).
     * Les erreurs par jour sont journalisées, jamais fatales.
     */
    suspend fun readDailyAggregates(from: LocalDate, to: LocalDate): List<DailyStats> {
        val client = HealthConnectClient.getOrCreate(context)
        val result = mutableListOf<DailyStats>()
        var date = from
        while (!date.isAfter(to)) {
            val timeRange = TimeRangeFilter.between(
                date.atStartOfDay(),
                date.plusDays(1).atStartOfDay(),
            )
            var chosen: DailyStats? = null
            for (origin in SourceHierarchy.WALKING_REFERENCE_ORIGINS) {
                // Agrégat principal : métriques essentielles uniquement.
                val aggregate = runCatching {
                    client.aggregate(
                        AggregateRequest(
                            metrics = setOf(
                                StepsRecord.COUNT_TOTAL,
                                DistanceRecord.DISTANCE_TOTAL,
                                TotalCaloriesBurnedRecord.ENERGY_TOTAL,
                                BasalMetabolicRateRecord.BASAL_CALORIES_TOTAL,
                            ),
                            timeRangeFilter = timeRange,
                            dataOriginFilter = setOf(DataOrigin(origin)),
                        ),
                    )
                }.onFailure {
                    SuiviLog.w(TAG, "agrégat Health Connect impossible pour $date ($origin) : ${it.message}")
                }.getOrNull()

                // Calories actives : lecture séparée et optionnelle — la
                // permission n'est pas accordable sur tous les appareils, et
                // un échec ne doit jamais priver le jour de ses pas/distance.
                val activeKcal = aggregate?.let {
                    runCatching {
                        client.aggregate(
                            AggregateRequest(
                                metrics = setOf(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL),
                                timeRangeFilter = timeRange,
                                dataOriginFilter = setOf(DataOrigin(origin)),
                            ),
                        )
                    }.getOrNull()?.get(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL)?.inKilocalories
                }

                if (aggregate != null) {
                    val steps = (aggregate[StepsRecord.COUNT_TOTAL] ?: 0L).toInt()
                    val distanceKm = aggregate[DistanceRecord.DISTANCE_TOTAL]?.inKilometers ?: 0.0
                    val totalKcal = aggregate[TotalCaloriesBurnedRecord.ENERGY_TOTAL]?.inKilocalories
                    val basalKcal = aggregate[BasalMetabolicRateRecord.BASAL_CALORIES_TOTAL]?.inKilocalories ?: 0.0
                    // Repli quand les calories actives ne sont pas publiées :
                    // net = total − basal (jamais négatif).
                    val netKcal = activeKcal
                        ?: totalKcal?.let { (it - basalKcal).coerceAtLeast(0.0) }
                        ?: 0.0
                    if (steps > 0 || distanceKm > 0.0 || netKcal > 0.0 || basalKcal > 0.0) {
                        chosen = DailyStats(
                            date = date,
                            steps = steps,
                            distanceKm = distanceKm,
                            grossKcal = totalKcal ?: (netKcal + basalKcal),
                            netKcal = netKcal,
                            bmrKcal = basalKcal,
                            provenance = StatsProvenance.HEALTH_CONNECT,
                        )
                        break
                    }
                }
            }
            if (chosen != null) {
                result.add(chosen)
            } else {
                SuiviLog.i(TAG, "aucune source de référence pour $date (jour ignoré, pas de somme)")
            }
            date = date.plusDays(1)
        }
        SuiviLog.i(TAG, "agrégats Health Connect lus : ${result.size} jours entre $from et $to")
        return result
    }

    /**
     * Dernières mesures corporelles (poids, taille, masse grasse) sur 1 an.
     * Chaque type est lu indépendamment : un échec ne bloque pas les autres.
     */
    suspend fun readLatestBodyMeasurements(): BodyMeasurements? {
        return runCatching {
            val client = HealthConnectClient.getOrCreate(context)
            val end = Instant.now()
            val filter = TimeRangeFilter.between(end.minus(365, ChronoUnit.DAYS), end)
            val weight = runCatching {
                client.readRecords(ReadRecordsRequest(WeightRecord::class, timeRangeFilter = filter))
                    .records.maxByOrNull { it.time }
            }.onFailure { SuiviLog.w(TAG, "lecture poids impossible : ${it.message}") }.getOrNull()
            val height = runCatching {
                client.readRecords(ReadRecordsRequest(HeightRecord::class, timeRangeFilter = filter))
                    .records.maxByOrNull { it.time }
            }.onFailure { SuiviLog.w(TAG, "lecture taille impossible : ${it.message}") }.getOrNull()
            val bodyFat = runCatching {
                client.readRecords(ReadRecordsRequest(BodyFatRecord::class, timeRangeFilter = filter))
                    .records.maxByOrNull { it.time }
            }.onFailure { SuiviLog.w(TAG, "lecture masse grasse impossible : ${it.message}") }.getOrNull()
            BodyMeasurements(
                weightKg = weight?.weight?.inKilograms,
                heightCm = height?.height?.inMeters?.times(100.0),
                bodyFatPercent = bodyFat?.percentage?.value,
            )
        }.onFailure {
            SuiviLog.e(TAG, "lecture des mesures corporelles Health Connect impossible", it)
        }.getOrNull()
    }

    /** Session brute avec ses agrégats par plage horaire (lecture seule). */
    data class SessionRaw(
        val id: String,
        val dataOrigin: String,
        val exerciseTypeCode: Int,
        val title: String,
        val startMillis: Long,
        val endMillis: Long,
        val distanceKm: Double,
        val activeKcal: Double,
        val totalKcal: Double,
        val steps: Int,
        val avgSpeedKmh: Double,
    )

    /**
     * Sessions d'activité [from ; to] inclus, avec distance / calories / pas
     * agrégés sur la plage de chaque session. Un échec d'agrégat laisse tomber
     * la session sans casser l'import (jamais fatal).
     */
    suspend fun readSessions(from: LocalDate, to: LocalDate): List<SessionRaw> {
        val client = HealthConnectClient.getOrCreate(context)
        val start = from.atStartOfDay()
        val end = to.plusDays(1).atStartOfDay()
        val sessions = runCatching {
            client.readRecords(
                ReadRecordsRequest(ExerciseSessionRecord::class, timeRangeFilter = TimeRangeFilter.between(start, end)),
            ).records
        }.onFailure {
            SuiviLog.e(TAG, "lecture des sessions Health Connect impossible", it)
        }.getOrDefault(emptyList())

        return sessions.mapNotNull { session ->
            runCatching {
                val aggregate = client.aggregate(
                    AggregateRequest(
                        metrics = setOf(
                            StepsRecord.COUNT_TOTAL,
                            DistanceRecord.DISTANCE_TOTAL,
                            ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL,
                            TotalCaloriesBurnedRecord.ENERGY_TOTAL,
                        ),
                        timeRangeFilter = TimeRangeFilter.between(session.startTime, session.endTime),
                        dataOriginFilter = setOf(session.metadata.dataOrigin),
                    ),
                )
                val distanceKm = aggregate[DistanceRecord.DISTANCE_TOTAL]?.inKilometers ?: 0.0
                val activeKcal = aggregate[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.inKilocalories ?: 0.0
                val totalKcal = aggregate[TotalCaloriesBurnedRecord.ENERGY_TOTAL]?.inKilocalories ?: 0.0
                val steps = (aggregate[StepsRecord.COUNT_TOTAL] ?: 0L).toInt()
                val durationMinutes =
                    (session.endTime.toEpochMilli() - session.startTime.toEpochMilli()) / 60000.0
                SessionRaw(
                    id = session.metadata.id,
                    dataOrigin = session.metadata.dataOrigin.packageName,
                    exerciseTypeCode = session.exerciseType,
                    title = session.title ?: "",
                    startMillis = session.startTime.toEpochMilli(),
                    endMillis = session.endTime.toEpochMilli(),
                    distanceKm = distanceKm,
                    activeKcal = activeKcal,
                    totalKcal = totalKcal,
                    steps = steps,
                    avgSpeedKmh = if (durationMinutes > 0.0 && distanceKm > 0.0) {
                        distanceKm / (durationMinutes / 60.0)
                    } else {
                        0.0
                    },
                )
            }.onFailure { failure ->
                SuiviLog.w(TAG, "agrégat de session impossible (${session.metadata.id}) : ${failure.message}")
            }.getOrNull()
        }
    }

    /** Plage d'un enregistrement brut avec sa valeur. */
    data class SpanRaw(
        val startMillis: Long,
        val endMillis: Long,
        val value: Double,
        val dataOrigin: String,
    )

    /** Timeline brute d'une journée : pas, distance, calories actives et totales. */
    data class DayTimeline(
        val stepSpans: List<SpanRaw> = emptyList(),
        val distanceSpans: List<SpanRaw> = emptyList(),
        val activeCalorieSpans: List<SpanRaw> = emptyList(),
        val totalCalorieSpans: List<SpanRaw> = emptyList(),
    )

    /**
     * Enregistrements bruts d'une journée (pour les barres horaires et les laps
     * de pas de la vue Jour). Chaque type est lu indépendamment, jamais fatal.
     *
     * Pagination complète obligatoire : readRecords ne retourne qu'une page
     * (triée par heure croissante). Sans pagination, les types publiés en petits
     * enregistrements nombreux (calories actives de Google Fit) s'arrêtaient en
     * début de journée — le graphe calories ne montrait que 0 h → 6 h environ.
     */
    suspend fun readDayTimeline(date: LocalDate): DayTimeline {
        val client = HealthConnectClient.getOrCreate(context)
        val filter = TimeRangeFilter.between(date.atStartOfDay(), date.plusDays(1).atStartOfDay())

        suspend fun <T : androidx.health.connect.client.records.Record> readSpans(
            recordClass: kotlin.reflect.KClass<T>,
            startTimeOf: (T) -> java.time.Instant,
            endTimeOf: (T) -> java.time.Instant,
            valueOf: (T) -> Double,
        ): List<SpanRaw> = runCatching {
            val result = mutableListOf<SpanRaw>()
            var token: String? = null
            var pages = 0
            do {
                val response = client.readRecords(
                    ReadRecordsRequest(recordClass, timeRangeFilter = filter, pageToken = token),
                )
                response.records.forEach { record ->
                    result += SpanRaw(
                        startMillis = startTimeOf(record).toEpochMilli(),
                        endMillis = endTimeOf(record).toEpochMilli(),
                        value = valueOf(record),
                        dataOrigin = record.metadata.dataOrigin.packageName,
                    )
                }
                token = response.pageToken
                pages += 1
            } while (token != null && pages < 100)
            val lastEnd = result.maxOfOrNull { Instant.ofEpochMilli(it.endMillis).atZone(ZoneId.systemDefault()) }
            val lastEndText = lastEnd?.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")) ?: "—"
            SuiviLog.i(
                TAG,
                "timeline $date ${recordClass.simpleName} : ${result.size} enregistrements ($pages pages), dernière donnée : $lastEndText",
            )
            result
        }.onFailure {
            SuiviLog.w(TAG, "lecture timeline $date (${recordClass.simpleName}) impossible : ${it.message}")
        }.getOrDefault(emptyList())

        // Une seule source de référence pour la timeline du jour (D10 simplifié) :
        // les enregistrements des autres applications sont écartés pour que les
        // barres horaires correspondent aux totaux importés (jamais de somme).
        fun List<SpanRaw>.singleReference(): List<SpanRaw> {
            val reference = com.nathargo.suivi.domain.results.SourceHierarchy.pickOrigin(map { it.dataOrigin }.toSet())
            return if (reference == null) this else filter { it.dataOrigin == reference }
        }

        return DayTimeline(
            stepSpans = readSpans(StepsRecord::class, { it.startTime }, { it.endTime }, { it.count.toDouble() }).singleReference(),
            distanceSpans = readSpans(DistanceRecord::class, { it.startTime }, { it.endTime }, { it.distance.inKilometers }).singleReference(),
            activeCalorieSpans = readSpans(ActiveCaloriesBurnedRecord::class, { it.startTime }, { it.endTime }, { it.energy.inKilocalories }).singleReference(),
            totalCalorieSpans = readSpans(TotalCaloriesBurnedRecord::class, { it.startTime }, { it.endTime }, { it.energy.inKilocalories }).singleReference(),
        )
    }

    /** Provenances (dataOrigin) ayant écrit des pas sur les [days] derniers jours. */
    suspend fun readStepDataOrigins(days: Int): List<String> {
        val end = Instant.now()
        val filter = TimeRangeFilter.between(end.minus(days.toLong(), ChronoUnit.DAYS), end)
        return runCatching {
            HealthConnectClient.getOrCreate(context)
                .readRecords(ReadRecordsRequest(StepsRecord::class, timeRangeFilter = filter))
                .records
                .map { it.metadata.dataOrigin.packageName }
                .distinct()
                .sorted()
        }.onFailure {
            SuiviLog.w(TAG, "lecture des provenances impossible : ${it.message}")
        }.getOrDefault(emptyList())
    }

    /** Permissions d'écriture des données corporelles (saisie utilisateur, écran Données corporelles). */
    val bodyWritePermissions: Set<String> = setOf(
        HealthPermission.getWritePermission(WeightRecord::class),
        HealthPermission.getWritePermission(HeightRecord::class),
        HealthPermission.getWritePermission(BodyFatRecord::class),
        HealthPermission.getWritePermission(BoneMassRecord::class),
    )

    /** Mesure corporelle à écrire dans Santé Connect (types officiels uniquement). */
    data class BodyEntry(
        val timestampMillis: Long,
        val weightKg: Double?,
        val heightCm: Double?,
        val bodyFatPercent: Double?,
        val boneMassKg: Double?,
    )

    /** Résultat d'écriture : types écrits vs types sans permission. */
    data class BodyWriteResult(
        val written: List<String>,
        val skipped: List<String>,
    )

    /**
     * Écriture des types officiels disponibles dans Santé Connect. Chaque type
     * est écrit indépendamment : sans permission pour un type, il est signalé
     * comme ignoré (jamais de plantage, jamais de conversion inventée).
     *
     * @param idBase base stable du clientRecordId (idéalement l'id Room de la
     *   mesure, ex. "suivi-body-3") : modifier une mesure — même en changeant
     *   sa date — met alors à jour les mêmes enregistrements Santé Connect au
     *   lieu d'en créer de nouveaux (jamais de doublon, CDC §0.1). Sans idBase,
     *   repli sur l'horodatage (comportement historique).
     */
    suspend fun writeBodyEntry(entry: BodyEntry, idBase: String? = null): BodyWriteResult {
        val client = HealthConnectClient.getOrCreate(context)
        val granted = runCatching { client.permissionController.getGrantedPermissions() }
            .onFailure { SuiviLog.w(TAG, "lecture des permissions impossible : ${it.message}") }
            .getOrDefault(emptySet())
        val zone = ZoneId.systemDefault().rules.getOffset(Instant.ofEpochMilli(entry.timestampMillis))
        val written = mutableListOf<String>()
        val skipped = mutableListOf<String>()

        /** clientRecordId stable par type : traçabilité et dédoublonnage possible. */
        val recordIdBase = idBase ?: "suivi-body-${entry.timestampMillis}"
        fun metadataFor(label: String) = Metadata.manualEntry(
            "$recordIdBase-${label.lowercase(Locale.FRENCH)}",
        )

        suspend fun <T : androidx.health.connect.client.records.Record> write(
            label: String,
            permission: String,
            record: () -> T,
        ) {
            if (!granted.contains(permission)) {
                skipped.add(label)
                return
            }
            runCatching { client.insertRecords(listOf(record())) }
                .onSuccess { written.add(label) }
                .onFailure { SuiviLog.w(TAG, "écriture $label impossible : ${it.message}") }
                .onFailure { skipped.add(label) }
        }

        entry.weightKg?.let { kg ->
            write("Poids", HealthPermission.getWritePermission(WeightRecord::class)) {
                WeightRecord(
                    time = Instant.ofEpochMilli(entry.timestampMillis),
                    zoneOffset = zone,
                    weight = Mass.kilograms(kg),
                    metadata = metadataFor("poids"),
                )
            }
        }
        entry.heightCm?.let { cm ->
            write("Taille", HealthPermission.getWritePermission(HeightRecord::class)) {
                HeightRecord(
                    time = Instant.ofEpochMilli(entry.timestampMillis),
                    zoneOffset = zone,
                    height = Length.meters(cm / 100.0),
                    metadata = metadataFor("taille"),
                )
            }
        }
        entry.bodyFatPercent?.let { pct ->
            write("Masse grasse", HealthPermission.getWritePermission(BodyFatRecord::class)) {
                BodyFatRecord(
                    time = Instant.ofEpochMilli(entry.timestampMillis),
                    zoneOffset = zone,
                    percentage = Percentage(pct),
                    metadata = metadataFor("masse grasse"),
                )
            }
        }
        entry.boneMassKg?.let { kg ->
            write("Masse osseuse", HealthPermission.getWritePermission(BoneMassRecord::class)) {
                BoneMassRecord(
                    time = Instant.ofEpochMilli(entry.timestampMillis),
                    zoneOffset = zone,
                    mass = Mass.kilograms(kg),
                    metadata = metadataFor("masse osseuse"),
                )
            }
        }
        return BodyWriteResult(written = written, skipped = skipped)
    }

    /** Totaux écrits par chaque source (dataOrigin) — écran Sources (CDC §4.6). */
    data class SourceTotals(
        val dataOrigin: String,
        val steps: Long,
        val distanceKm: Double,
        val activeKcal: Double,
        val totalKcal: Double,
        val recordCount: Int,
        val lastWriteMillis: Long,
    )

    /**
     * Totaux écrits par chaque application pour une journée civile (minuit
     * local → minuit local), calculés avec l'API d'agrégation de Santé Connect
     * restreinte à une origine : même sémantique de fusion des enregistrements
     * qui se chevauchent que l'application Santé Connect elle-même (les sommes
     * brutes d'enregistrements surestimeraient — intervalles doublés).
     * Le nombre d'enregistrements et la dernière écriture viennent des
     * enregistrements bruts du jour (l'agrégation ne les expose pas).
     */
    suspend fun readSourceTotalsForDay(date: LocalDate): List<SourceTotals> {
        val zone = ZoneId.systemDefault()
        val start = date.atStartOfDay(zone).toInstant()
        val end = date.plusDays(1).atStartOfDay(zone).toInstant()
        val timeRange = TimeRangeFilter.between(start, end)
        val client = HealthConnectClient.getOrCreate(context)

        class Acc {
            var count: Int = 0
            var last: Long = 0L
        }
        val raw = LinkedHashMap<String, Acc>()

        suspend fun <T : androidx.health.connect.client.records.Record> scan(
            recordClass: kotlin.reflect.KClass<T>,
        ) {
            runCatching {
                client.readRecords(ReadRecordsRequest(recordClass, timeRangeFilter = timeRange)).records
            }.onFailure {
                SuiviLog.w(TAG, "lecture sources (${recordClass.simpleName}) impossible : ${it.message}")
            }.getOrDefault(emptyList()).forEach { record ->
                val entry = raw.getOrPut(record.metadata.dataOrigin.packageName) { Acc() }
                entry.count += 1
                entry.last = maxOf(entry.last, record.metadata.lastModifiedTime.toEpochMilli())
            }
        }

        scan(StepsRecord::class)
        scan(DistanceRecord::class)
        scan(ActiveCaloriesBurnedRecord::class)
        scan(TotalCaloriesBurnedRecord::class)

        return raw.map { (origin, entry) ->
            val aggregate = runCatching {
                client.aggregate(
                    AggregateRequest(
                        metrics = setOf(
                            StepsRecord.COUNT_TOTAL,
                            DistanceRecord.DISTANCE_TOTAL,
                            ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL,
                            TotalCaloriesBurnedRecord.ENERGY_TOTAL,
                        ),
                        timeRangeFilter = timeRange,
                        dataOriginFilter = setOf(DataOrigin(origin)),
                    ),
                )
            }.onFailure {
                SuiviLog.w(TAG, "agrégat sources ($origin, $date) impossible : ${it.message}")
            }.getOrNull()

            val activeKcal = aggregate?.get(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL)?.inKilocalories ?: 0.0
            val totalKcal = aggregate?.get(TotalCaloriesBurnedRecord.ENERGY_TOTAL)?.inKilocalories ?: 0.0
            SourceTotals(
                dataOrigin = origin,
                steps = aggregate?.get(StepsRecord.COUNT_TOTAL) ?: 0L,
                distanceKm = aggregate?.get(DistanceRecord.DISTANCE_TOTAL)?.inKilometers ?: 0.0,
                activeKcal = activeKcal,
                totalKcal = totalKcal,
                recordCount = entry.count,
                lastWriteMillis = entry.last,
            )
        }.sortedByDescending { it.steps + (it.distanceKm * 1000) + (it.totalKcal * 10) }
    }

    /**
     * Résultat du test de fusion des pas (CDC D8) : un enregistrement de pas
     * de test chevauchant une fenêtre déjà occupée par le téléphone est écrit
     * puis supprimé ; le total de la fenêtre avant/après révèle si Santé
     * Connect additionne ou fusionne les enregistrements qui se recouvrent.
     */
    data class StepsFusionProbe(
        val windowStartMillis: Long,
        val windowEndMillis: Long,
        val stepsBefore: Long,
        val probeSteps: Int,
        val stepsAfter: Long,
        val stepsAfterCleanup: Long,
    ) {
        /** Interprétation : addition, fusion (déduplication) ou partiel. */
        val interpretation: String
            get() = when {
                stepsAfter >= stepsBefore + probeSteps ->
                    "ADDITION — les enregistrements qui se chevauchent s'additionnent"
                stepsAfter <= stepsBefore ->
                    "FUSION — le chevauchement est dédupliqué (pas d'addition)"
                else ->
                    "PARTIEL — somme intermédiaire (${stepsAfter - stepsBefore} pas pris en compte sur $probeSteps)"
            }

        /** Vrai si l'enregistrement de test a bien été retiré après lecture. */
        val cleanupOk: Boolean get() = stepsAfterCleanup <= stepsBefore
    }

    /** Permission d'écriture des pas (test de fusion D8, écran Sources). */
    val stepsWritePermissions: Set<String> =
        setOf(HealthPermission.getWritePermission(StepsRecord::class))

    /** Vrai si la permission d'écriture des pas est déjà accordée. */
    suspend fun hasStepsWritePermission(): Boolean = runCatching {
        HealthConnectClient.getOrCreate(context)
            .permissionController
            .getGrantedPermissions()
    }.onFailure { SuiviLog.w(TAG, "lecture permissions écriture impossible : ${it.message}") }
        .getOrDefault(emptySet())
        .containsAll(stepsWritePermissions)

    /**
     * Test de fusion des pas (CDC D8/D10, décision d'écriture V3) : cible la
     * fenêtre de pas la plus fournie du jour, y écrit [probeSteps] pas de test
     * (provenance = cette app), relit le total de la fenêtre, supprime le
     * sonde, relit encore. Retourne null si aucune donnée de pas ce jour.
     */
    suspend fun runStepsFusionProbe(probeSteps: Int = 500): StepsFusionProbe? {
        val client = HealthConnectClient.getOrCreate(context)
        val today = LocalDate.now()
        val dayFilter = TimeRangeFilter.between(today.atStartOfDay(), today.plusDays(1).atStartOfDay())

        // Fenêtre cible : l'enregistrement de pas le plus fourni du jour.
        val target = runCatching {
            client.readRecords(ReadRecordsRequest(StepsRecord::class, timeRangeFilter = dayFilter))
                .records
                .maxByOrNull { it.count }
        }.onFailure { SuiviLog.w(TAG, "repérage fenêtre D8 impossible : ${it.message}") }
            .getOrNull()
            ?: return null

        val windowFilter = TimeRangeFilter.between(target.startTime, target.endTime)

        suspend fun windowSteps(): Long = runCatching {
            client.readRecords(ReadRecordsRequest(StepsRecord::class, timeRangeFilter = windowFilter))
                .records.sumOf { it.count.toLong() }
        }.onFailure { SuiviLog.w(TAG, "lecture fenêtre D8 impossible : ${it.message}") }
            .getOrDefault(0L)

        val before = windowSteps()

        val probeMetadata = Metadata.manualEntry("suivi-fusion-probe-d8-${System.currentTimeMillis()}")
        val zoneOffset = ZoneId.systemDefault().rules.getOffset(target.startTime)
        val probeRecord = StepsRecord(
            startTime = target.startTime,
            startZoneOffset = zoneOffset,
            endTime = target.endTime,
            endZoneOffset = zoneOffset,
            count = probeSteps.toLong(),
            metadata = probeMetadata,
        )
        val insertedIds = runCatching {
            client.insertRecords(listOf(probeRecord)).recordIdsList
        }
            .onFailure { SuiviLog.w(TAG, "écriture sonde D8 impossible : ${it.message}") }
            .getOrNull()
            ?: return null

        val after = windowSteps()

        // Nettoyage : la sonde est retirée pour ne pas polluer les totaux.
        runCatching { client.deleteRecords(StepsRecord::class, insertedIds, emptyList()) }
            .onFailure { SuiviLog.w(TAG, "suppression sonde D8 impossible : ${it.message}") }
        val afterCleanup = windowSteps()

        val probe = StepsFusionProbe(
            windowStartMillis = target.startTime.toEpochMilli(),
            windowEndMillis = target.endTime.toEpochMilli(),
            stepsBefore = before,
            probeSteps = probeSteps,
            stepsAfter = after,
            stepsAfterCleanup = afterCleanup,
        )
        SuiviLog.i(TAG, "test fusion D8 : $probe")
        return probe
    }

    /**
     * Échantillons de vitesse (km/h) sur une fenêtre, aplatis depuis les
     * SpeedRecord (chaque enregistrement porte une liste d'échantillons
     * horodatés) — profil de vitesse d'une session.
     */
    suspend fun readSpeedSeries(from: Instant, to: Instant): List<TimedValue> =
        runCatching {
            val filter = TimeRangeFilter.between(from, to)
            val records = HealthConnectClient.getOrCreate(context)
                .readRecords(ReadRecordsRequest(SpeedRecord::class, timeRangeFilter = filter))
                .records
            records.flatMap { record ->
                record.samples.map { sample ->
                    TimedValue(
                        startMillis = sample.time.toEpochMilli(),
                        endMillis = sample.time.toEpochMilli(),
                        value = sample.speed.inKilometersPerHour,
                        origin = record.metadata.dataOrigin.packageName,
                    )
                }
            }.sortedBy { it.startMillis }
        }.onFailure { SuiviLog.w(TAG, "lecture vitesse impossible : ${it.message}") }
            .getOrDefault(emptyList())

    /**
     * Tranches de dénivelé positif (m) sur une fenêtre (ElevationGainedRecord).
     * Limite SDK 1.1.0 : pas de profil d'altitude continu — le D+ seulement.
     */
    suspend fun readElevationSlices(from: Instant, to: Instant): List<TimedValue> =
        runCatching {
            val filter = TimeRangeFilter.between(from, to)
            HealthConnectClient.getOrCreate(context)
                .readRecords(ReadRecordsRequest(ElevationGainedRecord::class, timeRangeFilter = filter))
                .records
                .map { record ->
                    TimedValue(
                        startMillis = record.startTime.toEpochMilli(),
                        endMillis = record.endTime.toEpochMilli(),
                        value = record.elevation.inMeters,
                        origin = record.metadata.dataOrigin.packageName,
                    )
                }
                .sortedBy { it.startMillis }
        }.onFailure { SuiviLog.w(TAG, "lecture dénivelé impossible : ${it.message}") }
            .getOrDefault(emptyList())

    private companion object {
        const val TAG = "HealthConnect"
    }
}
