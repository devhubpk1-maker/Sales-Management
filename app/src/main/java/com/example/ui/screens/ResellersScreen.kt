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
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.security.UserRole
import com.example.ui.components.CircleBackButton
import com.example.ui.theme.BricolageFont
import com.example.ui.theme.HankenFont
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.useTheme

private data class SampleReseller(
  val name: String,
  val city: String,
  val units: Int,
  val profit: String,
  val due: String,
)

private val SAMPLE_RESELLERS =
  listOf(
    SampleReseller("Farrukh Abbas", "Multan", 84, "Rs 287k", "Rs 0"),
    SampleReseller("Aisar Trader", "Lahore", 52, "Rs 164k", "Rs 106,000"),
    SampleReseller("Electron Elite.pk", "Rawalpindi", 41, "Rs 128k", "Rs 9,500"),
    SampleReseller("Nadeem Faroqabad", "Farooqabad", 29, "Rs 92k", "Rs 36,900"),
    SampleReseller("Smart Computer Hall Road", "Lahore", 22, "Rs 68k", "Rs 9,000"),
    SampleReseller("Perfect IT Shop SKP", "Sheikhupura", 18, "Rs 54k", "Rs 12,000"),
  )

@Composable
fun ResellersScreen(
  role: UserRole,
  onOpenWorkbook: (String) -> Unit,
) {
  val c = useTheme().tokens
  var query by remember { mutableStateOf("") }
  val filtered =
    remember(query) {
      val q = query.trim().lowercase()
      SAMPLE_RESELLERS.filter { q.isEmpty() || it.name.lowercase().contains(q) || it.city.lowercase().contains(q) }
    }

  Box(
    modifier = Modifier.fillMaxSize().background(c.bg).statusBarsPadding(),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxSize()) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
      ) {
        Text(
          text = "Resellers",
          color = c.text,
          fontFamily = BricolageFont,
          fontWeight = FontWeight.Bold,
          fontSize = 26.sp,
        )
        Text(
          text = "${SAMPLE_RESELLERS.size} active",
          color = c.muted,
          fontFamily = HankenFont,
          fontSize = 13.sp,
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
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.Search,
          contentDescription = null,
          tint = c.muted,
          modifier = Modifier.size(18.dp),
        )
        Box(modifier = Modifier.weight(1f)) {
          if (query.isEmpty()) {
            Text(
              text = "Search reseller or city",
              color = c.muted,
              fontFamily = HankenFont,
              fontSize = 15.sp,
            )
          }
          BasicTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            textStyle = TextStyle(color = c.text, fontFamily = HankenFont, fontSize = 15.sp),
            cursorBrush = SolidColor(c.accent),
            modifier = Modifier.fillMaxWidth(),
          )
        }
      }

      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding =
          PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        items(filtered, key = { it.name }) { reseller ->
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(c.surface)
                .border(1.dp, c.line, RoundedCornerShape(16.dp))
                .clickable(role = Role.Button) { onOpenWorkbook(reseller.name) }
                .padding(horizontal = 14.dp, vertical = 12.dp),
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
              Text(
                text = reseller.name.first().toString(),
                color = c.accent,
                fontFamily = BricolageFont,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = reseller.name,
                color = c.text,
                fontFamily = HankenFont,
                fontWeight = FontWeight.Bold,
                fontSize = 14.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = "${reseller.city} · ${reseller.units} units",
                color = c.muted,
                fontFamily = HankenFont,
                fontSize = 12.5.sp,
              )
            }
            Column(horizontalAlignment = Alignment.End) {
              if (role.canViewProfitAndCost) {
                Text(
                  text = reseller.profit,
                  color = c.profit,
                  fontFamily = BricolageFont,
                  fontWeight = FontWeight.Bold,
                  fontSize = 15.sp,
                )
              }
              if (reseller.due != "Rs 0") {
                Text(
                  text = "Due ${reseller.due}",
                  color = c.due,
                  fontFamily = HankenFont,
                  fontSize = 11.5.sp,
                )
              } else {
                Text(
                  text = "Settled",
                  color = c.muted,
                  fontFamily = HankenFont,
                  fontSize = 11.5.sp,
                )
              }
            }
          }
        }
        item { Spacer(modifier = Modifier.navigationBarsPadding()) }
      }
    }
  }
}

private data class WorkbookRow(
  val ym: String,
  val day: String,
  val mon: String,
  val model: String,
  val cust: String,
  val theirPrice: String,
  val sale: String,
  val profit: String,
)

private val WORKBOOK_ROWS =
  listOf(
    WorkbookRow("2026-11", "30", "Nov", "HP G8 Asad lot 32GB", "Waqas", "12,000", "10,800", "+4,300"),
    WorkbookRow("2026-11", "30", "Nov", "HP G8 Asad lot 32GB", "Hassan", "11,520", "10,500", "+3,500"),
    WorkbookRow("2026-11", "23", "Nov", "HP 14 G5 Ali lot 16GB", "Ibrar", "13,440", "12,000", "+3,000"),
    WorkbookRow("2026-11", "17", "Nov", "Dell 3100t new lot 32GB", "M Shafiq", "14,880", "12,800", "+5,300"),
    WorkbookRow("2026-10", "16", "Oct", "HP G8n 32GB", "Dilawar", "12,960", "10,500", "+3,500"),
    WorkbookRow("2026-10", "11", "Oct", "HP G8n 32GB", "M Usman", "12,480", "10,500", "+3,500"),
  )

@Composable
fun WorkbookScreen(
  resellerName: String,
  role: UserRole,
  onBack: () -> Unit,
  onOpenInvoice: (String) -> Unit,
  onAddSale: () -> Unit,
) {
  val c = useTheme().tokens
  val reseller = SAMPLE_RESELLERS.firstOrNull { it.name == resellerName } ?: SAMPLE_RESELLERS.first()
  var selectedMonth by remember { mutableStateOf("all") }
  var banner by remember { mutableStateOf<String?>(null) }

  val rows =
    remember(selectedMonth) {
      WORKBOOK_ROWS.filter { selectedMonth == "all" || it.ym == selectedMonth }
    }

  Box(
    modifier = Modifier.fillMaxSize().background(c.bg).statusBarsPadding(),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxSize()) {
      // Top bar
      Row(
        modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 16.dp, top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        CircleBackButton(onClick = onBack, outlined = false)
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = reseller.name,
            color = c.text,
            fontFamily = BricolageFont,
            fontWeight = FontWeight.Bold,
            fontSize = 22.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "Reseller · ${reseller.city}",
            color = c.muted,
            fontFamily = HankenFont,
            fontSize = 12.5.sp,
          )
        }
        Box(
          modifier =
            Modifier.size(44.dp)
              .clip(RoundedCornerShape(12.dp))
              .border(1.dp, c.line, RoundedCornerShape(12.dp))
              .semantics { contentDescription = "Statement PDF" }
              .clickable(role = Role.Button) {
                banner = "Statement PDF export connects in Phase 7."
              },
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.Description,
            contentDescription = "Statement PDF",
            tint = c.text,
            modifier = Modifier.size(18.dp),
          )
        }
      }

      // KPI cards (profit hidden for staff)
      Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (role.canViewProfitAndCost) {
          WorkbookKpiCard("Profit", reseller.profit, c.profit, Modifier.weight(1f))
        }
        WorkbookKpiCard("Units", reseller.units.toString(), c.text, Modifier.weight(1f))
        WorkbookKpiCard("Due", reseller.due, if (reseller.due == "Rs 0") c.text else c.due, Modifier.weight(1f))
      }

      // Month chips
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        listOf(
          Triple("all", "All", "86 sales"),
          Triple("2026-11", "Nov", "Rs 22,800"),
          Triple("2026-10", "Oct", "Rs 7,500"),
          Triple("2026-09", "Sep", "Rs 39,300"),
        ).forEach { (key, label, sub) ->
          val on = selectedMonth == key
          Column(
            modifier =
              Modifier.widthIn(min = 78.dp)
                .height(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(if (on) c.accentSoft else Color.Transparent)
                .border(1.dp, if (on) c.accentLine else c.line, RoundedCornerShape(14.dp))
                .clickable(role = Role.RadioButton) { selectedMonth = key }
                .padding(horizontal = 10.dp),
            verticalArrangement = Arrangement.Center,
          ) {
            Text(
              text = label,
              color = if (on) c.accent else c.soft,
              fontFamily = HankenFont,
              fontWeight = FontWeight.Bold,
              fontSize = 12.5.sp,
            )
            if (role.canViewProfitAndCost) {
              Text(
                text = sub,
                color = if (on) c.accent.copy(alpha = 0.85f) else c.muted,
                fontFamily = HankenFont,
                fontSize = 11.sp,
              )
            }
          }
        }
      }

      if (banner != null) {
        Text(
          text = banner.orEmpty(),
          color = c.accent,
          fontFamily = HankenFont,
          fontSize = 12.5.sp,
          modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
        )
      }

      LazyColumn(
        modifier = Modifier.weight(1f),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        items(rows) { row ->
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(c.surface)
                .border(1.dp, c.line, RoundedCornerShape(16.dp))
                .clickable(role = Role.Button) { onOpenInvoice("OLD-0205") }
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Column(
              modifier = Modifier.widthIn(min = 40.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Text(
                text = row.day,
                color = c.text,
                fontFamily = BricolageFont,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
              )
              Text(
                text = row.mon,
                color = c.muted,
                fontFamily = HankenFont,
                fontSize = 10.5.sp,
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = row.model,
                color = c.text,
                fontFamily = HankenFont,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = "${row.cust} · their price ${row.theirPrice}",
                color = c.muted,
                fontFamily = HankenFont,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Column(horizontalAlignment = Alignment.End) {
              Text(
                text = row.sale,
                color = c.text,
                fontFamily = JetBrainsMonoFont,
                fontSize = 13.sp,
              )
              if (role.canViewProfitAndCost) {
                Text(
                  text = row.profit,
                  color = c.profit,
                  fontFamily = HankenFont,
                  fontWeight = FontWeight.SemiBold,
                  fontSize = 12.sp,
                )
              }
            }
          }
        }
      }

      // Sticky bottom action bar
      HorizontalDivider(color = c.line, thickness = 1.dp)
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .background(c.bg)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Box(
          modifier =
            Modifier.weight(1f)
              .height(52.dp)
              .clip(RoundedCornerShape(16.dp))
              .background(c.accent)
              .clickable(role = Role.Button, onClick = onAddSale),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = "Add sale",
            color = c.onAccent,
            fontFamily = HankenFont,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
          )
        }
        Box(
          modifier =
            Modifier.weight(1f)
              .height(52.dp)
              .clip(RoundedCornerShape(16.dp))
              .background(c.surface)
              .border(1.dp, c.line, RoundedCornerShape(16.dp))
              .clickable(role = Role.Button) {
                banner = "Bulk order entry connects in Phase 7."
              },
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = "Bulk order",
            color = c.text,
            fontFamily = HankenFont,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
          )
        }
      }
    }
  }
}

@Composable
private fun WorkbookKpiCard(
  label: String,
  value: String,
  valueColor: Color,
  modifier: Modifier = Modifier,
) {
  val c = useTheme().tokens
  Column(
    modifier =
      modifier
        .clip(RoundedCornerShape(16.dp))
        .background(c.surface)
        .border(1.dp, c.line, RoundedCornerShape(16.dp))
        .padding(12.dp),
  ) {
    Text(text = label, color = c.muted, fontFamily = HankenFont, fontSize = 11.5.sp)
    Spacer(modifier = Modifier.height(3.dp))
    Text(
      text = value,
      color = valueColor,
      fontFamily = BricolageFont,
      fontWeight = FontWeight.ExtraBold,
      fontSize = 17.sp,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}
