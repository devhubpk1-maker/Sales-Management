package com.example.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.DealHeavenRepository
import com.example.data.db.SaleEntity
import com.example.data.db.UserEntity
import com.example.data.formatDisplayDate
import com.example.data.formatRs
import com.example.data.security.UserRole
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class InvoiceUiState(
  val isLoaded: Boolean = false,
  val sale: SaleEntity? = null,
  val businessCopy: Boolean = false,
  val isMarkingPaid: Boolean = false,
  val feedbackMessage: String? = null,
) {
  fun toRenderData(role: UserRole): InvoiceRenderData? {
    val s = sale ?: return null
    val showBiz = role.canViewProfitAndCost && businessCopy
    val st = s.status?.trim()?.lowercase().orEmpty()
    val ps = s.paymentStatus?.trim()?.lowercase().orEmpty()
    val isPaid = ps == "received"
    val paymentText =
      when {
        st == "returned" -> "Returned"
        st == "replacement" -> "Replacement"
        st == "dead" -> "Dead"
        st == "gift" -> "Gift"
        isPaid -> {
          val method = s.paymentMethod?.takeIf { it.isNotBlank() }
          if (method != null) "Paid — $method" else "Paid — received"
        }
        ps == "cod_pending" -> "COD — not received"
        else -> s.paymentStatus?.takeIf { it.isNotBlank() } ?: "Payment pending"
      }

    val customerDisplay =
      listOfNotNull(
        s.customerName?.takeIf { it.isNotBlank() } ?: "Walk-in",
        s.city?.takeIf { it.isNotBlank() },
      ).joinToString(" · ")

    val qtySuffix = if (s.qty > 1) "×${s.qty}" else null
    val modelDisplay =
      listOfNotNull(
        s.modelName?.takeIf { it.isNotBlank() } ?: "Chromebook",
        s.storage?.takeIf { it.isNotBlank() },
        qtySuffix,
      ).joinToString(" · ")

    return InvoiceRenderData(
      saleId = s.id,
      invoiceNo = s.invoiceNo?.takeIf { it.isNotBlank() } ?: s.id,
      dateDisplay = formatDisplayDate(s.date, includeYear = true),
      customerDisplay = customerDisplay,
      phone = s.phone?.takeIf { it.isNotBlank() },
      modelDisplay = modelDisplay,
      reseller = s.reseller?.takeIf { it.isNotBlank() },
      courier = s.courier?.takeIf { it.isNotBlank() },
      trackingId = s.trackingId?.takeIf { it.isNotBlank() },
      paymentText = paymentText,
      isPaid = isPaid,
      totalAmountText = formatRs(s.salePrice),
      notes = s.notes?.takeIf { it.isNotBlank() },
      showBusinessCopy = showBiz,
      costText = if (showBiz) formatRs(s.buyPrice) else null,
      resellerPriceText =
        if (showBiz && s.resellerPrice != null && s.resellerPrice > 0.0) {
          formatRs(s.resellerPrice)
        } else {
          null
        },
      ourProfitText = if (showBiz) formatRs(s.profit) else null,
      isNegativeProfit = if (showBiz) s.profit < 0.0 else false,
      resellerProfitText =
        if (showBiz && s.resellerProfit != null) formatRs(s.resellerProfit) else null,
    )
  }
}

class InvoiceViewModel(
  private val saleKey: String,
  private val repository: DealHeavenRepository,
  scopeOverride: CoroutineScope? = null,
) : ViewModel() {
  private val vmScope: CoroutineScope = scopeOverride ?: viewModelScope
  private val businessCopyFlow = MutableStateFlow(false)
  private val markingPaidFlow = MutableStateFlow(false)
  private val feedbackFlow = MutableStateFlow<String?>(null)

  val uiState: StateFlow<InvoiceUiState> =
    combine(
      repository.observeSaleByIdOrInvoice(saleKey),
      businessCopyFlow,
      markingPaidFlow,
      feedbackFlow,
    ) { sale, businessCopy, markingPaid, feedback ->
      InvoiceUiState(
        isLoaded = true,
        sale = sale,
        businessCopy = businessCopy,
        isMarkingPaid = markingPaid,
        feedbackMessage = feedback,
      )
    }.stateIn(
      scope = vmScope,
      started = SharingStarted.WhileSubscribed(5_000L),
      initialValue = InvoiceUiState(),
    )

  fun setBusinessCopy(enabled: Boolean, role: UserRole) {
    businessCopyFlow.value = enabled && role.canViewProfitAndCost
  }

  fun setFeedback(message: String?) {
    feedbackFlow.value = message
  }

  fun markPaymentReceived(actor: UserEntity?) {
    val sale = uiState.value.sale ?: return
    if (markingPaidFlow.value || sale.paymentStatus.equals("received", ignoreCase = true)) return
    vmScope.launch {
      markingPaidFlow.value = true
      val updated = repository.markSalePaymentReceived(sale.id, actor?.id, actor?.name)
      markingPaidFlow.value = false
      feedbackFlow.value =
        if (updated != null) "✓ Marked payment received"
        else "Could not update sale."
    }
  }

  fun softDeleteSale(actor: UserEntity?, onDeleted: () -> Unit) {
    val role = UserRole.fromRaw(actor?.role)
    if (!role.canDelete) return
    val sale = uiState.value.sale ?: return
    vmScope.launch {
      repository.softDeleteSale(sale.id)
      repository.logAudit(
        action = "delete_sale",
        entity = "sales",
        entityId = sale.id,
        userId = actor?.id,
        userName = actor?.name,
      )
      onDeleted()
    }
  }

  companion object {
    fun factory(
      saleKey: String,
      repository: DealHeavenRepository,
    ): ViewModelProvider.Factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
          return InvoiceViewModel(saleKey, repository) as T
        }
      }
  }
}
