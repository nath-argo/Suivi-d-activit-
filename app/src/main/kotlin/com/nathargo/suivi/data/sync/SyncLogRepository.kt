package com.nathargo.suivi.data.sync

import com.nathargo.suivi.data.db.SyncRecordDao
import com.nathargo.suivi.data.db.SyncRecordEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

/** Journal de synchro persisté (lecture filtrable par type / journée / source). */
@Singleton
class SyncLogRepository @Inject constructor(
    private val dao: SyncRecordDao,
) {
    fun observe(type: SyncRecordType?, day: String?, dataOrigin: String?): Flow<List<SyncRecordEntity>> =
        dao.observe(type?.name, day, dataOrigin)

    fun observeDays(): Flow<List<String>> = dao.observeDays()

    fun observeDataOrigins(): Flow<List<String>> = dao.observeDataOrigins()

    suspend fun upsertAll(items: List<SyncRecordEntity>) = dao.upsertAll(items)
}
