package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.theme.BricolageFont
import com.example.ui.theme.HankenFont
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.useTheme
import java.text.NumberFormat
import java.util.Locale

@Composable
fun SalesScreen(
  viewModel: SalesViewModel,
  onOpenInvoice: (String) -> Unit,
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  SalesScreenContent(
    state = state,
    onQueryChange = viewModel::setQuery,
    onFilterChange = viewModel::setFilter,
    onOpenInvoice = onOpenInvoice,
  )
}

@Composable
fun SalesScreenContent(
  state: SalesUiState,
  onQueryChange: (String) -> Unit,
  onFilterChange: (SaleFilter) -> Unit,
  onOpenInvoice: (String) -> Unit,
) {
  val c = useTheme().tokens
  var showScanner by remember { mutableStateOf(false) }

  val countText =
    remember(state.totalCount, state.rows.size, state.query, state.filter) {
      val nf = NumberFormat.getNumberInstance(Locale.US)
      if (state.query.isBlank() && state.filter == SaleFilter.ALL) {
        val label = if (state.totalCount == 1) "record" else "records"
        "${nf.format(state.totalCount)} $label"
      } else {
        "${nf.format(state.rows.size)} of ${nf.format(state.totalCount)}"
      }
    }

  Box(
    modifier = Modifier.fillMaxSize().background(c.bg).statusBarsPadding(),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxSize()) {
      // Header
      Row(
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
      ) {
        Text(
          text = "Sales",
          color = c.text,
          fontFamily = BricolageFont,
          fontWeight = FontWeight.Bold,
          fontSize = 26.sp,
        )
        Text(
          text = countText,
          color = c.muted,
          fontFamily = HankenFont,
          fontSize = 13.sp,
          modifier = Modifier.testTag("sales_count_label"),
        )
      }

      // Search input
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 14.dp)
            .height(48.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(c.surface)
            .border(1.dp, c.line, RoundedCornerShape(16.dp))
            .padding(start = 12.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.Search,
          contentDescription = null,
          tint = c.muted,
          modifier = Modifier.size(18.dp),
        )
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
          if (state.query.isEmpty()) {
            Text(
              text = "Customer, model, invoice or tracking ID",
              color = c.muted,
              fontFamily = HankenFont,
              fontSize = 15.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          BasicTextField(
            value = state.query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle =
              TextStyle(
                color = c.text,
                fontFamily = HankenFont,
                fontSize = 15.sp,
              ),
            cursorBrush = SolidColor(c.accent),
            modifier = Modifier.fillMaxWidth().testTag("sales_search_input"),
          )
        }
        if (state.query.isNotEmpty()) {
          Box(
            modifier =
              Modifier.size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .testTag("sales_clear_search")
                .semantics { contentDescription = "Clear search" }
                .clickable(role = Role.Button) { onQueryChange("") },
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = "Clear search",
              tint = c.muted,
              modifier = Modifier.size(17.dp),
            )
          }
        }
        Box(
          modifier =
            Modifier.size(44.dp)
              .clip(RoundedCornerShape(12.dp))
              .testTag("sales_scan_barcode_button")
              .semantics { contentDescription = "Scan tracking barcode" }
              .clickable(role = Role.Button) { showScanner = true },
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.QrCodeScanner,
            contentDescription = "Scan tracking barcode",
            tint = c.accent,
            modifier = Modifier.size(19.dp),
          )
        }
      }

      // Filter chips
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        SaleFilter.entries.forEach { filter ->
          val selected = state.filter == filter
          Box(
            modifier =
              Modifier.height(36.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(if (selected) c.accent else c.bg)
                .then(
                  if (!selected) Modifier.border(1.dp, c.line, RoundedCornerShape(18.dp))
                  else Modifier
                )
                .testTag("sales_filter_${filter.key}")
                .clickable(role = Role.RadioButton) { onFilterChange(filter) }
                .padding(horizontal = 13.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = filter.label,
              color = if (selected) c.onAccent else c.soft,
              fontFamily = HankenFont,
              fontWeight = FontWeight.SemiBold,
              fontSize = 13.sp,
            )
          }
        }
      }

      // Fast Sales rows list (keyed & typed for 2,000+ rows)
      LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("sales_list"),
        contentPadding =
          PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (state.rows.isEmpty()) {
          item(key = "empty") {
            val emptyMessage =
              when {
                state.totalCount == 0 -> "No sales in local database yet."
                state.query.isNotBlank() -> "No sale matches “${state.query.trim()}”."
                else -> "No ${state.filter.label.lowercase()} sales found."
              }
            Text(
              text = emptyMessage,
              color = c.muted,
              fontFamily = HankenFont,
              fontSize = 14.sp,
              textAlign = TextAlign.Center,
              modifier = Modifier.fillMaxWidth().padding(vertical = 30.dp),
            )
          }
        } else {
          items(
            items = state.rows,
            key = { it.saleId },
            contentType = { "sale_row" },
          ) { row ->
            val chipColors =
              when (row.badgeTone) {
                SaleBadgeTone.PROFIT -> c.profit to c.profitLine
                SaleBadgeTone.DUE -> c.due to c.dueLine
                SaleBadgeTone.WARN -> c.warn to c.accentLine
              }
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(16.dp))
                  .background(c.surface)
                  .border(1.dp, c.line, RoundedCornerShape(16.dp))
                  .testTag("sale_row_${row.saleId}")
                  .clickable(role = Role.Button) { onOpenInvoice(row.saleId) }
                  .padding(horizontal = 14.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Row(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = row.model,
                    color = c.text,
                    fontFamily = HankenFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                  )
                  Text(
                    text = row.invoiceNo,
                    color = c.accent,
                    fontFamily = JetBrainsMonoFont,
                    fontSize = 11.5.sp,
                  )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                  text = row.sub,
                  color = c.muted,
                  fontFamily = HankenFont,
                  fontSize = 12.5.sp,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                if (row.trackingId.isNotEmpty()) {
                  Spacer(modifier = Modifier.height(2.dp))
                  Text(
                    text = row.trackingId,
                    color = c.muted,
                    fontFamily = JetBrainsMonoFont,
                    fontSize = 11.5.sp,
                  )
                }
              }
              Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(5.dp),
              ) {
                Text(
                  text = row.saleAmountText,
                  color = c.text,
                  fontFamily = JetBrainsMonoFont,
                  fontSize = 14.sp,
                )
                Box(
                  modifier =
                    Modifier.clip(RoundedCornerShape(20.dp))
                      .border(1.dp, chipColors.second, RoundedCornerShape(20.dp))
                      .padding(horizontal = 9.dp, vertical = 3.dp),
                ) {
                  Text(
                    text = row.statusLabel,
                    color = chipColors.first,
                    fontFamily = HankenFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                  )
                }
              }
            }
          }
        }
        item(key = "nav_spacer") { Spacer(modifier = Modifier.navigationBarsPadding()) }
      }
    }
  }

  if (showScanner) {
    BarcodeScannerDialog(
      onDismiss = { showScanner = false },
      onBarcodeScanned = { scanned ->
        showScanner = false
        onQueryChange(scanned)
      },
    )
  }
}
