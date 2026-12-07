package com.example.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.DealHeavenRepository
import com.example.data.ProfitRules
import com.example.data.db.LocalSettingEntity
import com.example.data.db.ModelEntity
import com.example.data.db.PaymentEntity
import com.example.data.db.ResellerEntity
import com.example.data.db.SaleEntity
import com.example.data.db.VendorEntity
import com.example.data.db.WholesaleItemEntity
import com.example.data.db.WholesaleOrderEntity
import com.example.data.todayYmd
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DebugDbUiState(
  val sales: List<SaleEntity> = emptyList(),
  val wholesaleOrders: List<WholesaleOrderEntity> = emptyList(),
  val wholesaleItems: List<WholesaleItemEntity> = emptyList(),
  val resellers: List<ResellerEntity> = emptyList(),
  val models: List<ModelEntity> = emptyList(),
  val vendors: List<VendorEntity> = emptyList(),
  val payments: List<PaymentEntity> = emptyList(),
  val localSettings: List<LocalSettingEntity> = emptyList(),
  val salesProfit: Double = 0.0,
  val wholesaleProfit: Double = 0.0,
  val combinedProfit: Double = 0.0,
)

class DebugDbViewModel(private val repo: DealHeavenRepository) : ViewModel() {
  private val primaryFlows =
    combine(
      repo.observeSales(),
      repo.observeWholesaleOrders(),
      repo.observeWholesaleItems(),
      repo.observeResellers(),
      repo.observeModels(),
    ) { sales, orders, items, resellers, models ->
      PrimarySnapshot(sales, orders, items, resellers, models)
    }

  private val secondaryFlows =
    combine(
      repo.observeVendors(),
      repo.observePayments(),
      repo.observeLocalSettings(),
    ) { vendors, payments, settings ->
      SecondarySnapshot(vendors, payments, settings)
    }

  val uiState: StateFlow<DebugDbUiState> =
    combine(primaryFlows, secondaryFlows) { p, s ->
      val salesProfit = ProfitRules.totalSalesProfit(p.sales)
      val wholesaleProfit = ProfitRules.totalWholesaleProfit(p.orders, p.items)
      DebugDbUiState(
        sales = p.sales,
        wholesaleOrders = p.orders,
        wholesaleItems = p.items,
        resellers = p.resellers,
        models = p.models,
        vendors = s.vendors,
        payments = s.payments,
        localSettings = s.settings,
        salesProfit = salesProfit,
        wholesaleProfit = wholesaleProfit,
        combinedProfit = salesProfit + wholesaleProfit,
      )
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = DebugDbUiState(),
    )

  fun insertTestRows() {
    viewModelScope.launch {
      val nextNum = uiState.value.sales.size + 1
      val inv = "DHM-%04d".format(nextNum)
      val today = todayYmd()

      repo.addSale(
        SaleEntity(
          id = "",
          invoiceNo = inv,
          modelName = "Acer C731n new lot",
          storage = "32GB",
          category = "chromebook",
          qty = 1,
          buyPrice = 6000.0,
          salePrice = 12500.0,
          profit = 6500.0,
          customerName = "Test Customer $nextNum",
          city = "Sheikhupura",
          paymentMethod = "Cash",
          paymentStatus = "received",
          status = "delivered",
          date = today,
          src = "mobile",
        ),
      )

      if (uiState.value.wholesaleOrders.isEmpty()) {
        repo.addWholesaleOrder(
          order =
            WholesaleOrderEntity(
              id = "",
              orderNo = "WH-001",
              customerName = "Farrukh Abbas",
              city = "Multan",
              status = "delivered",
              paymentStatus = "received",
              date = today,
            ),
          items =
            listOf(
              WholesaleItemEntity(
                id = "",
                orderId = "",
                modelName = "HP 14 G5",
                qty = 5,
                buyPrice = 8000.0,
                salePrice = 10500.0,
                storage = "32GB",
                profit = null, // calculated via (10500 - 8000) * 5 = 12,500
              ),
            ),
        )
      }

      if (uiState.value.resellers.isEmpty()) {
        repo.addReseller(
          ResellerEntity(id = "", name = "Farrukh Abbas", type = "reseller", city = "Multan"),
        )
      }
      if (uiState.value.models.isEmpty()) {
        repo.addModel(
          ModelEntity(
            id = "",
            name = "Acer C731n new lot",
            cpu = "Celeron N3160",
            ram = "4GB",
            buyPrice = 6000.0,
            stock = 12,
          ),
        )
      }
      if (uiState.value.vendors.isEmpty()) {
        repo.addVendor(VendorEntity(id = "", name = "Asad Lot", city = "Lahore"))
      }
      if (uiState.value.payments.isEmpty()) {
        repo.addPayment(
          PaymentEntity(
            id = "",
            kind = "in",
            amount = 12500.0,
            date = today,
            party = "Test Customer $nextNum",
            category = "Customer payment",
            method = "Cash",
          ),
        )
      }
      repo.setLocalSetting("sync_cursor_sales", "0")
    }
  }

  fun clearAllTestRows() {
    viewModelScope.launch {
      val s = uiState.value
      s.sales.forEach { repo.softDeleteSale(it.id) }
      s.wholesaleOrders.forEach { repo.softDeleteWholesaleOrder(it.id) }
      s.resellers.forEach { repo.softDeleteReseller(it.id) }
      s.models.forEach { repo.softDeleteModel(it.id) }
      s.vendors.forEach { repo.softDeleteVendor(it.id) }
      s.payments.forEach { repo.softDeletePayment(it.id) }
    }
  }

  private data class PrimarySnapshot(
    val sales: List<SaleEntity>,
    val orders: List<WholesaleOrderEntity>,
    val items: List<WholesaleItemEntity>,
    val resellers: List<ResellerEntity>,
    val models: List<ModelEntity>,
  )

  private data class SecondarySnapshot(
    val vendors: List<VendorEntity>,
    val payments: List<PaymentEntity>,
    val settings: List<LocalSettingEntity>,
  )

  companion object {
    fun factory(repo: DealHeavenRepository): ViewModelProvider.Factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
          DebugDbViewModel(repo) as T
      }
  }
}
