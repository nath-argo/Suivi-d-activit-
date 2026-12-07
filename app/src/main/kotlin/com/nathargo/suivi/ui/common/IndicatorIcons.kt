package com.nathargo.suivi.ui.common

import androidx.annotation.DrawableRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsBike
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Hiking
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Pool
import androidx.compose.material.icons.filled.SportsScore
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import com.nathargo.suivi.R
import com.nathargo.suivi.domain.activity.ActivityType

/**
 * Icônes des indicateurs et des types d'activité — jeu Material neutre,
 * stable : chaque indicateur et chaque sport garde toujours la même icône.
 */
object IndicatorIcons {

    /** Icône d'un type d'activité (lignes d'activité et fiche détail). */
    fun activityTypeIcon(type: ActivityType): ImageVector = when (type) {
        ActivityType.WALKING -> Icons.Filled.DirectionsWalk
        ActivityType.HIKING -> Icons.Filled.Hiking
        ActivityType.RUNNING -> Icons.Filled.DirectionsRun
        ActivityType.BIKING -> Icons.Filled.DirectionsBike
        ActivityType.SWIMMING -> Icons.Filled.Pool
        ActivityType.STRENGTH_TRAINING -> Icons.Filled.FitnessCenter
        ActivityType.OTHER_SPORT -> Icons.Filled.SportsScore
        ActivityType.OTHER -> Icons.Filled.DirectionsWalk
    }

    /** Pas : chaussure légèrement levée. */
    val steps: ImageVector get() = Icons.Filled.DirectionsWalk

    /** Énergie dépensée : flamme. */
    val calories: ImageVector get() = Icons.Filled.LocalFireDepartment

    /** Jour(s) de sport : sportif avec un poids (haltère). */
    val sportDays: ImageVector get() = Icons.Filled.FitnessCenter

    /** Distance : icône dessinée (point — trait en pointillé — épingle). */
    @DrawableRes
    val distanceRes: Int = R.drawable.ic_distance
}

/** Icône distance (vecteur dessiné, API ImageVector indisponible en ressource). */
@Composable
fun DistanceIcon(modifier: Modifier = Modifier, tint: Color = Color.Unspecified) {
    androidx.compose.material3.Icon(
        painter = painterResource(IndicatorIcons.distanceRes),
        contentDescription = null,
        modifier = modifier,
        tint = tint,
    )
}
