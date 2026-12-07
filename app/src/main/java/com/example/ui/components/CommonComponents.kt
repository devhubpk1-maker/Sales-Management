package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.useTheme
import java.text.NumberFormat
import java.util.Locale

fun formatPkr(amount: Long, includePrefix: Boolean = true): String {
  val formatted = NumberFormat.getNumberInstance(Locale.US).format(kotlin.math.abs(amount))
  val sign = if (amount < 0) "−" else ""
  return if (includePrefix) "${sign}Rs $formatted" else "$sign$formatted"
}

@Composable
fun DhLogoTile(size: Dp = 44.dp, cornerRadius: Dp = 14.dp, fontSizeSp: Int = 16) {
  val c = useTheme().tokens
  Box(
    modifier =
      Modifier.size(size)
        .clip(RoundedCornerShape(cornerRadius))
        .background(c.surface)
        .border(1.dp, c.line, RoundedCornerShape(cornerRadius)),
    contentAlignment = Alignment.Center,
  ) {
    Image(
      painter = painterResource(id = R.drawable.deal_heaven_logo_icon),
      contentDescription = "Deal Heaven Logo",
      modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(cornerRadius)),
      contentScale = ContentScale.Crop,
    )
  }
}

@Composable
fun CircleBackButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  outlined: Boolean = true,
) {
  val c = useTheme().tokens
  Box(
    modifier =
      modifier
        .size(44.dp)
        .clip(CircleShape)
        .then(
          if (outlined) {
            Modifier.background(c.surface).border(1.dp, c.line, CircleShape)
          } else {
            Modifier
          }
        )
        .semantics { contentDescription = "Back" }
        .clickable(role = Role.Button, onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
      contentDescription = "Back",
      tint = c.text,
      modifier = Modifier.size(22.dp),
    )
  }
}
