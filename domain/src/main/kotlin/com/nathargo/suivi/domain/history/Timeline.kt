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
}
