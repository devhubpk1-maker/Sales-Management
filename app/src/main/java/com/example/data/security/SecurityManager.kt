package com.example.data.security

import com.example.data.DealHeavenRepository
import com.example.data.db.UserEntity
import com.example.data.sync.SecureTokenStore
import com.example.data.sync.SupabaseUrlCleaner
import com.example.data.sync.SyncException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

sealed interface PinVerifyResult {
  data class Success(val user: UserEntity) : PinVerifyResult
  data class InvalidPin(val remainingAttempts: Int, val lockedSeconds: Int = 0) : PinVerifyResult
  data class LockedOut(val remainingSeconds: Int) : PinVerifyResult
  data class InvalidInput(val message: String) : PinVerifyResult
}

sealed interface ChangePinResult {
  data object Success : ChangePinResult
  data class Error(val message: String) : ChangePinResult
}

data class SecurityUiState(
  val teamUsers: List<UserEntity> = emptyList(),
  val activeUser: UserEntity? = null,
  val selectedUserId: String? = null,
  val isLocked: Boolean = true,
  val autoLockMinutes: Int = DEFAULT_AUTO_LOCK_MINUTES,
  val failedAttempts: Int = 0,
  val lockedUntilMs: Long = 0L,
) {
  val role: UserRole
    get() =
      if (activeUser == null) UserRole.STAFF
      else UserRole.fromRaw(activeUser.role)

  val hasTeamUsers: Boolean
    get() = teamUsers.isNotEmpty()

  fun remainingLockoutSeconds(nowMs: Long): Int {
    val diff = lockedUntilMs - nowMs
    return if (diff <= 0L) 0 else ((diff + 999L) / 1000L).toInt()
  }

  companion object {
    const val DEFAULT_AUTO_LOCK_MINUTES = 10
  }
}

class SecurityManager(
  private val repository: DealHeavenRepository,
  private val clock: () -> Long = { System.currentTimeMillis() },
  private val cryptoDispatcher: CoroutineDispatcher = Dispatchers.Default,
  scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {
  companion object {
    const val MAX_PIN_ATTEMPTS = 5
    const val LOCKOUT_DURATION_MS = 60_000L
    const val KEY_LAST_USER_ID = "security_last_user_id"
    const val KEY_FAILED_ATTEMPTS = "security_failed_attempts"
    const val KEY_LOCKED_UNTIL_MS = "security_locked_until_ms"
    const val APP_SETTING_AUTO_LOCK_MINUTES = "auto_lock_minutes"
  }

  private val _uiState = MutableStateFlow(SecurityUiState())
  val uiState: StateFlow<SecurityUiState> = _uiState.asStateFlow()

  @Volatile private var lastInteractionMs: Long = clock()
  @Volatile private var backgroundedAtMs: Long? = null

  init {
    scope.launch {
      // Load persisted lockout state & last selected user
      val lastUserId = repository.getLocalSetting(KEY_LAST_USER_ID)
      val savedAttempts = repository.getLocalSetting(KEY_FAILED_ATTEMPTS)?.toIntOrNull() ?: 0
      val savedLockedUntil = repository.getLocalSetting(KEY_LOCKED_UNTIL_MS)?.toLongOrNull() ?: 0L
      val stillLockedOut = savedLockedUntil > clock()
      _uiState.update {
        it.copy(
          selectedUserId = lastUserId,
          failedAttempts = if (stillLockedOut) savedAttempts else 0,
          lockedUntilMs = if (stillLockedOut) savedLockedUntil else 0L,
        )
      }
    }

    scope.launch {
      combine(
        repository.observeUsers(),
        repository.observeAppSetting(APP_SETTING_AUTO_LOCK_MINUTES),
      ) { users, autoLockSetting ->
        val minutes =
          autoLockSetting?.value?.trim()?.toIntOrNull()?.takeIf { it > 0 }
            ?: SecurityUiState.DEFAULT_AUTO_LOCK_MINUTES
        users to minutes
      }.collect { (users, minutes) ->
        _uiState.update { cur ->
          val refreshedActive = cur.activeUser?.let { active -> users.find { it.id == active.id } ?: active }
          val validSelected =
            cur.selectedUserId?.takeIf { sid -> users.any { it.id == sid } }
              ?: users.firstOrNull()?.id
          cur.copy(
            teamUsers = users,
            activeUser = refreshedActive,
            selectedUserId = validSelected,
            autoLockMinutes = minutes,
          )
        }
      }
    }
  }

  fun selectLockUser(userId: String) {
    _uiState.update { it.copy(selectedUserId = userId) }
  }

  fun recordUserInteraction() {
    lastInteractionMs = clock()
  }

  fun onAppBackground() {
    backgroundedAtMs = clock()
  }

  suspend fun onAppForeground(): Boolean {
    val bgAt = backgroundedAtMs
    backgroundedAtMs = null
    val state = _uiState.value
    if (state.isLocked || !state.hasTeamUsers || bgAt == null) return false
    val timeoutMs = state.autoLockMinutes * 60_000L
    if (clock() - bgAt >= timeoutMs) {
      lockNow(reason = "background")
      return true
    }
    return false
  }

  suspend fun checkIdleTimeout(): Boolean {
    val state = _uiState.value
    if (state.isLocked || !state.hasTeamUsers) return false
    val timeoutMs = state.autoLockMinutes * 60_000L
    if (clock() - lastInteractionMs >= timeoutMs) {
      lockNow(reason = "idle")
      return true
    }
    return false
  }

  suspend fun lockNow(reason: String = "manual") {
    val user = _uiState.value.activeUser
    repository.logAudit(
      action = "lock",
      entity = "users",
      entityId = user?.id,
      userId = user?.id,
      userName = user?.name,
      snapshot = JSONObject().put("reason", reason).toString(),
    )
    _uiState.update {
      it.copy(
        isLocked = true,
        selectedUserId = user?.id ?: it.selectedUserId,
      )
    }
  }

  suspend fun verifyAndUnlock(userId: String, pin: String): PinVerifyResult {
    val now = clock()
    val current = _uiState.value
    if (now < current.lockedUntilMs) {
      return PinVerifyResult.LockedOut(current.remainingLockoutSeconds(now))
    }
    if (!PinHasher.isValidPinFormat(pin)) {
      return PinVerifyResult.InvalidInput("Enter your 4–8 digit PIN.")
    }

    val user =
      repository.getUser(userId)
        ?: current.teamUsers.find { it.id == userId }
        ?: return PinVerifyResult.InvalidInput("Select a user.")

    val matched =
      withContext(cryptoDispatcher) {
        PinHasher.verifyPin(pin, user.pinHash)
      }

    if (matched) {
      clearLockoutState()
      repository.setLocalSetting(KEY_LAST_USER_ID, user.id)
      lastInteractionMs = clock()
      _uiState.update {
        it.copy(
          activeUser = user,
          selectedUserId = user.id,
          isLocked = false,
          failedAttempts = 0,
          lockedUntilMs = 0L,
        )
      }
      repository.logAudit(
        action = "login",
        entity = "users",
        entityId = user.id,
        userId = user.id,
        userName = user.name,
        snapshot = JSONObject().put("method", "pin").put("role", user.role ?: "staff").toString(),
      )
      return PinVerifyResult.Success(user)
    }

    val nextAttempts = current.failedAttempts + 1
    val isNowLockedOut = nextAttempts >= MAX_PIN_ATTEMPTS
    val untilMs = if (isNowLockedOut) clock() + LOCKOUT_DURATION_MS else 0L
    repository.setLocalSetting(KEY_FAILED_ATTEMPTS, nextAttempts.toString())
    repository.setLocalSetting(KEY_LOCKED_UNTIL_MS, untilMs.toString())

    _uiState.update {
      it.copy(
        failedAttempts = nextAttempts,
        lockedUntilMs = untilMs,
      )
    }

    repository.logAudit(
      action = "failed_login",
      entity = "users",
      entityId = user.id,
      userId = user.id,
      userName = user.name,
      snapshot =
        JSONObject()
          .put("attempts", nextAttempts)
          .put("locked_60s", isNowLockedOut)
          .toString(),
    )

    return if (isNowLockedOut) {
      PinVerifyResult.InvalidPin(remainingAttempts = 0, lockedSeconds = 60)
    } else {
      PinVerifyResult.InvalidPin(remainingAttempts = MAX_PIN_ATTEMPTS - nextAttempts, lockedSeconds = 0)
    }
  }

  suspend fun unlockWithBiometric(user: UserEntity): Boolean {
    val now = clock()
    if (now < _uiState.value.lockedUntilMs) return false
    clearLockoutState()
    repository.setLocalSetting(KEY_LAST_USER_ID, user.id)
    lastInteractionMs = now
    _uiState.update {
      it.copy(
        activeUser = user,
        selectedUserId = user.id,
        isLocked = false,
        failedAttempts = 0,
        lockedUntilMs = 0L,
      )
    }
    repository.logAudit(
      action = "login",
      entity = "users",
      entityId = user.id,
      userId = user.id,
      userName = user.name,
      snapshot = JSONObject().put("method", "fingerprint").put("role", user.role ?: "staff").toString(),
    )
    return true
  }

  fun unlockOfflineOwnerSession() {
    lastInteractionMs = clock()
    _uiState.update { cur ->
      cur.copy(
        activeUser =
          UserEntity(
            id = "offline_owner",
            name = "Owner (Offline)",
            role = "owner",
          ),
        isLocked = false,
      )
    }
  }

  suspend fun changeCurrentUserPin(
    currentPin: String,
    newPin: String,
    confirmPin: String,
  ): ChangePinResult {
    val user =
      _uiState.value.activeUser
        ?: return ChangePinResult.Error("No signed-in user active.")

    if (!PinHasher.isValidPinFormat(newPin)) {
      return ChangePinResult.Error("New PIN must be 4–8 digits.")
    }
    if (newPin != confirmPin) {
      return ChangePinResult.Error("New PINs do not match.")
    }

    if (!user.pinHash.isNullOrBlank()) {
      if (!PinHasher.isValidPinFormat(currentPin)) {
        return ChangePinResult.Error("Enter your current 4–8 digit PIN.")
      }
      val validCurrent =
        withContext(cryptoDispatcher) {
          PinHasher.verifyPin(currentPin, user.pinHash)
        }
      if (!validCurrent) {
        return ChangePinResult.Error("Current PIN is incorrect.")
      }
    }

    val newHash =
      withContext(cryptoDispatcher) {
        PinHasher.hashPin(newPin)
      }
    val updated = repository.updateUserPinHash(user.id, newHash) ?: user.copy(pinHash = newHash)
    _uiState.update { it.copy(activeUser = updated) }
    repository.logAudit(
      action = "change_pin",
      entity = "users",
      entityId = user.id,
      userId = user.id,
      userName = user.name,
    )
    return ChangePinResult.Success
  }

  suspend fun updateAutoLockMinutes(minutes: Int) {
    val clamped = minutes.coerceIn(1, 120)
    repository.setAppSetting(APP_SETTING_AUTO_LOCK_MINUTES, clamped.toString())
  }

  fun resetLockoutForExpiredTimer() {
    val now = clock()
    val cur = _uiState.value
    if (cur.lockedUntilMs > 0L && now >= cur.lockedUntilMs) {
      _uiState.update { it.copy(failedAttempts = 0, lockedUntilMs = 0L) }
    }
  }

  private suspend fun clearLockoutState() {
    repository.setLocalSetting(KEY_FAILED_ATTEMPTS, "0")
    repository.setLocalSetting(KEY_LOCKED_UNTIL_MS, "0")
  }

  suspend fun hasAdvancedPassword(): Boolean {
    return !repository.getLocalSetting("advanced_settings_pin_hash").isNullOrBlank()
  }

  suspend fun verifyAdvancedPassword(pin: String): Boolean {
    val hash = repository.getLocalSetting("advanced_settings_pin_hash")
    if (hash.isNullOrBlank()) return false
    return withContext(cryptoDispatcher) {
      PinHasher.verifyPin(pin, hash)
    }
  }

  suspend fun setAdvancedPassword(currentPin: String?, newPin: String, confirmPin: String): ChangePinResult {
    if (!PinHasher.isValidPinFormat(newPin)) {
      return ChangePinResult.Error("Advanced password must be 4–8 digits.")
    }
    if (newPin != confirmPin) {
      return ChangePinResult.Error("New passwords do not match.")
    }
    val existingHash = repository.getLocalSetting("advanced_settings_pin_hash")
    if (!existingHash.isNullOrBlank()) {
      if (currentPin.isNullOrBlank() || !PinHasher.verifyPin(currentPin, existingHash)) {
        return ChangePinResult.Error("Current advanced password is incorrect.")
      }
    }
    val newHash = withContext(cryptoDispatcher) {
      PinHasher.hashPin(newPin)
    }
    repository.setLocalSetting("advanced_settings_pin_hash", newHash)
    val user = _uiState.value.activeUser
    repository.logAudit(
      action = "change_advanced_password",
      entity = "settings",
      userId = user?.id,
      userName = user?.name,
    )
    return ChangePinResult.Success
  }

  suspend fun updateDatabaseCredentials(urlInput: String, anonKeyInput: String, secureTokenStore: SecureTokenStore): Result<Unit> {
    return try {
      val cleanUrl = SupabaseUrlCleaner.clean(urlInput)
      val cleanAnon = anonKeyInput.trim()
      if (cleanAnon.isBlank()) {
        return Result.failure(SyncException.InvalidAnonKey())
      }
      secureTokenStore.updateDatabaseCredentials(cleanUrl, cleanAnon)
      val user = _uiState.value.activeUser
      repository.logAudit(
        action = "update_database_credentials",
        entity = "settings",
        userId = user?.id,
        userName = user?.name,
        snapshot = JSONObject().put("project_url", cleanUrl).toString(),
      )
      Result.success(Unit)
    } catch (e: Exception) {
      Result.failure(e)
    }
  }
}
