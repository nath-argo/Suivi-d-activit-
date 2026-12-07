package com.nathargo.suivi.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Card
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.nathargo.suivi.data.sync.ActivitySessionRepository
import com.nathargo.suivi.domain.activity.ActivityType
import com.nathargo.suivi.ui.common.IndicatorIcons
import com.nathargo.suivi.ui.common.SyncPullToRefresh
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Écran « Sport de la semaine » (ouvert depuis la case N j / 7 de l'accueil) :
 * liste chronologique des séances sportives de la semaine en cours
 * (hors marche ; la randonnée compte comme sport), avec type, jour, horaire, distance, calories.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SportWeekViewModel @Inject constructor(
    activitySessionRepository: ActivitySessionRepository,
    objectivesRepository: com.nathargo.suivi.data.objectives.ObjectivesRepository,
) : ViewModel() {

    /** Ancre du lundi de la semaine courante, recalculée chaque jour (minuit passé). */
    private val mondayAnchor = flow {
        while (true) {
            val today = LocalDate.now()
            emit(today.with(DayOfWeek.MONDAY))
            val nextDayStart = today.plusDays(1).atStartOfDay(ZoneId.systemDefault())
            val millis = Duration.between(ZonedDateTime.now(ZoneId.systemDefault()), nextDayStart)
                .toMillis()
                .coerceIn(60_000L, 24L * 60 * 60 * 1000)
            delay(millis)
        }
    }

    val state: StateFlow<SportWeekState> = mondayAnchor
        .flatMapLatest { monday ->
            activitySessionRepository.observeBetweenDays(monday, monday.plusDays(6))
                .combine(objectivesRepository.objectives) { sessions, objectives ->
                    sessions to objectives.weeklySportDays
                }
        }
        .map { (sessions, weeklySportDaysObjective) ->
            val zone = ZoneId.systemDefault()
            val dayFormatter = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRANCE)
            val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.FRANCE)
            val rows = sessions
                .filter { activitySessionRepository.typeOf(it).isSport }
                .sortedBy { it.startMillis }
                .map { session ->
                    val type = activitySessionRepository.typeOf(session)
                    val start = Instant.ofEpochMilli(session.startMillis).atZone(zone)
                    val end = Instant.ofEpochMilli(session.endMillis).atZone(zone)
                    SportWeekRow(
                        sessionId = session.id,
                        label = session.title.takeIf { it.isNotBlank() } ?: type.label,
                        typeName = type.name,
                        dayLabel = dayFormatter.format(start),
                        timeText = "%s → %s".format(
                            Locale.FRANCE,
                            timeFormatter.format(start),
                            timeFormatter.format(end),
                        ),
                        distanceKm = session.distanceKm,
                        kcal = session.activeKcal.takeIf { it > 0.0 } ?: session.totalKcal,
                        steps = session.steps,
                    )
                }
            val distinctDays = rows.groupingBy { it.dayLabel }.eachCount().size
            SportWeekState(
                days = distinctDays,
                objective = weeklySportDaysObjective,
                activities = rows,
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SportWeekState(),
        )
}

data class SportWeekState(
    /** Jours distincts de la semaine avec au moins une séance sportive. */
    val days: Int = 0,
    /** Objectif de jours de sport par semaine (0 = non défini, repli 7). */
    val objective: Int = 0,
    val activities: List<SportWeekRow> = emptyList(),
)

@Composable
fun SportWeekScreen(
    onOpenActivity: (String) -> Unit,
    viewModel: SportWeekViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    SyncPullToRefresh(modifier = Modifier.fillMaxSize()) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "${state.days}",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "/ " + (state.objective.takeIf { it > 0 } ?: 7),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                    }
                    Text(
                        if (state.activities.size > 1) {
                            "${state.activities.size} séances de sport synchronisées cette semaine (hors marche)"
                        } else {
                            "${state.activities.size} séance de sport synchronisée cette semaine (hors marche)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (state.activities.isEmpty()) {
            item {
                Text(
                    "Aucune séance sportive synchronisée cette semaine.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        itemsIndexed(state.activities) { index, activity ->
            if (index > 0) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenActivity(activity.sessionId) }
                    .padding(vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f, fill = false),
                    ) {
                        Icon(
                            IndicatorIcons.activityTypeIcon(activity.type()),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            activity.label,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        activity.dayLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val parts = buildList {
                    add(activity.timeText)
                    if (activity.distanceKm > 0.0) add("%.2f km".format(Locale.FRANCE, activity.distanceKm))
                    if (activity.kcal > 0.0) add("%.0f kcal".format(Locale.FRANCE, activity.kcal))
                    if (activity.steps > 0) add("%,d pas".format(Locale.FRANCE, activity.steps))
                }
                Text(
                    parts.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    }
}

/** Type d'activité d'une séance (repli sûr si le nom n'est plus connu). */
private fun SportWeekRow.type(): ActivityType =
    runCatching { ActivityType.valueOf(typeName) }.getOrDefault(ActivityType.OTHER)
