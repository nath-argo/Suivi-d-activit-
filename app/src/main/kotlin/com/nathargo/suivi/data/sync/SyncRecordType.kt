package com.nathargo.suivi.data.sync

/** Types de données du journal de synchro (filtre par type, CDC §0.1). */
enum class SyncRecordType(val label: String) {
    STEPS("Pas"),
    DISTANCE("Distance"),
    CALORIES("Calories totales"),
    SESSION("Activité"),
}
