package com.nathargo.suivi.ui.home

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import androidx.hilt.navigation.compose.hiltViewModel
import kotlinx.coroutines.delay
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nathargo.suivi.data.steps.StepSensorState
import com.nathargo.suivi.domain.activity.ActivityType
import com.nathargo.suivi.log.SuiviLog
import com.nathargo.suivi.ui.common.DistanceIcon
import com.nathargo.suivi.ui.common.IndicatorIcons
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Page d'accueil « Activités » : tuiles pas / calories / distance / sport de la semaine. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenDetail: (String) -> Unit,
    onOpenActivity: (String) -> Unit,
    onOpenProfile: () -> Unit,
    onOpenSportWeek: () -> Unit,
    onOpenObjectives: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    var permissionsRequested by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        permissionsRequested = true
        val refused = grants.filterValues { !it }.keys.joinToString(", ")
        if (refused.isNotEmpty()) {
            SuiviLog.w("Home", "permissions refusées : $refused")
        }
    }

    val healthConnectLauncher = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract(),
    ) { granted ->
        viewModel.onHealthConnectPermissionsResult(granted)
    }

    // Synchro par tirage vers le bas (gestuelle standard Android) ; la synchro
    // automatique au démarrage et l'écran Synchro restent inchangés.
    // Contournement du comportement de PullToRefreshBox (material3 1.3.x) : si
    // la synchro est déjà en cours ou très courte, isRefreshing retombe avant
    // la fin du geste et le rafraîchissement semble inopérant — on garantit
    // une fenêtre visible d'au moins 600 ms après chaque geste.
    val pullState = rememberPullToRefreshState()
    var refreshWindow by remember { mutableStateOf(false) }
    LaunchedEffect(syncState.running) {
        if (!syncState.running && refreshWindow) {
            delay(600)
            refreshWindow = false
        }
    }
    PullToRefreshBox(
        isRefreshing = syncState.running || refreshWindow,
        onRefresh = {
            refreshWindow = true
            viewModel.syncNow()
        },
        state = pullState,
        modifier = Modifier.fillMaxSize(),
    ) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.FRANCE)
                .format(LocalDate.now())
                .replaceFirstChar { it.uppercase(Locale.FRANCE) },
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        val activityRecognitionGranted = when (state.sensorState) {
            is StepSensorState.Reading -> true
            is StepSensorState.PermissionDenied -> false
            is StepSensorState.Unavailable -> true
        }
        if (!activityRecognitionGranted && !permissionsRequested) {
            BannerCard(
                text = "Les pas nécessitent la permission « Activité physique ». " +
                    "Sans elle, l'app ne compte pas vos pas. Vous pouvez l'accorder maintenant.",
                actionLabel = "Accorder",
                onAction = {
                    val list = buildList {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            add(Manifest.permission.ACTIVITY_RECOGNITION)
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            add(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                    if (list.isNotEmpty()) permissionLauncher.launch(list.toTypedArray())
                },
                onDismiss = { permissionsRequested = true },
            )
        }

        if (state.profile == null) {
            BannerCard(
                text = "Aucun profil renseigné : calories indisponibles (BMR, brut, net). " +
                    "Ajoutez poids, taille, âge et sexe dans l'onglet Données corporelles.",
                actionLabel = "Ouvrir le profil",
                onAction = onOpenProfile,
                onDismiss = null,
            )
        }

        // Tuiles : chaque indicateur remplit l'espace disponible (poids
        // élastiques, sans trou sous les blocs) et rappelle l'objectif défini.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val stats = state.todayResult
            ColoredMetricCard(
                title = "Énergie dépensée",
                value = "%.0f kcal".format(Locale.FRANCE, stats?.totalKcal ?: 0.0),
                color = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                onClick = { onOpenDetail("CALORIES_TOTAL") },
                icon = {
                    Icon(IndicatorIcons.calories, contentDescription = null, modifier = Modifier.size(20.dp))
                },
                objective = state.objectives.dailyKcal.takeIf { it > 0.0 }
                    ?.let { "Objectif : %.0f kcal".format(Locale.FRANCE, it) },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ColoredMetricCard(
                    title = "Nombre de pas",
                    value = "%,d".format(Locale.FRANCE, state.todayResult?.steps ?: 0),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = { onOpenDetail("STEPS") },
                    icon = {
                        Icon(IndicatorIcons.steps, contentDescription = null, modifier = Modifier.size(20.dp))
                    },
                    objective = state.objectives.dailySteps.takeIf { it > 0 }
                        ?.let { "Objectif : %,d pas".format(Locale.FRANCE, it) },
                    modifier = Modifier.weight(1f, fill = false),
                )
                ColoredMetricCard(
                    title = "Distance parcourue",
                    value = "%.2f km".format(Locale.FRANCE, state.todayResult?.distanceKm ?: 0.0),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    onClick = { onOpenDetail("DISTANCE_KM") },
                    icon = { DistanceIcon(modifier = Modifier.size(20.dp)) },
                    objective = state.objectives.dailyDistanceKm.takeIf { it > 0.0 }
                        ?.let { "Objectif : %.0f km".format(Locale.FRANCE, it) },
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
        }

        SportDaysCard(
            sportDays = state.sportDays,
            dayLabels = state.sportDayLabels,
            objectiveDays = state.objectives.weeklySportDays,
            onClick = onOpenSportWeek,
        )

        TextButton(onClick = onOpenObjectives) {
            Text("Objectifs d'activité")
        }

        TodayActivitiesCard(activities = state.todayActivities, onOpenActivity = onOpenActivity)

        if (!state.healthConnect.available || !state.healthConnect.permissionsGranted) {
            HealthConnectCard(
                healthConnect = state.healthConnect,
                onConnect = { healthConnectLauncher.launch(viewModel.healthConnectPermissions) },
            )
        }

        when (val sensor = state.sensorState) {
            is StepSensorState.Unavailable -> Text(
                "Podomètre indisponible sur cet appareil : pas et distance estimée inaccessibles.",
                style = MaterialTheme.typography.bodySmall,
            )
            is StepSensorState.PermissionDenied -> Text(
                "Permission « Activité physique » refusée : pas non comptés.",
                style = MaterialTheme.typography.bodySmall,
            )
            is StepSensorState.Reading -> Unit
        }
    }
}
}

/**
 * Liste « Activités du jour » (style Google Fit) : la marche quotidienne
 * récapitulée en tête, puis les séances importées avec type, horaire
 * début-fin, distance et calories ; chaque ligne porte l'icône de son sport.
 */
@Composable
private fun TodayActivitiesCard(
    activities: List<TodayActivityRow>,
    onOpenActivity: (String) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Activités du jour", style = MaterialTheme.typography.titleMedium)
            if (activities.isEmpty()) {
                Text(
                    "Aucune activité enregistrée aujourd'hui. La marche du quotidien " +
                        "apparaît ici dès que le podomètre compte des pas.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                return@Column
            }
            activities.forEachIndexed { index, activity ->
                if (index > 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (activity.sessionId != null) {
                                Modifier.clickable { activity.sessionId?.let(onOpenActivity) }
                            } else {
                                Modifier
                            },
                        )
                        .padding(vertical = 8.dp),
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
                                tint = if (activity.isSport) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                activity.label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (activity.isSport) FontWeight.Bold else FontWeight.Medium,
                                color = if (activity.isSport) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Text(
                            activity.timeText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    val parts = buildList {
                        if (activity.distanceKm > 0.0) add("%.2f km".format(Locale.FRANCE, activity.distanceKm))
                        add("%.0f kcal".format(Locale.FRANCE, activity.kcal))
                        activity.steps?.let { add("%,d pas".format(Locale.FRANCE, it)) }
                    }
                    Text(
                        parts.joinToString(" · ") + if (activity.estimated) " (estimation téléphone)" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** Type d'activité d'une ligne (repli sûr si le nom n'est plus connu). */
private fun TodayActivityRow.type(): ActivityType =
    runCatching { ActivityType.valueOf(typeName) }.getOrDefault(ActivityType.OTHER)

/**
 * Tuile « sport de la semaine » : indicateur de jours d'entraînement hors
 * marche et randonnée (lun → dim) ; la liste des séances vit dans l'écran
 * ouvert au clic (Sport de la semaine).
 */
@Composable
private fun SportDaysCard(
    sportDays: Int,
    dayLabels: List<String>,
    objectiveDays: Int,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    IndicatorIcons.sportDays,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Text("Sport cette semaine", style = MaterialTheme.typography.labelLarge)
            }
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("$sportDays", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "/ 7 par semaine",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
            if (objectiveDays > 0) {
                Text(
                    "Objectif : $objectiveDays",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            val labels = if (dayLabels.isEmpty()) "aucune séance synchronisée" else dayLabels.joinToString(", ")
            Text(
                labels + " · hors marche et randonnée",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun BannerCard(
    text: String,
    actionLabel: String,
    onAction: () -> Unit,
    onDismiss: (() -> Unit)?,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text, style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onAction) { Text(actionLabel) }
                onDismiss?.let {
                    OutlinedButton(onClick = it) { Text("Plus tard") }
                }
            }
        }
    }
}

@Composable
private fun ColoredMetricCard(
    title: String,
    value: String,
    color: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: (@Composable () -> Unit)? = null,
    objective: String? = null,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = color, contentColor = contentColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    icon?.invoke()
                    Text(title, style = MaterialTheme.typography.labelLarge)
                }
                Text(value, style = MaterialTheme.typography.headlineMedium)
            }
            objective?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor.copy(alpha = 0.8f),
                )
            }
        }
    }
}

/** Carte Health Connect : état de la synchro automatique, connexion ou installation. */
@Composable
private fun HealthConnectCard(
    healthConnect: HealthConnectState,
    onConnect: () -> Unit,
) {
    val context = LocalContext.current
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Santé Connect", style = MaterialTheme.typography.titleMedium)
            when {
                !healthConnect.available -> {
                    Text(
                        "Santé Connect n'est pas disponible sur cet appareil. Installez l'app " +
                            "Santé Connect (Play Store), puis ouvrez-la et autorisez Suivi d'activité " +
                            "à lire les pas, la distance et les calories. Sans elle, l'app ne peut pas " +
                            "accéder aux données comptées par les autres applications (Google Fit…).",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Button(onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=com.google.android.apps.healthdata")),
                            )
                        }.onFailure {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=com.google.android.apps.healthdata")),
                            )
                        }
                    }) { Text("Installer Santé Connect") }
                }

                !healthConnect.permissionsGranted -> {
                    Text(
                        "Connectez Santé Connect pour importer automatiquement l'historique passé " +
                            "(pas, distance, calories, activités des autres apps). Lecture seule.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    healthConnect.error?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    Button(onClick = onConnect) { Text("Connecter Santé Connect") }
                }

            }
        }
    }
}
