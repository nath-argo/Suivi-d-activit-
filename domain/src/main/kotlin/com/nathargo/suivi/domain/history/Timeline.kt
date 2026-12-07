package com.nathargo.suivi.domain.history

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Valeurs horodatées (enregistrements bruts Health Connect) et barres temporelles
 * de la vue Jour. Toutes les fonctions sont pures : la zone est passée en paramètre.
 */
data class TimedValue(
    val startMillis: Long,
    val endMillis: Long,
    val value: Double,
    val origin: String = "",
)

object Timeline {

    /** Barre d'un créneau de la journée ([slotMinutes] minutes par créneau). */
    data class SlotBucket(
        /** Index du créneau dans la journée (0 = premier créneau après minuit). */
        val slot: Int,
        /** Minute de début du créneau dans la journée (0, 30, 60…). */
        val startMinuteOfDay: Int,
        val value: Double,
        val hasData: Boolean,
    ) {
        val label: String
            get() {
                val hour = startMinuteOfDay / 60
                val minute = startMinuteOfDay % 60
                return if (minute == 0) "${hour}h" else "%dh%02d".format(hour, minute)
            }
    }

    const val MINUTES_PER_DAY = 24 * 60

    /**
     * Barres par créneau de [slotMinutes] minutes pour une journée : la valeur d'un
     * enregistrement est portée par le créneau de son début (les enregistrements
     * Health Connect sont courts). Les enregistrements hors de la journée sont ignorés.
     */
    fun timeBuckets(
        records: List<TimedValue>,
        day: LocalDate,
        zone: ZoneId,
        slotMinutes: Int,
    ): List<SlotBucket> {
        require(slotMinutes in 1..MINUTES_PER_DAY) { "créneau invalide : $slotMinutes min" }
        val slotCount = MINUTES_PER_DAY / slotMinutes
        val dayStart = day.atStartOfDay(zone).toInstant().toEpochMilli()
        val dayEnd = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val sums = DoubleArray(slotCount)
        val touched = BooleanArray(slotCount)
        records.forEach { record ->
            val start = Instant.ofEpochMilli(record.startMillis).atZone(zone)
            if (start.toLocalDate() != day) return@forEach
            val minuteOfDay = start.hour * 60 + start.minute
            val slot = minuteOfDay / slotMinutes
            if (slot in 0 until slotCount) {
                sums[slot] += record.value
                touched[slot] = true
            }
        }
        return (0 until slotCount).map { slot ->
            SlotBucket(
                slot = slot,
                startMinuteOfDay = slot * slotMinutes,
                value = sums[slot],
                hasData = touched[slot],
            )
        }
    }

    /** Barres horaires (créneaux de 60 minutes). */
    fun hourlyBuckets(
        records: List<TimedValue>,
        day: LocalDate,
        zone: ZoneId,
    ): List<SlotBucket> = timeBuckets(records, day, zone, slotMinutes = 60)

    /**
     * Barres par créneau avec **répartition temporelle des enregistrements
     * longs** : une valeur couvrant plusieurs créneaux (calories actives
     * publiées par Google Fit sous forme de plages de plusieurs heures) est
     * répartie au prorata du temps passé dans chaque créneau, au lieu d'être
     * portée en bloc par le créneau de son début (sinon une seule barre à
     * 00:00 concentre la matinée entière). Les enregistrements courts
     * (≤ [slotMinutes]) gardent le comportement de [timeBuckets].
     */
    fun timeBucketsDistributed(
        records: List<TimedValue>,
        day: LocalDate,
        zone: ZoneId,
        slotMinutes: Int,
    ): List<SlotBucket> {
        require(slotMinutes in 1..MINUTES_PER_DAY) { "créneau invalide : $slotMinutes min" }
        val slotCount = MINUTES_PER_DAY / slotMinutes
        val dayStart = day.atStartOfDay(zone).toInstant().toEpochMilli()
        val dayEnd = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val slotSpanMs = slotMinutes * 60_000L
        val sums = DoubleArray(slotCount)
        val touched = BooleanArray(slotCount)
        records.forEach { record ->
            val duration = record.endMillis - record.startMillis
            if (record.endMillis <= dayStart || record.startMillis >= dayEnd || duration <= 0) {
                return@forEach
            }
            if (duration <= slotSpanMs) {
                // Enregistrement court : créneau de son début (comportement
                // identique à timeBuckets).
                val start = Instant.ofEpochMilli(record.startMillis).atZone(zone)
                if (start.toLocalDate() != day) return@forEach
                val slot = (start.hour * 60 + start.minute) / slotMinutes
                if (slot in 0 until slotCount) {
                    sums[slot] += record.value
                    touched[slot] = true
                }
            } else {
                // Enregistrement long : part de valeur dans chaque créneau
                // recouvert, au prorata du temps de recouvrement.
                val firstSlot = (((record.startMillis - dayStart) / slotSpanMs)
                    .coerceIn(0L, (slotCount - 1).toLong())).toInt()
                val lastSlot = (((record.endMillis - dayStart - 1) / slotSpanMs)
                    .coerceIn(0L, (slotCount - 1).toLong())).toInt()
                for (slot in firstSlot..lastSlot) {
                    val slotStart = dayStart + slot * slotSpanMs
                    val slotEnd = slotStart + slotSpanMs
                    val overlapMs = (minOf(record.endMillis, slotEnd) -
                        maxOf(record.startMillis, slotStart)).coerceAtLeast(0L)
                    if (overlapMs > 0) {
                        sums[slot] += record.value * (overlapMs.toDouble() / duration)
                        touched[slot] = true
                    }
                }
            }
        }
        return (0 until slotCount).map { slot ->
            SlotBucket(
                slot = slot,
                startMinuteOfDay = slot * slotMinutes,
                value = sums[slot],
                hasData = touched[slot],
            )
        }
    }
}
