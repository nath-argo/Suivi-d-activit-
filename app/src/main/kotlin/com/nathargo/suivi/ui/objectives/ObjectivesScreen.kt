package com.nathargo.suivi.ui.objectives

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nathargo.suivi.domain.format.DecimalInput

/**
 * Page « Objectifs » (panneau latéral) en deux parties :
 *  1. Objectifs d'activités — pas, distance, énergie (journaliers) et jours
 *     de sport par semaine ;
 *  2. Objectifs corporels — poids et masse grasse cibles.
 * Les objectifs alimentent le rappel affiché dans les tuiles de l'accueil.
 */
@Composable
fun ObjectivesScreen(
    onClose: () -> Unit = {},
    viewModel: ObjectivesViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Objectifs", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Un objectif vide ou à 0 n'affiche aucun rappel. Format des nombres : " +
                "24,5 (virgule décimale, sans point ni espace).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    "Objectifs d'activités",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                IntField(
                    label = "Pas par jour",
                    value = state.dailySteps,
                    onValueChange = viewModel::onDailyStepsChange,
                )
                DecimalField(
                    label = "Distance par jour (km)",
                    value = state.dailyDistanceKm,
                    onValueChange = viewModel::onDailyDistanceChange,
                )
                DecimalField(
                    label = "Énergie dépensée par jour (kcal)",
                    value = state.dailyKcal,
                    onValueChange = viewModel::onDailyKcalChange,
                )
                IntField(
                    label = "Jours de sport par semaine (0 à 7)",
                    value = state.weeklySportDays,
                    onValueChange = viewModel::onWeeklySportDaysChange,
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    "Objectifs corporels",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                DecimalField(
                    label = "Poids cible (kg)",
                    value = state.targetWeightKg,
                    onValueChange = viewModel::onTargetWeightChange,
                )
                DecimalField(
                    label = "Masse grasse cible (%)",
                    value = state.targetBodyFatPercent,
                    onValueChange = viewModel::onTargetBodyFatChange,
                )
            }
        }

        if (state.saved) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "Bien enregistré",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                Button(onClick = {
                    viewModel.confirm()
                    onClose()
                }) { Text("OK") }
                TextButton(onClick = viewModel::revert) { Text("Annuler") }
            }
        } else {
            Button(
                onClick = viewModel::save,
                enabled = state.inputsValid,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Enregistrer les objectifs") }
        }

        state.error?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

/** Champ d'entiers (pas, jours de sport) — chiffres seuls. */
@Composable
private fun IntField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { raw -> onValueChange(raw.filter { it.isDigit() }.take(7)) },
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Champ décimal au format imposé « 24,5 » : rouge dès qu'un caractère est interdit. */
@Composable
private fun DecimalField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
) {
    val invalid = DecimalInput.hasForbiddenCharacters(value)
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        isError = invalid,
        supportingText = if (invalid) {
            { Text("Format : 24,5 (virgule décimale)", color = MaterialTheme.colorScheme.error) }
        } else {
            null
        },
        modifier = Modifier.fillMaxWidth(),
    )
}
