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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.formatRs
import com.example.data.todayYmd
import com.example.ui.components.CircleBackButton
import com.example.ui.theme.BricolageFont
import com.example.ui.theme.HankenFont
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.useTheme

@Composable
fun DebugDbScreen(
  viewModel: DebugDbViewModel,
  onBack: () -> Unit,
) {
  val c = useTheme().tokens
  val state by viewModel.uiState.collectAsStateWithLifecycle()

  Column(
    modifier =
      Modifier.fillMaxSize()
        .background(c.bg)
        .statusBarsPadding()
        .navigationBarsPadding(),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxSize()) {
      // Header
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        CircleBackButton(onClick = onBack, modifier = Modifier.testTag("debug_db_back"))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Local database (Debug)",
            color = c.text,
            fontFamily = BricolageFont,
            fontWeight = FontWeight.Bold,
            fontSize = 21.sp,
          )
          Text(
            text = "SQLite Room · Today ${todayYmd()}",
            color = c.muted,
            fontFamily = HankenFont,
            fontSize = 12.5.sp,
          )
        }
      }
      HorizontalDivider(color = c.line, thickness = 1.dp)

      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        // Action buttons
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Box(
              modifier =
                Modifier.weight(1f)
                  .height(48.dp)
                  .clip(RoundedCornerShape(14.dp))
                  .background(c.accent)
                  .testTag("debug_insert_test_row")
                  .clickable(role = Role.Button) { viewModel.insertTestRows() },
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = "Insert test row",
                color = c.onAccent,
                fontFamily = HankenFont,
                fontWeight = FontWeight.Bold,
                fontSize = 14.5.sp,
              )
            }
            Box(
              modifier =
                Modifier.weight(1f)
                  .height(48.dp)
                  .clip(RoundedCornerShape(14.dp))
                  .background(c.surface)
                  .border(1.dp, c.line, RoundedCornerShape(14.dp))
                  .testTag("debug_clear_test_rows")
                  .clickable(role = Role.Button) { viewModel.clearAllTestRows() },
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = "Soft-delete all",
                color = c.due,
                fontFamily = HankenFont,
                fontWeight = FontWeight.Bold,
                fontSize = 14.5.sp,
              )
            }
          }
        }

        // Profit rules summary
        item {
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(c.surface)
                .border(1.dp, c.line, RoundedCornerShape(20.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = "Computed profit (Phase 2 rules)",
              color = c.muted,
              fontFamily = HankenFont,
              fontWeight = FontWeight.Bold,
              fontSize = 12.5.sp,
            )
            Text(
              text = formatRs(state.combinedProfit),
              color = c.profit,
              fontFamily = BricolageFont,
              fontWeight = FontWeight.ExtraBold,
              fontSize = 28.sp,
            )
            Text(
              text =
                "Sales ${formatRs(state.salesProfit)} · Wholesale ${formatRs(state.wholesaleProfit)}",
              color = c.soft,
              fontFamily = HankenFont,
              fontSize = 13.sp,
            )
          }
        }

        // Table row counts
        item {
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(c.surface)
                .border(1.dp, c.line, RoundedCornerShape(20.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text(
              text = "Table counts (deleted = 0)",
              color = c.muted,
              fontFamily = HankenFont,
              fontWeight = FontWeight.Bold,
              fontSize = 12.5.sp,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text =
                "sales=${state.sales.size}  orders=${state.wholesaleOrders.size}  items=${state.wholesaleItems.size}  " +
                  "resellers=${state.resellers.size}  models=${state.models.size}  vendors=${state.vendors.size}  " +
                  "payments=${state.payments.size}  local_settings=${state.localSettings.size}",
              color = c.text,
              fontFamily = JetBrainsMonoFont,
              fontSize = 12.sp,
              lineHeight = 18.sp,
            )
          }
        }

        // Persisted sales rows
        item {
          Text(
            text = "Sales rows in SQLite (${state.sales.size})",
            color = c.muted,
            fontFamily = HankenFont,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            modifier = Modifier.padding(top = 4.dp),
          )
        }

        if (state.sales.isEmpty()) {
          item {
            Box(
              modifier =
                Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(16.dp))
                  .background(c.surface)
                  .border(1.dp, c.line, RoundedCornerShape(16.dp))
                  .padding(16.dp),
            ) {
              Text(
                text = "No rows yet. Tap \"Insert test row\" above to write a sample sale, wholesale order, reseller, model, vendor, and payment.",
                color = c.muted,
                fontFamily = HankenFont,
                fontSize = 13.5.sp,
              )
            }
          }
        } else {
          items(state.sales, key = { it.id }) { sale ->
            Column(
              modifier =
                Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(16.dp))
                  .background(c.surface)
                  .border(1.dp, c.line, RoundedCornerShape(16.dp))
                  .padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "${sale.invoiceNo ?: "—"} · ${sale.modelName ?: ""}",
                  color = c.text,
                  fontFamily = HankenFont,
                  fontWeight = FontWeight.Bold,
                  fontSize = 14.5.sp,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f),
                )
                Text(
                  text = "synced=${sale.synced}",
                  color = c.accent,
                  fontFamily = JetBrainsMonoFont,
                  fontSize = 11.5.sp,
                )
              }
              Text(
                text =
                  "${sale.customerName ?: "—"} · ${sale.status ?: "—"} · Sale ${formatRs(sale.salePrice)} · Profit ${formatRs(sale.profit)}",
                color = c.profit,
                fontFamily = HankenFont,
                fontSize = 12.5.sp,
              )
              Text(
                text = "id=${sale.id}  date=${sale.date}  updated=${sale.updatedAt}",
                color = c.muted,
                fontFamily = JetBrainsMonoFont,
                fontSize = 11.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    }
  }
}
