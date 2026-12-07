package com.example.data.sync

import com.example.data.DealHeavenRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class SyncStatusKind {
  NOT_JOINED,
  SYNCING,
  SYNCED,
  ERROR,
}

data class SyncUiState(
  val isJoined: Boolean = false,
  val shopEmail: String? = null,
  val projectUrl: String? = null,
  val kind: SyncStatusKind = SyncStatusKind.NOT_JOINED,
  val statusText: String = "Offline · not joined",
  val lastError: String? = null,
  val lastSyncAtMs: Long? = null,
)

@OptIn(FlowPreview::class)
class SyncManager(
  private val repository: DealHeavenRepository,
  private val authManager: SupabaseAuthManager,
  private val syncEngine: SyncEngine,
  private val clock: () -> Long = { System.currentTimeMillis() },
  private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {
  private val syncMutex = Mutex()
  @Volatile private var resyncRequested = false
  private var periodicJob: Job? = null

  private val _uiState = MutableStateFlow(initialState())
  val uiState: StateFlow<SyncUiState> = _uiState.asStateFlow()

  init {
    // Auto-sync 3 seconds after any local change
    scope.launch {
      repository.localChanges
        .debounce(3_000L)
        .collect {
          if (authManager.isJoined()) {
            syncNowBlocking()
          }
        }
    }
  }

  private fun initialState(): SyncUiState {
    val cfg = authManager.currentConfig()
    val joined = authManager.isJoined()
    return if (joined && cfg != null) {
      SyncUiState(
        isJoined = true,
        shopEmail = cfg.email,
        projectUrl = cfg.projectUrl,
        kind = SyncStatusKind.SYNCED,
        statusText = "Ready to sync",
      )
    } else {
      SyncUiState()
    }
  }

  fun onAppForeground() {
    if (authManager.isJoined()) {
      syncNow()
    }
    if (periodicJob?.isActive != true) {
      periodicJob =
        scope.launch {
          while (isActive) {
            delay(60_000L)
            if (authManager.isJoined()) {
              syncNowBlocking()
            }
          }
        }
    }
  }

  fun onAppBackground() {
    periodicJob?.cancel()
    periodicJob = null
  }

  suspend fun joinShop(
    rawUrl: String,
    anonKey: String,
    email: String,
    password: String,
  ): Result<SyncSummary> {
    return try {
      _uiState.update {
        it.copy(kind = SyncStatusKind.SYNCING, statusText = "Signing in…", lastError = null)
      }
      val cfg = authManager.signInWithPassword(rawUrl, anonKey, email, password)
      repository.clearSyncCursors()
      _uiState.update {
        it.copy(
          isJoined = true,
          shopEmail = cfg.email,
          projectUrl = cfg.projectUrl,
          kind = SyncStatusKind.SYNCING,
          statusText = "Pulling shop data…",
          lastError = null,
        )
      }
      val summary = runSingleFlightSync()
      Result.success(summary)
    } catch (e: SyncException) {
      _uiState.update {
        it.copy(
          kind = SyncStatusKind.ERROR,
          statusText = e.userMessage,
          lastError = e.userMessage,
        )
      }
      Result.failure(e)
    } catch (e: Exception) {
      val msg = e.message ?: "Could not connect to Supabase."
      _uiState.update {
        it.copy(kind = SyncStatusKind.ERROR, statusText = msg, lastError = msg)
      }
      Result.failure(e)
    }
  }

  fun syncNow() {
    scope.launch { syncNowBlocking() }
  }

  suspend fun syncNowBlocking(): Result<SyncSummary> {
    if (!authManager.isJoined()) {
      _uiState.update {
        it.copy(
          isJoined = false,
          kind = SyncStatusKind.NOT_JOINED,
          statusText = "Not signed in",
          lastError = "Join your shop to sync.",
        )
      }
      return Result.failure(SyncException.NotSignedIn())
    }

    if (syncMutex.isLocked) {
      resyncRequested = true
      return Result.success(SyncSummary(0, 0))
    }

    return try {
      val summary = runSingleFlightSync()
      Result.success(summary)
    } catch (e: SyncException) {
      _uiState.update {
        it.copy(
          kind = SyncStatusKind.ERROR,
          statusText = e.userMessage,
          lastError = e.userMessage,
        )
      }
      Result.failure(e)
    } catch (e: Exception) {
      val msg = e.message ?: "Sync failed"
      _uiState.update {
        it.copy(kind = SyncStatusKind.ERROR, statusText = msg, lastError = msg)
      }
      Result.failure(e)
    }
  }

  private suspend fun runSingleFlightSync(): SyncSummary {
    return syncMutex.withLock {
      var totalPushed = 0
      var totalPulled = 0
      do {
        resyncRequested = false
        _uiState.update {
          it.copy(kind = SyncStatusKind.SYNCING, statusText = "Syncing…", lastError = null)
        }
        val summary = syncEngine.syncAll()
        totalPushed += summary.pushedRows
        totalPulled += summary.pulledRows
      } while (resyncRequested)

      val now = clock()
      _uiState.update {
        it.copy(
          isJoined = true,
          kind = SyncStatusKind.SYNCED,
          statusText = "Synced just now",
          lastError = null,
          lastSyncAtMs = now,
        )
      }
      SyncSummary(totalPushed, totalPulled)
    }
  }

  fun signOut() {
    authManager.signOut()
    scope.launch { repository.clearSyncCursors() }
    _uiState.value = SyncUiState()
  }
}
