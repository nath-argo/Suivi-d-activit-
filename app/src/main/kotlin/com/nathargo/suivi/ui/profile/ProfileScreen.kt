package com.nathargo.suivi.ui.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.health.connect.client.PermissionController
import com.nathargo.suivi.data.db.BodyMeasurementEntity
import com.nathargo.suivi.domain.format.DecimalInput
import com.nathargo.suivi.domain.model.Sex
import com.nathargo.suivi.log.SuiviLog
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dayFormat = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.FRANCE)
private val hourFormat = DateTimeFormatter.ofPattern("HH:mm", Locale.FRANCE)
private val shortDayFormat = DateTimeFormatter.ofPattern("dd/MM", Locale.FRANCE)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    onOpenObjectives: () -> Unit = {},
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val entries by viewModel.entries.collectAsStateWithLifecycle()
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val entryNote by viewModel.entryNote.collectAsStateWithLifecycle()
    val writePermissionNeeded by viewModel.writePermissionNeeded.collectAsStateWithLifecycle()

    // Demande de permissions d'écriture déclenchée uniquement quand des types
    // d'une mesure viennent d'être ignorés faute de permission (popup système).
    val writeLauncher = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract(),
    ) { granted ->
        SuiviLog.i("Profile", "permissions écriture Santé Connect accordées : ${granted.size}")
        viewModel.onWritePermissionResult()
    }

    LaunchedEffect(writePermissionNeeded) {
        if (writePermissionNeeded) {
            writeLauncher.launch(viewModel.bodyWritePermissions)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Données corporelles", style = MaterialTheme.typography.headlineSmall)
        Text(
            "La dernière mesure alimente l'en-tête et les calculs (BMR). " +
                "Chaque mesure est conservée dans l'app et écrite dans Santé Connect " +
                "(poids, taille, masse grasse, masse osseuse).",
            style = MaterialTheme.typography.bodySmall,
        )

        Button(
            onClick = { viewModel.openDraft(null) },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Text("  Ajouter une mesure")
        }

        TextButton(onClick = onOpenObjectives) {
            Text("Objectifs corporels")
        }

        entryNote?.let { note ->
            Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }

        LatestMeasureHeader(entries.firstOrNull())

        BodySeriesChart(
            title = "Poids",
            series = entries.filter { it.weightKg != null }.sortedBy { it.timestampMillis },
            valueOf = { it.weightKg },
            unitLabel = "kg",
            color = MaterialTheme.colorScheme.primary,
        )
        BodySeriesChart(
            title = "Masse grasse",
            series = entries.filter { it.bodyFatPercent != null }.sortedBy { it.timestampMillis },
            valueOf = { it.bodyFatPercent },
            unitLabel = "%",
            color = MaterialTheme.colorScheme.tertiary,
        )

        HistorySection(
            entries = entries,
            onEdit = viewModel::openDraft,
            onDelete = viewModel::deleteEntry,
        )

        HorizontalDivider()

        ProfileSection(state = state, viewModel = viewModel)

        state.error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        if (state.saved) {
            Text("Données enregistrées.", style = MaterialTheme.typography.bodySmall)
        }

        state.syncNote?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        OutlinedButton(
            onClick = viewModel::syncFromHealthConnect,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Importer la dernière mesure de Santé Connect")
        }
    }

    draft?.let { current ->
        EntryDialog(
            draft = current,
            onDraftChange = viewModel::onDraftChange,
            onDismiss = viewModel::dismissDraft,
            onSave = viewModel::saveEntry,
        )
    }
}

/** En-tête compact : dernière mesure (remplacée à chaque nouvelle entrée). */
@Composable
private fun LatestMeasureHeader(latest: BodyMeasurementEntity?) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (latest == null) {
                Text("Aucune mesure enregistrée.", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Ajoutez une mesure (bouton +) : poids, taille, masse grasse…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                return@Column
            }
            val instant = Instant.ofEpochMilli(latest.timestampMillis).atZone(ZoneId.systemDefault())
            Text(
                "Dernière mesure — ${dayFormat.format(instant)} à ${hourFormat.format(instant)}",
                style = MaterialTheme.typography.titleSmall,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Metric("Poids", latest.weightKg?.fmt() ?: "—", "kg")
                Metric("Taille", latest.heightCm?.fmt() ?: "—", "cm")
                Metric("Masse grasse", latest.bodyFatPercent?.fmt() ?: "—", "%")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Metric("Muscle", latest.musclePercent?.fmt() ?: "—", "%")
                Metric("Os", latest.boneMassKg?.fmt() ?: "—", "kg")
                Metric("Eau", latest.waterPercent?.fmt() ?: "—", "%")
            }
            Text(
                if (latest.writtenToHealthConnect) {
                    "Provenance : saisie manuelle · écrite dans Santé Connect"
                } else {
                    "Provenance : saisie manuelle (local)"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Metric(label: String, value: String, unit: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            "$value $unit",
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

/**
 * Évolution d'une mesure (poids, masse grasse…) : un graphe par donnée —
 * nuage de points relié par courbes, date en abscisse, valeur et unité en
 * ordonnée (échelle propre, 5 graduations). Rien ne s'affiche sous 2 mesures.
 */
@Composable
private fun BodySeriesChart(
    title: String,
    series: List<BodyMeasurementEntity>,
    valueOf: (BodyMeasurementEntity) -> Double?,
    unitLabel: String,
    color: Color,
) {
    if (series.isEmpty()) return
    val scale = Scale.of(series.mapNotNull(valueOf), unitLabel = unitLabel) ?: return
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant

    // Tracé progressif : la courbe se dessine de gauche à droite à chaque
    // changement de série (ajout, suppression, modification d'une mesure).
    val drawProgress = remember { Animatable(1f) }
    LaunchedEffect(series) {
        drawProgress.snapTo(0f)
        drawProgress.animateTo(
            1f,
            animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        )
    }

    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            LegendDot(color, "$title ($unitLabel)")
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Column(
                modifier = Modifier
                    .width(38.dp)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End,
            ) {
                // Échelle du bas vers le haut : min en bas, max en haut.
                (4 downTo 0).forEach { i ->
                    Text(
                        scale.tickText(i),
                        fontSize = 8.sp,
                        color = labelColor,
                    )
                }
            }
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                drawLine(
                    color = gridColor,
                    start = Offset(0f, size.height * 0.25f),
                    end = Offset(size.width, size.height * 0.25f),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)),
                    strokeWidth = 1f,
                )
                drawLine(
                    color = gridColor,
                    start = Offset(0f, size.height * 0.75f),
                    end = Offset(size.width, size.height * 0.75f),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)),
                    strokeWidth = 1f,
                )
                clipRect(right = size.width * drawProgress.value) {
                    drawSeries(series, valueOf, scale, color)
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            series.firstOrNull()?.let { Text(xLabel(it), fontSize = 8.sp, color = labelColor) }
            series.lastOrNull()?.let { Text(xLabel(it), fontSize = 8.sp, color = labelColor) }
        }
    }
}

private fun xLabel(entity: BodyMeasurementEntity): String {
    val date = Instant.ofEpochMilli(entity.timestampMillis).atZone(ZoneId.systemDefault()).toLocalDate()
    return shortDayFormat.format(date)
}

private fun DrawScope.drawSeries(
    series: List<BodyMeasurementEntity>,
    valueOf: (BodyMeasurementEntity) -> Double?,
    scale: Scale,
    color: Color,
) {
    // Abscisse = date réelle des enregistrements (position temporelle,
    // pas un index uniforme) ; les points sont toujours dessinés, la courbe
    // ne relie que s'il y a au moins deux mesures.
    val times = series.map { it.timestampMillis }
    val tMin = times.min()
    val tMax = times.max()
    val points = series.mapNotNull { entity ->
        valueOf(entity)?.let { value ->
            val x = if (tMax == tMin) {
                size.width / 2f
            } else {
                (entity.timestampMillis - tMin).toFloat() / (tMax - tMin).toFloat() * size.width
            }
            val y = size.height - (scale.fractionOf(value) * size.height).toFloat()
            Offset(x, y)
        }
    }
    if (points.size >= 2) {
        val path = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 1 until points.size) {
                val previous = points[i - 1]
                val current = points[i]
                val midX = (previous.x + current.x) / 2f
                cubicTo(midX, previous.y, midX, current.y, current.x, current.y)
            }
        }
        drawPath(path, color = color, style = Stroke(width = 3f, cap = StrokeCap.Round))
    }
    points.forEach { point ->
        drawCircle(color = color, radius = 5f, center = point)
        drawCircle(color = Color.Black, radius = 2f, center = point, alpha = 0.25f)
    }
}

/** Échelle verticale d'une série (bornes arrondies, 5 graduations). */
private data class Scale(
    val min: Double,
    val max: Double,
    private val unitLabel: String,
) {
    val span: Double get() = (max - min).coerceAtLeast(1e-9)

    fun fractionOf(value: Double): Double = ((value - min) / span).coerceIn(0.0, 1.0)

    /** Texte de la i-ème graduation (0 en bas → 4 en haut). */
    fun tickText(i: Int): String {
        val value = min + span * i / 4.0
        val rounded = Math.round(value * 10.0) / 10.0
        return if (rounded == rounded.toLong().toDouble()) {
            rounded.toLong().toString()
        } else {
            String.format(Locale.FRANCE, "%.1f", rounded)
        }
    }

    companion object {
        /** Bornes élargies de 10 % de chaque côté (données plates ⇒ ±1). */
        fun of(values: List<Double>, unitLabel: String): Scale? {
            if (values.isEmpty()) return null
            val rawMin = values.min()
            val rawMax = values.max()
            val padding = if (rawMax - rawMin < 1e-9) 1.0 else (rawMax - rawMin) * 0.10
            return Scale(
                min = (rawMin - padding).coerceAtLeast(0.0),
                max = rawMax + padding,
                unitLabel = unitLabel,
            )
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(8.dp).background(color, CircleShape))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Historique : chaque ligne est éditable (tap) et supprimable. */
@Composable
private fun HistorySection(
    entries: List<BodyMeasurementEntity>,
    onEdit: (Long) -> Unit,
    onDelete: (Long) -> Unit,
) {
    if (entries.isEmpty()) return
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Historique", style = MaterialTheme.typography.titleSmall)
            entries.forEach { entity ->
                val instant = Instant.ofEpochMilli(entity.timestampMillis).atZone(ZoneId.systemDefault())
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 4.dp),
                    ) {
                        Text(
                            "${shortDayFormat.format(instant)} ${hourFormat.format(instant)}",
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Text(
                            buildString {
                                entity.weightKg?.let { append("${it.fmt()} kg · ") }
                                entity.bodyFatPercent?.let { append("MG ${it.fmt()} % · ") }
                                entity.musclePercent?.let { append("muscle ${it.fmt()} % · ") }
                                entity.boneMassKg?.let { append("os ${it.fmt()} kg · ") }
                                entity.waterPercent?.let { append("eau ${it.fmt()} % · ") }
                            }.removeSuffix(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { entity.id.let(onEdit) }) {
                        Icon(Icons.Filled.Event, contentDescription = "Modifier la mesure")
                    }
                    IconButton(onClick = { entity.id.let(onDelete) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Supprimer la mesure")
                    }
                }
            }
        }
    }
}

/**
 * Section profil réduite à un résumé (âgé × sexe) avec menu « ⋮ » : une fois
 * l'âge renseigné, il n'y a rien à voir ni modifier au quotidien — l'édition
 * (âge, sexe) et l'import depuis le profil du téléphone vivent dans le menu.
 */
@Composable
private fun ProfileSection(state: ProfileFormState, viewModel: ProfileViewModel) {
    val context = LocalContext.current
    var menuOpen by remember { mutableStateOf(false) }
    var editorOpen by remember { mutableStateOf(false) }
    val contactsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            viewModel.importAgeFromPhone()
            viewModel.save()
        } else {
            viewModel.onPhoneProfilePermissionDenied()
        }
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Profil", style = MaterialTheme.typography.titleSmall)
                Text(
                    profileSummary(state),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                state.error?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                if (state.saved) {
                    Text("Profil enregistré.", style = MaterialTheme.typography.bodySmall)
                }
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "Menu profil")
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("Modifier l'âge et le sexe") },
                        onClick = {
                            menuOpen = false
                            editorOpen = true
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Importer l'âge depuis le profil du téléphone") },
                        onClick = {
                            menuOpen = false
                            val granted = androidx.core.content.ContextCompat.checkSelfPermission(
                                context,
                                android.Manifest.permission.READ_CONTACTS,
                            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                viewModel.importAgeFromPhone()
                                viewModel.save()
                            } else {
                                contactsLauncher.launch(android.Manifest.permission.READ_CONTACTS)
                            }
                        },
                    )
                }
            }
        }
    }

    if (editorOpen) {
        ProfileEditorDialog(
            state = state,
            viewModel = viewModel,
            onDismiss = { editorOpen = false },
        )
    }
}

private fun profileSummary(state: ProfileFormState): String = buildString {
    val age = state.ageYears.takeIf { it.isNotBlank() }
    append(if (age != null) "$age ans" else "âge non renseigné")
    append(" · ")
    append(if (state.sex == Sex.MALE) "Homme" else "Femme")
}

/** Édition occasionnelle du profil : âge et sexe, enregistrés explicitement. */
@Composable
private fun ProfileEditorDialog(
    state: ProfileFormState,
    viewModel: ProfileViewModel,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Modifier le profil") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = state.ageYears,
                    onValueChange = viewModel::onAgeChange,
                    label = { Text("Âge (années)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = state.sex == Sex.MALE,
                        onClick = { viewModel.onSexChange(Sex.MALE) },
                        label = { Text("Homme") },
                    )
                    FilterChip(
                        selected = state.sex == Sex.FEMALE,
                        onClick = { viewModel.onSexChange(Sex.FEMALE) },
                        label = { Text("Femme") },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                viewModel.save()
                onDismiss()
            }) { Text("Enregistrer") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        },
    )
}

/**
 * Champ de mesure au format imposé « 24,5 » : rouge + message dès qu'un
 * caractère interdit (point, espace…) est saisi ; l'enregistrement est bloqué.
 */
@Composable
private fun DecimalField(
    value: String,
    label: String,
    onValueChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        isError = DecimalInput.hasForbiddenCharacters(value),
        supportingText = if (DecimalInput.hasForbiddenCharacters(value)) {
            { Text("Format : 24,5 (virgule décimale)", color = MaterialTheme.colorScheme.error) }
        } else {
            null
        },
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Dialog d'ajout/édition : date et heure modifiables + mesures. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EntryDialog(
    draft: EntryDraft,
    onDraftChange: ((EntryDraft) -> EntryDraft) -> Unit,
    onDismiss: () -> Unit,
    onSave: (EntryDraft) -> Unit,
) {
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    val instant = Instant.ofEpochMilli(draft.timestampMillis).atZone(ZoneId.systemDefault())
    val formatInvalid = listOf(
        draft.weightKg,
        draft.heightCm,
        draft.bodyFatPercent,
        draft.musclePercent,
        draft.boneMassKg,
        draft.waterPercent,
    ).any { DecimalInput.hasForbiddenCharacters(it) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (draft.id == null) "Nouvelle mesure" else "Modifier la mesure") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { showDatePicker = true }) {
                        Icon(Icons.Filled.Event, contentDescription = null)
                        Text("  ${dayFormat.format(instant)}")
                    }
                    OutlinedButton(onClick = { showTimePicker = true }) {
                        Icon(Icons.Filled.Schedule, contentDescription = null)
                        Text("  ${hourFormat.format(instant)}")
                    }
                }
                DecimalField(
                    value = draft.weightKg,
                    label = "Poids (kg)",
                    onValueChange = { value -> onDraftChange { it.copy(weightKg = value) } },
                )
                DecimalField(
                    value = draft.heightCm,
                    label = "Taille (cm)",
                    onValueChange = { value -> onDraftChange { it.copy(heightCm = value) } },
                )
                DecimalField(
                    value = draft.bodyFatPercent,
                    label = "% de masse grasse",
                    onValueChange = { value -> onDraftChange { it.copy(bodyFatPercent = value) } },
                )
                DecimalField(
                    value = draft.musclePercent,
                    label = "% de masse musculaire",
                    onValueChange = { value -> onDraftChange { it.copy(musclePercent = value) } },
                )
                DecimalField(
                    value = draft.boneMassKg,
                    label = "Masse osseuse (kg)",
                    onValueChange = { value -> onDraftChange { it.copy(boneMassKg = value) } },
                )
                DecimalField(
                    value = draft.waterPercent,
                    label = "% d'eau",
                    onValueChange = { value -> onDraftChange { it.copy(waterPercent = value) } },
                )
                if (formatInvalid) {
                    Text(
                        "Format refusé : chiffres et virgule décimale uniquement (ex. 24,5) — sans point ni espace.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(draft) },
                enabled = !formatInvalid,
            ) { Text("Enregistrer") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        },
    )

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = draft.timestampMillis,
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { selectedUtc ->
                            val zone = ZoneId.systemDefault()
                            val current = Instant.ofEpochMilli(draft.timestampMillis).atZone(zone)
                            val picked = Instant.ofEpochMilli(selectedUtc).atZone(ZoneId.of("UTC"))
                            val merged = current
                                .withYear(picked.year)
                                .withMonth(picked.monthValue)
                                .withDayOfMonth(picked.dayOfMonth)
                            onDraftChange {
                                it.copy(timestampMillis = merged.toInstant().toEpochMilli())
                            }
                        }
                        showDatePicker = false
                    },
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Annuler") }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showTimePicker) {
        val timeState = rememberTimePickerState(
            initialHour = instant.hour,
            initialMinute = instant.minute,
            is24Hour = true,
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Heure de la mesure") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val zone = ZoneId.systemDefault()
                        val merged = Instant.ofEpochMilli(draft.timestampMillis).atZone(zone)
                            .withHour(timeState.hour)
                            .withMinute(timeState.minute)
                        onDraftChange { it.copy(timestampMillis = merged.toInstant().toEpochMilli()) }
                        showTimePicker = false
                    },
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Annuler") }
            },
        )
    }
}

private fun Double.fmt(): String {
    val rounded = Math.round(this * 10.0) / 10.0
    return if (rounded == rounded.toLong().toDouble()) {
        rounded.toLong().toString()
    } else {
        String.format(Locale.FRANCE, "%.1f", rounded)
    }
}
