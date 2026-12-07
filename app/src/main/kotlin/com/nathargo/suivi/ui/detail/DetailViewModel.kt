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
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Ligne de total sous un graphique semaine / mois / année. */
data class DayRow(
    val label: String,
    val valueText: String,
    val hasData: Boolean,
    /** Drill-down : date à ouvrir (jour) ou 1er du mois (année). */
    val drillDate: LocalDate,
)

/** Session / segment affiché sous la vue Jour (calories, distance, pas). */
data class SessionRow(
    val sessionId: String?,
    val label: String,
    val type: ActivityType,
    val startMillis: Long,
    val timeRangeText: String,
    val valueText: String,
    val steps: Int,
    val avgSpeedKmh: Double,
    val origin: String,
    /** Fin de la période (pré-remplissage du dialogue de correction). */
    val endMillis: Long = 0L,
    val distanceKm: Double = 0.0,
    /** Calories nettes et brutes recalculées (règle R5.2). */
    val kcalNet: Double = 0.0,
    val kcalGross: Double = 0.0,
    /** Correction manuelle : uid + flag (affichage du bouton « Supprimer la correction »). */
    val overrideUid: String? = null,
    val edited: Boolean = false,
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
    /** Calories brutes du lap (MET × poids × durée), affichées à côté du net. */
    val grossKcal: Double = 0.0,
    /** Séance recouvrant le lap (lien vers la fiche d'activité), sinon null.
    *  Un lap couvert n'est pas répété : la séance représente sa période. */
    val linkedSessionId: String?,
    /** Correction manuelle : uid + flag. */
    val overrideUid: String? = null,
    val edited: Boolean = false,
)

/** Contenu spécifique à la vue Jour : barres horaires + laps + sessions. */
data class DayDetail(
    val hourly: List<Timeline.SlotBucket>,
    val hourlyNote: String?,
    val laps: List<DayLap>,
    val sessions: List<SessionRow>,
    /** Ligne de référence en tête (calories) : BMR de minuit à l'heure actuelle. */
    val bmrLineText: String?,
    /** Ligne de référence en tête (distance) : marche du quotidien, hors séances. */
    val walkLineText: String?,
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
    private val manualOverrideRepository: com.nathargo.suivi.data.edits.ManualOverrideRepository,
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

    /** Enregistre une correction manuelle : la ligne est recalculée par la formule. */
    fun saveActivityOverride(uid: String, startMillis: Long, endMillis: Long, distanceKm: Double?) {
        viewModelScope.launch {
            runCatching {
                val day = java.time.Instant.ofEpochMilli(startMillis)
                    .atZone(java.time.ZoneId.systemDefault()).toLocalDate()
                val existing = manualOverrideRepository.observeDay(day).firstOrNull()?.get(uid)
                manualOverrideRepository.save(
                    uid = uid,
                    day = day,
                    startMillis = startMillis,
                    endMillis = endMillis,
                    distanceKm = distanceKm ?: existing?.distanceKm ?: 0.0,
                )
            }.onFailure { SuiviLog.e(TAG, "correction d'activité impossible", it) }
        }
    }

    /** Supprime la correction : la ligne revient aux données importées. */
    fun clearActivityOverride(uid: String) {
        viewModelScope.launch {
            runCatching { manualOverrideRepository.delete(uid) }
                .onFailure { SuiviLog.e(TAG, "suppression de correction impossible", it) }
        }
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
        // Corrections manuelles du jour affiché (vue Jour uniquement).
        val overridesFlow: kotlinx.coroutines.flow.Flow<Map<String, com.nathargo.suivi.data.db.ActivityOverrideEntity>> =
            if (nav.period == Period.DAY) {
                manualOverrideRepository.observeDay(nav.anchor)
            } else {
                flowOf(emptyMap())
            }
        combine(
            resultsFlow,
            sessionsFlow,
            timelineFlow,
            profileRepository.profile,
            overridesFlow,
        ) { results, sessions, timeline, profile, overrides ->
            buildState(nav, results, sessions, timeline, profile, overrides).copy(loading = false)
        }
            // À chaque changement de période/métrique/date : squelette immédiat
            // (barres ondulantes) en attendant les données de la nouvelle plage.
            .onStart {
                emit(buildState(nav, emptyList(), emptyList(), null, null, emptyMap()).copy(loading = true))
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
        overrides: Map<String, com.nathargo.suivi.data.db.ActivityOverrideEntity>,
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
            buildDayDetail(
                nav.anchor,
                results.firstOrNull(),
                sessions,
                timeline,
                profile,
                overrides,
            )
        } else {
            null
        }

        // Vue Jour : total = valeur consolidée de la journée (identique à la tuile
        // d'accueil) ; les barres ne sont qu'une répartition. Autres périodes :
        // total et moyenne sur les barres.
        val dayResult = results.firstOrNull()
        val total = if (nav.period == Period.DAY) {
            dayResult?.let { metric.valueOf(it) } ?: 0.0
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
        overrides: Map<String, com.nathargo.suivi.data.db.ActivityOverrideEntity>,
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

        val calorieSpans = timeline?.totalCalorieSpans.orEmpty().ifEmpty { timeline?.activeCalorieSpans.orEmpty() }
        val hourlyRecords = when (metric) {
            StatMetric.STEPS -> toTimed(timeline?.stepSpans.orEmpty())
            StatMetric.DISTANCE_KM -> toTimed(timeline?.distanceSpans.orEmpty())
            else -> toTimed(calorieSpans)
        }
        // Calories : les sources publient souvent des plages de plusieurs heures
        // (Google Fit : 00:00 → 05:00 en un seul enregistrement) — sans
        // répartition, toute la matinée se concentrait sur la barre de 00:00.
        // Les créneaux couverts reçoivent leur part au prorata du temps.
        val caloriesMetric = metric == StatMetric.CALORIES_TOTAL ||
            metric == StatMetric.CALORIES_ACTIVE_NET || metric == StatMetric.CALORIES_ACTIVE_GROSS
        var slots = if (caloriesMetric) {
            Timeline.timeBucketsDistributed(hourlyRecords, date, zone, slotMinutes = 30)
        } else {
            Timeline.timeBuckets(hourlyRecords, date, zone, slotMinutes = 30)
        }

        // Calories : BMR lissé par demi-heure (1/48 du jour par créneau écoulé)
        // ajouté aux barres quand les enregistrements publiés sont des calories
        // actives (ou absents) — le graphique reflète alors le total tuile.
        val activeSpansOnly = timeline?.totalCalorieSpans.isNullOrEmpty()
        val bmrAdded = caloriesMetric && activeSpansOnly && (dayResult?.bmrKcal ?: 0.0) > 0.0
        if (bmrAdded) {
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
            // diviser par 48 produisait une double proratation (barres =
            // BMR × (n/48)² au lieu de × n/48). Diviser par les créneaux
            // écoulés redonne exactement BMR journalier / 48 dans les deux cas
            // (jour en cours proraté comme jour passé complet).
            val bmrPerSlot = dayResult?.bmrKcal?.div(completed.coerceAtLeast(1).toDouble()) ?: 0.0
            slots = slots.mapIndexed { index, bucket ->
                if (index < completed) {
                    bucket.copy(value = bucket.value + bmrPerSlot, hasData = true)
                } else {
                    bucket
                }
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
            bmrAdded -> "BMR lissé sur 24 h (1/48 par demi-heure écoulée) + calories d'activité."
            hourlyNoteText != null -> hourlyNoteText
            caloriesMetric && !activeSpansOnly -> "Répartition des calories totales publiées par les sources."
            else -> null
        }

        val laps = buildDayLaps(timeline, dayResult, profile, sessions, overrides)

        val sessionRows = sessions
            .filter { entity ->
                when (metric) {
                    // Pas : toute séance porteuse de pas représente sa période
                    // (les laps couverts ne sont pas répétés) ; la marche
                    // quotidienne est portée par les laps de temps.
                    StatMetric.STEPS -> entity.steps > 0 || runCatching { ActivityType.valueOf(entity.typeName) }
                        .getOrDefault(ActivityType.OTHER).isSport
                    StatMetric.DISTANCE_KM -> entity.distanceKm > 0.0
                    // Énergie : toutes les séances du jour apparaissent, la
                    // valeur seule (kcal) diffère de ligne en ligne.
                    StatMetric.CALORIES_TOTAL,
                    StatMetric.CALORIES_ACTIVE_NET,
                    StatMetric.CALORIES_ACTIVE_GROSS,
                    -> true
                    else -> false
                }
            }
            .map { entity ->
                val type = runCatching { ActivityType.valueOf(entity.typeName) }.getOrDefault(ActivityType.OTHER)
                // Correction manuelle : horaire et distance remplacés, calories
                // recalculées (règle R5.2 : brut + net, D5 pour le sport).
                val override = overrides["SESSION|${entity.id}"]
                val startMillis = override?.startMillis ?: entity.startMillis
                val endMillis = override?.endMillis ?: entity.endMillis
                val distanceKm = override?.distanceKm ?: entity.distanceKm
                val weightKg = profile?.weightKg?.takeIf { it > 0.0 }
                val bmrHour = (dayResult?.bmrKcal ?: 0.0) / 24.0
                val (netKcal, brutKcal) = com.nathargo.suivi.domain.results.Consolidation.sessionDisplayKcal(
                    com.nathargo.suivi.domain.results.Consolidation.SessionInfo(
                        startMillis = startMillis,
                        endMillis = endMillis,
                        type = type,
                        steps = entity.steps,
                        distanceKm = distanceKm,
                        activeKcal = entity.activeKcal,
                        totalKcal = entity.totalKcal,
                        origin = entity.dataOrigin,
                        avgSpeedKmh = entity.avgSpeedKmh.takeIf { override == null } ?: 0.0,
                    ),
                    weightKg,
                    bmrHour,
                )
                val value = when (metric) {
                    StatMetric.STEPS -> entity.steps.toDouble()
                    StatMetric.DISTANCE_KM -> distanceKm
                    StatMetric.CALORIES_ACTIVE_NET -> netKcal
                    StatMetric.CALORIES_ACTIVE_GROSS, StatMetric.CALORIES_TOTAL ->
                        brutKcal.takeIf { it > 0.0 } ?: netKcal
                    else -> if (entity.totalKcal > 0.0) entity.totalKcal else entity.activeKcal
                }
                SessionRow(
                    sessionId = entity.id,
                    label = entity.title.takeIf { it.isNotBlank() } ?: type.label,
                    type = type,
                    startMillis = startMillis,
                    timeRangeText = timeText(startMillis, endMillis),
                    valueText = formatValue(value, metric) + " " + metric.unitLabel,
                    steps = entity.steps,
                    avgSpeedKmh = entity.avgSpeedKmh,
                    origin = entity.dataOrigin,
                    endMillis = endMillis,
                    distanceKm = distanceKm,
                    kcalNet = netKcal,
                    kcalGross = brutKcal,
                    overrideUid = "SESSION|${entity.id}",
                    edited = override != null,
                )
            }
            // Du plus récent au plus ancien sur la journée.
            .sortedByDescending { it.startMillis }

        // Ligne de référence en tête de liste, calculée par l'app :
        // - énergie : BMR de minuit à l'heure actuelle (proratisé par la couche
        //   résultat pour le jour en cours, journée complète pour les jours passés) ;
        // - distance : marche du quotidien hors séances (mesurée sinon foulée).
        val isToday = date == LocalDate.now()
        val spanLabel = if (isToday) {
            "00:00 → %s".format(Locale.FRANCE, timeFormatter.format(java.time.LocalTime.now()))
        } else {
            "journée"
        }
        val bmrLineText = if (caloriesMetric && dayResult != null) {
            "Métabolisme de base (%s) · %s %s".format(
                Locale.FRANCE,
                spanLabel,
                formatValue(dayResult.bmrKcal, metric),
                metric.unitLabel,
            )
        } else {
            null
        }
        val walkLineText = if (metric == StatMetric.DISTANCE_KM && dayResult != null &&
            (dayResult.walkingDistanceKm > 0.0 || dayResult.walkingSteps > 0)
        ) {
            "Marche du quotidien, hors séances (%s) · %s %s".format(
                Locale.FRANCE,
                spanLabel,
                formatValue(dayResult.walkingDistanceKm, metric),
                metric.unitLabel,
            )
        } else {
            null
        }

        return DayDetail(
            hourly = slots,
            hourlyNote = hourlyNote,
            laps = laps,
            sessions = sessionRows,
            bmrLineText = bmrLineText,
            walkLineText = walkLineText,
        )
    }

    /**
     * Laps de marche du jour avec distance et calories nettes : distance
     * mesurée (enregistrements de distance chevauchants) sinon estimée par la
     * foulée ; kcal nettes recalculées depuis la vitesse réelle du lap
     * (MET×poids×h − BMR×h, CDC D7). Sans profil, pas d'estimation possible :
     * distance mesurée seule et kcal à 0. Chaque lap est rattaché à la séance
     * qui le recouvre le plus (lien vers la fiche d'activité), sinon il reste
     * un lap libre (marche du quotidien).
     */
    private fun buildDayLaps(
        timeline: HealthConnectRepository.DayTimeline?,
        dayResult: DailyResult?,
        profile: Profile?,
        sessions: List<ActivitySessionEntity>,
        overrides: Map<String, com.nathargo.suivi.data.db.ActivityOverrideEntity>,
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
            // Correction manuelle : horaire et distance remplacés, kcal
            // recalculées (brut et net) par la formule.
            val override = overrides["LAP|${lap.startMillis}|${lap.endMillis}"]
            val startMillis = override?.startMillis ?: lap.startMillis
            val endMillis = override?.endMillis ?: lap.endMillis
            val measured = override != null || lap.distanceKm > 0.0
            val distanceKm = when {
                override != null -> override.distanceKm
                measured -> lap.distanceKm
                heightCm != null -> StepMetrics.distanceKm(lap.steps, heightCm)
                else -> 0.0
            }
            val durationMinutes = (endMillis - startMillis).coerceAtLeast(0L) / 60_000.0
            val totals = if (weightKg != null && durationMinutes > 0.0) {
                WalkingCalories.lapTotals(
                    steps = lap.steps,
                    distanceKm = distanceKm,
                    durationMinutes = durationMinutes,
                    weightKg = weightKg,
                    bmrPerHour = bmrPerHour,
                )
            } else {
                WalkingCalories.Totals(0.0, 0.0)
            }
            val covering = coveringSession(lap.startMillis, lap.endMillis, sessions)
            DayLap(
                startMillis = startMillis,
                endMillis = endMillis,
                steps = lap.steps,
                origin = lap.origin,
                distanceKm = distanceKm,
                distanceMeasured = measured,
                netKcal = totals.netKcal,
                grossKcal = totals.grossKcal,
                linkedSessionId = covering?.id,
                overrideUid = "LAP|${lap.startMillis}|${lap.endMillis}",
                edited = override != null,
            )
        }
    }

    /** Séance recouvrant le plus le créneau [start ; end], null si aucune. */
    private fun coveringSession(
        startMillis: Long,
        endMillis: Long,
        sessions: List<ActivitySessionEntity>,
    ): ActivitySessionEntity? = sessions
        .map { session ->
            val overlap = minOf(endMillis, session.endMillis) - maxOf(startMillis, session.startMillis)
            session to overlap
        }
        .filter { (_, overlap) -> overlap > 0 }
        .maxByOrNull { (_, overlap) -> overlap }
        ?.first

    private companion object {
        const val TAG = "DetailVM"
    }
}
