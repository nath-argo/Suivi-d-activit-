package com.nathargo.suivi.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import com.nathargo.suivi.domain.format.DecimalInput
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Correction manuelle d'une ligne d'activité (V1.20) : heure de début, heure
 * de fin et distance — l'app recalcule ensuite les calories avec la formule
 * (fonctions pures). Format forcé « 24,5 » (DecimalInput) ; distance vide =
 * inchangée. « Supprimer la correction » restaure les données importées.
 */
@Composable
fun ActivityEditDialog(
    title: String,
    initialStartMillis: Long,
    initialEndMillis: Long,
    initialDistanceKm: Double,
    hasOverride: Boolean,
    onSave: (startMillis: Long, endMillis: Long, distanceKm: Double?) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val zone = ZoneId.systemDefault()
    val dayStartMillis = remember(initialStartMillis) {
        Instant.ofEpochMilli(initialStartMillis).atZone(zone).toLocalDate()
            .atStartOfDay(zone).toInstant().toEpochMilli()
    }
    val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.FRANCE)
    val initialStartText = timeFormatter.format(Instant.ofEpochMilli(initialStartMillis).atZone(zone))
    val initialEndText = timeFormatter.format(Instant.ofEpochMilli(initialEndMillis).atZone(zone))
    val initialDistanceText = if (initialDistanceKm > 0.0) {
        String.format(Locale.FRANCE, "%.2f", initialDistanceKm).trimEnd('0').trimEnd(',')
    } else {
        ""
    }

    var startText by remember { mutableStateOf(initialStartText) }
    var endText by remember { mutableStateOf(initialEndText) }
    var distanceText by remember { mutableStateOf(initialDistanceText) }

    val startMinutes = parseTime(startText)
    val endMinutes = parseTime(endText)
    val distanceKm = if (distanceText.isEmpty()) null else DecimalInput.parse(distanceText)
    val timesValid = startMinutes != null && endMinutes != null && endMinutes > startMinutes
    val distanceValid = !DecimalInput.hasForbiddenCharacters(distanceText) &&
        (distanceText.isEmpty() || (distanceKm != null && distanceKm >= 0.0))
    val valid = timesValid && distanceValid

    fun millisOf(minutes: Int): Long = dayStartMillis + minutes * 60_000L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Corriger l'activité") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = startText,
                        onValueChange = { startText = it },
                        label = { Text("Début") },
                        placeholder = { Text("HH:mm") },
                        isError = parseTime(startText) == null,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth().weight(1f),
                    )
                    OutlinedTextField(
                        value = endText,
                        onValueChange = { endText = it },
                        label = { Text("Fin") },
                        placeholder = { Text("HH:mm") },
                        isError = parseTime(endText) == null,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth().weight(1f),
                    )
                }
                OutlinedTextField(
                    value = distanceText,
                    onValueChange = { if (DecimalInput.isValid(it)) distanceText = it },
                    label = { Text("Distance (km)") },
                    placeholder = { Text("ex. 24,5 — vide = inchangée") },
                    isError = DecimalInput.hasForbiddenCharacters(distanceText),
                    supportingText = {
                        if (DecimalInput.hasForbiddenCharacters(distanceText)) {
                            Text("Format refusé : chiffres et virgule uniquement")
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = {
                    val s = startMinutes
                    val e = endMinutes
                    if (s != null && e != null && e > s) {
                        onSave(millisOf(s), millisOf(e), distanceKm)
                        onDismiss()
                    }
                },
            ) { Text("Enregistrer") }
        },
        dismissButton = {
            Row {
                if (hasOverride) {
                    TextButton(onClick = {
                        onDelete()
                        onDismiss()
                    }) { Text("Supprimer la correction") }
                }
                TextButton(onClick = onDismiss) { Text("Annuler") }
            }
        },
    )
}

/** « HH:mm » → minutes depuis minuit, null si invalide. */
private fun parseTime(raw: String): Int? {
    val match = Regex("""^(\d{1,2}):(\d{2})$""").find(raw.trim()) ?: return null
    val (h, m) = match.destructured
    val hour = h.toIntOrNull() ?: return null
    val minute = m.toIntOrNull() ?: return null
    if (hour !in 0..23 || minute !in 0..59) return null
    return hour * 60 + minute
}
