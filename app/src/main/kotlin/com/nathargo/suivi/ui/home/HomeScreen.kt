package com.nathargo.suivi.ui.home

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nathargo.suivi.data.session.DistanceSource
import com.nathargo.suivi.data.session.WalkSessionState
import com.nathargo.suivi.data.session.WalkSummary
import com.nathargo.suivi.data.steps.StepSensorState
import com.nathargo.suivi.log.SuiviLog
import java.util.Locale

@Composable
fun HomeScreen(
    onOpenProfile: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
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

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            val activityRecognitionGranted = when (state.sensorState) {
                is StepSensorState.Reading -> true
                is StepSensorState.PermissionDenied -> false
                is StepSensorState.Unavailable -> true
            }
            if (!activityRecognitionGranted && !permissionsRequested) {
                PermissionBanner(
                    text = "Les pas nécessitent la permission « Activité physique ». " +
                        "Sans elle, l'app ne compte pas vos pas. Vous pouvez l'accorder maintenant.",
                    onRequest = {
                        permissionLauncher.launch(requiredPermissions().toTypedArray())
                    },
                    onDismiss = { permissionsRequested = true },
                )
            }
        }

        item {
            if (state.profile == null) {
                PermissionBanner(
                    text = "Aucun profil renseigné : calories indisponibles (BMR, brut, net). " +
                        "Ajoutez poids, taille, âge et sexe dans l'onglet Profil.",
                    onRequest = onOpenProfile,
                    requestLabel = "Ouvrir le profil",
                    onDismiss = null,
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
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricTile(
                    title = "Pas du jour",
                    value = "%,d pas".format(Locale.FRANCE, state.steps),
                    provenance = "Téléphone (podomètre)",
                    modifier = Modifier.weight(1f),
                )
                MetricTile(
                    title = "Distance du jour",
                    value = "%.2f km".format(Locale.FRANCE, state.totalDistanceKm),
                    provenance = if (state.continuousDistanceKm > 0.0) {
                        "Sorties + estimation téléphone (pas × foulée)"
                    } else {
                        "Téléphone (pas × foulée)"
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricTile(
                    title = "BMR",
                    value = state.bmrKcalPerDay?.let { "%.0f kcal/j".format(Locale.FRANCE, it) } ?: "—",
                    provenance = if (state.profile?.bodyFatPercent != null) {
                        "Katch-McArdle (% MG renseigné)"
                    } else {
                        "Mifflin-St Jeor"
                    },
                    modifier = Modifier.weight(1f),
                )
                MetricTile(
                    title = "Calories activité",
                    value = "brut %.0f / net %.0f kcal".format(
                        Locale.FRANCE,
                        state.grossKcal,
                        state.netKcal,
                    ),
                    provenance = "Estimation continue (MET 3,3 à 4,5 km/h) + sorties (segments 5 min)",
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            if (state.continuousDistanceKm > 0.0) {
                Text(
                    "Estimation continue : %.2f km en %.0f min de marche " +
                        "(brut %.0f / net %.0f kcal), pas hors sorties enregistrées.".format(
                            Locale.FRANCE,
                            state.continuousDistanceKm,
                            state.continuousDurationMinutes,
                            state.continuousGrossKcal,
                            state.continuousNetKcal,
                        ),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        item {
            Text(
                "Les pas sont comptés à partir de l'installation de l'app : le podomètre du " +
                    "téléphone ne fournit pas d'historique. L'import Health Connect (historique " +
                    "complet multi-apps) arrive en V1.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        item {
            WalkSessionControls(
                state = state,
                onStart = viewModel::startWalk,
                onStop = viewModel::stopWalk,
            )
        }

        items(state.summaries.asReversed()) { summary ->
            WalkSummaryCard(summary)
        }
    }
}

@Composable
private fun PermissionBanner(
    text: String,
    onRequest: () -> Unit,
    requestLabel: String = "Accorder",
    onDismiss: (() -> Unit)?,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text, style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onRequest) { Text(requestLabel) }
                onDismiss?.let {
                    OutlinedButton(onClick = it) { Text("Plus tard") }
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
    title: String,
    value: String,
    provenance: String,
    modifier: Modifier = Modifier,
) {
    Card(modifier = modifier) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium)
            Text(value, style = MaterialTheme.typography.headlineSmall)
            Text(
                provenance,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun WalkSessionControls(
    state: HomeUiState,
    onStart: () -> Unit,
    onStop: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Sortie de marche", style = MaterialTheme.typography.titleMedium)
            when (val session = state.sessionState) {
                is WalkSessionState.Recording -> {
                    Text(
                        "En cours : %.1f min · %d pas · %.1f km/h · %s".format(
                            Locale.FRANCE,
                            session.elapsedMinutes,
                            session.steps,
                            session.currentSpeedKmh,
                            session.kind.label,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Button(onClick = onStop, modifier = Modifier.fillMaxWidth()) { Text("Terminer la sortie") }
                }
                is WalkSessionState.Finished -> {
                    Text("Dernière sortie : voir résumé ci-dessous.", style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = onStart, modifier = Modifier.fillMaxWidth()) { Text("Nouvelle sortie") }
                }
                WalkSessionState.Idle -> {
                    val enabled = state.profile != null
                    Button(onClick = onStart, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
                        Text(if (enabled) "Démarrer une sortie de marche" else "Renseignez d'abord le profil")
                    }
                }
            }
        }
    }
}

@Composable
private fun WalkSummaryCard(summary: WalkSummary) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                "%,d pas · %.1f min · %.2f km · %s".format(
                    Locale.FRANCE,
                    summary.steps,
                    summary.durationMinutes,
                    summary.distanceKm,
                    summary.kind.label,
                ),
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                "Brut %.0f kcal · Net %.0f kcal · %d segments de 5 min · vitesse max %.1f km/h".format(
                    Locale.FRANCE,
                    summary.grossKcal,
                    summary.netKcal,
                    summary.segmentCount,
                    summary.topSpeedKmh,
                ),
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                "Distance : ${summary.distanceSource.label}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (summary.distanceSource == DistanceSource.NONE) {
                Text(
                    "Aucune mesure exploitable : sortie sans pas ni position.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

private fun requiredPermissions(): List<String> = buildList {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) add(Manifest.permission.ACTIVITY_RECOGNITION)
    add(Manifest.permission.ACCESS_FINE_LOCATION)
    add(Manifest.permission.ACCESS_COARSE_LOCATION)
    add(Manifest.permission.BODY_SENSORS)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        add(Manifest.permission.POST_NOTIFICATIONS)
    }
}
