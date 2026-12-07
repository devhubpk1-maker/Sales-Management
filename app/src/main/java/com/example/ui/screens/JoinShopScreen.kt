package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.sync.SupabaseUrlCleaner
import com.example.data.sync.SyncManager
import com.example.data.sync.SyncSummary
import com.example.ui.components.CircleBackButton
import com.example.ui.components.DhLogoTile
import com.example.ui.theme.BricolageFont
import com.example.ui.theme.HankenFont
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.useTheme
import kotlinx.coroutines.launch

@Composable
fun JoinShopScreen(
  syncManager: SyncManager,
  initialUrl: String = "",
  initialAnonKey: String = "",
  initialEmail: String = "",
  canGoBack: Boolean = false,
  onJoined: (SyncSummary) -> Unit,
  onContinueOffline: () -> Unit,
) {
  val c = useTheme().tokens
  val scope = rememberCoroutineScope()

  var projectUrl by remember { mutableStateOf(initialUrl) }
  var anonKey by remember { mutableStateOf(initialAnonKey) }
  var email by remember { mutableStateOf(initialEmail) }
  var password by remember { mutableStateOf("") }
  var showPassword by remember { mutableStateOf(false) }
  var loading by remember { mutableStateOf(false) }
  var errorMsg by remember { mutableStateOf<String?>(null) }

  val cleanedPreview =
    remember(projectUrl) {
      if (projectUrl.isBlank()) null
      else runCatching { SupabaseUrlCleaner.clean(projectUrl) }.getOrNull()
    }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(c.bg)
        .statusBarsPadding()
        .navigationBarsPadding(),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier =
        Modifier.widthIn(max = 520.dp)
          .fillMaxSize()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      if (canGoBack) {
        CircleBackButton(onClick = onContinueOffline)
      } else {
        Spacer(modifier = Modifier.height(12.dp))
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        DhLogoTile(size = 48.dp, cornerRadius = 15.dp, fontSizeSp = 17)
        Column {
          Text(
            text = "Join your shop",
            color = c.text,
            fontFamily = BricolageFont,
            fontWeight = FontWeight.Bold,
            fontSize = 26.sp,
          )
          Text(
            text = "Connect to your Supabase shop database",
            color = c.muted,
            fontFamily = HankenFont,
            fontSize = 13.5.sp,
          )
        }
      }

      // Project URL
      Column {
        JoinFieldLabel("Project URL")
        JoinInputBox(
          value = projectUrl,
          onValueChange = {
            projectUrl = it
            errorMsg = null
          },
          placeholder = "https://xxxxx.supabase.co",
          fontFamily = JetBrainsMonoFont,
          fontSizeSp = 13,
          keyboardType = KeyboardType.Uri,
          testTag = "join_url_input",
        )
        if (cleanedPreview != null && cleanedPreview != projectUrl.trim()) {
          Text(
            text = "Will connect to: $cleanedPreview",
            color = c.muted,
            fontFamily = JetBrainsMonoFont,
            fontSize = 11.5.sp,
            modifier = Modifier.padding(top = 4.dp),
          )
        }
      }

      // Anon Key
      Column {
        JoinFieldLabel("Anon key")
        JoinInputBox(
          value = anonKey,
          onValueChange = {
            anonKey = it
            errorMsg = null
          },
          placeholder = "eyJhbGciOi...",
          fontFamily = JetBrainsMonoFont,
          fontSizeSp = 13,
          testTag = "join_anon_input",
        )
      }

      // Shop Email
      Column {
        JoinFieldLabel("Shop email")
        JoinInputBox(
          value = email,
          onValueChange = {
            email = it
            errorMsg = null
          },
          placeholder = "shop@example.com",
          keyboardType = KeyboardType.Email,
          testTag = "join_email_input",
        )
      }

      // Shop Password (never stored)
      Column {
        JoinFieldLabel("Shop password")
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .height(50.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(c.surface)
              .border(1.dp, c.line, RoundedCornerShape(14.dp))
              .padding(start = 14.dp, end = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (password.isEmpty()) {
              Text(
                text = "Never saved on this phone",
                color = c.muted,
                fontFamily = HankenFont,
                fontSize = 14.5.sp,
              )
            }
            BasicTextField(
              value = password,
              onValueChange = {
                password = it
                errorMsg = null
              },
              singleLine = true,
              visualTransformation =
                if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
              textStyle = TextStyle(color = c.text, fontFamily = HankenFont, fontSize = 15.sp),
              cursorBrush = SolidColor(c.accent),
              modifier = Modifier.fillMaxWidth().testTag("join_password_input"),
            )
          }
          Box(
            modifier =
              Modifier.size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .semantics {
                  contentDescription = if (showPassword) "Hide password" else "Show password"
                }
                .clickable(role = Role.Button) { showPassword = !showPassword },
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector =
                if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
              contentDescription = null,
              tint = c.muted,
              modifier = Modifier.size(19.dp),
            )
          }
        }
      }

      AnimatedVisibility(visible = errorMsg != null) {
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(c.dueSoft)
              .border(1.dp, c.dueLine, RoundedCornerShape(14.dp))
              .padding(14.dp),
        ) {
          Text(
            text = errorMsg.orEmpty(),
            color = c.due,
            fontFamily = HankenFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.5.sp,
          )
        }
      }

      Spacer(modifier = Modifier.height(4.dp))

      // Primary Join button
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(54.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(c.accent)
            .testTag("join_submit_button")
            .clickable(enabled = !loading, role = Role.Button) {
              errorMsg = null
              loading = true
              scope.launch {
                val res = syncManager.joinShop(projectUrl, anonKey, email, password)
                loading = false
                res.onSuccess { summary ->
                  password = ""
                  onJoined(summary)
                }.onFailure { err ->
                  errorMsg = err.message ?: "Sign-in failed."
                }
              }
            },
        contentAlignment = Alignment.Center,
      ) {
        if (loading) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            CircularProgressIndicator(
              color = c.onAccent,
              strokeWidth = 2.2.dp,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = "Signing in & syncing…",
              color = c.onAccent,
              fontFamily = HankenFont,
              fontWeight = FontWeight.Bold,
              fontSize = 15.sp,
            )
          }
        } else {
          Text(
            text = "Join shop",
            color = c.onAccent,
            fontFamily = HankenFont,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
          )
        }
      }

      // Secondary offline button
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, c.line, RoundedCornerShape(14.dp))
            .testTag("join_skip_offline_button")
            .clickable(enabled = !loading, role = Role.Button, onClick = onContinueOffline),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = if (canGoBack) "Cancel" else "Continue offline for now",
          color = c.soft,
          fontFamily = HankenFont,
          fontWeight = FontWeight.SemiBold,
          fontSize = 14.sp,
        )
      }

      Text(
        text =
          "Only your session refresh token is stored securely in Android Keystore. Your shop password is never saved.",
        color = c.muted,
        fontFamily = HankenFont,
        fontSize = 12.sp,
      )
    }
  }
}

@Composable
private fun JoinFieldLabel(text: String) {
  val c = useTheme().tokens
  Text(
    text = text,
    color = c.muted,
    fontFamily = HankenFont,
    fontWeight = FontWeight.SemiBold,
    fontSize = 12.5.sp,
    modifier = Modifier.padding(bottom = 6.dp),
  )
}

@Composable
private fun JoinInputBox(
  value: String,
  onValueChange: (String) -> Unit,
  placeholder: String,
  fontFamily: FontFamily = HankenFont,
  fontSizeSp: Int = 15,
  keyboardType: KeyboardType = KeyboardType.Text,
  testTag: String,
) {
  val c = useTheme().tokens
  Box(
    modifier =
      Modifier.fillMaxWidth()
        .height(50.dp)
        .clip(RoundedCornerShape(14.dp))
        .background(c.surface)
        .border(1.dp, c.line, RoundedCornerShape(14.dp))
        .padding(horizontal = 14.dp),
    contentAlignment = Alignment.CenterStart,
  ) {
    if (value.isEmpty()) {
      Text(
        text = placeholder,
        color = c.muted,
        fontFamily = fontFamily,
        fontSize = fontSizeSp.sp,
      )
    }
    BasicTextField(
      value = value,
      onValueChange = onValueChange,
      singleLine = true,
      keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
      textStyle = TextStyle(color = c.text, fontFamily = fontFamily, fontSize = fontSizeSp.sp),
      cursorBrush = SolidColor(c.accent),
      modifier = Modifier.fillMaxWidth().testTag(testTag),
    )
  }
}
