package com.example.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.DealHeavenRepository
import com.example.data.db.SaleEntity
import com.example.data.formatDisplayDate
import com.example.ui.components.formatPkr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlin.math.roundToLong

enum class SaleFilter(val key: String, val label: String) {
  ALL("all", "All"),
  PAID("paid", "Paid"),
  COD_DUE("COD due", "COD due"),
  PENDING("pending", "Pending"),
  RETURNED("returned", "Returned"),
}

enum class SaleBadgeTone {
  PROFIT,
  DUE,
  WARN,
}

data class SaleListRowUi(
  val saleId: String,
  val invoiceNo: String,
  val model: String,
  val sub: String,
  val trackingId: String,
  val saleAmountText: String,
  val statusLabel: String,
  val badgeTone: SaleBadgeTone,
)

data class SalesUiState(
  val isLoaded: Boolean = false,
  val totalCount: Int = 0,
  val query: String = "",
  val filter: SaleFilter = SaleFilter.ALL,
  val rows: List<SaleListRowUi> = emptyList(),
)

object SalesFilterEngine {
  private val RETURNED_LIKE = setOf("returned", "dead", "replacement")

  fun matchesFilter(sale: SaleEntity, filter: SaleFilter): Boolean {
    if (sale.deleted != 0) return false
    val st = sale.status?.trim()?.lowercase().orEmpty()
    val ps = sale.paymentStatus?.trim()?.lowercase().orEmpty()
    return when (filter) {
      SaleFilter.ALL -> true
      SaleFilter.PAID -> ps == "received" && st !in RETURNED_LIKE
      SaleFilter.COD_DUE ->
        st !in RETURNED_LIKE &&
          st != "pending" &&
          st != "gift" &&
          st != "personal" &&
          (ps == "cod_pending" || (st == "delivered" && ps != "received"))
      SaleFilter.PENDING -> st == "pending"
      SaleFilter.RETURNED -> st in RETURNED_LIKE
    }
  }

  fun matchesQuery(sale: SaleEntity, normalizedQuery: String): Boolean {
    if (normalizedQuery.isEmpty()) return true
    return sale.customerName?.contains(normalizedQuery, ignoreCase = true) == true ||
      sale.modelName?.contains(normalizedQuery, ignoreCase = true) == true ||
      sale.invoiceNo?.contains(normalizedQuery, ignoreCase = true) == true ||
      sale.reseller?.contains(normalizedQuery, ignoreCase = true) == true ||
      sale.trackingId?.contains(normalizedQuery, ignoreCase = true) == true ||
      sale.city?.contains(normalizedQuery, ignoreCase = true) == true ||
      sale.phone?.contains(normalizedQuery, ignoreCase = true) == true
  }

  fun toRowUi(sale: SaleEntity): SaleListRowUi {
    val st = sale.status?.trim()?.lowercase().orEmpty()
    val ps = sale.paymentStatus?.trim()?.lowercase().orEmpty()

    val (badgeLabel, badgeTone) =
      when {
        st in RETURNED_LIKE -> (if (st == "returned") "returned" else st) to SaleBadgeTone.DUE
        st == "pending" -> "pending" to SaleBadgeTone.WARN
        ps == "received" -> "paid" to SaleBadgeTone.PROFIT
        ps == "cod_pending" || (st == "delivered" && ps != "received") ->
          "COD due" to SaleBadgeTone.DUE
        st == "gift" -> "gift" to SaleBadgeTone.PROFIT
        else -> (st.ifEmpty { "pending" }) to SaleBadgeTone.WARN
      }

    val customerOrWalkIn = sale.customerName?.takeIf { it.isNotBlank() } ?: "Walk-in"
    val channel =
      sale.reseller?.takeIf { it.isNotBlank() }
        ?: sale.city?.takeIf { it.isNotBlank() }
        ?: sale.platform?.takeIf { it.isNotBlank() }
        ?: "Local"
    val dateDisplay = formatDisplayDate(sale.date, includeYear = false).takeIf { it != "—" }
    val sub = listOfNotNull(customerOrWalkIn, channel, dateDisplay).joinToString(" · ")

    return SaleListRowUi(
      saleId = sale.id,
      invoiceNo = sale.invoiceNo?.takeIf { it.isNotBlank() } ?: sale.id,
      model = sale.modelName?.takeIf { it.isNotBlank() } ?: "Chromebook",
      sub = sub,
      trackingId = sale.trackingId.orEmpty(),
      saleAmountText = formatPkr(sale.salePrice.roundToLong(), includePrefix = false),
      statusLabel = badgeLabel,
      badgeTone = badgeTone,
    )
  }

  fun filterAndMap(
    sales: List<SaleEntity>,
    query: String,
    filter: SaleFilter,
  ): SalesUiState {
    val q = query.trim()
    val rows =
      sales
        .asSequence()
        .filter { it.deleted == 0 && matchesFilter(it, filter) && matchesQuery(it, q) }
        .map { toRowUi(it) }
        .toList()
    return SalesUiState(
      isLoaded = true,
      totalCount = sales.count { it.deleted == 0 },
      query = query,
      filter = filter,
      rows = rows,
    )
  }
}

class SalesViewModel(
  repository: DealHeavenRepository,
) : ViewModel() {
  private val queryFlow = MutableStateFlow("")
  private val filterFlow = MutableStateFlow(SaleFilter.ALL)

  val uiState: StateFlow<SalesUiState> =
    combine(repository.observeSales(), queryFlow, filterFlow) { sales, q, filter ->
      SalesFilterEngine.filterAndMap(sales = sales, query = q, filter = filter)
    }
      .flowOn(Dispatchers.Default)
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SalesUiState(),
      )

  fun setQuery(q: String) {
    queryFlow.value = q
  }

  fun setFilter(filter: SaleFilter) {
    filterFlow.value = filter
  }

  companion object {
    fun factory(repository: DealHeavenRepository): ViewModelProvider.Factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
          return SalesViewModel(repository) as T
        }
      }
  }
}
