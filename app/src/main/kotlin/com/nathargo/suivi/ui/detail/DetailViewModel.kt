package com.nathargo.suivi.ui.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nathargo.suivi.data.db.ActivitySessionEntity
import com.nathargo.suivi.data.healthconnect.HealthConnectRepository
import com.nathargo.suivi.data.profile.ProfileRepository
import com.nathargo.suivi.data.results.DailyResultsRepository
import com.nathargo.suivi.data.sync.ActivitySessionRepository
import com.nathargo.suivi.domain.activity.ActivityType
import com.nathargo.suivi.domain.calories.WalkingCalories
import com.nathargo.suivi.domain.history.CalendarGrid
import com.nathargo.suivi.domain.history.Period
import com.nathargo.suivi.domain.history.StatMetric
import com.nathargo.suivi.domain.history.StatsAggregation
import com.nathargo.suivi.domain.history.Timeline
import com.nathargo.suivi.domain.history.TimedValue
import com.nathargo.suivi.domain.model.Profile
import com.nathargo.suivi.domain.results.Consolidation
import com.nathargo.suivi.domain.results.DailyResult
import com.nathargo.suivi.domain.results.valueOf
import com.nathargo.suivi.domain.steps.StepLaps
import com.nathargo.suivi.domain.steps.StepMetrics
import com.nathargo.suivi.log.SuiviLog
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/** Ligne de total sous un graphique semaine / mois / année. */
data class DayRow(
    val label: String,
    val valueText: String,
    val hasData: Boolean,
    /** Drill-down : date à ouvrir (jour) ou 1er du mois (année). */
    val drillDate: LocalDate,
)

/** Session / segment affiché sous la vue Jour (calories ou distance). */
data class SessionRow(
    val sessionId: String?,
    val label: String,
    val type: ActivityType,
    val timeRangeText: String,
    val valueText: String,
    val steps: Int,
    val avgSpeedKmh: Double,
    val origin: String,
)

/**
 * Lap de pas de la vue Jour, enrichi pour l'affichage : distance mesurée
 * (sinon estimée via la foulée) et calories nettes recalculées depuis la
 * vitesse réelle du lap (cf. WalkingCalories.netLap, CDC D7).
 */
data class DayLap(
    val startMillis: Long,
    val endMillis: Long,
    val steps: Int,
    val origin: String,
    val distanceKm: Double,
    /** Vrai si la distance vient des enregistrements mesurés (non estimée). */
    val distanceMeasured: Boolean,
    val netKcal: Double,
)

/** Contenu spécifique à la vue Jour : barres horaires + laps + sessions. */
data class DayDetail(
    val hourly: List<Timeline.SlotBucket>,
    val hourlyNote: String?,
    val laps: List<DayLap>,
    val sessions: List<SessionRow>,
    val phoneWalkText: String?,
)

data class DetailUiState(
    val metric: StatMetric = StatMetric.STEPS,
    val period: Period = Period.DAY,
    val anchor: LocalDate = LocalDate.now(),
    /** Vrai tant que les données de la période demandée ne sont pas arrivées. */
    val loading: Boolean = true,
    val buckets: List<StatsAggregation.Bucket> = emptyList(),
    val isHourly: Boolean = false,
    val total: Double = 0.0,
    val averagePerDay: Double = 0.0,
    val rangeLabel: String = "",
    val caloriesBreakdown: CaloriesBreakdown? = null,
    val provenances: Set<String> = emptySet(),
    val calendarWeeks: List<List<LocalDate?>>? = null,
    val calendarValues: Map<LocalDate, Double> = emptyMap(),
    val dayRows: List<DayRow> = emptyList(),
    val dayDetail: DayDetail? = null,
    val canPopDrill: Boolean = false,
)

/** Identité d'un graphique pour l'animation de transition. */
data class ChartKey(
    val metric: StatMetric,
    val period: Period,
    val anchor: LocalDate,
)

data class CaloriesBreakdown(
    val bmrKcal: Double,
    val activeNetKcal: Double,
    val activeGrossKcal: Double,
)

private data class NavState(
    val period: Period = Period.DAY,
    val anchor: LocalDate = LocalDate.now(),
    val stack: List<Pair<Period, LocalDate>> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    dailyResultsRepository: DailyResultsRepository,
    profileRepository: ProfileRepository,
    private val activitySessionRepository: ActivitySessionRepository,
    private val healthConnectRepository: HealthConnectRepository,
) : ViewModel() {

    val metric: StatMetric =
        runCatching { StatMetric.valueOf(savedStateHandle.get<String>("metric") ?: "STEPS") }
            .getOrDefault(StatMetric.STEPS)

    private val navState = MutableStateFlow(NavState())

    /** Changement de période : recentre sur aujourd'hui, pile de drill-down vidée. */
    fun setPeriod(value: Period) {
        navState.update { it.copy(period = value, anchor = LocalDate.now(), stack = emptyList()) }
    }

    fun shiftAnchor(direction: Int) {
        navState.update { it.copy(anchor = it.period.shift(it.anchor, direction)) }
    }

    fun setAnchor(date: LocalDate) {
        navState.update { it.copy(anchor = date) }
    }

    /** Drill-down depuis une barre/ligne : semaine/mois → jour, année → mois. */
    fun openDrillDown(date: LocalDate) {
        navState.update { current ->
            val target = if (current.period == Period.YEAR) Period.MONTH else Period.DAY
            current.copy(
                period = target,
                anchor = date,
                stack = current.stack + (current.period to current.anchor),
            )
        }
    }

    /** Bouton « Aujourd'hui » : revenir à la période courante, aujourd'hui. */
    fun goToday() {
        navState.update { it.copy(anchor = LocalDate.now(), stack = emptyList()) }
    }

    /** Retour d'un drill-down ; false si la pile est vide (retour navigation). */
    fun popDrillDown(): Boolean {
        val current = navState.value
        val previous = current.stack.lastOrNull() ?: return false
        navState.update {
            it.copy(period = previous.first, anchor = previous.second, stack = it.stack.dropLast(1))
        }
        return true
    }

    private val uiStateFlow = navState.flatMapLatest { nav ->
        val range = nav.period.range(nav.anchor)
        val resultsFlow = dailyResultsRepository.observeRange(range.start, range.endInclusive)
        val sessionsFlow = activitySessionRepository.observeBetweenDays(range.start, range.endInclusive)
        val timelineFlow: kotlinx.coroutines.flow.Flow<HealthConnectRepository.DayTimeline?> =
            if (nav.period == Period.DAY) {
                flow { emit(readTimeline(nav.anchor)) }
            } else {
                flowOf(null)
            }
        combine(resultsFlow, sessionsFlow, timelineFlow, profileRepository.profile) { results, sessions, timeline, profile ->
            buildState(nav, results, sessions, timeline, profile).copy(loading = false)
        }
            // À chaque changement de période/métrique/date : squelette immédiat
            // (barres ondulantes) en attendant les données de la nouvelle plage.
            .onStart {
                emit(buildState(nav, emptyList(), emptyList(), null, null).copy(loading = true))
            }
    }

    val uiState: StateFlow<DetailUiState> = uiStateFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DetailUiState(metric = metric),
    )

    private suspend fun readTimeline(date: LocalDate): HealthConnectRepository.DayTimeline? =
        runCatching { healthConnectRepository.readDayTimeline(date) }
            .onFailure { SuiviLog.w(TAG, "timeline $date indisponible : ${it.message}") }
            .getOrNull()

    private fun buildState(
        nav: NavState,
        results: List<DailyResult>,
        sessions: List<ActivitySessionEntity>,
        timeline: HealthConnectRepository.DayTimeline?,
        profile: Profile?,
    ): DetailUiState {
        val allBuckets = if (nav.period == Period.YEAR) {
            monthlyBuckets(results, nav.anchor)
        } else {
            dailyBuckets(results, nav.period, nav.anchor)
        }
        // Mois courant : les jours postérieurs à aujourd'hui n'ont aucune donnée
        // possible — ils ne sont ni dessinés ni listés (comme Google Fit).
        val todayDate = LocalDate.now()
        val currentMonth = nav.period == Period.MONTH &&
            nav.anchor.year == todayDate.year && nav.anchor.month == todayDate.month
        val buckets = if (currentMonth) {
            allBuckets.filter { !it.anchorDate.isAfter(todayDate) }
        } else {
            allBuckets
        }
        val range = nav.period.range(nav.anchor)
        val dayFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
        val rangeLabel = when (nav.period) {
            Period.DAY -> DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.FRANCE).format(nav.anchor)
            Period.MONTH -> DateTimeFormatter.ofPattern("MMMM yyyy", Locale.FRANCE).format(nav.anchor)
            Period.YEAR -> "${nav.anchor.year}"
            else -> "${range.start.format(dayFormatter)} → ${range.endInclusive.format(dayFormatter)}"
        }
        val breakdown = if (metric == StatMetric.CALORIES_TOTAL && results.isNotEmpty()) {
            CaloriesBreakdown(
                bmrKcal = results.sumOf { it.bmrKcal },
                activeNetKcal = results.sumOf { it.netKcal },
                activeGrossKcal = results.sumOf { it.grossKcal },
            )
        } else {
            null
        }

        val rowLabelFormatter = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRANCE)
        val monthRowFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.FRANCE)
        val dayRows = when (nav.period) {
            Period.DAY -> emptyList()
            Period.YEAR -> buckets.map { bucket ->
                DayRow(
                    label = monthRowFormatter.format(bucket.anchorDate),
                    valueText = if (bucket.hasData) formatValue(bucket.value, metric) + " " + metric.unitLabel else "pas de donnée",
                    hasData = bucket.hasData,
                    drillDate = bucket.anchorDate,
                )
            }
            else -> buckets.map { bucket ->
                DayRow(
                    label = rowLabelFormatter.format(bucket.anchorDate),
                    valueText = if (bucket.hasData) formatValue(bucket.value, metric) + " " + metric.unitLabel else "pas de donnée",
                    hasData = bucket.hasData,
                    drillDate = bucket.anchorDate,
                )
            }
        }

        val calendarWeeks = if (nav.period == Period.MONTH) CalendarGrid.monthGrid(nav.anchor) else null
        val calendarValues = if (nav.period == Period.MONTH) buckets.associate { it.anchorDate to it.value } else emptyMap()

        val dayDetail = if (nav.period == Period.DAY) {
            buildDayDetail(nav.anchor, results.firstOrNull(), sessions, timeline, profile)
        } else {
            null
        }

        // Vue Jour : total = valeur consolidée de la journée (identique à la tuile
        // d'accueil) ; les barres ne sont qu'une répartition. Autres périodes :
        // total et moyenne sur les barres.
        val dayResult = results.firstOrNull()
        val direct = dayResult?.let { metric.valueOf(it) } ?: 0.0
        val hourlySum = dayDetail?.hourly?.filter { it.hasData }?.sumOf { it.value } ?: 0.0
        val total = if (nav.period == Period.DAY) {
            if (direct > 0.0) direct else hourlySum
        } else {
            StatsAggregation.total(buckets)
        }
        val average = if (nav.period == Period.DAY) {
            total
        } else {
            StatsAggregation.averagePerDay(buckets)
        }

        return DetailUiState(
            metric = metric,
            period = nav.period,
            anchor = nav.anchor,
            buckets = buckets,
            isHourly = nav.period == Period.DAY,
            total = total,
            averagePerDay = average,
            rangeLabel = rangeLabel,
            caloriesBreakdown = breakdown,
            provenances = results.flatMap { it.provenances }.toSet(),
            calendarWeeks = calendarWeeks,
            calendarValues = calendarValues,
            dayRows = dayRows,
            dayDetail = dayDetail,
            canPopDrill = nav.stack.isNotEmpty(),
        )
    }

    /** Barres journalières sur résultats consolidés. */
    private fun dailyBuckets(
        results: List<DailyResult>,
        period: Period,
        anchor: LocalDate,
    ): List<StatsAggregation.Bucket> {
        val byDate = results.associateBy { it.date }
        return StatsAggregation.daysOf(period, anchor).map { date ->
            val result = byDate[date]
            StatsAggregation.Bucket(
                label = DateTimeFormatter.ofPattern("dd/MM").format(date),
                value = result?.let { metric.valueOf(it) } ?: 0.0,
                days = 1,
                hasData = result?.hasData == true,
                anchorDate = date,
            )
        }
    }

    /** Barres mensuelles (année civile) sur résultats consolidés. */
    private fun monthlyBuckets(results: List<DailyResult>, anchor: LocalDate): List<StatsAggregation.Bucket> {
        val byDate = results.associateBy { it.date }
        return (1..12).map { month ->
            val first = LocalDate.of(anchor.year, month, 1)
            val end = first.plusMonths(1).minusDays(1)
            val present = StatsAggregation.daysBetween(first, end).mapNotNull { byDate[it] }
            StatsAggregation.Bucket(
                label = DateTimeFormatter.ofPattern("MM/yyyy").format(first),
                value = present.sumOf { metric.valueOf(it) },
                days = end.dayOfMonth,
                hasData = present.isNotEmpty(),
                anchorDate = first,
            )
        }
    }

    /** Vue Jour : barres horaires, laps de pas (distance + kcal nettes), sessions. */
    private fun buildDayDetail(
        date: LocalDate,
        dayResult: DailyResult?,
        sessions: List<ActivitySessionEntity>,
        timeline: HealthConnectRepository.DayTimeline?,
        profile: Profile?,
    ): DayDetail {
        val zone = ZoneId.systemDefault()
        val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.FRANCE)

        fun timeText(startMillis: Long, endMillis: Long): String {
            val start = Instant.ofEpochMilli(startMillis).atZone(zone)
            val end = Instant.ofEpochMilli(endMillis).atZone(zone)
            return if (start.toLocalDate() == end.toLocalDate()) {
                "${timeFormatter.format(start)} → ${timeFormatter.format(end)}"
            } else {
                "${timeFormatter.format(start)} → ${timeFormatter.format(end)} (+1 j)"
            }
        }

        fun toTimed(spans: List<HealthConnectRepository.SpanRaw>) = spans.map {
            TimedValue(it.startMillis, it.endMillis, it.value, it.dataOrigin)
        }

        // Vue Jour : le graphique reflète TOUJOURS la couche résultat (règle R5).
        // - Pas / distance : enregistrements bruts répartis au prorata du temps ;
        //   un enregistrement couvrant plusieurs créneaux (agrégat d'une source)
        //   n'est plus porté en bloc par son créneau de début.
        // - Calories : calcul de l'app — BMR lissé par demi-heure + kcal nettes
        //   de marche par lap + kcal des séances (règle ±20 %) ; les calories
        //   publiées par les sources ne servent jamais d'affichage direct.
        val laps = buildDayLaps(timeline, dayResult, profile)

        val caloriesMetric = metric == StatMetric.CALORIES_TOTAL ||
            metric == StatMetric.CALORIES_ACTIVE_NET || metric == StatMetric.CALORIES_ACTIVE_GROSS
        val hourlyRecords = when (metric) {
            StatMetric.STEPS -> toTimed(timeline?.stepSpans.orEmpty())
            StatMetric.DISTANCE_KM -> toTimed(timeline?.distanceSpans.orEmpty())
            else -> emptyList()
        }
        var slots = Timeline.timeBucketsDistributed(hourlyRecords, date, zone, slotMinutes = 30)

        if (caloriesMetric) {
            val today = LocalDate.now()
            val completed = if (date == today) {
                com.nathargo.suivi.domain.calories.completedHalfHours(
                    java.time.LocalTime.now().let { it.hour * 60 + it.minute },
                )
            } else {
                48
            }
            // Pour aujourd'hui, dayResult.bmrKcal est déjà proraté par
            // DailyResultsRepository (BMR journalier × créneaux écoulés / 48) :
            // diviser par les créneaux écoulés redonne exactement BMR / 48 par
            // demi-heure (jour en cours proraté comme jour passé complet).
            val bmrPerSlot = dayResult?.bmrKcal?.div(completed.coerceAtLeast(1).toDouble()) ?: 0.0
            val base = List(48) { index ->
                Timeline.SlotBucket(
                    slot = index,
                    startMinuteOfDay = index * 30,
                    value = if (index < completed) bmrPerSlot else 0.0,
                    hasData = index < completed,
                )
            }
            val lapTimed = laps.map {
                TimedValue(it.startMillis, it.endMillis, it.netKcal, it.origin)
            }
            val weightKg = profile?.weightKg?.takeIf { it > 0.0 }
            val bmrPerHour = (dayResult?.bmrKcal ?: 0.0) / 24.0
            val sessionTimed = sessions.map { entity ->
                val type = runCatching { ActivityType.valueOf(entity.typeName) }
                    .getOrDefault(ActivityType.OTHER)
                val kcal = if (weightKg != null) {
                    Consolidation.effectiveSessionKcal(
                        Consolidation.SessionInfo(
                            startMillis = entity.startMillis,
                            endMillis = entity.endMillis,
                            type = type,
                            steps = entity.steps,
                            distanceKm = entity.distanceKm,
                            activeKcal = entity.activeKcal,
                            totalKcal = entity.totalKcal,
                            origin = entity.dataOrigin,
                            avgSpeedKmh = entity.avgSpeedKmh,
                        ),
                        weightKg,
                        bmrPerHour,
                    )
                } else {
                    entity.activeKcal.takeIf { it > 0.0 } ?: entity.totalKcal
                }
                TimedValue(entity.startMillis, entity.endMillis, kcal, entity.dataOrigin)
            }.filter { it.value > 0.0 }
            val lapSlots = Timeline.timeBucketsDistributed(lapTimed, date, zone, slotMinutes = 30)
            val sessionSlots = Timeline.timeBucketsDistributed(sessionTimed, date, zone, slotMinutes = 30)
            slots = base.mapIndexed { index, bucket ->
                Timeline.SlotBucket(
                    slot = bucket.slot,
                    startMinuteOfDay = bucket.startMinuteOfDay,
                    value = bucket.value + lapSlots[index].value + sessionSlots[index].value,
                    hasData = bucket.hasData || lapSlots[index].hasData || sessionSlots[index].hasData,
                )
            }
        }

        // Repli : aucun enregistrement horaire pour ce jour mais un total
        // importé existe (agrégat journalier sans granularité horaire) →
        // une seule barre « journée », le graphe reflète toujours les données.
        var hourlyNoteText: String? = null
        if (slots.none { it.hasData }) {
            val dayTotal = dayResult?.let { metric.valueOf(it) } ?: 0.0
            if (dayTotal > 0.0) {
                slots = listOf(
                    Timeline.SlotBucket(
                        slot = 0,
                        startMinuteOfDay = 0,
                        value = dayTotal,
                        hasData = true,
                    ),
                )
                hourlyNoteText = "Granularité horaire indisponible pour ce jour : " +
                    "total journalier affiché (agrégat importé, source de référence)."
            }
        }

        val hourlyNote = when {
            hourlyNoteText != null -> hourlyNoteText
            caloriesMetric -> "Calcul de l'app : BMR lissé (1/48 par demi-heure écoulée) + marche " +
                "(MET sur la vitesse réelle) + séances (règle ±20 %)."
            else -> null
        }

        val sessionRows = sessions
            .filter { entity ->
                when (metric) {
                    StatMetric.DISTANCE_KM -> entity.distanceKm > 0.0
                    StatMetric.CALORIES_TOTAL,
                    StatMetric.CALORIES_ACTIVE_NET,
                    StatMetric.CALORIES_ACTIVE_GROSS,
                    -> entity.totalKcal > 0.0 || entity.activeKcal > 0.0
                    else -> false
                }
            }
            .map { entity ->
                val type = runCatching { ActivityType.valueOf(entity.typeName) }.getOrDefault(ActivityType.OTHER)
                val value = when (metric) {
                    StatMetric.DISTANCE_KM -> entity.distanceKm
                    StatMetric.CALORIES_ACTIVE_NET, StatMetric.CALORIES_ACTIVE_GROSS -> entity.activeKcal
                    else -> if (entity.totalKcal > 0.0) entity.totalKcal else entity.activeKcal
                }
                SessionRow(
                    sessionId = entity.id,
                    label = entity.title.takeIf { it.isNotBlank() } ?: type.label,
                    type = type,
                    timeRangeText = timeText(entity.startMillis, entity.endMillis),
                    valueText = formatValue(value, metric) + " " + metric.unitLabel,
                    steps = entity.steps,
                    avgSpeedKmh = entity.avgSpeedKmh,
                    origin = entity.dataOrigin,
                )
            }
            .sortedBy { it.timeRangeText }

        val phoneWalkText = dayResult
            ?.takeIf { it.walkingSteps > 0 || (it.netKcal > 0.0 && it.sportKcal < it.netKcal) }
            ?.let { day ->
                val walkingNet = day.netKcal - day.sportKcal
                when (metric) {
                    StatMetric.CALORIES_TOTAL,
                    StatMetric.CALORIES_ACTIVE_NET,
                    StatMetric.CALORIES_ACTIVE_GROSS,
                    -> "Journée (hors séances) : %.0f kcal nettes".format(
                        Locale.FRANCE,
                        walkingNet.coerceAtLeast(0.0),
                    )
                    StatMetric.DISTANCE_KM,
                    StatMetric.STEPS,
                    -> "Journée (hors séances) : %,d pas".format(
                        Locale.FRANCE,
                        day.walkingSteps,
                    )
                    else -> null
                }
            }

        return DayDetail(
            hourly = slots,
            hourlyNote = hourlyNote,
            laps = laps,
            sessions = sessionRows,
            phoneWalkText = phoneWalkText,
        )
    }

    /**
     * Laps de marche du jour avec distance et calories nettes : distance
     * mesurée (enregistrements de distance chevauchants) sinon estimée par la
     * foulée ; kcal nettes recalculées depuis la vitesse réelle du lap
     * (MET×poids×h − BMR×h, CDC D7). Sans profil, pas d'estimation possible :
     * distance mesurée seule et kcal à 0.
     */
    private fun buildDayLaps(
        timeline: HealthConnectRepository.DayTimeline?,
        dayResult: DailyResult?,
        profile: Profile?,
    ): List<DayLap> {
        val stepTimed = timeline?.stepSpans.orEmpty().map {
            TimedValue(it.startMillis, it.endMillis, it.value, it.dataOrigin)
        }
        val distanceTimed = timeline?.distanceSpans.orEmpty().map {
            TimedValue(it.startMillis, it.endMillis, it.value, it.dataOrigin)
        }
        val heightCm = profile?.heightCm?.takeIf { it > 0.0 }
        val weightKg = profile?.weightKg?.takeIf { it > 0.0 }
        val bmrPerHour = (dayResult?.bmrKcal ?: 0.0) / 24.0
        return StepLaps.usefulLaps(stepTimed, distanceTimed).map { lap ->
            val measured = lap.distanceKm > 0.0
            val distanceKm = when {
                measured -> lap.distanceKm
                heightCm != null -> StepMetrics.distanceKm(lap.steps, heightCm)
                else -> 0.0
            }
            val durationMinutes = (lap.endMillis - lap.startMillis).coerceAtLeast(0L) / 60_000.0
            val netKcal = if (weightKg != null && durationMinutes > 0.0) {
                WalkingCalories.netLap(
                    steps = lap.steps,
                    distanceKm = distanceKm,
                    durationMinutes = durationMinutes,
                    weightKg = weightKg,
                    bmrPerHour = bmrPerHour,
                )
            } else {
                0.0
            }
            DayLap(
                startMillis = lap.startMillis,
                endMillis = lap.endMillis,
                steps = lap.steps,
                origin = lap.origin,
                distanceKm = distanceKm,
                distanceMeasured = measured,
                netKcal = netKcal,
            )
        }
    }

    private companion object {
        const val TAG = "DetailVM"
    }
}
