package com.nathargo.suivi.ui.chrome

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nathargo.suivi.data.sync.SyncManager
import com.nathargo.suivi.data.sync.SyncManager.SyncState
import com.nathargo.suivi.log.SuiviLog
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Actions de la barre du haut : relance de synchro + état (icônes de la page Activités). */
@HiltViewModel
class ChromeViewModel @Inject constructor(
    private val syncManager: SyncManager,
) : ViewModel() {

    val syncState: StateFlow<SyncState> = syncManager.state

    fun syncNow() {
        viewModelScope.launch {
            runCatching { syncManager.syncNow() }
                .onFailure { SuiviLog.e(TAG, "synchro depuis la barre du haut impossible", it) }
        }
    }

    private companion object {
        const val TAG = "ChromeVM"
    }
}
