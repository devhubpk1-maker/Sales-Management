package com.example.ui.screens

import android.content.Context
import android.content.ContextWrapper
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.data.db.UserEntity
import com.example.data.security.PinVerifyResult
import com.example.data.security.SecurityManager
import com.example.data.security.SecurityUiState
import com.example.data.security.UserRole
import com.example.ui.components.DhLogoTile
import com.example.ui.theme.BricolageFont
import com.example.ui.theme.HankenFont
import com.example.ui.theme.useTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun LockScreen(
  securityState: SecurityUiState,
  securityManager: SecurityManager,
  isJoined: Boolean,
  onSyncNow: () -> Unit,
  onOpenJoinShop: () -> Unit,
  onUnlocked: () -> Unit,
) {
  val themeCtx = useTheme()
  val c = themeCtx.tokens
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  var pin by remember { mutableStateOf("") }
  var errorText by remember { mutableStateOf<String?>(null) }
  var verifying by remember { mutableStateOf(false) }
  var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

  val users = securityState.teamUsers
  val selectedUser =
    remember(users, securityState.selectedUserId) {
      users.find { it.id == securityState.selectedUserId } ?: users.firstOrNull()
    }

  val lockoutSeconds = securityState.remainingLockoutSeconds(nowMs)
  val isLockedOut = lockoutSeconds > 0

  LaunchedEffect(securityState.lockedUntilMs) {
    while (securityState.lockedUntilMs > System.currentTimeMillis()) {
      nowMs = System.currentTimeMillis()
      delay(500L)
    }
    nowMs = System.currentTimeMillis()
    if (securityState.lockedUntilMs > 0L) {
      securityManager.resetLockoutForExpiredTimer()
    }
  }

  val biometricAvailable = remember(context) { canAuthenticateWithBiometrics(context) }
  val canUseFingerprint =
    themeCtx.fingerprintEnabled && biometricAvailable && selectedUser != null && !isLockedOut

  val launchFingerprintPrompt: () -> Unit = {
    val activity = context.findFragmentActivity()
    val targetUser = selectedUser
    if (activity != null && targetUser != null && !isLockedOut) {
      showBiometricPrompt(
        activity = activity,
        userName = targetUser.name ?: "Team member",
        onSucceeded = {
          scope.launch {
            val unlocked = securityManager.unlockWithBiometric(targetUser)
            if (unlocked) {
              pin = ""
              errorText = null
              onUnlocked()
            } else {
              errorText = "Locked out for ${lockoutSeconds}s"
            }
          }
        },
        onError = { msg ->
          if (msg.isNotBlank()) {
            errorText = msg
          }
        },
      )
    }
  }

  // Trigger fingerprint prompt automatically once on entry when enabled and available
  LaunchedEffect(selectedUser?.id, themeCtx.fingerprintEnabled, biometricAvailable, isLockedOut) {
    if (themeCtx.fingerprintEnabled && biometricAvailable && selectedUser != null && !isLockedOut) {
      launchFingerprintPrompt()
    }
  }

  val submitPin: () -> Unit = {
    val target = selectedUser
    if (target != null && !verifying && !isLockedOut) {
      scope.launch {
        verifying = true
        errorText = null
        when (val result = securityManager.verifyAndUnlock(target.id, pin)) {
          is PinVerifyResult.Success -> {
            pin = ""
            onUnlocked()
          }
          is PinVerifyResult.InvalidPin -> {
            pin = ""
            nowMs = System.currentTimeMillis()
            errorText =
              if (result.lockedSeconds > 0) {
                "Too many wrong PINs · locked ${result.lockedSeconds}s"
              } else {
                "Wrong PIN · ${result.remainingAttempts} ${if (result.remainingAttempts == 1) "try" else "tries"} left"
              }
          }
          is PinVerifyResult.LockedOut -> {
            pin = ""
            nowMs = System.currentTimeMillis()
            errorText = "Locked · wait ${result.remainingSeconds}s"
          }
          is PinVerifyResult.InvalidInput -> {
            errorText = result.message
          }
        }
        verifying = false
      }
    }
  }

  Column(
    modifier =
      Modifier.fillMaxSize()
        .background(c.bg)
        .statusBarsPadding()
        .navigationBarsPadding()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp, vertical = 28.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Spacer(modifier = Modifier.height(14.dp))
    DhLogoTile(size = 58.dp, cornerRadius = 17.dp, fontSizeSp = 21)
    Spacer(modifier = Modifier.height(14.dp))
    Text(
      text = "Deal Heaven",
      color = c.text,
      fontFamily = BricolageFont,
      fontWeight = FontWeight.Bold,
      fontSize = 24.sp,
    )
    Spacer(modifier = Modifier.height(4.dp))
    Text(
      text = "Who's using the app?",
      color = c.muted,
      fontFamily = HankenFont,
      fontSize = 14.sp,
    )

    Spacer(modifier = Modifier.height(20.dp))

    if (users.isEmpty()) {
      NoUsersSyncedCard(
        isJoined = isJoined,
        onSyncNow = onSyncNow,
        onOpenJoinShop = onOpenJoinShop,
        onContinueOffline = {
          securityManager.unlockOfflineOwnerSession()
          onUnlocked()
        },
      )
    } else {
      // Cloud-synced team user tiles
      Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        users.forEach { user ->
          val selected = user.id == selectedUser?.id
          val displayName = user.name?.takeIf { it.isNotBlank() } ?: "Team"
          val initial = displayName.first().uppercaseChar().toString()
          val roleLabel = UserRole.fromRaw(user.role).displayLabel
          Column(
            modifier =
              Modifier.width(94.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(if (selected) c.accentSoft else c.surface)
                .border(
                  width = 1.dp,
                  color = if (selected) c.accentLine else c.line,
                  shape = RoundedCornerShape(18.dp),
                )
                .testTag("lock_user_${user.id}")
                .clickable(role = Role.RadioButton) {
                  securityManager.selectLockUser(user.id)
                  pin = ""
                  errorText = null
                }
                .padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Box(
              modifier =
                Modifier.size(38.dp)
                  .clip(CircleShape)
                  .background(if (selected) c.accent else c.surface2),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = initial,
                color = if (selected) c.onAccent else c.text,
                fontFamily = HankenFont,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
              )
            }
            Text(
              text = displayName,
              color = c.text,
              fontFamily = HankenFont,
              fontWeight = FontWeight.SemiBold,
              fontSize = 13.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = roleLabel,
              color = c.muted,
              fontFamily = HankenFont,
              fontSize = 11.sp,
              maxLines = 1,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(26.dp))
      val dotCount = maxOf(4, pin.length)
      Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        repeat(dotCount) { index ->
          val filled = index < pin.length
          Box(
            modifier =
              Modifier.size(14.dp)
                .clip(CircleShape)
                .then(
                  if (filled) {
                    Modifier.background(if (isLockedOut) c.due else c.accent)
                  } else {
                    Modifier.border(2.dp, if (isLockedOut) c.due else c.muted, CircleShape)
                  }
                ),
          )
        }
      }

      Spacer(modifier = Modifier.height(12.dp))
      val hintText =
        when {
          isLockedOut -> "Too many wrong PINs · wait ${lockoutSeconds}s"
          verifying -> "Checking PIN…"
          errorText != null -> errorText!!
          pin.isEmpty() -> "Enter your 4–8 digit PIN"
          else -> "${pin.length} digits"
        }
      val hintColor =
        when {
          isLockedOut || errorText != null -> c.due
          verifying -> c.accent
          else -> c.muted
        }
      Text(
        text = hintText,
        color = hintColor,
        fontFamily = HankenFont,
        fontWeight = if (isLockedOut || errorText != null) FontWeight.SemiBold else FontWeight.Normal,
        fontSize = 13.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.testTag("lock_status_text"),
      )

      Spacer(modifier = Modifier.height(14.dp))
      val keypadRows =
        listOf(
          listOf("1", "2", "3"),
          listOf("4", "5", "6"),
          listOf("7", "8", "9"),
          listOf("C", "0", "⌫"),
        )
      Column(
        modifier = Modifier.widthIn(max = 290.dp).fillMaxWidth().alpha(if (isLockedOut) 0.5f else 1f),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        keypadRows.forEach { rowKeys ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            rowKeys.forEach { key ->
              Box(
                modifier =
                  Modifier.weight(1f)
                    .height(64.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(c.surface)
                    .border(1.dp, c.line, RoundedCornerShape(20.dp))
                    .testTag("pin_key_$key")
                    .clickable(enabled = !verifying && !isLockedOut, role = Role.Button) {
                      errorText = null
                      when (key) {
                        "C" -> pin = ""
                        "⌫" -> if (pin.isNotEmpty()) pin = pin.dropLast(1)
                        else -> if (pin.length < 8) pin += key
                      }
                    },
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = key,
                  color = c.text,
                  fontFamily = BricolageFont,
                  fontWeight = FontWeight.SemiBold,
                  fontSize = 24.sp,
                )
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(20.dp))
      val unlockEnabled = !verifying && !isLockedOut && pin.length >= 4 && selectedUser != null
      Box(
        modifier =
          Modifier.widthIn(max = 290.dp)
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (unlockEnabled) c.accent else c.accent.copy(alpha = 0.45f))
            .testTag("unlock_button")
            .clickable(enabled = !verifying && !isLockedOut, role = Role.Button, onClick = submitPin),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text =
            when {
              isLockedOut -> "Locked (${lockoutSeconds}s)"
              verifying -> "Unlocking…"
              else -> "Unlock"
            },
          color = c.onAccent,
          fontFamily = HankenFont,
          fontWeight = FontWeight.Bold,
          fontSize = 15.sp,
        )
      }

      if (canUseFingerprint) {
        Spacer(modifier = Modifier.height(10.dp))
        Row(
          modifier =
            Modifier.widthIn(max = 290.dp)
              .fillMaxWidth()
              .height(48.dp)
              .clip(RoundedCornerShape(16.dp))
              .background(c.surface)
              .border(1.dp, c.line, RoundedCornerShape(16.dp))
              .testTag("fingerprint_unlock_button")
              .clickable(role = Role.Button, onClick = launchFingerprintPrompt),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Rounded.Fingerprint,
            contentDescription = "Unlock with fingerprint",
            tint = c.accent,
            modifier = Modifier.size(20.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "Unlock with fingerprint",
            color = c.text,
            fontFamily = HankenFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
          )
        }
      } else if (themeCtx.fingerprintEnabled && !biometricAvailable) {
        Spacer(modifier = Modifier.height(8.dp))
        Text(
          text = "Fingerprint not set up on this phone — use PIN",
          color = c.muted,
          fontFamily = HankenFont,
          fontSize = 12.sp,
          textAlign = TextAlign.Center,
        )
      }

      Spacer(modifier = Modifier.height(12.dp))
      Text(
        text = "Same PIN as on the shop computer",
        color = c.muted,
        fontFamily = HankenFont,
        fontSize = 12.sp,
      )
    }
  }
}

@Composable
private fun NoUsersSyncedCard(
  isJoined: Boolean,
  onSyncNow: () -> Unit,
  onOpenJoinShop: () -> Unit,
  onContinueOffline: () -> Unit,
) {
  val c = useTheme().tokens
  Column(
    modifier =
      Modifier.widthIn(max = 360.dp)
        .fillMaxWidth()
        .clip(RoundedCornerShape(20.dp))
        .background(c.surface)
        .border(1.dp, c.line, RoundedCornerShape(20.dp))
        .padding(18.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Text(
      text = "No team logins found yet",
      color = c.text,
      fontFamily = BricolageFont,
      fontWeight = FontWeight.Bold,
      fontSize = 17.sp,
    )
    Text(
      text =
        if (isJoined) {
          "Sync with your shop Supabase project to pull the team users and PINs."
        } else {
          "Join your shop from cloud to load team logins, or continue in local offline mode."
        },
      color = c.muted,
      fontFamily = HankenFont,
      fontSize = 13.sp,
      textAlign = TextAlign.Center,
    )
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(48.dp)
          .clip(RoundedCornerShape(14.dp))
          .background(c.accent)
          .testTag("lock_sync_or_join_button")
          .clickable(role = Role.Button) {
            if (isJoined) onSyncNow() else onOpenJoinShop()
          },
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = if (isJoined) "Sync users now" else "Join your shop",
        color = c.onAccent,
        fontFamily = HankenFont,
        fontWeight = FontWeight.Bold,
        fontSize = 14.5.sp,
      )
    }
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(46.dp)
          .clip(RoundedCornerShape(14.dp))
          .border(1.dp, c.line, RoundedCornerShape(14.dp))
          .testTag("lock_continue_offline_button")
          .clickable(role = Role.Button, onClick = onContinueOffline),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = "Continue offline",
        color = c.soft,
        fontFamily = HankenFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
      )
    }
  }
}

private fun canAuthenticateWithBiometrics(context: Context): Boolean {
  val bm = BiometricManager.from(context)
  val res =
    bm.canAuthenticate(
      BiometricManager.Authenticators.BIOMETRIC_STRONG or
        BiometricManager.Authenticators.BIOMETRIC_WEAK,
    )
  return res == BiometricManager.BIOMETRIC_SUCCESS
}

private tailrec fun Context.findFragmentActivity(): FragmentActivity? =
  when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
  }

private fun showBiometricPrompt(
  activity: FragmentActivity,
  userName: String,
  onSucceeded: () -> Unit,
  onError: (String) -> Unit,
) {
  val executor = ContextCompat.getMainExecutor(activity)
  val prompt =
    BiometricPrompt(
      activity,
      executor,
      object : BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
          onSucceeded()
        }

        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
          // User tapped "Use PIN" or cancelled — stay silently on PIN keypad unless real error
          if (errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
            errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
            errorCode != BiometricPrompt.ERROR_CANCELED
          ) {
            onError(errString.toString())
          }
        }
      },
    )

  val promptInfo =
    BiometricPrompt.PromptInfo.Builder()
      .setTitle("Unlock Deal Heaven")
      .setSubtitle("Sign in as $userName")
      .setNegativeButtonText("Use PIN")
      .setAllowedAuthenticators(
        BiometricManager.Authenticators.BIOMETRIC_STRONG or
          BiometricManager.Authenticators.BIOMETRIC_WEAK,
      )
      .build()

  prompt.authenticate(promptInfo)
}
