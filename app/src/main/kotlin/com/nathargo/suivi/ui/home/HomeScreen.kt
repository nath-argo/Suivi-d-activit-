package com.nathargo.suivi.ui.home

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nathargo.suivi.data.steps.StepSensorState
import com.nathargo.suivi.domain.activity.ActivityType
import com.nathargo.suivi.log.SuiviLog
import com.nathargo.suivi.ui.common.ActivityEditDialog
import com.nathargo.suivi.ui.common.DistanceIcon
import com.nathargo.suivi.ui.common.IndicatorIcons
import com.nathargo.suivi.ui.common.SyncPullToRefresh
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

    // Synchro par tirage vers le bas (gestuelle standard Android) : le
    // composant partagé (V1.3) gère la synchro et la fenêtre visible de
    // l'indicateur, identiquement sur toutes les pages hors panneau latéral.
    val dateHeader: @Composable () -> Unit = {
        Text(
            DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.FRANCE)
                .format(LocalDate.now())
                .replaceFirstChar { it.uppercase(Locale.FRANCE) },
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    val banners: @Composable () -> Unit = {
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
    }
    val sensorNote: @Composable () -> Unit = {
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
    val sportCard: @Composable () -> Unit = {
        SportDaysCard(
            sportDays = state.sportDays,
            objective = state.objectives.weeklySportDays,
            dayLabels = state.sportDayLabels,
            onClick = onOpenSportWeek,
        )
    }
    val activitiesCard: @Composable () -> Unit = {
        TodayActivitiesCard(
            activities = state.todayActivities,
            onOpenActivity = onOpenActivity,
            onSaveOverride = viewModel::saveActivityOverride,
            onClearOverride = viewModel::clearActivityOverride,
        )
    }

    SyncPullToRefresh(modifier = Modifier.fillMaxSize()) {
        // UI adaptative (guide Android adaptive apps) : deux volets seulement
        // en fenêtre vraiment large (≥ 840 dp). Entre 600 et 840 dp (miroir,
        // écran partagé redimensionné), la colonne unique reste plus lisible —
        // le passage brutal aux deux volets à 600 dp rendait le redimensionnement
        // de fenêtre instable (volets écrasés, états perdus).
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val expanded = maxWidth >= 840.dp
            if (expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    dateHeader()
                    banners()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(0.42f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            HomeIndicatorTiles(
                                state = state,
                                onOpenDetail = onOpenDetail,
                                stacked = true,
                            )
                            sportCard()
                            sensorNote()
                        }
                        Column(
                            modifier = Modifier
                                .weight(0.58f)
                                .verticalScroll(rememberScrollState()),
                        ) {
                            activitiesCard()
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    dateHeader()
                    banners()
                    // Tuiles compactes sur une ligne : icône visible, double
                    // anneau (360° = objectif), valeur colorée au centre.
                    // Hauteur intrinsèque obligatoire : un enfant « weight»
                    // d'une Column scrollable reçoit l'espace restant (0 quand
                    // la liste d'activités dépasse l'écran — tuiles invisibles,
                    // régression V1.16/V1.17, notamment en paysage ou fenêtre
                    // réduite). Les tuiles ne dépendent donc d'aucun espace
                    // restant : elles s'affichent toujours, quelle que soit la
                    // longueur de la liste ou la taille de la fenêtre.
                    HomeIndicatorTiles(
                        state = state,
                        onOpenDetail = onOpenDetail,
                        stacked = false,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    sportCard()
                    activitiesCard()
                    sensorNote()
                }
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
    onSaveOverride: (uid: String, startMillis: Long, endMillis: Long, distanceKm: Double?) -> Unit,
    onClearOverride: (uid: String) -> Unit,
) {
    var editing by remember { mutableStateOf<TodayActivityRow?>(null) }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
    ) {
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
                        if (activity.durationText.isNotBlank()) add(activity.durationText)
                        add("%.0f kcal".format(Locale.FRANCE, activity.kcal))
                        // Brut affiché à côté du net quand la source le fournit
                        // (règle R5.2 : le brut contient le BMR de la période).
                        if (activity.kcalGross > activity.kcal + 0.5) {
                            add("brut %.0f".format(Locale.FRANCE, activity.kcalGross))
                        }
                        if (activity.distanceKm > 0.0) add("%.2f km".format(Locale.FRANCE, activity.distanceKm))
                        activity.steps?.let { add("%,d pas".format(Locale.FRANCE, it)) }
                        if (activity.avgSpeedKmh > 0.0) add("%.1f km/h".format(Locale.FRANCE, activity.avgSpeedKmh))
                    }
                    Text(
                        parts.joinToString(" · ") + if (activity.estimated) " (estimation téléphone)" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                // Correction manuelle : crayon sur chaque ligne modifiable.
                activity.overrideUid?.let { uid ->
                    Text(
                        "Corriger",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .clickable { editing = activity },
                    )
                }
            }
        }
    }
    editing?.let { row ->
        ActivityEditDialog(
            title = row.label + " · " + row.timeText,
            initialStartMillis = row.startMillis,
            initialEndMillis = row.endMillis,
            initialDistanceKm = row.distanceKm,
            hasOverride = row.edited,
            onSave = { start, end, distance ->
                row.overrideUid?.let { uid -> onSaveOverride(uid, start, end, distance) }
            },
            onDelete = { row.overrideUid?.let(onClearOverride) },
            onDismiss = { editing = null },
        )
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
    objective: Int,
    dayLabels: List<String>,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    IndicatorIcons.sportDays,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text("Sport cette semaine", style = MaterialTheme.typography.labelLarge)
            }
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "$sportDays",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                    "/ " + (objective.takeIf { it > 0 } ?: 7),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
            val labels = if (dayLabels.isEmpty()) "aucune séance synchronisée" else dayLabels.joinToString(", ")
            Text(
                labels + " · hors marche",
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
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ),
    ) {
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

/**
 * Tuile indicateur compacte (style Health/Fit) : icône Material You dans une
 * pastille tonale, double anneau de progression (360° = objectif), valeur
 * colorée au centre et objectif « / 13 000 » en retrait sous la valeur.
 * À l'atteinte de l'objectif : bascule animée de couleur + check.
 */
/**
 * Tuiles d'indicateurs du jour : une ligne en fenêtre compacte, empilées en
 * colonne quand la fenêtre est large (mode adaptatif). Chaque tuile garde
 * toujours la même couleur tonale et le même lien de détail.
 */
@Composable
private fun HomeIndicatorTiles(
    state: HomeUiState,
    onOpenDetail: (String) -> Unit,
    stacked: Boolean,
    modifier: Modifier = Modifier,
) {
    val stats = state.todayResult
    val kcal = stats?.totalKcal ?: 0.0
    val steps = stats?.steps ?: 0
    val distanceKm = stats?.distanceKm ?: 0.0

    // Décimales adaptatives : au-delà de 10 km le texte ne tient plus dans
    // l'anneau avec 2 décimales (ex. « 13,98 km ») — on réduit à 1, puis 0.
    val distanceText = when {
        distanceKm >= 100.0 -> "%.0f km".format(Locale.FRANCE, distanceKm)
        distanceKm >= 10.0 -> "%.1f km".format(Locale.FRANCE, distanceKm)
        else -> "%.2f km".format(Locale.FRANCE, distanceKm)
    }

    val kcalTile: @Composable (Modifier) -> Unit = { m ->
        IndicatorTile(
            title = "Énergie",
            value = "%.0f".format(Locale.FRANCE, kcal),
            objective = state.objectives.dailyKcal.takeIf { it > 0.0 }
                ?.let { "/ %.0f".format(Locale.FRANCE, it) },
            progress = state.objectives.dailyKcal.takeIf { it > 0.0 }
                ?.let { (kcal / it).toFloat().coerceIn(0f, 3f) },
            accent = MaterialTheme.colorScheme.tertiary,
            container = MaterialTheme.colorScheme.tertiaryContainer,
            onContainer = MaterialTheme.colorScheme.onTertiaryContainer,
            onClick = { onOpenDetail("CALORIES_TOTAL") },
            icon = {
                Icon(
                    IndicatorIcons.calories,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.tertiary,
                )
            },
            modifier = m,
        )
    }
    val stepsTile: @Composable (Modifier) -> Unit = { m ->
        IndicatorTile(
            title = "Pas",
            value = "%,d".format(Locale.FRANCE, steps),
            objective = state.objectives.dailySteps.takeIf { it > 0 }
                ?.let { "/ %,d".format(Locale.FRANCE, it) },
            progress = state.objectives.dailySteps.takeIf { it > 0 }
                ?.let { (steps.toFloat() / it).coerceIn(0f, 3f) },
            accent = MaterialTheme.colorScheme.primary,
            container = MaterialTheme.colorScheme.primaryContainer,
            onContainer = MaterialTheme.colorScheme.onPrimaryContainer,
            onClick = { onOpenDetail("STEPS") },
            icon = {
                Icon(
                    IndicatorIcons.steps,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
            modifier = m,
        )
    }
    val distanceTile: @Composable (Modifier) -> Unit = { m ->
        IndicatorTile(
            title = "Distance",
            value = distanceText,
            objective = state.objectives.dailyDistanceKm.takeIf { it > 0.0 }
                ?.let { "/ %.0f km".format(Locale.FRANCE, it) },
            progress = state.objectives.dailyDistanceKm.takeIf { it > 0.0 }
                ?.let { (distanceKm / it).toFloat().coerceIn(0f, 3f) },
            accent = MaterialTheme.colorScheme.secondary,
            container = MaterialTheme.colorScheme.secondaryContainer,
            onContainer = MaterialTheme.colorScheme.onSecondaryContainer,
            onClick = { onOpenDetail("DISTANCE_KM") },
            icon = {
                DistanceIcon(
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.secondary,
                )
            },
            modifier = m,
        )
    }

    // Ordre demandé : pas à gauche, puis énergie, puis distance.
    if (stacked) {
        Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            stepsTile(Modifier.fillMaxWidth())
            kcalTile(Modifier.fillMaxWidth())
            distanceTile(Modifier.fillMaxWidth())
        }
    } else {
        Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            stepsTile(Modifier.weight(1f))
            kcalTile(Modifier.weight(1f))
            distanceTile(Modifier.weight(1f))
        }
    }
}

@Composable
private fun IndicatorTile(
    title: String,
    value: String,
    objective: String?,
    progress: Float?,
    accent: Color,
    container: Color,
    onContainer: Color,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reached = progress != null && progress >= 1f
    val valueColor by animateColorAsState(
        targetValue = if (reached) onContainer else accent,
        animationSpec = tween(400),
        label = "tileValueColor",
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        // Mode reduit (fenetre flottante, ecran partage) : l'anneau et les
        // textes s'adaptent a la largeur reelle ; les chiffres se reduisent
        // automatiquement au lieu d'etre coupes.
        val ringSize = (maxWidth - 24.dp).coerceIn(56.dp, 88.dp)
        var valueScale by remember(value) { mutableStateOf(1f) }
        var objectiveScale by remember(objective) { mutableStateOf(1f) }
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.cardColors(
                containerColor = container,
                contentColor = onContainer,
            ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .background(accent.copy(alpha = 0.18f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { icon() }
                    Text(
                        title,
                        style = MaterialTheme.typography.labelMedium,
                        color = onContainer.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                ProgressRing(
                    progress = progress,
                    baseColor = accent,
                    overlayColor = onContainer,
                    modifier = Modifier.size(ringSize),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 3.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                value,
                                style = MaterialTheme.typography.titleMedium,
                                fontSize = MaterialTheme.typography.titleMedium.fontSize * valueScale,
                                fontWeight = FontWeight.Bold,
                                color = valueColor,
                                maxLines = 1,
                                softWrap = false,
                                onTextLayout = {
                                    if (it.didOverflowWidth && valueScale > 0.45f) valueScale *= 0.85f
                                },
                            )
                            if (reached) {
                                Icon(
                                    Icons.Filled.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = valueColor,
                                )
                            }
                        }
                        objective?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = MaterialTheme.typography.labelSmall.fontSize * objectiveScale,
                                color = onContainer.copy(alpha = 0.75f),
                                maxLines = 1,
                                softWrap = false,
                                onTextLayout = {
                                    if (it.didOverflowWidth && objectiveScale > 0.45f) objectiveScale *= 0.85f
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProgressRing(
    progress: Float?,
    baseColor: Color,
    overlayColor: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val animated by animateFloatAsState(
        targetValue = progress ?: 0f,
        animationSpec = tween(700, easing = FastOutSlowInEasing),
        label = "ringProgress",
    )
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val stroke = 6.dp.toPx()
            val inset = stroke / 2
            val ringSize = Size(size.minDimension - stroke, size.minDimension - stroke)
            drawArc(
                color = baseColor.copy(alpha = 0.30f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = ringSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            if (progress != null && progress > 0f) {
                if (animated >= 1f) {
                    drawArc(
                        color = baseColor,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = ringSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                    val remainder = animated - floor(animated)
                    if (remainder > 0.01f) {
                        drawArc(
                            color = overlayColor.copy(alpha = 0.85f),
                            startAngle = -90f,
                            sweepAngle = 360f * remainder,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = ringSize,
                            style = Stroke(width = stroke, cap = StrokeCap.Round),
                        )
                    }
                } else {
                    drawArc(
                        color = baseColor,
                        startAngle = -90f,
                        sweepAngle = 360f * animated,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = ringSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                }
                // Point-curseur à l'extrémité de l'arc de progression : marque
                // visiblement la position actuelle sur l'anneau.
                val sweep = if (animated >= 1f) {
                    360f * (animated - floor(animated)).coerceIn(0f, 1f)
                } else {
                    360f * animated.coerceIn(0f, 1f)
                }
                if (sweep > 0.01f) {
                    val angleRad = Math.toRadians((-90f + sweep).toDouble())
                    val ringRadius = (size.minDimension - stroke) / 2f
                    val cursorRadius = stroke * 0.9f
                    val cx = size.width / 2f + ringRadius * cos(angleRad).toFloat()
                    val cy = size.height / 2f + ringRadius * sin(angleRad).toFloat()
                    drawCircle(
                        color = if (animated >= 1f) overlayColor else baseColor,
                        radius = cursorRadius,
                        center = Offset(cx, cy),
                    )
                }
            }
        }
        content()
    }
}
