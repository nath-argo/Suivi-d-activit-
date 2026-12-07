package com.nathargo.suivi.log

import android.util.Log

/**
 * Journalisation structurée (CDC §0.3) : préfixe unique, niveaux contrôlés,
 * activable en debug. Toutes les erreurs des sources de données passent par ici.
 */
object SuiviLog {

    const val TAG_PREFIX = "Suivi/"
    const val MAX_TAG_LENGTH = 23

    @Volatile
    var debugEnabled: Boolean = false

    fun d(tag: String, message: String) {
        if (debugEnabled) Log.d(safeTag(tag), message)
    }

    fun i(tag: String, message: String) {
        Log.i(safeTag(tag), message)
    }

    fun w(tag: String, message: String, throwable: Throwable? = null) {
        Log.w(safeTag(tag), message, throwable)
    }

    fun e(tag: String, message: String, throwable: Throwable? = null) {
        Log.e(safeTag(tag), message, throwable)
    }

    private fun safeTag(tag: String): String {
        val full = TAG_PREFIX + tag
        return if (full.length <= MAX_TAG_LENGTH) full else full.take(MAX_TAG_LENGTH)
    }
}
