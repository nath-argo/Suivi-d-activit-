package com.nathargo.suivi.ui.profile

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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nathargo.suivi.domain.model.Sex
import java.util.Locale

@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Profil", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Les calories (BMR, brut, net) utilisent le poids à la date de l'activité.",
            style = MaterialTheme.typography.bodySmall,
        )

        OutlinedTextField(
            value = state.weightKg,
            onValueChange = viewModel::onWeightChange,
            label = { Text("Poids (kg)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = state.heightCm,
            onValueChange = viewModel::onHeightChange,
            label = { Text("Taille (cm)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = state.ageYears,
            onValueChange = viewModel::onAgeChange,
            label = { Text("Âge (années)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Sexe", style = MaterialTheme.typography.labelMedium)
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
        }

        OutlinedTextField(
            value = state.bodyFatPercent,
            onValueChange = viewModel::onBodyFatChange,
            label = { Text("% de masse grasse (optionnel)") },
            supportingText = {
                Text(
                    "Si renseigné : formule Katch-McArdle (plus précise). Sinon ignoré silencieusement.",
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
            value = state.musclePercent,
            onValueChange = viewModel::onMuscleChange,
            label = { Text("% de masse musculaire (optionnel)") },
            supportingText = { Text("Info V0 : stocké, pas encore utilisé dans les calculs.") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
            value = state.boneMassKg,
            onValueChange = viewModel::onBoneMassChange,
            label = { Text("Masse osseuse en kg (optionnel)") },
            supportingText = { Text("Info V0 : stockée, pas encore utilisée dans les calculs.") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
            value = state.waterPercent,
            onValueChange = viewModel::onWaterChange,
            label = { Text("% d'eau (optionnel)") },
            supportingText = { Text("Info V0 : stocké, pas encore utilisé dans les calculs.") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        state.error?.let {
            Text(
                it,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (state.saved) {
            Text("Profil enregistré.", style = MaterialTheme.typography.bodySmall)
        }

        Button(onClick = viewModel::save, modifier = Modifier.fillMaxWidth()) {
            Text("Enregistrer")
        }
    }
}
