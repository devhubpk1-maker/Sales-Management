package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.db.UserEntity
import com.example.data.security.UserRole
import com.example.ui.components.CircleBackButton
import com.example.ui.theme.BricolageFont
import com.example.ui.theme.HankenFont
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.useTheme

@Composable
fun InvoiceScreen(
  viewModel: InvoiceViewModel,
  role: UserRole,
  activeUser: UserEntity?,
  onBack: () -> Unit,
  onEdit: (String) -> Unit,
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val c = useTheme().tokens
  val renderData = state.toRenderData(role)

  InvoiceScreenContent(
    isLoaded = state.isLoaded,
    data = renderData,
    role = role,
    businessCopy = state.businessCopy,
    isMarkingPaid = state.isMarkingPaid,
    actionFeedback = state.feedbackMessage,
    onBack = onBack,
    onEdit = {
      renderData?.let { onEdit(it.saleId) }
    },
    onSelectBusinessCopy = { enabled ->
      viewModel.setBusinessCopy(enabled, role)
    },
    onMarkPaymentReceived = {
      viewModel.markPaymentReceived(activeUser)
    },
    onSharePdf = {
      renderData?.let { data ->
        InvoicePdfHelper.sharePdf(
          context = context,
          data = data,
          accentColorInt = c.accent.toArgb(),
          onAccentColorInt = c.onAccent.toArgb(),
        ).onFailure { err ->
          viewModel.setFeedback(err.message ?: "Could not share PDF.")
        }
      }
    },
    onPrint = {
      renderData?.let { data ->
        InvoicePdfHelper.printPdf(
          context = context,
          data = data,
          accentColorInt = c.accent.toArgb(),
          onAccentColorInt = c.onAccent.toArgb(),
        ).onFailure { err ->
          viewModel.setFeedback(err.message ?: "Could not open print preview.")
        }
      }
    },
  )
}

@Composable
fun InvoiceScreenContent(
  isLoaded: Boolean,
  data: InvoiceRenderData?,
  role: UserRole,
  businessCopy: Boolean,
  isMarkingPaid: Boolean,
  actionFeedback: String?,
  onBack: () -> Unit,
  onEdit: () -> Unit,
  onSelectBusinessCopy: (Boolean) -> Unit,
  onMarkPaymentReceived: () -> Unit,
  onSharePdf: () -> Unit,
  onPrint: () -> Unit,
) {
  val c = useTheme().tokens
  val showBusinessCopy = role.canViewProfitAndCost && businessCopy

  Box(
    modifier = Modifier.fillMaxSize().background(c.bg).statusBarsPadding().navigationBarsPadding(),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxSize()) {
      // Top header
      Row(
        modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 16.dp, top = 8.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        CircleBackButton(onClick = onBack, outlined = false)
        Text(
          text = "Invoice",
          color = c.text,
          fontFamily = BricolageFont,
          fontWeight = FontWeight.Bold,
          fontSize = 20.sp,
          modifier = Modifier.weight(1f),
        )
        if (data != null) {
          Box(
            modifier =
              Modifier.size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, c.line, RoundedCornerShape(12.dp))
                .testTag("invoice_edit_button")
                .semantics { contentDescription = "Edit sale" }
                .clickable(role = Role.Button, onClick = onEdit),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Rounded.Edit,
              contentDescription = "Edit sale",
              tint = c.text,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }

      if (!isLoaded) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Text(
            text = "Loading invoice…",
            color = c.muted,
            fontFamily = HankenFont,
            fontSize = 14.sp,
          )
        }
        return@Column
      }

      if (data == null) {
        Box(
          modifier = Modifier.fillMaxSize().padding(24.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = "Invoice not found in local database.",
            color = c.muted,
            fontFamily = HankenFont,
            fontSize = 15.sp,
            textAlign = TextAlign.Center,
          )
        }
        return@Column
      }

      // Customer / Business copy segmented toggle (owner & partner only)
      if (role.canViewProfitAndCost) {
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 6.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(c.surface)
              .border(1.dp, c.line, RoundedCornerShape(14.dp))
              .padding(4.dp),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          listOf(false to "Customer copy", true to "Business copy").forEach { (isBiz, label) ->
            val on = businessCopy == isBiz
            Box(
              modifier =
                Modifier.weight(1f)
                  .height(40.dp)
                  .clip(RoundedCornerShape(11.dp))
                  .background(if (on) c.accent else Color.Transparent)
                  .testTag(if (isBiz) "invoice_business_copy" else "invoice_customer_copy")
                  .clickable(role = Role.RadioButton) { onSelectBusinessCopy(isBiz) },
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = label,
                color = if (on) c.onAccent else c.soft,
                fontFamily = HankenFont,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
              )
            }
          }
        }
      }

      Column(
        modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
      ) {
        Spacer(modifier = Modifier.height(6.dp))
        // Receipt paper card
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(20.dp))
              .background(c.paper)
              .border(1.dp, c.paperLine, RoundedCornerShape(20.dp)),
        ) {
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .background(c.accent)
                .padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
          ) {
            Column {
              Text(
                text = "DEAL HEAVEN",
                color = c.onAccent,
                fontFamily = BricolageFont,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 19.sp,
              )
              Text(
                text = "Sheikhupura, Punjab",
                color = c.onAccent.copy(alpha = 0.85f),
                fontFamily = HankenFont,
                fontSize = 12.sp,
              )
            }
            Column(horizontalAlignment = Alignment.End) {
              Text(
                text = data.invoiceNo,
                color = c.onAccent,
                fontFamily = JetBrainsMonoFont,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp,
              )
              Text(
                text = data.dateDisplay,
                color = c.onAccent.copy(alpha = 0.85f),
                fontFamily = HankenFont,
                fontSize = 12.sp,
              )
            }
          }

          Column(
            modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
          ) {
            InvoiceLine("Customer", data.customerDisplay, c.paperMuted, c.paperText, boldValue = true)
            data.phone?.let {
              InvoiceLine(
                "Phone",
                it,
                c.paperMuted,
                c.paperText,
                valueFont = JetBrainsMonoFont,
                valueSizeSp = 13,
              )
            }
            InvoiceLine("Model", data.modelDisplay, c.paperMuted, c.paperText, boldValue = true)
            data.reseller?.let {
              InvoiceLine("Reseller", it, c.paperMuted, c.paperText)
            }
            val trackingText =
              listOfNotNull(data.courier, data.trackingId).joinToString(" · ")
            if (trackingText.isNotEmpty()) {
              InvoiceLine(
                "Tracking",
                trackingText,
                c.paperMuted,
                c.paperText,
                valueFont = JetBrainsMonoFont,
                valueSizeSp = 13,
              )
            }
            InvoiceLine(
              "Payment",
              data.paymentText,
              c.paperMuted,
              if (data.isPaid) Color(0xFF0B7A55) else Color(0xFFB42318),
              boldValue = true,
            )

            AnimatedVisibility(visible = showBusinessCopy && data.showBusinessCopy) {
              Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                DashedPaperDivider(color = Color(0xFFC9B27A))
                Spacer(modifier = Modifier.height(2.dp))
                data.costText?.let {
                  InvoiceLine(
                    "Cost",
                    it,
                    Color(0xFF6B5212),
                    Color(0xFF6B5212),
                    valueFont = JetBrainsMonoFont,
                  )
                }
                data.resellerPriceText?.let {
                  InvoiceLine(
                    "Their price to customer",
                    it,
                    Color(0xFF6B5212),
                    Color(0xFF6B5212),
                    valueFont = JetBrainsMonoFont,
                  )
                }
                data.ourProfitText?.let { profitStr ->
                  val profitColor = if (data.isNegativeProfit) Color(0xFFB42318) else Color(0xFF0B7A55)
                  InvoiceLine(
                    "Our profit",
                    profitStr,
                    profitColor,
                    profitColor,
                    boldValue = true,
                    valueFont = JetBrainsMonoFont,
                  )
                }
                data.resellerProfitText?.let {
                  InvoiceLine(
                    "Reseller profit",
                    it,
                    Color(0xFF6B5212),
                    Color(0xFF6B5212),
                    valueFont = JetBrainsMonoFont,
                  )
                }
              }
            }

            HorizontalDivider(color = c.paperText, thickness = 2.dp)
            Row(
              modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.Bottom,
            ) {
              Text(
                text = "Total",
                color = c.paperText,
                fontFamily = HankenFont,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
              )
              Text(
                text = data.totalAmountText,
                color = c.paperText,
                fontFamily = BricolageFont,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 24.sp,
              )
            }
          }
        }

        data.notes?.let { note ->
          Text(
            text = "Notes: $note",
            color = c.soft,
            fontFamily = HankenFont,
            fontSize = 12.5.sp,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
          )
        }

        Text(
          text =
            if (showBusinessCopy) {
              "Business copy shows cost and profit — only the owner and partner can open it."
            } else {
              "Customer copy: safe to send on WhatsApp — no cost or profit on it."
            },
          color = c.muted,
          fontFamily = HankenFont,
          fontSize = 12.5.sp,
          modifier = Modifier.padding(horizontal = 4.dp, vertical = 10.dp),
        )

        if (actionFeedback != null) {
          Text(
            text = actionFeedback,
            color = c.profit,
            fontFamily = HankenFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            modifier = Modifier.padding(horizontal = 4.dp),
          )
        }
      }

      // Bottom buttons
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .height(52.dp)
              .clip(RoundedCornerShape(16.dp))
              .background(c.profitSoft)
              .border(1.dp, c.profitLine, RoundedCornerShape(16.dp))
              .testTag("invoice_mark_paid_button")
              .clickable(enabled = !data.isPaid && !isMarkingPaid, role = Role.Button) {
                onMarkPaymentReceived()
              },
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text =
              when {
                data.isPaid -> "Payment received ✓"
                isMarkingPaid -> "Saving…"
                else -> "Mark payment received"
              },
            color = c.profit,
            fontFamily = HankenFont,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier =
              Modifier.weight(1f)
                .height(52.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(c.accent)
                .testTag("invoice_share_pdf_button")
                .clickable(role = Role.Button, onClick = onSharePdf),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Rounded.IosShare,
              contentDescription = null,
              tint = c.onAccent,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.size(8.dp))
            Text(
              text = "Share PDF",
              color = c.onAccent,
              fontFamily = HankenFont,
              fontWeight = FontWeight.Bold,
              fontSize = 15.sp,
            )
          }

          Row(
            modifier =
              Modifier.weight(1f)
                .height(52.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(c.surface)
                .border(1.dp, c.line, RoundedCornerShape(16.dp))
                .testTag("invoice_print_button")
                .clickable(role = Role.Button, onClick = onPrint),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Rounded.Print,
              contentDescription = null,
              tint = c.text,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.size(8.dp))
            Text(
              text = "Print",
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
}

@Composable
private fun InvoiceLine(
  label: String,
  value: String,
  labelColor: Color,
  valueColor: Color,
  boldValue: Boolean = false,
  valueFont: FontFamily = HankenFont,
  valueSizeSp: Int = 14,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      color = labelColor,
      fontFamily = HankenFont,
      fontWeight = if (boldValue && labelColor == valueColor) FontWeight.Bold else FontWeight.Normal,
      fontSize = 14.sp,
    )
    Text(
      text = value,
      color = valueColor,
      fontFamily = valueFont,
      fontWeight = if (boldValue) FontWeight.Bold else FontWeight.Normal,
      fontSize = valueSizeSp.sp,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
      textAlign = TextAlign.End,
      modifier = Modifier.padding(start = 12.dp),
    )
  }
}

@Composable
private fun DashedPaperDivider(color: Color) {
  Canvas(modifier = Modifier.fillMaxWidth().height(1.dp)) {
    drawLine(
      color = color,
      start = Offset(0f, 0f),
      end = Offset(size.width, 0f),
      strokeWidth = 1.dp.toPx(),
      pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
    )
  }
}
