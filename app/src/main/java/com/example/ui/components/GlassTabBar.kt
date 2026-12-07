package com.example.ui.components

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.navigation.MainTab
import com.example.ui.theme.HankenFont
import com.example.ui.theme.useTheme
import kotlinx.coroutines.delay

@Composable
fun GlassTabBar(
  activeTab: MainTab,
  onSelectTab: (MainTab) -> Unit,
  onNewSale: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val c = useTheme().tokens
  val tabs = MainTab.entries
  val selectedIndex = tabs.indexOf(activeTab).coerceAtLeast(0)

  var previousIndex by remember { mutableIntStateOf(selectedIndex) }
  var isMoving by remember { mutableStateOf(false) }

  LaunchedEffect(selectedIndex) {
    if (selectedIndex != previousIndex) {
      previousIndex = selectedIndex
      isMoving = true
      delay(240L)
      isMoving = false
    }
  }

  val scaleX by
    animateFloatAsState(
      targetValue = if (isMoving) 1.14f else 1.0f,
      animationSpec = spring(dampingRatio = 0.55f, stiffness = 360f),
      label = "bubbleScaleX",
    )
  val scaleY by
    animateFloatAsState(
      targetValue = if (isMoving) 0.84f else 1.0f,
      animationSpec = spring(dampingRatio = 0.55f, stiffness = 360f),
      label = "bubbleScaleY",
    )

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = 16.dp, vertical = 14.dp),
    contentAlignment = Alignment.Center,
  ) {
    Row(
      modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth().height(66.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      // Frosted-glass pill container
      BoxWithConstraints(
        modifier =
          Modifier.weight(1f)
            .height(66.dp)
            .shadow(
              elevation = 16.dp,
              shape = RoundedCornerShape(33.dp),
              ambientColor = c.shadowColor,
              spotColor = c.shadowColor,
            )
            .clip(RoundedCornerShape(33.dp)),
      ) {
        val innerPad = 4.dp
        val tabWidth = (maxWidth - innerPad * 2) / tabs.size

        val bubbleX by
          animateDpAsState(
            targetValue = innerPad + tabWidth * selectedIndex,
            animationSpec = spring(dampingRatio = 0.68f, stiffness = 260f),
            label = "bubbleOffsetX",
          )

        // Backdrop frosted glass layer (blurred independently so labels/icons stay sharp)
        Box(
          modifier =
            Modifier.fillMaxSize()
              .then(
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                  Modifier.graphicsLayer {
                    renderEffect =
                      RenderEffect.createBlurEffect(22f, 22f, Shader.TileMode.CLAMP)
                        .asComposeRenderEffect()
                  }
                } else {
                  Modifier
                }
              )
              .background(
                Brush.verticalGradient(
                  colors =
                    listOf(
                      c.glass.copy(alpha = (c.glass.alpha + 0.14f).coerceAtMost(0.92f)),
                      c.glass,
                    ),
                ),
              ),
        )

        // Subtle glass rim border
        Box(
          modifier =
            Modifier.fillMaxSize()
              .border(width = 1.dp, color = c.glassHi, shape = RoundedCornerShape(33.dp)),
        )

        // Spring-sliding, squashing active bubble
        Box(
          modifier =
            Modifier.offset(x = bubbleX, y = 5.dp)
              .width(tabWidth)
              .height(56.dp)
              .graphicsLayer {
                this.scaleX = scaleX
                this.scaleY = scaleY
              }
              .clip(RoundedCornerShape(28.dp))
              .background(c.accentSoft)
              .drawBehind {
                // Top specular highlight + 1.5dp accent outline
                drawRoundRect(
                  color = c.accentLine,
                  cornerRadius = CornerRadius(28.dp.toPx(), 28.dp.toPx()),
                  style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx()),
                )
                drawLine(
                  color = c.glassHi.copy(alpha = 0.7f),
                  start = Offset(20.dp.toPx(), 1.dp.toPx()),
                  end = Offset(size.width - 20.dp.toPx(), 1.dp.toPx()),
                  strokeWidth = 1.dp.toPx(),
                )
              },
        )

        // Tab buttons row
        Row(
          modifier = Modifier.fillMaxSize().padding(horizontal = innerPad),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          tabs.forEach { tab ->
            val selected = tab == activeTab
            val tint by
              animateColorAsState(
                targetValue = if (selected) c.accent else c.muted,
                label = "tabTint",
              )
            val icon = tabIcon(tab, selected)

            Box(
              modifier =
                Modifier.weight(1f)
                  .fillMaxHeight()
                  .clip(RoundedCornerShape(28.dp))
                  .testTag(tab.testTag)
                  .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = true, color = c.accent),
                    role = Role.Tab,
                    onClick = { onSelectTab(tab) },
                  ),
              contentAlignment = Alignment.Center,
            ) {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp),
              ) {
                Icon(
                  imageVector = icon,
                  contentDescription = null,
                  tint = tint,
                  modifier = Modifier.size(21.dp),
                )
                Text(
                  text = tab.label,
                  color = tint,
                  fontFamily = HankenFont,
                  fontWeight = FontWeight.Bold,
                  fontSize = 11.sp,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }
      }

      // Round accent New Sale button beside the pill
      Box(
        modifier =
          Modifier.size(62.dp)
            .shadow(
              elevation = 16.dp,
              shape = CircleShape,
              ambientColor = c.shadowColor,
              spotColor = c.shadowColor,
            )
            .clip(CircleShape)
            .background(c.accent)
            .border(
              width = 1.dp,
              color = Color.White.copy(alpha = if (c.isLight) 0.25f else 0.35f),
              shape = CircleShape,
            )
            .testTag("new_sale_fab")
            .semantics { contentDescription = "New sale" }
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = ripple(bounded = true, color = c.onAccent),
              role = Role.Button,
              onClick = onNewSale,
            ),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Rounded.Add,
          contentDescription = "New sale",
          tint = c.onAccent,
          modifier = Modifier.size(26.dp),
        )
      }
    }
  }
}

private fun tabIcon(tab: MainTab, selected: Boolean): ImageVector =
  when (tab) {
    MainTab.HOME -> if (selected) Icons.Rounded.Home else Icons.Outlined.Home
    MainTab.SALES -> if (selected) Icons.Rounded.ReceiptLong else Icons.Outlined.ReceiptLong
    MainTab.PAYMENTS ->
      if (selected) Icons.Rounded.AccountBalanceWallet else Icons.Outlined.AccountBalanceWallet
    MainTab.RESELLERS -> if (selected) Icons.Rounded.Group else Icons.Outlined.Group
  }
