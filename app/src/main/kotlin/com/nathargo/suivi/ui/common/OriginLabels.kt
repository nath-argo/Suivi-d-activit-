package com.nathargo.suivi.ui.common

/**
 * Libellés affichables des provenances Health Connect (dataOrigin).
 * Les noms de paquets connus sont traduits en nom d'application ; les autres
 * gardent leur suffixe de paquet lisible (aucune donnée inventée).
 */
object OriginLabels {

    private val knownPackages: Map<String, String> = mapOf(
        "com.google.android.apps.fitness" to "Google Fit",
        "com.google.android.apps.healthdata" to "Health Connect",
        "com.google.android.gms" to "Services Google",
        "com.sec.android.app.shealth" to "Samsung Health",
        "com.huawei.health" to "Huawei Santé",
        "com.huawei.hid" to "Huawei Santé",
        "com.xiaomi.mi.health" to "Mi Fitness",
        "com.runtastic.android" to "adidas Running",
        "com.strava" to "Strava",
        "com.getremarkable.fx" to "Remarkable",
    )

    /** Libellé court d'un paquet : nom d'app connu, sinon suffixe du paquet. */
    fun label(packageName: String): String {
        val trimmed = packageName.trim()
        if (trimmed.isEmpty()) return "inconnue"
        return knownPackages[trimmed]
            ?: trimmed.substringAfterLast('.', "").ifBlank { trimmed }
    }
}
