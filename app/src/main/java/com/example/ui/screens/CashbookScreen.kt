package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.formatPkr
import com.example.ui.theme.BricolageFont
import com.example.ui.theme.HankenFont
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.useTheme

private data class CashbookEntry(
  val id: Long,
  val kind: String, // "in" or "out"
  val amount: Long,
  val who: String,
  val category: String,
  val method: String,
  val note: String,
  val date: String,
)

private val INITIAL_CASHBOOK =
  listOf(
    CashbookEntry(7, "out", 18000, "Asad", "Salary", "Cash", "", "5 Dec"),
    CashbookEntry(6, "in", 21500, "Shahzad", "Customer payment", "Cash", "Lenovo 14w", "5 Dec"),
    CashbookEntry(5, "out", 2400, "TCS", "Courier", "Cash", "6 parcels", "4 Dec"),
    CashbookEntry(4, "in", 9500, "TCS", "COD from courier", "Bank", "Electron Elite.pk order", "4 Dec"),
    CashbookEntry(3, "out", 60000, "Asad lot", "Stock purchase", "Bank", "HP G8 ×10", "3 Dec"),
    CashbookEntry(2, "in", 106000, "Aisar Trader", "Reseller payment", "Bank", "HP 14 G5 ×10", "2 Dec"),
    CashbookEntry(1, "out", 15000, "", "Shop rent", "Cash", "", "1 Dec"),
  )

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CashbookScreen() {
  val c = useTheme().tokens
  val entries = remember { mutableStateListOf<CashbookEntry>().apply { addAll(INITIAL_CASHBOOK) } }
  var filter by remember { mutableStateOf("all") }
  var sheetOpen by remember { mutableStateOf(false) }
  var statusMessage by remember { mutableStateOf("") }

  var draftKind by remember { mutableStateOf("out") }
  var draftAmount by remember { mutableStateOf("") }
  var draftWho by remember { mutableStateOf("") }
  var draftNote by remember { mutableStateOf("") }
  var draftCat by remember { mutableStateOf("Stock purchase") }
  var draftMethod by remember { mutableStateOf("Cash") }

  val totalIn = entries.filter { it.kind == "in" }.sumOf { it.amount }
  val totalOut = entries.filter { it.kind == "out" }.sumOf { it.amount }
  val visible = entries.filter { filter == "all" || it.kind == filter }

  Box(
    modifier = Modifier.fillMaxSize().background(c.bg).statusBarsPadding(),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxSize()) {
      // Header
      Row(
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
      ) {
        Column {
          Text(
            text = "Payments",
            color = c.text,
            fontFamily = BricolageFont,
            fontWeight = FontWeight.Bold,
            fontSize = 26.sp,
          )
          Text(
            text = "Money in and out · December 2026",
            color = c.muted,
            fontFamily = HankenFont,
            fontSize = 13.5.sp,
          )
        }
        Row(
          modifier =
            Modifier.height(44.dp)
              .clip(RoundedCornerShape(22.dp))
              .background(c.accent)
              .testTag("cashbook_add_button")
              .clickable(role = Role.Button) {
                statusMessage = ""
                sheetOpen = true
              }
              .padding(horizontal = 16.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = null,
            tint = c.onAccent,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = "Add",
            color = c.onAccent,
            fontFamily = HankenFont,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
          )
        }
      }

      // 3-column summary
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 16.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(c.surface)
            .border(1.dp, c.line, RoundedCornerShape(20.dp)),
      ) {
        SummaryStatCell(
          label = "Money in",
          value = formatPkr(totalIn),
          valueColor = c.profit,
          modifier = Modifier.weight(1f),
        )
        Box(modifier = Modifier.size(width = 1.dp, height = 66.dp).background(c.line))
        SummaryStatCell(
          label = "Money out",
          value = formatPkr(totalOut),
          valueColor = c.due,
          modifier = Modifier.weight(1f),
        )
        Box(modifier = Modifier.size(width = 1.dp, height = 66.dp).background(c.line))
        SummaryStatCell(
          label = "Balance",
          value = formatPkr(totalIn - totalOut),
          valueColor = c.text,
          modifier = Modifier.weight(1f),
        )
      }

      // Segmented filter
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(c.surface)
            .border(1.dp, c.line, RoundedCornerShape(16.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        listOf("all" to "All", "in" to "Money in", "out" to "Money out").forEach { (key, label) ->
          val selected = filter == key
          Box(
            modifier =
              Modifier.weight(1f)
                .height(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (selected) c.accent else Color.Transparent)
                .clickable(role = Role.RadioButton) { filter = key },
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = label,
              color = if (selected) c.onAccent else c.soft,
              fontFamily = HankenFont,
              fontWeight = FontWeight.Bold,
              fontSize = 13.5.sp,
            )
          }
        }
      }

      if (statusMessage.isNotEmpty()) {
        Text(
          text = statusMessage,
          color = c.profit,
          fontFamily = HankenFont,
          fontSize = 12.5.sp,
          modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp),
        )
      } else {
        Spacer(modifier = Modifier.height(8.dp))
      }

      // Cashbook list
      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding =
          PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        items(visible, key = { it.id }) { item ->
          val isIn = item.kind == "in"
          val title = if (item.who.isNotEmpty()) "${item.who} · ${item.category}" else item.category
          val sub = listOf(item.method, item.note).filter { it.isNotEmpty() }.joinToString(" · ")
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(c.surface)
                .border(1.dp, c.line, RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Box(
              modifier =
                Modifier.size(38.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .background(if (isIn) c.profitSoft else c.dueSoft),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector =
                  if (isIn) Icons.AutoMirrored.Rounded.CallReceived
                  else Icons.AutoMirrored.Rounded.CallMade,
                contentDescription = if (isIn) "Money in" else "Money out",
                tint = if (isIn) c.profit else c.due,
                modifier = Modifier.size(17.dp),
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = title,
                color = c.text,
                fontFamily = HankenFont,
                fontWeight = FontWeight.Bold,
                fontSize = 14.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (sub.isNotEmpty()) {
                Text(
                  text = sub,
                  color = c.muted,
                  fontFamily = HankenFont,
                  fontSize = 12.5.sp,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
            Column(horizontalAlignment = Alignment.End) {
              val prefix = if (isIn) "+" else "−"
              Text(
                text = prefix + formatPkr(item.amount, includePrefix = false),
                color = if (isIn) c.profit else c.due,
                fontFamily = JetBrainsMonoFont,
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
              )
              Text(
                text = item.date,
                color = c.muted,
                fontFamily = HankenFont,
                fontSize = 11.5.sp,
              )
            }
          }
        }
        item { Spacer(modifier = Modifier.navigationBarsPadding()) }
      }
    }

    if (sheetOpen) {
      val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
      val amtVal = draftAmount.toLongOrNull() ?: 0L
      val categories =
        if (draftKind == "in") {
          listOf("Customer payment", "Reseller payment", "COD from courier", "Loan / investment", "Other")
        } else {
          listOf("Stock purchase", "Parts", "Courier", "Shop rent", "Salary", "Bills", "Other")
        }

      ModalBottomSheet(
        onDismissRequest = { sheetOpen = false },
        sheetState = sheetState,
        containerColor = c.surface,
        contentColor = c.text,
      ) {
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .verticalScroll(rememberScrollState())
              .padding(start = 18.dp, end = 18.dp, bottom = 26.dp),
          verticalArrangement = Arrangement.spacedBy(13.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "New payment",
              color = c.text,
              fontFamily = BricolageFont,
              fontWeight = FontWeight.Bold,
              fontSize = 20.sp,
            )
            Box(
              modifier =
                Modifier.size(44.dp)
                  .clip(CircleShape)
                  .border(1.dp, c.line, CircleShape)
                  .semantics { contentDescription = "Close" }
                  .clickable(role = Role.Button) { sheetOpen = false },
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

          // Money in / Money out toggle
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            val inOn = draftKind == "in"
            Row(
              modifier =
                Modifier.weight(1f)
                  .height(52.dp)
                  .clip(RoundedCornerShape(16.dp))
                  .background(if (inOn) c.profitSoft else Color.Transparent)
                  .border(
                    width = if (inOn) 1.5.dp else 1.dp,
                    color = if (inOn) c.profitLine else c.line,
                    shape = RoundedCornerShape(16.dp),
                  )
                  .clickable(role = Role.RadioButton) {
                    draftKind = "in"
                    draftCat = "Customer payment"
                  },
              horizontalArrangement = Arrangement.Center,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.CallReceived,
                contentDescription = null,
                tint = if (inOn) c.profit else c.muted,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.size(8.dp))
              Text(
                text = "Money in",
                color = if (inOn) c.profit else c.muted,
                fontFamily = HankenFont,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
              )
            }

            val outOn = draftKind == "out"
            Row(
              modifier =
                Modifier.weight(1f)
                  .height(52.dp)
                  .clip(RoundedCornerShape(16.dp))
                  .background(if (outOn) c.dueSoft else Color.Transparent)
                  .border(
                    width = if (outOn) 1.5.dp else 1.dp,
                    color = if (outOn) c.dueLine else c.line,
                    shape = RoundedCornerShape(16.dp),
                  )
                  .clickable(role = Role.RadioButton) {
                    draftKind = "out"
                    draftCat = "Stock purchase"
                  },
              horizontalArrangement = Arrangement.Center,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.CallMade,
                contentDescription = null,
                tint = if (outOn) c.due else c.muted,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.size(8.dp))
              Text(
                text = "Money out",
                color = if (outOn) c.due else c.muted,
                fontFamily = HankenFont,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
              )
            }
          }

          // Amount input
          Column {
            Text(
              text = "Amount (Rs)",
              color = c.muted,
              fontFamily = HankenFont,
              fontWeight = FontWeight.SemiBold,
              fontSize = 12.5.sp,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Box(
              modifier =
                Modifier.fillMaxWidth()
                  .height(60.dp)
                  .clip(RoundedCornerShape(16.dp))
                  .background(c.field)
                  .border(1.dp, c.accentLine, RoundedCornerShape(16.dp))
                  .padding(horizontal = 16.dp),
              contentAlignment = Alignment.CenterStart,
            ) {
              if (draftAmount.isEmpty()) {
                Text(
                  text = "0",
                  color = c.muted,
                  fontFamily = BricolageFont,
                  fontWeight = FontWeight.Bold,
                  fontSize = 28.sp,
                )
              }
              BasicTextField(
                value = draftAmount,
                onValueChange = { v -> draftAmount = v.filter { it.isDigit() } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                textStyle =
                  TextStyle(
                    color = c.text,
                    fontFamily = BricolageFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 28.sp,
                  ),
                cursorBrush = SolidColor(c.accent),
                modifier = Modifier.fillMaxWidth(),
              )
            }
          }

          // From / to + Note
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "From / to (optional)",
                color = c.muted,
                fontFamily = HankenFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.5.sp,
              )
              Spacer(modifier = Modifier.height(6.dp))
              SheetTextField(value = draftWho, onValueChange = { draftWho = it }, placeholder = "Name")
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Note (optional)",
                color = c.muted,
                fontFamily = HankenFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.5.sp,
              )
              Spacer(modifier = Modifier.height(6.dp))
              SheetTextField(value = draftNote, onValueChange = { draftNote = it }, placeholder = "Details")
            }
          }

          // Category chips
          Column {
            Text(
              text = "Category",
              color = c.muted,
              fontFamily = HankenFont,
              fontWeight = FontWeight.SemiBold,
              fontSize = 12.5.sp,
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              categories.forEach { cat ->
                val selected = draftCat == cat
                Box(
                  modifier =
                    Modifier.height(38.dp)
                      .clip(RoundedCornerShape(19.dp))
                      .background(if (selected) c.accentSoft else Color.Transparent)
                      .border(
                        1.dp,
                        if (selected) c.accentLine else c.line,
                        RoundedCornerShape(19.dp),
                      )
                      .clickable(role = Role.RadioButton) { draftCat = cat }
                      .padding(horizontal = 13.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = cat,
                    color = if (selected) c.text else c.soft,
                    fontFamily = HankenFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                  )
                }
              }
            }
          }

          // Paid by chips
          Column {
            Text(
              text = "Paid by",
              color = c.muted,
              fontFamily = HankenFont,
              fontWeight = FontWeight.SemiBold,
              fontSize = 12.5.sp,
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              listOf("Cash", "JazzCash", "Easypaisa", "Bank").forEach { m ->
                val selected = draftMethod == m
                Box(
                  modifier =
                    Modifier.height(38.dp)
                      .clip(RoundedCornerShape(19.dp))
                      .background(if (selected) c.accentSoft else Color.Transparent)
                      .border(
                        1.dp,
                        if (selected) c.accentLine else c.line,
                        RoundedCornerShape(19.dp),
                      )
                      .clickable(role = Role.RadioButton) { draftMethod = m }
                      .padding(horizontal = 13.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = m,
                    color = if (selected) c.text else c.soft,
                    fontFamily = HankenFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                  )
                }
              }
            }
          }

          // Save button
          Box(
            modifier =
              Modifier.fillMaxWidth()
                .height(54.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(c.accent)
                .clickable(enabled = amtVal > 0L, role = Role.Button) {
                  entries.add(
                    0,
                    CashbookEntry(
                      id = System.currentTimeMillis(),
                      kind = draftKind,
                      amount = amtVal,
                      who = draftWho.trim(),
                      category = draftCat,
                      method = draftMethod,
                      note = draftNote.trim(),
                      date = "Today",
                    ),
                  )
                  statusMessage =
                    "✓ Saved ${formatPkr(amtVal)} ${if (draftKind == "in") "in" else "out"}"
                  draftAmount = ""
                  draftWho = ""
                  draftNote = ""
                  sheetOpen = false
                },
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text =
                if (amtVal > 0L) {
                  "Save ${if (draftKind == "in") "money in" else "money out"} · ${formatPkr(amtVal)}"
                } else {
                  "Enter an amount"
                },
              color = c.onAccent,
              fontFamily = HankenFont,
              fontWeight = FontWeight.Bold,
              fontSize = 16.sp,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun SummaryStatCell(
  label: String,
  value: String,
  valueColor: Color,
  modifier: Modifier = Modifier,
) {
  val c = useTheme().tokens
  Column(modifier = modifier.padding(14.dp)) {
    Text(text = label, color = c.muted, fontFamily = HankenFont, fontSize = 12.sp)
    Spacer(modifier = Modifier.height(3.dp))
    Text(
      text = value,
      color = valueColor,
      fontFamily = BricolageFont,
      fontWeight = FontWeight.Bold,
      fontSize = 16.sp,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun SheetTextField(
  value: String,
  onValueChange: (String) -> Unit,
  placeholder: String,
) {
  val c = useTheme().tokens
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
      Text(text = placeholder, color = c.muted, fontFamily = HankenFont, fontSize = 15.sp)
    }
    BasicTextField(
      value = value,
      onValueChange = onValueChange,
      singleLine = true,
      textStyle = TextStyle(color = c.text, fontFamily = HankenFont, fontSize = 15.sp),
      cursorBrush = SolidColor(c.accent),
      modifier = Modifier.fillMaxWidth(),
    )
  }
}
