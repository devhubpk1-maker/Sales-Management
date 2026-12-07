package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.security.ChangePinResult
import com.example.data.security.SecurityManager
import com.example.data.security.SecurityUiState
import com.example.data.security.UserRole
import com.example.data.sync.KeystoreTokenStore
import com.example.data.sync.SecureTokenStore
import com.example.data.sync.SyncStatusKind
import com.example.data.sync.SyncUiState
import com.example.ui.components.CircleBackButton
import com.example.ui.theme.AccentTheme
import com.example.ui.theme.BricolageFont
import com.example.ui.theme.HankenFont
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.accentPreviewColor
import com.example.ui.theme.useTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
  securityState: SecurityUiState,
  securityManager: SecurityManager,
  syncState: SyncUiState,
  onSyncNow: () -> Unit,
  onOpenJoinShop: () -> Unit,
  onSignOut: () -> Unit,
  onBack: () -> Unit,
  onLockNow: () -> Unit,
  onOpenDebugDb: () -> Unit,
) {
  val context = LocalContext.current
  val secureTokenStore = remember { KeystoreTokenStore(context) }
  val themeCtx = useTheme()
  val c = themeCtx.tokens
  val scope = rememberCoroutineScope()
  val role = securityState.role
  val activeUser = securityState.activeUser

  var statusBanner by remember { mutableStateOf<String?>(null) }
  var changePinSheetOpen by remember { mutableStateOf(false) }
  var masterPasswordModalOpen by remember { mutableStateOf(false) }
  var masterPasswordMode by remember { mutableStateOf(MasterPasswordMode.ENTER) }
  var advancedSettingsSheetOpen by remember { mutableStateOf(false) }

  LaunchedEffect(statusBanner) {
    if (statusBanner != null) {
      delay(3000L)
      statusBanner = null
    }
  }

  Column(
    modifier =
      Modifier.fillMaxSize()
        .background(c.bg)
        .statusBarsPadding()
        .navigationBarsPadding(),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxSize()) {
      // Top header
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        CircleBackButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button"))
        Text(
          text = "Settings",
          color = c.text,
          fontFamily = BricolageFont,
          fontWeight = FontWeight.Bold,
          fontSize = 24.sp,
          modifier = Modifier.weight(1f),
        )
        if (activeUser != null) {
          Box(
            modifier =
              Modifier.clip(RoundedCornerShape(14.dp))
                .background(c.accentSoft)
                .border(1.dp, c.accentLine, RoundedCornerShape(14.dp))
                .testTag("settings_user_role_badge")
                .padding(horizontal = 10.dp, vertical = 5.dp),
          ) {
            Text(
              text = "${activeUser.name ?: "User"} · ${role.displayLabel}",
              color = c.accent,
              fontFamily = HankenFont,
              fontWeight = FontWeight.Bold,
              fontSize = 12.sp,
            )
          }
        }
      }
      HorizontalDivider(color = c.line, thickness = 1.dp)

      Column(
        modifier =
          Modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        // Appearance section
        Text(
          text = "Appearance",
          color = c.muted,
          fontFamily = HankenFont,
          fontWeight = FontWeight.Bold,
          fontSize = 13.sp,
        )

        // Mode selector (Light / Dark / System)
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(24.dp))
              .background(c.surface2)
              .border(1.dp, c.line, RoundedCornerShape(24.dp))
              .padding(4.dp),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          ThemeMode.entries.forEach { mode ->
            val selected = themeCtx.mode == mode
            val bgColor by
              animateColorAsState(
                targetValue =
                  when {
                    selected && c.isLight -> Color.White
                    selected && !c.isLight -> c.surface
                    else -> Color.Transparent
                  },
                label = "modeBg",
              )
            Box(
              modifier =
                Modifier.weight(1f)
                  .height(46.dp)
                  .then(
                    if (selected && c.isLight) {
                      Modifier.shadow(4.dp, RoundedCornerShape(20.dp))
                    } else {
                      Modifier
                    }
                  )
                  .clip(RoundedCornerShape(20.dp))
                  .background(bgColor)
                  .then(
                    if (selected && !c.isLight) {
                      Modifier.border(
                        1.dp,
                        Color.White.copy(alpha = 0.22f),
                        RoundedCornerShape(20.dp),
                      )
                    } else {
                      Modifier
                    }
                  )
                  .testTag("mode_${mode.key}")
                  .clickable(role = Role.RadioButton) { themeCtx.setMode(mode) },
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = mode.label,
                color = if (selected) c.text else c.muted,
                fontFamily = HankenFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Colour accent swatches
        Text(
          text = "Colour accent",
          color = c.muted,
          fontFamily = HankenFont,
          fontWeight = FontWeight.Bold,
          fontSize = 13.sp,
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          AccentTheme.entries.forEach { swatch ->
            val selected = themeCtx.accentTheme == swatch
            val swatchColor = accentPreviewColor(swatch, c.isLight)
            Column(
              modifier =
                Modifier.weight(1f)
                  .height(98.dp)
                  .clip(RoundedCornerShape(18.dp))
                  .background(if (selected) c.accentSoft else c.surface)
                  .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) c.accent else c.line,
                    shape = RoundedCornerShape(18.dp),
                  )
                  .testTag("accent_${swatch.key}")
                  .clickable(role = Role.RadioButton) { themeCtx.setAccent(swatch) },
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.Center,
            ) {
              Box(
                modifier = Modifier.size(40.dp).clip(CircleShape).background(swatchColor),
                contentAlignment = Alignment.Center,
              ) {
                if (selected) {
                  Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "${swatch.label} selected",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
              Spacer(modifier = Modifier.height(9.dp))
              Text(
                text = swatch.label,
                color = if (selected) c.accent else c.soft,
                fontFamily = HankenFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.5.sp,
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // PIN & fingerprint section
        Text(
          text = "PIN & fingerprint",
          color = c.muted,
          fontFamily = HankenFont,
          fontWeight = FontWeight.Bold,
          fontSize = 13.sp,
        )

        // App PIN card
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(20.dp))
              .background(c.surface)
              .border(1.dp, c.line, RoundedCornerShape(20.dp))
              .padding(horizontal = 16.dp, vertical = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Box(
            modifier =
              Modifier.size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(c.accentSoft),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = "123",
              color = c.accent,
              fontFamily = JetBrainsMonoFont,
              fontWeight = FontWeight.SemiBold,
              fontSize = 11.sp,
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "My PIN",
              color = c.text,
              fontFamily = HankenFont,
              fontWeight = FontWeight.Bold,
              fontSize = 15.sp,
            )
            Text(
              text =
                if (activeUser != null && activeUser.id != "offline_owner") {
                  "${activeUser.name ?: "User"} · syncs with shop computer"
                } else {
                  "Set · same PIN as the shop computer"
                },
              color = c.muted,
              fontFamily = HankenFont,
              fontSize = 12.5.sp,
            )
          }
          Box(
            modifier =
              Modifier.height(40.dp)
                .clip(RoundedCornerShape(20.dp))
                .border(1.dp, c.line, RoundedCornerShape(20.dp))
                .testTag("change_pin_button")
                .clickable(role = Role.Button) {
                  if (activeUser == null || activeUser.id == "offline_owner") {
                    statusBanner = "Join cloud shop and log in as a team user to change PIN."
                  } else {
                    changePinSheetOpen = true
                  }
                }
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = "Change",
              color = c.text,
              fontFamily = HankenFont,
              fontWeight = FontWeight.Bold,
              fontSize = 13.sp,
            )
          }
        }

        // Fingerprint unlock card
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(20.dp))
              .background(c.surface)
              .border(1.dp, c.line, RoundedCornerShape(20.dp))
              .padding(horizontal = 16.dp, vertical = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Box(
            modifier =
              Modifier.size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(c.accentSoft),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Rounded.Fingerprint,
              contentDescription = null,
              tint = c.accent,
              modifier = Modifier.size(20.dp),
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Fingerprint unlock",
              color = c.text,
              fontFamily = HankenFont,
              fontWeight = FontWeight.Bold,
              fontSize = 15.sp,
            )
            Text(
              text = "Per phone · falls back to PIN",
              color = c.muted,
              fontFamily = HankenFont,
              fontSize = 12.5.sp,
            )
          }
          DealHeavenSwitch(
            checked = themeCtx.fingerprintEnabled,
            onToggle = { themeCtx.setFingerprintEnabled(!themeCtx.fingerprintEnabled) },
            modifier = Modifier.testTag("fingerprint_switch"),
          )
        }

        // Auto-lock card
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(20.dp))
              .background(c.surface)
              .border(1.dp, c.line, RoundedCornerShape(20.dp))
              .padding(horizontal = 16.dp, vertical = 14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Box(
              modifier =
                Modifier.size(38.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .background(c.accentSoft),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Rounded.Schedule,
                contentDescription = null,
                tint = c.accent,
                modifier = Modifier.size(19.dp),
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Auto-lock",
                color = c.text,
                fontFamily = HankenFont,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
              )
              Text(
                text = "Locks after ${securityState.autoLockMinutes} min idle or in background",
                color = c.muted,
                fontFamily = HankenFont,
                fontSize = 12.5.sp,
              )
            }
          }
          if (role.canAccessCloudSettings) {
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              listOf(1, 5, 10, 15, 30).forEach { mins ->
                val selected = securityState.autoLockMinutes == mins
                Box(
                  modifier =
                    Modifier.height(34.dp)
                      .clip(RoundedCornerShape(12.dp))
                      .background(if (selected) c.accentSoft else c.surface2)
                      .border(
                        1.dp,
                        if (selected) c.accentLine else c.line,
                        RoundedCornerShape(12.dp),
                      )
                      .testTag("autolock_${mins}m")
                      .clickable(role = Role.RadioButton) {
                        scope.launch {
                          securityManager.updateAutoLockMinutes(mins)
                          statusBanner = "Auto-lock set to $mins minutes"
                        }
                      }
                      .padding(horizontal = 12.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = "${mins} min",
                    color = if (selected) c.accent else c.soft,
                    fontFamily = HankenFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.5.sp,
                  )
                }
              }
            }
          }
        }

        // Team section — Owner only (Staff and Partner cannot open Settings -> team)
        if (role.canAccessTeamSettings) {
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = "Team",
            color = c.muted,
            fontFamily = HankenFont,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
          )
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(c.surface)
                .border(1.dp, c.line, RoundedCornerShape(20.dp))
                .testTag("settings_team_section")
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Box(
                modifier =
                  Modifier.size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.accentSoft),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Rounded.Group,
                  contentDescription = null,
                  tint = c.accent,
                  modifier = Modifier.size(19.dp),
                )
              }
              Column {
                Text(
                  text = "Shop team (${securityState.teamUsers.size})",
                  color = c.text,
                  fontFamily = HankenFont,
                  fontWeight = FontWeight.Bold,
                  fontSize = 15.sp,
                )
                Text(
                  text = "Synced from the shop computer",
                  color = c.muted,
                  fontFamily = HankenFont,
                  fontSize = 12.5.sp,
                )
              }
            }
            if (securityState.teamUsers.isEmpty()) {
              Text(
                text = "No team users synced yet.",
                color = c.muted,
                fontFamily = HankenFont,
                fontSize = 12.5.sp,
              )
            } else {
              securityState.teamUsers.forEach { member ->
                val memberRole = UserRole.fromRaw(member.role)
                Row(
                  modifier =
                    Modifier.fillMaxWidth()
                      .clip(RoundedCornerShape(12.dp))
                      .background(c.surface2)
                      .padding(horizontal = 12.dp, vertical = 8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Column {
                    Text(
                      text = member.name ?: "Unnamed",
                      color = c.text,
                      fontFamily = HankenFont,
                      fontWeight = FontWeight.SemiBold,
                      fontSize = 13.5.sp,
                    )
                    Text(
                      text = memberRole.displayLabel,
                      color = c.muted,
                      fontFamily = HankenFont,
                      fontSize = 11.5.sp,
                    )
                  }
                  Text(
                    text = if (member.pinHash.isNullOrBlank()) "No PIN" else "PIN set",
                    color = if (member.pinHash.isNullOrBlank()) c.due else c.profit,
                    fontFamily = JetBrainsMonoFont,
                    fontSize = 11.5.sp,
                  )
                }
              }
            }
          }
        }

        // Cloud sync card — Owner only (Staff and Partner cannot open Settings -> cloud)
        if (role.canAccessCloudSettings) {
          val syncBg =
            when (syncState.kind) {
              SyncStatusKind.ERROR -> c.dueSoft
              SyncStatusKind.SYNCING -> c.accentSoft
              SyncStatusKind.SYNCED -> c.profitSoft
              SyncStatusKind.NOT_JOINED -> c.surface2
            }
          val syncTint =
            when (syncState.kind) {
              SyncStatusKind.ERROR -> c.due
              SyncStatusKind.SYNCING -> c.accent
              SyncStatusKind.SYNCED -> c.profit
              SyncStatusKind.NOT_JOINED -> c.muted
            }
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(c.surface)
                .border(1.dp, c.line, RoundedCornerShape(20.dp))
                .testTag("settings_cloud_section")
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Box(
                modifier =
                  Modifier.size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(syncBg),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Rounded.Sync,
                  contentDescription = null,
                  tint = syncTint,
                  modifier = Modifier.size(19.dp),
                )
              }
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Cloud sync",
                  color = c.text,
                  fontFamily = HankenFont,
                  fontWeight = FontWeight.Bold,
                  fontSize = 15.sp,
                )
                Text(
                  text =
                    if (syncState.isJoined && !syncState.shopEmail.isNullOrBlank()) {
                      "${syncState.statusText} · ${syncState.shopEmail}"
                    } else {
                      syncState.statusText
                    },
                  color = if (syncState.kind == SyncStatusKind.ERROR) c.due else c.muted,
                  fontFamily = HankenFont,
                  fontSize = 12.5.sp,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Box(
                modifier =
                  Modifier.height(40.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .border(1.dp, c.line, RoundedCornerShape(20.dp))
                    .testTag("sync_now_button")
                    .clickable(role = Role.Button) {
                      if (syncState.isJoined) onSyncNow() else onOpenJoinShop()
                    }
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = if (syncState.isJoined) "Sync now" else "Join shop",
                  color = c.text,
                  fontFamily = HankenFont,
                  fontWeight = FontWeight.Bold,
                  fontSize = 13.sp,
                )
              }
            }
            if (syncState.isJoined) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Box(
                  modifier =
                    Modifier.weight(1f)
                      .height(36.dp)
                      .clip(RoundedCornerShape(12.dp))
                      .border(1.dp, c.line, RoundedCornerShape(12.dp))
                      .clickable(role = Role.Button, onClick = onOpenJoinShop),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = "Switch shop",
                    color = c.soft,
                    fontFamily = HankenFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.5.sp,
                  )
                }
                Box(
                  modifier =
                    Modifier.weight(1f)
                      .height(36.dp)
                      .clip(RoundedCornerShape(12.dp))
                      .border(1.dp, c.dueLine, RoundedCornerShape(12.dp))
                      .clickable(role = Role.Button, onClick = onSignOut),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = "Sign out",
                    color = c.due,
                    fontFamily = HankenFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.5.sp,
                  )
                }
              }
            }
          }
        }

        // Lock app now button (available to everyone)
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .height(54.dp)
              .clip(RoundedCornerShape(20.dp))
              .background(c.surface)
              .border(1.dp, c.line, RoundedCornerShape(20.dp))
              .testTag("lock_app_button")
              .clickable(role = Role.Button, onClick = onLockNow),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Rounded.Lock,
            contentDescription = null,
            tint = c.text,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(10.dp))
          Text(
            text = "Lock app now",
            color = c.text,
            fontFamily = HankenFont,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
          )
        }

        // Advanced Settings card
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(20.dp))
              .background(c.surface)
              .border(1.dp, c.line, RoundedCornerShape(20.dp))
              .testTag("advanced_settings_card")
              .clickable(role = Role.Button) {
                scope.launch {
                  val hasPass = securityManager.hasAdvancedPassword()
                  if (!hasPass) {
                    masterPasswordMode = MasterPasswordMode.SET
                    masterPasswordModalOpen = true
                  } else {
                    masterPasswordMode = MasterPasswordMode.ENTER
                    masterPasswordModalOpen = true
                  }
                }
              }
              .padding(horizontal = 16.dp, vertical = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Box(
            modifier =
              Modifier.size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(c.accentSoft),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Rounded.Lock,
              contentDescription = null,
              tint = c.accent,
              modifier = Modifier.size(20.dp),
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Advanced Settings",
              color = c.text,
              fontFamily = HankenFont,
              fontWeight = FontWeight.Bold,
              fontSize = 15.sp,
            )
            Text(
              text = "Database credentials & master password",
              color = c.muted,
              fontFamily = HankenFont,
              fontSize = 12.5.sp,
            )
          }
          Box(
            modifier =
              Modifier.height(40.dp)
                .clip(RoundedCornerShape(20.dp))
                .border(1.dp, c.line, RoundedCornerShape(20.dp))
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = "Access",
              color = c.text,
              fontFamily = HankenFont,
              fontWeight = FontWeight.Bold,
              fontSize = 13.sp,
            )
          }
        }

        // Local database debug row — Owner only
        if (role.canAccessCloudSettings) {
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .height(50.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(c.surface2)
                .border(1.dp, c.line, RoundedCornerShape(18.dp))
                .testTag("open_debug_db_button")
                .clickable(role = Role.Button, onClick = onOpenDebugDb),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Local database (Debug)",
              color = c.muted,
              fontFamily = HankenFont,
              fontWeight = FontWeight.SemiBold,
              fontSize = 14.sp,
            )
          }
        }

        AnimatedVisibility(visible = statusBanner != null) {
          Text(
            text = statusBanner.orEmpty(),
            color = c.accent,
            fontFamily = HankenFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
          )
        }
      }
    }
  }

  if (changePinSheetOpen && activeUser != null) {
    ChangePinModalSheet(
      userName = activeUser.name ?: "User",
      requireCurrentPin = !activeUser.pinHash.isNullOrBlank(),
      securityManager = securityManager,
      onDismiss = { changePinSheetOpen = false },
      onSaved = {
        changePinSheetOpen = false
        statusBanner = "✓ PIN updated and queued for sync"
      },
    )
  }

  if (masterPasswordModalOpen) {
    MasterPasswordModalSheet(
      mode = masterPasswordMode,
      securityManager = securityManager,
      onDismiss = { masterPasswordModalOpen = false },
      onUnlocked = {
        masterPasswordModalOpen = false
        advancedSettingsSheetOpen = true
      },
    )
  }

  if (advancedSettingsSheetOpen) {
    AdvancedSettingsModalSheet(
      securityManager = securityManager,
      secureTokenStore = secureTokenStore,
      onDismiss = { advancedSettingsSheetOpen = false },
      onStatusMessage = { msg -> statusBanner = msg },
    )
  }
}

enum class MasterPasswordMode {
  SET,
  ENTER
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MasterPasswordModalSheet(
  mode: MasterPasswordMode,
  securityManager: SecurityManager,
  onDismiss: () -> Unit,
  onUnlocked: () -> Unit,
) {
  val c = useTheme().tokens
  val scope = rememberCoroutineScope()
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  var passwordInput by remember { mutableStateOf("") }
  var newPasswordInput by remember { mutableStateOf("") }
  var confirmPasswordInput by remember { mutableStateOf("") }
  var errorText by remember { mutableStateOf<String?>(null) }
  var working by remember { mutableStateOf(false) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = c.surface,
    contentColor = c.text,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(start = 18.dp, end = 18.dp, bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text(
            text = if (mode == MasterPasswordMode.SET) "Set Master Password" else "Enter Master Password",
            color = c.text,
            fontFamily = BricolageFont,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
          )
          Text(
            text = "Required to access advanced settings & database credentials",
            color = c.muted,
            fontFamily = HankenFont,
            fontSize = 12.5.sp,
          )
        }
        Box(
          modifier =
            Modifier.size(44.dp)
              .clip(CircleShape)
              .border(1.dp, c.line, CircleShape)
              .clickable(role = Role.Button, onClick = onDismiss),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Close",
            tint = c.text,
            modifier = Modifier.size(16.dp),
          )
        }
      }

      if (mode == MasterPasswordMode.ENTER) {
        PinSheetField(
          label = "Master Password (PIN)",
          value = passwordInput,
          onValueChange = { v -> passwordInput = v.filter { it.isDigit() }.take(8) },
          testTag = "master_password_enter_input",
        )
      } else {
        PinSheetField(
          label = "New Master Password (4–8 digits)",
          value = newPasswordInput,
          onValueChange = { v -> newPasswordInput = v.filter { it.isDigit() }.take(8) },
          testTag = "master_password_new_input",
        )
        PinSheetField(
          label = "Confirm Master Password",
          value = confirmPasswordInput,
          onValueChange = { v -> confirmPasswordInput = v.filter { it.isDigit() }.take(8) },
          testTag = "master_password_confirm_input",
        )
      }

      if (errorText != null) {
        Text(
          text = errorText.orEmpty(),
          color = c.due,
          fontFamily = HankenFont,
          fontWeight = FontWeight.SemiBold,
          fontSize = 13.sp,
          modifier = Modifier.testTag("master_password_error"),
        )
      }

      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(c.accent)
            .testTag("master_password_submit_button")
            .clickable(enabled = !working, role = Role.Button) {
              scope.launch {
                working = true
                errorText = null
                if (mode == MasterPasswordMode.ENTER) {
                  val ok = securityManager.verifyAdvancedPassword(passwordInput)
                  if (ok) {
                    onUnlocked()
                  } else {
                    errorText = "Incorrect master password."
                  }
                } else {
                  when (val res = securityManager.setAdvancedPassword(null, newPasswordInput, confirmPasswordInput)) {
                    ChangePinResult.Success -> onUnlocked()
                    is ChangePinResult.Error -> errorText = res.message
                  }
                }
                working = false
              }
            },
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = if (working) "Please wait…" else if (mode == MasterPasswordMode.ENTER) "Unlock" else "Set Master Password",
          color = c.onAccent,
          fontFamily = HankenFont,
          fontWeight = FontWeight.Bold,
          fontSize = 15.sp,
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdvancedSettingsModalSheet(
  securityManager: SecurityManager,
  secureTokenStore: SecureTokenStore,
  onDismiss: () -> Unit,
  onStatusMessage: (String) -> Unit,
) {
  val c = useTheme().tokens
  val scope = rememberCoroutineScope()
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  val currentConfig = remember { secureTokenStore.loadConfig() }
  var projectUrlInput by remember { mutableStateOf(currentConfig?.projectUrl ?: "") }
  var anonKeyInput by remember { mutableStateOf(currentConfig?.anonKey ?: "") }

  var currentPasswordInput by remember { mutableStateOf("") }
  var newPasswordInput by remember { mutableStateOf("") }
  var confirmPasswordInput by remember { mutableStateOf("") }

  var errorText by remember { mutableStateOf<String?>(null) }
  var working by remember { mutableStateOf(false) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = c.surface,
    contentColor = c.text,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(start = 18.dp, end = 18.dp, bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text(
            text = "Advanced Settings",
            color = c.text,
            fontFamily = BricolageFont,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
          )
          Text(
            text = "Database credentials & master security",
            color = c.muted,
            fontFamily = HankenFont,
            fontSize = 12.5.sp,
          )
        }
        Box(
          modifier =
            Modifier.size(44.dp)
              .clip(CircleShape)
              .border(1.dp, c.line, CircleShape)
              .clickable(role = Role.Button, onClick = onDismiss),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Close",
            tint = c.text,
            modifier = Modifier.size(16.dp),
          )
        }
      }

      // Database Credentials Section
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Database Credentials (Supabase)",
          color = c.muted,
          fontFamily = HankenFont,
          fontWeight = FontWeight.Bold,
          fontSize = 13.sp,
        )
        AdvancedField(
          label = "Supabase Project URL",
          value = projectUrlInput,
          onValueChange = { projectUrlInput = it },
          testTag = "adv_project_url_input",
        )
        AdvancedField(
          label = "Supabase Anon Key",
          value = anonKeyInput,
          onValueChange = { anonKeyInput = it },
          testTag = "adv_anon_key_input",
        )
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .height(46.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(c.surface2)
              .border(1.dp, c.line, RoundedCornerShape(14.dp))
              .testTag("save_db_creds_button")
              .clickable(enabled = !working, role = Role.Button) {
                scope.launch {
                  working = true
                  errorText = null
                  val res = securityManager.updateDatabaseCredentials(projectUrlInput, anonKeyInput, secureTokenStore)
                  if (res.isSuccess) {
                    onStatusMessage("✓ Database credentials updated successfully")
                    onDismiss()
                  } else {
                    errorText = res.exceptionOrNull()?.message ?: "Failed to update database credentials."
                  }
                  working = false
                }
              },
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = "Save Database Credentials",
            color = c.text,
            fontFamily = HankenFont,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
          )
        }
      }

      HorizontalDivider(color = c.line, thickness = 1.dp)

      // Change Master Password Section
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Change Master Password",
          color = c.muted,
          fontFamily = HankenFont,
          fontWeight = FontWeight.Bold,
          fontSize = 13.sp,
        )
        PinSheetField(
          label = "Current Master Password",
          value = currentPasswordInput,
          onValueChange = { currentPasswordInput = it.filter { ch -> ch.isDigit() }.take(8) },
          testTag = "adv_current_pass_input",
        )
        PinSheetField(
          label = "New Master Password (4–8 digits)",
          value = newPasswordInput,
          onValueChange = { newPasswordInput = it.filter { ch -> ch.isDigit() }.take(8) },
          testTag = "adv_new_pass_input",
        )
        PinSheetField(
          label = "Confirm New Master Password",
          value = confirmPasswordInput,
          onValueChange = { confirmPasswordInput = it.filter { ch -> ch.isDigit() }.take(8) },
          testTag = "adv_confirm_pass_input",
        )
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .height(46.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(c.accent)
              .testTag("save_new_master_pass_button")
              .clickable(enabled = !working, role = Role.Button) {
                scope.launch {
                  working = true
                  errorText = null
                  when (val res = securityManager.setAdvancedPassword(currentPasswordInput, newPasswordInput, confirmPasswordInput)) {
                    ChangePinResult.Success -> {
                      onStatusMessage("✓ Master password updated successfully")
                      onDismiss()
                    }
                    is ChangePinResult.Error -> {
                      errorText = res.message
                    }
                  }
                  working = false
                }
              },
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = "Update Master Password",
            color = c.onAccent,
            fontFamily = HankenFont,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
          )
        }
      }

      if (errorText != null) {
        Text(
          text = errorText.orEmpty(),
          color = c.due,
          fontFamily = HankenFont,
          fontWeight = FontWeight.SemiBold,
          fontSize = 13.sp,
          modifier = Modifier.testTag("adv_settings_error"),
        )
      }
    }
  }
}

@Composable
private fun AdvancedField(
  label: String,
  value: String,
  onValueChange: (String) -> Unit,
  testTag: String,
) {
  val c = useTheme().tokens
  Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
    Text(
      text = label,
      color = c.muted,
      fontFamily = HankenFont,
      fontWeight = FontWeight.SemiBold,
      fontSize = 12.5.sp,
    )
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(48.dp)
          .clip(RoundedCornerShape(14.dp))
          .background(c.field)
          .border(1.dp, c.line, RoundedCornerShape(14.dp))
          .padding(horizontal = 14.dp),
      contentAlignment = Alignment.CenterStart,
    ) {
      BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = TextStyle(color = c.text, fontFamily = JetBrainsMonoFont, fontSize = 14.sp),
        cursorBrush = SolidColor(c.accent),
        modifier = Modifier.fillMaxWidth().testTag(testTag),
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChangePinModalSheet(
  userName: String,
  requireCurrentPin: Boolean,
  securityManager: SecurityManager,
  onDismiss: () -> Unit,
  onSaved: () -> Unit,
) {
  val c = useTheme().tokens
  val scope = rememberCoroutineScope()
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  var currentPin by remember { mutableStateOf("") }
  var newPin by remember { mutableStateOf("") }
  var confirmPin by remember { mutableStateOf("") }
  var saving by remember { mutableStateOf(false) }
  var errorText by remember { mutableStateOf<String?>(null) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = c.surface,
    contentColor = c.text,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(start = 18.dp, end = 18.dp, bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text(
            text = "Change PIN",
            color = c.text,
            fontFamily = BricolageFont,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
          )
          Text(
            text = "Updating PIN for $userName (syncs to desktop)",
            color = c.muted,
            fontFamily = HankenFont,
            fontSize = 12.5.sp,
          )
        }
        Box(
          modifier =
            Modifier.size(44.dp)
              .clip(CircleShape)
              .border(1.dp, c.line, CircleShape)
              .clickable(role = Role.Button, onClick = onDismiss),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Close",
            tint = c.text,
            modifier = Modifier.size(16.dp),
          )
        }
      }

      if (requireCurrentPin) {
        PinSheetField(
          label = "Current PIN",
          value = currentPin,
          onValueChange = { v -> currentPin = v.filter { it.isDigit() }.take(8) },
          testTag = "change_pin_current_input",
        )
      }
      PinSheetField(
        label = "New PIN (4–8 digits)",
        value = newPin,
        onValueChange = { v -> newPin = v.filter { it.isDigit() }.take(8) },
        testTag = "change_pin_new_input",
      )
      PinSheetField(
        label = "Confirm new PIN",
        value = confirmPin,
        onValueChange = { v -> confirmPin = v.filter { it.isDigit() }.take(8) },
        testTag = "change_pin_confirm_input",
      )

      if (errorText != null) {
        Text(
          text = errorText.orEmpty(),
          color = c.due,
          fontFamily = HankenFont,
          fontWeight = FontWeight.SemiBold,
          fontSize = 13.sp,
          modifier = Modifier.testTag("change_pin_error"),
        )
      }

      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(c.accent)
            .testTag("save_new_pin_button")
            .clickable(enabled = !saving, role = Role.Button) {
              scope.launch {
                saving = true
                errorText = null
                when (val res = securityManager.changeCurrentUserPin(currentPin, newPin, confirmPin)) {
                  ChangePinResult.Success -> onSaved()
                  is ChangePinResult.Error -> errorText = res.message
                }
                saving = false
              }
            },
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = if (saving) "Saving PIN…" else "Save new PIN",
          color = c.onAccent,
          fontFamily = HankenFont,
          fontWeight = FontWeight.Bold,
          fontSize = 15.sp,
        )
      }
    }
  }
}

@Composable
private fun PinSheetField(
  label: String,
  value: String,
  onValueChange: (String) -> Unit,
  testTag: String,
) {
  val c = useTheme().tokens
  Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
    Text(
      text = label,
      color = c.muted,
      fontFamily = HankenFont,
      fontWeight = FontWeight.SemiBold,
      fontSize = 12.5.sp,
    )
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(48.dp)
          .clip(RoundedCornerShape(14.dp))
          .background(c.field)
          .border(1.dp, c.line, RoundedCornerShape(14.dp))
          .padding(horizontal = 14.dp),
      contentAlignment = Alignment.CenterStart,
    ) {
      if (value.isEmpty()) {
        Text(
          text = "••••",
          color = c.muted,
          fontFamily = JetBrainsMonoFont,
          fontSize = 16.sp,
        )
      }
      BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        textStyle = TextStyle(color = c.text, fontFamily = JetBrainsMonoFont, fontSize = 16.sp),
        cursorBrush = SolidColor(c.accent),
        modifier = Modifier.fillMaxWidth().testTag(testTag),
      )
    }
  }
}

@Composable
private fun DealHeavenSwitch(
  checked: Boolean,
  onToggle: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val c = useTheme().tokens
  val trackColor by
    animateColorAsState(
      targetValue = if (checked) c.accent else c.surface2,
      label = "switchTrack",
    )
  val knobOffset by
    animateDpAsState(
      targetValue = if (checked) 22.dp else 0.dp,
      animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
      label = "switchKnob",
    )

  Box(
    modifier =
      modifier
        .size(width = 56.dp, height = 34.dp)
        .clip(RoundedCornerShape(17.dp))
        .background(trackColor)
        .semantics { contentDescription = "Fingerprint unlock" }
        .clickable(role = Role.Switch, onClick = onToggle)
        .padding(3.dp),
    contentAlignment = Alignment.CenterStart,
  ) {
    Box(
      modifier =
        Modifier.offset(x = knobOffset)
          .size(28.dp)
          .shadow(2.dp, CircleShape)
          .clip(CircleShape)
          .background(Color.White),
    )
  }
}
