package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.db.UserEntity
import com.example.ui.components.CircleBackButton
import com.example.ui.theme.BricolageFont
import com.example.ui.theme.HankenFont
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.useTheme

@Composable
fun PaymentsDueScreen(
  viewModel: PaymentsDueViewModel,
  activeUser: UserEntity?,
  onBack: () -> Unit,
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  PaymentsDueScreenContent(
    state = state,
    onBack = onBack,
    onToggleSelectionMode = { viewModel.toggleSelectionMode() },
    onToggleSelectRow = { key -> viewModel.toggleSelectRow(key) },
    onSelectAll = { viewModel.selectAll() },
    onClearSelection = { viewModel.clearSelection() },
    onMarkRowReceived = { row -> viewModel.markRowReceived(row, activeUser) },
    onMarkSelectedAsPaid = { viewModel.markSelectedAsPaid(activeUser) },
  )
}

@Composable
fun PaymentsDueScreenContent(
  state: PaymentsDueUiState,
  onBack: () -> Unit,
  onToggleSelectionMode: () -> Unit,
  onToggleSelectRow: (String) -> Unit,
  onSelectAll: () -> Unit,
  onClearSelection: () -> Unit,
  onMarkRowReceived: (DueRowUi) -> Unit,
  onMarkSelectedAsPaid: () -> Unit,
) {
  val c = useTheme().tokens

  Box(
    modifier = Modifier.fillMaxSize().background(c.bg).statusBarsPadding(),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxSize()) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 16.dp, top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        CircleBackButton(onClick = onBack, outlined = false)
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Payments due",
            color = c.text,
            fontFamily = BricolageFont,
            fontWeight = FontWeight.Bold,
            fontSize = 26.sp,
          )
          Text(
            text = "Delivered, money not received yet",
            color = c.muted,
            fontFamily = HankenFont,
            fontSize = 13.5.sp,
          )
        }
        if (state.rows.isNotEmpty()) {
          Box(
            modifier =
              Modifier.height(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (state.isSelectionMode) c.accentSoft else c.surface)
                .border(
                  1.dp,
                  if (state.isSelectionMode) c.accentLine else c.line,
                  RoundedCornerShape(12.dp),
                )
                .testTag("payments_due_select_toggle")
                .clickable(role = Role.Button, onClick = onToggleSelectionMode)
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = if (state.isSelectionMode) "Done" else "Select",
              color = if (state.isSelectionMode) c.accent else c.soft,
              fontFamily = HankenFont,
              fontWeight = FontWeight.SemiBold,
              fontSize = 13.sp,
            )
          }
        }
      }

      // Total due card
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 14.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(c.surface)
            .border(1.dp, c.dueLine, RoundedCornerShape(20.dp))
            .padding(horizontal = 18.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text(
            text = "Still to collect",
            color = c.muted,
            fontFamily = HankenFont,
            fontSize = 12.5.sp,
          )
          Text(
            text = state.totalDueText,
            color = c.due,
            fontFamily = BricolageFont,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 30.sp,
            modifier = Modifier.testTag("payments_due_total"),
          )
        }
        Column(horizontalAlignment = Alignment.End) {
          Text(
            text = state.rows.size.toString(),
            color = c.text,
            fontFamily = BricolageFont,
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp,
            modifier = Modifier.testTag("payments_due_count"),
          )
          Text(
            text = "unpaid",
            color = c.muted,
            fontFamily = HankenFont,
            fontSize = 13.sp,
          )
        }
      }

      // Multi-select batch action bar
      AnimatedVisibility(visible = state.isSelectionMode && state.rows.isNotEmpty()) {
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .padding(start = 16.dp, end = 16.dp, top = 10.dp)
              .clip(RoundedCornerShape(16.dp))
              .background(c.surface)
              .border(1.dp, c.accentLine, RoundedCornerShape(16.dp))
              .padding(horizontal = 12.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Column(modifier = Modifier.weight(1f)) {
            val selectedCount = state.selectedKeys.size
            Text(
              text =
                if (selectedCount == 0) "Tap rows to select"
                else "$selectedCount selected · ${state.selectedTotalText}",
              color = c.text,
              fontFamily = HankenFont,
              fontWeight = FontWeight.Bold,
              fontSize = 13.5.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            val allSelected = selectedCount == state.rows.size && state.rows.isNotEmpty()
            Text(
              text = if (allSelected) "Clear selection" else "Select all (${state.rows.size})",
              color = c.accent,
              fontFamily = HankenFont,
              fontWeight = FontWeight.SemiBold,
              fontSize = 12.5.sp,
              modifier =
                Modifier.testTag("payments_due_select_all_button")
                  .clickable(role = Role.Button) {
                    if (allSelected) onClearSelection() else onSelectAll()
                  },
            )
          }

          val canMarkBatch = state.selectedKeys.isNotEmpty() && !state.isSubmitting
          Box(
            modifier =
              Modifier.height(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (canMarkBatch) c.profitSoft else c.surface2)
                .border(
                  1.dp,
                  if (canMarkBatch) c.profitLine else c.line,
                  RoundedCornerShape(12.dp),
                )
                .testTag("mark_selected_paid_button")
                .clickable(enabled = canMarkBatch, role = Role.Button, onClick = onMarkSelectedAsPaid)
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = if (state.isSubmitting) "Saving…" else "Mark as paid",
              color = if (canMarkBatch) c.profit else c.muted,
              fontFamily = HankenFont,
              fontWeight = FontWeight.Bold,
              fontSize = 13.5.sp,
            )
          }
        }
      }

      Text(
        text = state.statusMessage,
        color = if (state.statusMessage.startsWith("✓")) c.profit else c.muted,
        fontFamily = HankenFont,
        fontSize = 12.5.sp,
        modifier =
          Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 4.dp)
            .testTag("payments_due_status_message"),
      )

      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding =
          PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (state.isLoaded && state.rows.isEmpty()) {
          item {
            Text(
              text = "All settled.",
              color = c.profit,
              fontFamily = HankenFont,
              fontWeight = FontWeight.SemiBold,
              fontSize = 15.sp,
              textAlign = TextAlign.Center,
              modifier = Modifier.fillMaxWidth().padding(vertical = 30.dp),
            )
          }
        } else {
          items(state.rows, key = { it.key }) { row ->
            val isSelected = row.key in state.selectedKeys
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(16.dp))
                  .background(if (isSelected) c.accentSoft else c.surface)
                  .border(
                    1.dp,
                    if (isSelected) c.accentLine else c.line,
                    RoundedCornerShape(16.dp),
                  )
                  .testTag("due_row_${row.key}")
                  .clickable(role = Role.Checkbox) { onToggleSelectRow(row.key) }
                  .padding(start = 14.dp, end = 12.dp, top = 11.dp, bottom = 11.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              if (state.isSelectionMode) {
                Box(
                  modifier =
                    Modifier.size(22.dp)
                      .clip(CircleShape)
                      .background(if (isSelected) c.accent else Color.Transparent)
                      .border(1.5.dp, if (isSelected) c.accent else c.line, CircleShape),
                  contentAlignment = Alignment.Center,
                ) {
                  if (isSelected) {
                    Icon(
                      imageVector = Icons.Rounded.Check,
                      contentDescription = "Selected",
                      tint = c.onAccent,
                      modifier = Modifier.size(14.dp),
                    )
                  }
                }
              }

              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = row.who,
                  color = c.text,
                  fontFamily = HankenFont,
                  fontWeight = FontWeight.Bold,
                  fontSize = 14.5.sp,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                  text = row.what,
                  color = c.muted,
                  fontFamily = HankenFont,
                  fontSize = 12.5.sp,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }

              Text(
                text = row.amountText,
                color = c.text,
                fontFamily = JetBrainsMonoFont,
                fontSize = 13.5.sp,
              )

              Box(
                modifier =
                  Modifier.height(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.profitSoft)
                    .border(1.dp, c.profitLine, RoundedCornerShape(12.dp))
                    .testTag("due_received_${row.key}")
                    .clickable(enabled = !state.isSubmitting, role = Role.Button) {
                      onMarkRowReceived(row)
                    }
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = "Received",
                  color = c.profit,
                  fontFamily = HankenFont,
                  fontWeight = FontWeight.Bold,
                  fontSize = 13.sp,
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
