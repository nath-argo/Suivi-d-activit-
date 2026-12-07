package com.nathargo.suivi.ui.licences

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Page « Licences » (panneau latéral) : références des licences des
 * composants tiers utilisés par l'application. L'app n'utilise aucune
 * dépendance Google directe hors Santé Connect (CDC §0).
 */
@Composable
fun LicencesScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Licences", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Suivi d'activité est un projet personnel. Les composants tiers " +
                "suivants sont utilisés dans le respect de leurs licences.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        LicenceCard(
            title = "AndroidX / Jetpack (Compose, Room, Navigation, Lifecycle)",
            licence = "Apache License 2.0",
            detail = "androidx.compose.*, androidx.room, androidx.navigation, androidx.lifecycle, " +
                "androidx.health.connect:connect-client (Santé Connect), androidx.hilt.",
        )
        LicenceCard(
            title = "Dagger Hilt (injection de dépendances)",
            licence = "Apache License 2.0",
            detail = "com.google.dagger:hilt-android — injection utilisée par l'app ; " +
                "aucun service Google n'est appelé par cette bibliothèque.",
        )
        LicenceCard(
            title = "Kotlin & kotlinx.coroutines",
            licence = "Apache License 2.0",
            detail = "Langage Kotlin et coroutines (JetBrains / Kotlin Foundation).",
        )
        LicenceCard(
            title = "Santé Connect (données santé de l'appareil)",
            licence = "SDK androidx.health.connect — Apache License 2.0",
            detail = "Les données importées restent la propriété de l'utilisateur et " +
                "proviennent des applications qu'il a lui-même connectées.",
        )
    }
}

@Composable
private fun LicenceCard(title: String, licence: String, detail: String) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(licence, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            Text(
                detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
