package com.nathargo.suivi.ui.sync

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.health.connect.client.PermissionController
import com.nathargo.suivi.data.db.SyncRecordEntity
import com.nathargo.suivi.data.healthconnect.HealthConnectRepository
import com.nathargo.suivi.data.sync.ActivitySessionRepository
import com.nathargo.suivi.data.sync.SyncLogRepository
import com.nathargo.suivi.data.sync.SyncManager
import com.nathargo.suivi.data.sync.SyncManager.SyncState
import com.nathargo.suivi.data.sync.SyncRecordType
import com.nathargo.suivi.log.SuiviLog
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SyncFilters(
    val type: SyncRecordType? = null,
    val day: String? = null,
    val origin: String? = null,
)

data class SyncUiState(
    val filters: SyncFilters = SyncFilters(),
    val records: List<SyncRecordEntity> = emptyList(),
    val days: List<String> = emptyList(),
    val origins: List<String> = emptyList(),
    val syncState: SyncState = SyncState(),
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SyncViewModel @Inject constructor(
    private val syncManager: SyncManager,
    private val syncLogRepository: SyncLogRepository,
    private val healthConnectRepository: HealthConnectRepository,
    activitySessionRepository: ActivitySessionRepository,
) : ViewModel() {

    private val filters = MutableStateFlow(SyncFilters())

    init {
        syncNow()
    }

    /** Permissions de lecture attendues pour la contract Health Connect. */
    val healthConnectPermissions: Set<String> = healthConnectRepository.requiredPermissions

    /**
     * Retour du launcher de permissions : relance toujours la synchro —
     * syncNow() rafraîchit l'état (disponible/permissions) et la carte de
     * statut affiche alors la situation réelle, jamais de silence.
     */
    fun onPermissionsResult(granted: Set<String>) {
        SuiviLog.i(TAG, "retour des permissions : ${granted.size} accordée(s)")
        syncNow()
    }

    fun setFilters(value: SyncFilters) {
        filters.value = value
    }

    fun syncNow() {
        viewModelScope.launch {
            runCatching { syncManager.syncNow() }
                .onFailure { SuiviLog.e(TAG, "synchro manuelle impossible", it) }
        }
    }

    private val records = filters.flatMapLatest { current ->
        syncLogRepository.observe(current.type, current.day, current.origin)
    }

    private val origins = combine(
        syncLogRepository.observeDataOrigins(),
        activitySessionRepository.observeDataOrigins(),
    ) { fromLog, fromSessions ->
        (fromLog + fromSessions).distinct().sorted()
    }

    val uiState: StateFlow<SyncUiState> = combine(
        filters,
        records,
        syncLogRepository.observeDays(),
        origins,
        syncManager.state,
    ) { current, recordList, days, originList, syncState ->
        SyncUiState(
            filters = current,
            records = recordList,
            days = days,
            origins = originList,
            syncState = syncState,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SyncUiState(),
    )

    /** Session liée à un enregistrement (uid « SESSION|<id> »), pour le drill-down. */
    fun sessionIdOf(record: SyncRecordEntity): String? =
        if (record.type == SyncRecordType.SESSION.name) record.uid.removePrefix("SESSION|") else null

    private companion object {
        const val TAG = "SyncVM"
    }
}
