package com.example.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.DealHeavenRepository
import com.example.data.db.SaleEntity
import com.example.data.db.UserEntity
import com.example.data.db.WholesaleItemEntity
import com.example.data.db.WholesaleOrderEntity
import com.example.data.formatDisplayDate
import com.example.data.formatRs
import com.example.data.sync.SyncManager
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class DueEntityType {
  SALE,
  WHOLESALE_ORDER,
}

data class DueRowUi(
  val key: String,
  val entityType: DueEntityType,
  val entityId: String,
  val who: String,
  val what: String,
  val amount: Double,
  val amountText: String,
  val dateSortKey: String,
  val updatedSortKey: String,
)

data class PaymentsDueUiState(
  val isLoaded: Boolean = false,
  val rows: List<DueRowUi> = emptyList(),
  val totalDue: Double = 0.0,
  val totalDueText: String = "Rs 0",
  val selectedKeys: Set<String> = emptySet(),
  val selectedTotalText: String = "Rs 0",
  val isSelectionMode: Boolean = false,
  val isSubmitting: Boolean = false,
  val statusMessage: String = "Tap Received when the courier or reseller pays you.",
)

object PaymentsDueCalculator {
  fun buildDueRows(
    sales: List<SaleEntity>,
    orders: List<WholesaleOrderEntity>,
    items: List<WholesaleItemEntity>,
  ): List<DueRowUi> {
    val activeItems = items.filter { it.deleted == 0 }
    val itemsByOrder = activeItems.groupBy { it.orderId }

    val saleRows =
      sales
        .asSequence()
        .filter { sale ->
          sale.deleted == 0 &&
            sale.status?.trim()?.lowercase() == "delivered" &&
            sale.paymentStatus?.trim()?.lowercase() == "cod_pending"
        }
        .map { sale ->
          val who =
            sale.reseller?.takeIf { it.isNotBlank() }
              ?: sale.customerName?.takeIf { it.isNotBlank() }
              ?: "Walk-in COD"
          val courierTracking =
            listOfNotNull(
              sale.courier?.takeIf { it.isNotBlank() },
              sale.trackingId?.takeIf { it.isNotBlank() },
            ).joinToString(" ").ifBlank { null }
          val shortDate = formatDisplayDate(sale.date, includeYear = false).takeIf { it != "—" }
          val what =
            listOfNotNull(
              sale.modelName?.takeIf { it.isNotBlank() } ?: sale.invoiceNo,
              courierTracking,
              shortDate,
            ).joinToString(" · ")
          DueRowUi(
            key = "sale:${sale.id}",
            entityType = DueEntityType.SALE,
            entityId = sale.id,
            who = who,
            what = what.ifBlank { sale.invoiceNo ?: "COD sale" },
            amount = sale.salePrice,
            amountText = formatRs(sale.salePrice),
            dateSortKey = sale.date.orEmpty(),
            updatedSortKey = sale.updatedAt.orEmpty(),
          )
        }
        .toList()

    val orderRows =
      orders
        .asSequence()
        .filter { order ->
          order.deleted == 0 &&
            order.status?.trim()?.lowercase() == "delivered" &&
            order.paymentStatus?.trim()?.lowercase() == "cod_pending"
        }
        .map { order ->
          val orderItems = itemsByOrder[order.id].orEmpty()
          val totalAmt = orderItems.sumOf { it.salePrice * it.qty }
          val totalQty = orderItems.sumOf { it.qty }
          val firstModel = orderItems.firstOrNull { !it.modelName.isNullOrBlank() }?.modelName
          val itemSummary =
            when {
              firstModel != null && orderItems.size == 1 -> "$firstModel ×$totalQty"
              firstModel != null -> "$firstModel +${orderItems.size - 1} (${totalQty} pcs)"
              else -> order.orderNo?.takeIf { it.isNotBlank() } ?: "Bulk order"
            }
          val shortDate = formatDisplayDate(order.date, includeYear = false).takeIf { it != "—" }
          val who =
            order.customerName?.takeIf { it.isNotBlank() }
              ?: order.orderNo?.takeIf { it.isNotBlank() }
              ?: "Bulk order"
          val what = listOfNotNull("Bulk", itemSummary, shortDate).joinToString(" · ")
          DueRowUi(
            key = "order:${order.id}",
            entityType = DueEntityType.WHOLESALE_ORDER,
            entityId = order.id,
            who = who,
            what = what,
            amount = totalAmt,
            amountText = formatRs(totalAmt),
            dateSortKey = order.date.orEmpty(),
            updatedSortKey = order.updatedAt.orEmpty(),
          )
        }
        .toList()

    return (saleRows + orderRows).sortedWith(
      compareByDescending<DueRowUi> { it.dateSortKey }
        .thenByDescending { it.updatedSortKey }
        .thenBy { it.key },
    )
  }
}

class PaymentsDueViewModel(
  private val repository: DealHeavenRepository,
  private val syncManager: SyncManager? = null,
  scopeOverride: CoroutineScope? = null,
  flowDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
  private val vmScope: CoroutineScope = scopeOverride ?: viewModelScope
  private val selectedKeysFlow = MutableStateFlow<Set<String>>(emptySet())
  private val selectionModeFlow = MutableStateFlow(false)
  private val submittingFlow = MutableStateFlow(false)
  private val statusMessageFlow =
    MutableStateFlow("Tap Received when the courier or reseller pays you.")

  private val dueRowsFlow =
    combine(
      repository.observeSales(),
      repository.observeWholesaleOrders(),
      repository.observeWholesaleItems(),
    ) { sales, orders, items ->
      PaymentsDueCalculator.buildDueRows(sales, orders, items)
    }.flowOn(flowDispatcher)

  val uiState: StateFlow<PaymentsDueUiState> =
    combine(
      dueRowsFlow,
      selectedKeysFlow,
      selectionModeFlow,
      submittingFlow,
      statusMessageFlow,
    ) { rows, selectedKeys, selectionMode, submitting, message ->
      val validKeys = rows.map { it.key }.toSet()
      val activeSelected = selectedKeys.intersect(validKeys)
      val totalDue = rows.sumOf { it.amount }
      val selectedTotal = rows.asSequence().filter { it.key in activeSelected }.sumOf { it.amount }
      PaymentsDueUiState(
        isLoaded = true,
        rows = rows,
        totalDue = totalDue,
        totalDueText = formatRs(totalDue),
        selectedKeys = activeSelected,
        selectedTotalText = formatRs(selectedTotal),
        isSelectionMode = selectionMode || activeSelected.isNotEmpty(),
        isSubmitting = submitting,
        statusMessage = message,
      )
    }.stateIn(
      scope = vmScope,
      started = SharingStarted.WhileSubscribed(5_000L),
      initialValue = PaymentsDueUiState(),
    )

  fun toggleSelectionMode() {
    val next = !selectionModeFlow.value
    selectionModeFlow.value = next
    if (!next) {
      selectedKeysFlow.value = emptySet()
    }
  }

  fun toggleSelectRow(key: String) {
    selectedKeysFlow.update { current ->
      val updated = if (key in current) current - key else current + key
      if (updated.isNotEmpty()) {
        selectionModeFlow.value = true
      }
      updated
    }
  }

  fun selectAll() {
    val allKeys = uiState.value.rows.map { it.key }.toSet()
    selectedKeysFlow.value = allKeys
    if (allKeys.isNotEmpty()) {
      selectionModeFlow.value = true
    }
  }

  fun clearSelection() {
    selectedKeysFlow.value = emptySet()
    selectionModeFlow.value = false
  }

  fun markRowReceived(row: DueRowUi, actor: UserEntity?) {
    if (submittingFlow.value) return
    vmScope.launch {
      submittingFlow.value = true
      val ok =
        when (row.entityType) {
          DueEntityType.SALE ->
            repository.markSalePaymentReceived(row.entityId, actor?.id, actor?.name) != null
          DueEntityType.WHOLESALE_ORDER ->
            repository.markWholesaleOrderPaymentReceived(row.entityId, actor?.id, actor?.name) != null
        }
      selectedKeysFlow.update { it - row.key }
      if (selectedKeysFlow.value.isEmpty()) {
        selectionModeFlow.value = false
      }
      submittingFlow.value = false
      if (ok) {
        statusMessageFlow.value = "✓ ${row.who} marked paid — ${row.amountText} received."
        syncManager?.syncNow()
      } else {
        statusMessageFlow.value = "Could not update payment status."
      }
    }
  }

  fun markSelectedAsPaid(actor: UserEntity?) {
    if (submittingFlow.value) return
    val current = uiState.value
    val selectedRows = current.rows.filter { it.key in current.selectedKeys }
    if (selectedRows.isEmpty()) return

    val saleIds =
      selectedRows.filter { it.entityType == DueEntityType.SALE }.map { it.entityId }
    val orderIds =
      selectedRows.filter { it.entityType == DueEntityType.WHOLESALE_ORDER }.map { it.entityId }
    val selectedSum = selectedRows.sumOf { it.amount }

    vmScope.launch {
      submittingFlow.value = true
      val updatedCount =
        repository.markDuePaymentsReceived(
          saleIds = saleIds,
          orderIds = orderIds,
          actorId = actor?.id,
          actorName = actor?.name,
        )
      selectedKeysFlow.value = emptySet()
      selectionModeFlow.value = false
      submittingFlow.value = false
      if (updatedCount > 0) {
        statusMessageFlow.value =
          "✓ Marked $updatedCount paid — ${formatRs(selectedSum)} received."
        syncManager?.syncNow()
      } else {
        statusMessageFlow.value = "Could not update selected payments."
      }
    }
  }

  companion object {
    fun factory(
      repository: DealHeavenRepository,
      syncManager: SyncManager? = null,
    ): ViewModelProvider.Factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
          return PaymentsDueViewModel(repository, syncManager) as T
        }
      }
  }
}
