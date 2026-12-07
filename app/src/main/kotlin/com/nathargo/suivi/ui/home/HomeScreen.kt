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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nathargo.suivi.data.steps.StepSensorState
import com.nathargo.suivi.log.SuiviLog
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
    PullToRefreshBox(
        isRefreshing = syncState.running,
        onRefresh = viewModel::syncNow,
        modifier = Modifier.fillMaxSize(),
    ) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.FRANCE)
                    .format(LocalDate.now())
                    .replaceFirstChar { it.uppercase(Locale.FRANCE) },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        item {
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
        }

        item {
            if (state.profile == null) {
                BannerCard(
                    text = "Aucun profil renseigné : calories indisponibles (BMR, brut, net). " +
                        "Ajoutez poids, taille, âge et sexe dans l'onglet Données corporelles.",
                    actionLabel = "Ouvrir le profil",
                    onAction = onOpenProfile,
                    onDismiss = null,
                )
            }
        }

        item {
            val stats = state.todayResult
            ColoredMetricCard(
                title = "Calories du jour",
                value = "%.0f kcal".format(Locale.FRANCE, stats?.totalKcal ?: 0.0),
                color = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                onClick = { onOpenDetail("CALORIES_TOTAL") },
                provenance = stats?.provenanceLabel ?: "Téléphone",
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ColoredMetricCard(
                    title = "Pas du jour",
                    value = "%,d pas".format(Locale.FRANCE, state.todayResult?.steps ?: 0),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = { onOpenDetail("STEPS") },
                    modifier = Modifier.weight(1f),
                    provenance = state.todayResult?.provenanceLabel ?: "Téléphone",
                )
                ColoredMetricCard(
                    title = "Distance du jour",
                    value = "%.2f km".format(Locale.FRANCE, state.todayResult?.distanceKm ?: 0.0),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    onClick = { onOpenDetail("DISTANCE_KM") },
                    modifier = Modifier.weight(1f),
                    provenance = state.todayResult?.provenanceLabel ?: "Téléphone",
                )
            }
        }

        item {
            SportDaysCard(
                sportDays = state.sportDays,
                activities = state.sportWeekActivities,
                onOpenActivity = onOpenActivity,
            )
        }

        item {
            TodayActivitiesCard(activities = state.todayActivities, onOpenActivity = onOpenActivity)
        }

        item {
            if (!state.healthConnect.available || !state.healthConnect.permissionsGranted) {
                HealthConnectCard(
                    healthConnect = state.healthConnect,
                    onConnect = { healthConnectLauncher.launch(viewModel.healthConnectPermissions) },
                )
            }
        }

        item {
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

        item {
            Text(
                "Les pas sont comptés en continu à partir de l'installation de l'app (le podomètre " +
                    "du téléphone ne fournit pas d'historique). La synchro Santé Connect est " +
                    "automatique : pas, distance, calories et activités des autres apps, avec " +
                    "provenance conservée. L'estimation calories suppose une marche à 4,5 km/h (MET 3,3).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
}

/**
 * Liste « Activités du jour » (style Google Fit) : sessions importées et marche
 * quotidienne, avec type, horaire début-fin, distance et calories par ligne.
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
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            activity.label,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (activity.isSport) FontWeight.Bold else FontWeight.Medium,
                            color = if (activity.isSport) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurface,
                        )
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
            Text(
                "Marche : distance estimée (foulée 0,413 × taille), calories = activité " +
                    "nette du jour hors séances sportives.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Carte « Sport cette semaine » : liste des séances sportives (hors marche
 * et randonnée) de la semaine, avec type, jour, horaire, distance, calories.
 */
@Composable
private fun SportDaysCard(
    sportDays: Int,
    activities: List<SportWeekRow>,
    onOpenActivity: (String) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Sport cette semaine", style = MaterialTheme.typography.labelLarge)
            Text(
                "$sportDays jour(x) · hors marche et randonnée",
                style = MaterialTheme.typography.bodySmall,
            )
            if (activities.isEmpty()) {
                Text(
                    "Aucune séance synchronisée cette semaine.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                activities.forEachIndexed { index, activity ->
                    if (index > 0) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenActivity(activity.sessionId) }
                            .padding(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                activity.label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                activity.dayLabel,
                                style = MaterialTheme.typography.bodySmall,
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
    provenance: String? = null,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = color, contentColor = contentColor),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            Text(value, style = MaterialTheme.typography.headlineMedium)
            // CDC §0.4 : aucun chiffre affiché sans unité ni badge de provenance.
            provenance?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor.copy(alpha = 0.7f),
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
