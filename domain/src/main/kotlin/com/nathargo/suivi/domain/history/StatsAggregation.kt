package com.nathargo.suivi.domain.history

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

/*
 * Note API : ce module ne doit utiliser que des API java.time de Java 8.
 * LocalDate.datesUntil (Java 9) n'existe pas sur Android < 34.
 */

/**
 * Agrégation des statistiques journalières pour les écrans de détail :
 * barres par jour (semaine / mois), par mois civil (année).
 * Moyenne pondérée par le nombre de jours réels de chaque barre (les jours
 * sans donnée comptent zéro, comme Google Fit).
 */
object StatsAggregation {

    data class Bucket(
        val label: String,
        val value: Double,
        val days: Int,
        val hasData: Boolean,
        /** Date à ouvrir au drill-down : jour de la barre, 1er du mois pour l'année. */
        val anchorDate: LocalDate,
    )

    private val dayLabelFormatter = DateTimeFormatter.ofPattern("dd/MM")
    private val monthLabelFormatter = DateTimeFormatter.ofPattern("MM/yyyy")

    /** Jours de la fenêtre [début ; fin] inclus — sans LocalDate.datesUntil (Java 9). */
    fun daysBetween(start: LocalDate, endInclusive: LocalDate): List<LocalDate> {
        val days = mutableListOf<LocalDate>()
        var date = start
        while (!date.isAfter(endInclusive)) {
            days.add(date)
            date = date.plusDays(1)
        }
        return days
    }

    fun daysOf(period: Period, anchor: LocalDate): List<LocalDate> {
        val range = period.range(anchor)
        return daysBetween(range.start, range.endInclusive)
    }

    /** Barres par jour sur la période (les jours absents de la liste valent zéro, hasData=false). */
    fun dailyBuckets(
        stats: List<DailyStats>,
        metric: StatMetric,
        period: Period,
        anchor: LocalDate,
    ): List<Bucket> {
        val byDate = stats.associateBy { it.date }
        return daysOf(period, anchor).map { date ->
            val day = byDate[date]
            Bucket(
                label = dayLabelFormatter.format(date),
                value = day?.let { metric.valueOf(it) } ?: 0.0,
                days = 1,
                hasData = day != null,
                anchorDate = date,
            )
        }
    }

    /** Mois civils de l'année de l'ancre (12 barres), pour la vue année. */
    fun monthlyBuckets(stats: List<DailyStats>, metric: StatMetric, anchor: LocalDate): List<Bucket> {
        val year = anchor.year
        val byDate = stats.associateBy { it.date }
        return (1..12).map { month ->
            val yearMonth = YearMonth.of(year, month)
            val first = yearMonth.atDay(1)
            val present = daysBetween(first, yearMonth.atEndOfMonth()).mapNotNull { byDate[it] }
            Bucket(
                label = monthLabelFormatter.format(first),
                value = present.sumOf { metric.valueOf(it) },
                days = yearMonth.lengthOfMonth(),
                hasData = present.isNotEmpty(),
                anchorDate = first,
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
