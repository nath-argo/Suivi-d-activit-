package com.nathargo.suivi.ui.indications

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
 * Page « Indications » (panneau latéral) : notice utilisateur qui explique
 * rapidement comment fonctionne l'app — comptage, synchro, estimations,
 * activités du jour, objectifs. Les notes techniques de l'accueil vivent ici.
 */
@Composable
fun IndicationsScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Indications", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Comment fonctionne Suivi d'activité — la notice complète des écrans.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        IndicationCard("Comptage des pas") {
            "Les pas sont comptés en continu par le podomètre du téléphone, à " +
                "partir de l'installation de l'app : le capteur ne fournit pas " +
                "d'historique, les premiers jours se remplissent donc progressivement."
        }
        IndicationCard("Synchro Santé Connect") {
            "La synchro est automatique à l'ouverture et à chaque tirage vers le " +
                "bas sur l'accueil : pas, distance, calories et activités des autres " +
                "applications (Google Fit, Google Health…) sont importés, avec la " +
                "provenance d'origine conservée. L'écran Synchro relance la même " +
                "opération manuellement."
        }
        IndicationCard("Activités du jour") {
            "Sous les tuiles de l'accueil, la liste « Activités du jour » réunit " +
                "les séances importées (heure de début-fin, type, distance, " +
                "calories) puis la marche quotidienne du téléphone, résumée sur " +
                "la journée. Toucher une séance ouvre sa fiche détaillée (vitesse, " +
                "dénivelé, horaires)."
        }
        IndicationCard("Calculs et estimations") {
            "Distance de marche : estimation foulée (0,413 × taille). Calories : " +
                "équivalent métabolique (MET) selon la vitesse réelle, nettes du " +
                "métabolisme de base ; la marche du quotidien suppose 4,5 km/h " +
                "(MET 3,3). Les formules détaillées apparaissent sous les " +
                "graphiques des pages pas et distance."
        }
        IndicationCard("Graphiques et navigation") {
            "Chaque indicateur s'ouvre directement sur la vue du jour (par " +
                "demi-heure) puis se déplie en semaine, mois, année : toucher une " +
                "barre ou une bulle du calendrier descend d'un niveau, les flèches " +
                "naviguent entre les périodes, le bouton « Aujourd'hui » revient " +
                "au jour courant."
        }
        IndicationCard("Objectifs") {
            "La page Objectifs (panneau latéral) fixe vos repères journaliers " +
                "(pas, distance, énergie, jours de sport par semaine) et vos " +
                "cibles corporelles (poids, masse grasse). Une fois définis, les " +
                "objectifs s'affichent en rappel dans les tuiles de l'accueil."
        }
        IndicationCard("Sources") {
            "L'écran Sources liste les applications qui écrivent dans Santé " +
                "Connect (provenances réelles de votre téléphone) et permet de " +
                "tester le comportement de fusion des pas : chaque chiffre affiché " +
                "reste traçable jusqu'à sa source."
        }
    }
}

@Composable
private fun IndicationCard(title: String, body: () -> String) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                body(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
