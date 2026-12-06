package com.nathargo.suivi.domain.history

import java.time.LocalDate
import java.time.format.DateTimeFormatter

/*
 * Note API : ce module ne doit utiliser que des API java.time de Java 8.
 * LocalDate.datesUntil (Java 9) n'existe pas sur Android < 34 et fermerait
 * l'application à l'ouverture des écrans de détail (crash NoSuchMethodError).
 */

/**
 * Agrégation des statistiques journalières pour les écrans de détail
 * (barres par jour ; par mois pour la vue année). Moyenne pondérée par le
 * nombre de jours réels de chaque barre (les jours sans donnée comptent zéro,
 * comme Google Fit).
 */
object StatsAggregation {

    data class Bucket(
        val label: String,
        val value: Double,
        val days: Int,
        val hasData: Boolean,
    )

    private val dayLabelFormatter = DateTimeFormatter.ofPattern("dd/MM")
    private val monthLabelFormatter = DateTimeFormatter.ofPattern("MM/yyyy")

    /** Jours de la fenêtre, bornes incluses — sans LocalDate.datesUntil (Java 9, absent d'Android < 34). */
    fun daysOf(period: Period, reference: LocalDate): List<LocalDate> {
        val range = period.range(reference)
        val days = mutableListOf<LocalDate>()
        var date = range.start
        while (!date.isAfter(range.endInclusive)) {
            days.add(date)
            date = date.plusDays(1)
        }
        return days
    }

    /** Barres par jour sur la période (les jours absents de la liste valent zéro, hasData=false). */
    fun dailyBuckets(
        stats: List<DailyStats>,
        metric: StatMetric,
        period: Period,
        reference: LocalDate,
    ): List<Bucket> {
        val byDate = stats.associateBy { it.date }
        return daysOf(period, reference).map { date ->
            val day = byDate[date]
            Bucket(
                label = dayLabelFormatter.format(date),
                value = day?.let { metric.valueOf(it) } ?: 0.0,
                days = 1,
                hasData = day != null,
            )
        }
    }

    /** Barres par mois civil (somme des jours), pour la vue année. */
    fun monthlyBuckets(stats: List<DailyStats>, metric: StatMetric, reference: LocalDate): List<Bucket> {
        val months = daysOf(Period.YEAR, reference).groupBy { it.year to it.month }
        val byDate = stats.associateBy { it.date }
        return months.map { (_, days) ->
            val first = days.first()
            val present = days.mapNotNull { byDate[it] }
            Bucket(
                label = monthLabelFormatter.format(first),
                value = present.sumOf { metric.valueOf(it) },
                days = days.size,
                hasData = present.isNotEmpty(),
            )
        }
    }

    fun total(buckets: List<Bucket>): Double = buckets.sumOf { it.value }

    /** Moyenne par jour réel, jours sans donnée comptés zéro. */
    fun averagePerDay(buckets: List<Bucket>): Double {
        val days = buckets.sumOf { it.days }
        if (days == 0) return 0.0
        return total(buckets) / days
    }
}
