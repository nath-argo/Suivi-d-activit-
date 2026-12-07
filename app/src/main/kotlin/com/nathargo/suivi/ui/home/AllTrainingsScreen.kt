package com.nathargo.suivi.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.stateIn

/**
 * Écran « Tous les entraînements » (depuis « Sport de la semaine ») : liste
 * chronologique (récent → ancien) de toutes les séances sportives enregistrées
 * dans Santé Connect. La marche est exclue par défaut ; le filtre « Inclure la
 * marche » vit dans le ViewModel, donc se réinitialise à chaque fermeture.
 */
@HiltViewModel
class AllTrainingsViewModel @Inject constructor(
    activitySessionRepository: ActivitySessionRepository,
) : ViewModel() {

    /** Filtre non persistant : marche incluse ou non (reset à la fermeture). */
    val includeWalking = MutableStateFlow(false)

    fun toggleWalking() {
        includeWalking.value = !includeWalking.value
    }

    val state: StateFlow<AllTrainingsState> =
        combine(activitySessionRepository.observeAll(), includeWalking) { sessions, walking ->
            val zone = ZoneId.systemDefault()
            val dayFormatter = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.FRANCE)
            val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.FRANCE)
            val rows = sessions
                .map { session ->
                    AllTrainingsRow(
                        sessionId = session.id,
                        type = activitySessionRepository.typeOf(session),
                        label = session.title.takeIf { it.isNotBlank() }
                            ?: activitySessionRepository.typeOf(session).label,
                        dayLabel = dayFormatter.format(
                            Instant.ofEpochMilli(session.startMillis).atZone(zone),
                        ),
                        timeText = "%s → %s".format(
                            Locale.FRANCE,
                            timeFormatter.format(Instant.ofEpochMilli(session.startMillis).atZone(zone)),
                            timeFormatter.format(Instant.ofEpochMilli(session.endMillis).atZone(zone)),
                        ),
                        distanceKm = session.distanceKm,
                        kcal = session.activeKcal.takeIf { it > 0.0 } ?: session.totalKcal,
                        steps = session.steps,
                    )
                }
                .filter { row ->
                    row.type.isSport || (walking && row.type == ActivityType.WALKING)
                }
            AllTrainingsState(
                includeWalking = walking,
                activities = rows,
            )
        }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = AllTrainingsState(),
            )
}

data class AllTrainingsState(
    val includeWalking: Boolean = false,
    val activities: List<AllTrainingsRow> = emptyList(),
)

data class AllTrainingsRow(
    val sessionId: String,
    val type: ActivityType,
    val label: String,
    val dayLabel: String,
    val timeText: String,
    val distanceKm: Double,
    val kcal: Double,
    val steps: Int,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AllTrainingsScreen(
    onOpenActivity: (String) -> Unit,
    viewModel: AllTrainingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            FilterChip(
                selected = state.includeWalking,
                onClick = { viewModel.toggleWalking() },
                label = { Text("Inclure la marche") },
            )
        }
        if (state.activities.isEmpty()) {
            item {
                Text(
                    "Aucun entraînement enregistré.",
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
                            IndicatorIcons.activityTypeIcon(activity.type),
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
                    if (activity.steps > 0 &&
                        (activity.type == ActivityType.WALKING || activity.type == ActivityType.HIKING)
                    ) {
                        add("%,d pas".format(Locale.FRANCE, activity.steps))
                    }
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
