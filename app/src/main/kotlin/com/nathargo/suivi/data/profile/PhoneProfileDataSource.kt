package com.nathargo.suivi.data.profile

import android.content.Context
import android.provider.ContactsContract
import com.nathargo.suivi.domain.format.BirthDate
import com.nathargo.suivi.log.SuiviLog
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Profil du téléphone (ContactsContract.Profile) — seule source de la date de
 * naissance : Santé Connect n'expose aucun type « date de naissance ».
 * La permission READ_CONTACTS est demandée au geste utilisateur, jamais au
 * démarrage ; toute erreur est interceptée (jamais de plantage).
 */
@Singleton
class PhoneProfileDataSource @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    /** Année de naissance du profil du téléphone, ou null (absente / refus / erreur). */
    fun birthYear(): Int? = runCatching {
        val dataUri = ContactsContract.Profile.CONTENT_URI
            .buildUpon()
            .appendPath(ContactsContract.Contacts.Data.CONTENT_DIRECTORY)
            .build()
        context.contentResolver.query(
            dataUri,
            arrayOf(ContactsContract.CommonDataKinds.Event.START_DATE),
            "${ContactsContract.CommonDataKinds.Event.MIMETYPE} = ? AND " +
                "${ContactsContract.CommonDataKinds.Event.TYPE} = ?",
            arrayOf(
                ContactsContract.CommonDataKinds.Event.CONTENT_ITEM_TYPE,
                ContactsContract.CommonDataKinds.Event.TYPE_BIRTHDAY.toString(),
            ),
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) BirthDate.year(cursor.getString(0)) else null
        }
    }
        .onFailure { SuiviLog.w(TAG, "lecture du profil téléphone impossible : ${it.message}") }
        .getOrNull()

    private companion object {
        const val TAG = "PhoneProfile"
    }
}
