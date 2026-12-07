package com.nathargo.suivi.ui.detail

import com.nathargo.suivi.domain.history.StatMetric
import java.util.Locale

/** Formatage affichage des métriques : jamais de chiffre sans unité (CDC §0.4). */

fun metricTitle(metric: StatMetric): String = when (metric) {
    StatMetric.STEPS -> "Pas"
    StatMetric.DISTANCE_KM -> "Distance"
    StatMetric.CALORIES_TOTAL -> "Calories"
    StatMetric.CALORIES_BMR -> "Calories — BMR"
    StatMetric.CALORIES_ACTIVE_NET -> "Calories — activité nette"
    StatMetric.CALORIES_ACTIVE_GROSS -> "Calories — activité brute"
}

fun formatValue(value: Double, metric: StatMetric): String = when (metric) {
    StatMetric.STEPS -> "%,.0f".format(Locale.FRANCE, value)
    StatMetric.DISTANCE_KM -> "%.2f".format(Locale.FRANCE, value)
    else -> "%.0f".format(Locale.FRANCE, value)
}
