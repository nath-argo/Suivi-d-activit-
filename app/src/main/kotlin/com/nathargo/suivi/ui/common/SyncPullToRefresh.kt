package com.nathargo.suivi.ui.common

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.nathargo.suivi.data.sync.SyncManager
import com.nathargo.suivi.log.SuiviLog
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Tirage vers le bas partagé (V1.3) : relance la synchronisation Health Connect
 * depuis toutes les pages hors panneau latéral. Le composant gère la fenêtre
 * visible minimale de l'indicateur (600 ms) pour un retour perceptible même
 * quand la synchro est rapide ou ignorée (permissions manquantes).
 */
@HiltViewModel
class SyncRefreshViewModel @Inject constructor(
    private val syncManager: SyncManager,
) : ViewModel() {

    val running: StateFlow<Boolean> = syncManager.state
        .map { it.running }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun syncNow() {
        viewModelScope.launch {
            runCatching { syncManager.syncNow() }
                .onFailure { SuiviLog.e(TAG, "synchro impossible", it) }
        }
    }

    private companion object {
        const val TAG = "SyncRefresh"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SyncPullToRefresh(
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit,
) {
    val viewModel: SyncRefreshViewModel = hiltViewModel()
    val running by viewModel.running.collectAsStateWithLifecycle()
    val pullState = rememberPullToRefreshState()
    var refreshWindow by remember { mutableStateOf(false) }

    LaunchedEffect(running) {
        if (!running && refreshWindow) {
            delay(600)
            refreshWindow = false
        }
    }

    // Indicateur visible uniquement pour un tirage utilisateur : les synchros
    // automatiques (démarrage, périodique) ne doivent pas faire apparaître le
    // spinner sur toutes les pages — c'est ce qui donnait l'impression d'une
    // « synchro en boucle » (régression rapportée V1.18). La fenêtre de 600 ms
    // garantit un retour perceptible même quand la synchro est rapide.
    PullToRefreshBox(
        isRefreshing = refreshWindow,
        onRefresh = {
            refreshWindow = true
            viewModel.syncNow()
        },
        state = pullState,
        modifier = modifier,
        content = content,
    )
}
