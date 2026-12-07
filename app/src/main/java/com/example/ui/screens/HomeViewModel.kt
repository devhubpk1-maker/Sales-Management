package com.example.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.DealHeavenRepository
import com.example.data.ProfitRules
import com.example.data.db.PaymentEntity
import com.example.data.db.SaleEntity
import com.example.data.db.WholesaleItemEntity
import com.example.data.db.WholesaleOrderEntity
import com.example.data.formatDisplayDate
import com.example.data.last7DaysDates
import com.example.data.security.UserRole
import com.example.data.todayYmd
import com.example.ui.components.formatPkr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlin.math.abs
import kotlin.math.roundToLong

data class DailyProfitBarUi(
  val dateYmd: String,
  val dayLetter: String,
  val profit: Double,
  val heightFraction: Float,
  val isToday: Boolean,
)

data class HomeRecentSaleUi(
  val saleId: String,
  val invoiceNo: String,
  val model: String,
  val sub: String,
  val saleAmountText: String,
  val profitText: String?,
  val isNegativeProfit: Boolean,
)

data class HomeUiState(
  val isLoaded: Boolean = false,
  val monthOrderCount: Int = 0,
  val monthTotalProfit: Double? = null,
  val monthSalesProfit: Double? = null,
  val monthBulkProfit: Double? = null,
  val paymentDueTotal: Double = 0.0,
  val cashInHandThisMonth: Double = 0.0,
  val weeklyBars: List<DailyProfitBarUi> = emptyList(),
  val bestDayProfit: Double? = null,
  val recentSales: List<HomeRecentSaleUi> = emptyList(),
)

object HomeStatsCalculator {
  fun isDueSale(sale: SaleEntity): Boolean {
    if (sale.deleted != 0 || sale.salePrice <= 0.0) return false
    val st = sale.status?.trim()?.lowercase()
    val ps = sale.paymentStatus?.trim()?.lowercase()
    return (st == "delivered" || (st.isNullOrEmpty() && ps == "cod_pending")) && ps != "received"
  }

  fun isDueWholesaleOrder(order: WholesaleOrderEntity): Boolean {
    if (order.deleted != 0) return false
    val st = order.status?.trim()?.lowercase()
    val ps = order.paymentStatus?.trim()?.lowercase()
    return ProfitRules.isCountedWholesaleStatus(st) && st != "pending" && ps != "received"
  }

  fun compute(
    sales: List<SaleEntity>,
    orders: List<WholesaleOrderEntity>,
    items: List<WholesaleItemEntity>,
    payments: List<PaymentEntity>,
    role: UserRole,
    nowMs: Long = System.currentTimeMillis(),
  ): HomeUiState {
    val currentYm = todayYmd(nowMs).take(7)

    val activeSales = sales.filter { it.deleted == 0 }
    val activeOrders = orders.filter { it.deleted == 0 }
    val activeItems = items.filter { it.deleted == 0 }
    val activePayments = payments.filter { it.deleted == 0 }

    val monthCountedSales =
      activeSales.filter {
        it.date?.startsWith(currentYm) == true && ProfitRules.isCountedSaleStatus(it.status)
      }
    val monthCountedOrders =
      activeOrders.filter {
        it.date?.startsWith(currentYm) == true && ProfitRules.isCountedWholesaleStatus(it.status)
      }
    val monthOrderCount = monthCountedSales.size + monthCountedOrders.size

    val itemsByOrder = activeItems.groupBy { it.orderId }
    val salesDue = activeSales.filter { isDueSale(it) }.sumOf { it.salePrice }
    val bulkDue =
      activeOrders
        .filter { isDueWholesaleOrder(it) }
        .sumOf { order ->
          itemsByOrder[order.id].orEmpty().sumOf { item -> item.salePrice * item.qty }
        }
    val paymentDueTotal = salesDue + bulkDue

    val cashInHandThisMonth =
      activePayments
        .asSequence()
        .filter { it.date?.startsWith(currentYm) == true }
        .sumOf { payment ->
          when (payment.kind.trim().lowercase()) {
            "in" -> payment.amount
            "out" -> -payment.amount
            else -> 0.0
          }
        }

    // Staff never compute or see profit/cost
    val monthSalesProfit: Double?
    val monthBulkProfit: Double?
    val monthTotalProfit: Double?
    val weeklyBars: List<DailyProfitBarUi>
    val bestDayProfit: Double?

    if (role.canViewProfitAndCost) {
      val sp = ProfitRules.totalSalesProfit(monthCountedSales)
      val bp = ProfitRules.totalWholesaleProfit(monthCountedOrders, activeItems)
      monthSalesProfit = sp
      monthBulkProfit = bp
      monthTotalProfit = sp + bp

      val days = last7DaysDates(nowMs)
      val salesByDate =
        activeSales
          .filter { ProfitRules.isCountedSaleStatus(it.status) && !it.date.isNullOrBlank() }
          .groupBy { it.date.orEmpty() }
      val ordersByDate =
        activeOrders
          .filter { ProfitRules.isCountedWholesaleStatus(it.status) && !it.date.isNullOrBlank() }
          .groupBy { it.date.orEmpty() }

      val rawDaily =
        days.map { (ymd, letter) ->
          val daySalesP = ProfitRules.totalSalesProfit(salesByDate[ymd].orEmpty())
          val dayBulkP =
            ordersByDate[ymd].orEmpty().sumOf { order ->
              itemsByOrder[order.id].orEmpty().sumOf { ProfitRules.wholesaleLineProfit(it) }
            }
          Triple(ymd, letter, daySalesP + dayBulkP)
        }
      val maxProfit = rawDaily.maxOfOrNull { it.third }?.coerceAtLeast(0.0) ?: 0.0
      bestDayProfit = maxProfit
      weeklyBars =
        rawDaily.mapIndexed { idx, (ymd, letter, p) ->
          val fraction =
            if (maxProfit > 0.0) (p.coerceAtLeast(0.0) / maxProfit).toFloat().coerceIn(0f, 1f)
            else 0f
          DailyProfitBarUi(
            dateYmd = ymd,
            dayLetter = letter,
            profit = p,
            heightFraction = fraction,
            isToday = idx == rawDaily.lastIndex,
          )
        }
    } else {
      monthSalesProfit = null
      monthBulkProfit = null
      monthTotalProfit = null
      weeklyBars = emptyList()
      bestDayProfit = null
    }

    val recentSales =
      activeSales
        .sortedWith(
          compareByDescending<SaleEntity> { it.date.orEmpty() }
            .thenByDescending { it.updatedAt.orEmpty() },
        )
        .take(5)
        .map { sale ->
          val who =
            sale.customerName?.takeIf { it.isNotBlank() }
              ?: sale.reseller?.takeIf { it.isNotBlank() }
              ?: "Walk-in"
          val methodOrCity =
            sale.paymentMethod?.takeIf { it.isNotBlank() }
              ?: sale.city?.takeIf { it.isNotBlank() }
              ?: sale.status?.takeIf { it.isNotBlank() }
          val shortDate = formatDisplayDate(sale.date, includeYear = false).takeIf { it != "—" }
          val subParts = listOfNotNull(who, methodOrCity, shortDate)

          val profitText: String?
          val isNegativeProfit: Boolean
          if (role.canViewProfitAndCost) {
            val roundedProfit = sale.profit.roundToLong()
            isNegativeProfit = roundedProfit < 0L
            profitText =
              if (isNegativeProfit) "−${formatPkr(abs(roundedProfit), includePrefix = false)}"
              else "+${formatPkr(roundedProfit, includePrefix = false)}"
          } else {
            profitText = null
            isNegativeProfit = false
          }

          HomeRecentSaleUi(
            saleId = sale.id,
            invoiceNo = sale.invoiceNo?.takeIf { it.isNotBlank() } ?: sale.id,
            model = sale.modelName?.takeIf { it.isNotBlank() } ?: "Chromebook",
            sub = subParts.joinToString(" · "),
            saleAmountText = formatPkr(sale.salePrice.roundToLong(), includePrefix = false),
            profitText = profitText,
            isNegativeProfit = isNegativeProfit,
          )
        }

    return HomeUiState(
      isLoaded = true,
      monthOrderCount = monthOrderCount,
      monthTotalProfit = monthTotalProfit,
      monthSalesProfit = monthSalesProfit,
      monthBulkProfit = monthBulkProfit,
      paymentDueTotal = paymentDueTotal,
      cashInHandThisMonth = cashInHandThisMonth,
      weeklyBars = weeklyBars,
      bestDayProfit = bestDayProfit,
      recentSales = recentSales,
    )
  }
}

class HomeViewModel(
  repository: DealHeavenRepository,
  private val clock: () -> Long = { System.currentTimeMillis() },
) : ViewModel() {
  private val roleFlow = MutableStateFlow(UserRole.STAFF)

  fun setRole(role: UserRole) {
    roleFlow.value = role
  }

  val uiState: StateFlow<HomeUiState> =
    combine(
      repository.observeSales(),
      repository.observeWholesaleOrders(),
      repository.observeWholesaleItems(),
      repository.observePayments(),
      roleFlow,
    ) { sales, orders, items, payments, role ->
      HomeStatsCalculator.compute(
        sales = sales,
        orders = orders,
        items = items,
        payments = payments,
        role = role,
        nowMs = clock(),
      )
    }
      .flowOn(Dispatchers.Default)
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = HomeUiState(),
      )

  companion object {
    fun factory(
      repository: DealHeavenRepository,
      clock: () -> Long = { System.currentTimeMillis() },
    ): ViewModelProvider.Factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
          return HomeViewModel(repository, clock) as T
        }
      }
  }
}
