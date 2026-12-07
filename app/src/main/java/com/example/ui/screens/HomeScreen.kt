package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.formatRs
import com.example.data.security.UserRole
import com.example.data.sync.SyncStatusKind
import com.example.data.sync.SyncUiState
import com.example.ui.components.DhLogoTile
import com.example.ui.theme.BricolageFont
import com.example.ui.theme.HankenFont
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.useTheme

@Composable
fun HomeScreen(
  role: UserRole,
  activeUserName: String?,
  homeState: HomeUiState,
  syncState: SyncUiState,
  onTapSync: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenPaymentsDue: () -> Unit,
  onOpenCashbook: () -> Unit,
  onViewAllSales: () -> Unit,
  onOpenInvoice: (String) -> Unit,
) {
  val c = useTheme().tokens

  Box(
    modifier = Modifier.fillMaxSize().background(c.bg).statusBarsPadding(),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
      contentPadding =
        PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 116.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      // Top header
      item {
        Row(
          modifier = Modifier.fillMaxWidth().padding(start = 4.dp, bottom = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          DhLogoTile(size = 44.dp, cornerRadius = 14.dp, fontSizeSp = 16)
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Deal Heaven",
              color = c.text,
              fontFamily = BricolageFont,
              fontWeight = FontWeight.Bold,
              fontSize = 20.sp,
            )
            val dotColor =
              when (syncState.kind) {
                SyncStatusKind.SYNCED -> c.profit
                SyncStatusKind.SYNCING -> c.accent
                SyncStatusKind.ERROR -> c.due
                SyncStatusKind.NOT_JOINED -> c.muted
              }
            val userSuffix = activeUserName?.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
            Row(
              modifier =
                Modifier.clip(RoundedCornerShape(8.dp))
                  .testTag("home_sync_status")
                  .clickable(role = Role.Button, onClick = onTapSync)
                  .padding(vertical = 2.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(dotColor))
              Text(
                text = "${syncState.statusText}$userSuffix",
                color = if (syncState.kind == SyncStatusKind.ERROR) c.due else c.muted,
                fontFamily = HankenFont,
                fontSize = 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
          Box(
            modifier =
              Modifier.size(44.dp)
                .clip(CircleShape)
                .background(c.surface)
                .border(1.dp, c.line, CircleShape)
                .testTag("settings_button")
                .semantics { contentDescription = "Settings" }
                .clickable(role = Role.Button, onClick = onOpenSettings),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Rounded.Settings,
              contentDescription = "Settings",
              tint = c.text,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }

      // Hero card (profit hidden & never computed for staff)
      item {
        val ordersLabel =
          if (homeState.monthOrderCount == 1) "1 order" else "${homeState.monthOrderCount} orders"
        if (role.canViewProfitAndCost) {
          val totalProfit = homeState.monthTotalProfit ?: 0.0
          val salesProfit = homeState.monthSalesProfit ?: 0.0
          val bulkProfit = homeState.monthBulkProfit ?: 0.0
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(c.heroBgBase)
                .background(c.heroBgBrush)
                .testTag("home_profit_hero")
                .padding(horizontal = 20.dp, vertical = 18.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Profit this month",
                color = c.heroMuted,
                fontFamily = HankenFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.5.sp,
              )
              Box(
                modifier =
                  Modifier.clip(RoundedCornerShape(14.dp))
                    .background(c.heroPill)
                    .padding(horizontal = 11.dp, vertical = 6.dp),
              ) {
                Text(
                  text = ordersLabel,
                  color = c.heroText,
                  fontFamily = HankenFont,
                  fontWeight = FontWeight.SemiBold,
                  fontSize = 12.5.sp,
                )
              }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = formatRs(totalProfit),
              color = c.heroText,
              fontFamily = BricolageFont,
              fontWeight = FontWeight.ExtraBold,
              fontSize = 38.sp,
              letterSpacing = (-0.75).sp,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = "Sales ${formatRs(salesProfit)} · Bulk ${formatRs(bulkProfit)}",
              color = c.heroMuted,
              fontFamily = HankenFont,
              fontSize = 13.sp,
            )
          }
        } else {
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(c.heroBgBase)
                .background(c.heroBgBrush)
                .testTag("home_staff_hero")
                .padding(horizontal = 20.dp, vertical = 18.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Sales this month",
                color = c.heroMuted,
                fontFamily = HankenFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.5.sp,
              )
              Box(
                modifier =
                  Modifier.clip(RoundedCornerShape(14.dp))
                    .background(c.heroPill)
                    .padding(horizontal = 11.dp, vertical = 6.dp),
              ) {
                Text(
                  text = "Staff view",
                  color = c.heroText,
                  fontFamily = HankenFont,
                  fontWeight = FontWeight.SemiBold,
                  fontSize = 12.5.sp,
                )
              }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = ordersLabel,
              color = c.heroText,
              fontFamily = BricolageFont,
              fontWeight = FontWeight.ExtraBold,
              fontSize = 34.sp,
              letterSpacing = (-0.75).sp,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = "Tap + to record a new sale or scan tracking",
              color = c.heroMuted,
              fontFamily = HankenFont,
              fontSize = 13.sp,
            )
          }
        }
      }

      // Payment due & Cash in hand grid
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Column(
            modifier =
              Modifier.weight(1f)
                .clip(RoundedCornerShape(20.dp))
                .background(c.surface)
                .border(1.dp, c.line, RoundedCornerShape(20.dp))
                .testTag("home_payment_due_card")
                .clickable(role = Role.Button, onClick = onOpenPaymentsDue)
                .padding(horizontal = 14.dp, vertical = 13.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
              Box(
                modifier =
                  Modifier.size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.warnSoft),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Rounded.AccountBalanceWallet,
                  contentDescription = null,
                  tint = c.warn,
                  modifier = Modifier.size(17.dp),
                )
              }
              Text(
                text = "Payment due",
                color = c.muted,
                fontFamily = HankenFont,
                fontSize = 12.5.sp,
              )
            }
            Spacer(modifier = Modifier.height(9.dp))
            Text(
              text = formatRs(homeState.paymentDueTotal),
              color = if (homeState.paymentDueTotal > 0.0) c.due else c.text,
              fontFamily = BricolageFont,
              fontWeight = FontWeight.Bold,
              fontSize = 20.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          Column(
            modifier =
              Modifier.weight(1f)
                .clip(RoundedCornerShape(20.dp))
                .background(c.surface)
                .border(1.dp, c.line, RoundedCornerShape(20.dp))
                .testTag("home_cash_in_hand_card")
                .clickable(role = Role.Button, onClick = onOpenCashbook)
                .padding(horizontal = 14.dp, vertical = 13.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
              Box(
                modifier =
                  Modifier.size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.profitSoft),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.TrendingUp,
                  contentDescription = null,
                  tint = c.profit,
                  modifier = Modifier.size(17.dp),
                )
              }
              Text(
                text = "Cash in hand",
                color = c.muted,
                fontFamily = HankenFont,
                fontSize = 12.5.sp,
              )
            }
            Spacer(modifier = Modifier.height(9.dp))
            Text(
              text = formatRs(homeState.cashInHandThisMonth),
              color = if (homeState.cashInHandThisMonth < 0.0) c.due else c.text,
              fontFamily = BricolageFont,
              fontWeight = FontWeight.Bold,
              fontSize = 20.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }

      // 7-day profit bar chart (hidden for staff)
      if (role.canViewProfitAndCost) {
        item {
          val bars = homeState.weeklyBars
          val bestText =
            if ((homeState.bestDayProfit ?: 0.0) > 0.0) {
              "Best ${formatRs(homeState.bestDayProfit ?: 0.0)}"
            } else {
              "No sales in 7 days"
            }
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(c.surface)
                .border(1.dp, c.line, RoundedCornerShape(20.dp))
                .testTag("home_profit_chart")
                .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Profit · last 7 days",
                color = c.text,
                fontFamily = HankenFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.5.sp,
              )
              Text(
                text = bestText,
                color = c.muted,
                fontFamily = HankenFont,
                fontSize = 12.sp,
              )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
              modifier = Modifier.fillMaxWidth().height(86.dp),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              verticalAlignment = Alignment.Bottom,
            ) {
              bars.forEach { bar ->
                val barHeight = maxOf(6f, bar.heightFraction * 82f).dp
                Box(
                  modifier =
                    Modifier.weight(1f)
                      .height(barHeight)
                      .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 3.dp, bottomEnd = 3.dp))
                      .background(if (bar.isToday) c.accent else c.bar),
                )
              }
            }
            HorizontalDivider(color = c.line, thickness = 1.dp)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              bars.forEach { bar ->
                Text(
                  text = bar.dayLetter,
                  color = if (bar.isToday) c.accent else c.muted,
                  fontFamily = HankenFont,
                  fontWeight = if (bar.isToday) FontWeight.Bold else FontWeight.Medium,
                  fontSize = 12.sp,
                  textAlign = TextAlign.Center,
                  modifier = Modifier.weight(1f),
                )
              }
            }
          }
        }
      }

      // Recent sales header
      item {
        Row(
          modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 6.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Recent sales",
            color = c.text,
            fontFamily = BricolageFont,
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp,
          )
          Text(
            text = "View all",
            color = c.accent,
            fontFamily = HankenFont,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            modifier =
              Modifier.clip(RoundedCornerShape(8.dp))
                .testTag("home_view_all_sales")
                .clickable(role = Role.Button, onClick = onViewAllSales)
                .padding(horizontal = 6.dp, vertical = 4.dp),
          )
        }
      }

      // Recent sales list card
      item {
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(20.dp))
              .background(c.surface)
              .border(1.dp, c.line, RoundedCornerShape(20.dp)),
        ) {
          if (homeState.recentSales.isEmpty()) {
            Box(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 20.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text =
                  if (syncState.isJoined) "No sales recorded yet. Tap + to add a sale."
                  else "No local sales yet. Join your shop or tap + to add one.",
                color = c.muted,
                fontFamily = HankenFont,
                fontSize = 13.5.sp,
                textAlign = TextAlign.Center,
              )
            }
          } else {
            homeState.recentSales.forEachIndexed { idx, row ->
              if (idx > 0) {
                HorizontalDivider(color = c.line, thickness = 1.dp)
              }
              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .testTag("home_recent_sale_${row.saleId}")
                    .clickable(role = Role.Button) { onOpenInvoice(row.saleId) }
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Box(
                  modifier =
                    Modifier.size(40.dp)
                      .clip(RoundedCornerShape(12.dp))
                      .background(c.accentSoft),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = Icons.Rounded.ReceiptLong,
                    contentDescription = null,
                    tint = c.accent,
                    modifier = Modifier.size(19.dp),
                  )
                }
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = row.model,
                    color = c.text,
                    fontFamily = HankenFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = row.sub,
                    color = c.muted,
                    fontFamily = HankenFont,
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                Column(horizontalAlignment = Alignment.End) {
                  Text(
                    text = row.saleAmountText,
                    color = c.text,
                    fontFamily = JetBrainsMonoFont,
                    fontSize = 13.5.sp,
                  )
                  if (role.canViewProfitAndCost && row.profitText != null) {
                    Text(
                      text = row.profitText,
                      color = if (row.isNegativeProfit) c.due else c.profit,
                      fontFamily = HankenFont,
                      fontWeight = FontWeight.SemiBold,
                      fontSize = 12.sp,
                    )
                  }
                }
              }
            }
          }
        }
      }

      item { Spacer(modifier = Modifier.navigationBarsPadding()) }
    }
  }
}
