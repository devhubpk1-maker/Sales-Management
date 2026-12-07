package com.example.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.DealHeavenRepository
import com.example.data.db.ModelEntity
import com.example.data.db.ResellerEntity
import com.example.data.db.SaleEntity
import com.example.data.db.UserEntity
import com.example.data.security.UserRole
import com.example.data.sync.SyncManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.roundToLong

data class NewSaleCatalogState(
  val isLoaded: Boolean = false,
  val existingSale: SaleEntity? = null,
  val nextInvoiceNo: String = "DHM-0001",
  val models: List<ModelEntity> = emptyList(),
  val resellers: List<ResellerEntity> = emptyList(),
)

class NewSaleViewModel(
  private val editSaleId: String?,
  private val repository: DealHeavenRepository,
  private val syncManager: SyncManager? = null,
  scopeOverride: CoroutineScope? = null,
) : ViewModel() {
  private val vmScope: CoroutineScope = scopeOverride ?: viewModelScope
  private val existingSaleFlow = MutableStateFlow<SaleEntity?>(null)
  private val nextInvoiceNoFlow = MutableStateFlow("DHM-0001")
  private val loadedFlow = MutableStateFlow(false)

  init {
    vmScope.launch {
      if (!editSaleId.isNullOrBlank()) {
        val loaded = repository.getSaleByIdOrInvoice(editSaleId)
        existingSaleFlow.value = loaded
        nextInvoiceNoFlow.value =
          loaded?.invoiceNo?.takeIf { it.isNotBlank() }
            ?: loaded?.id
            ?: repository.nextDhmInvoiceNo()
      } else {
        nextInvoiceNoFlow.value = repository.nextDhmInvoiceNo()
      }
      loadedFlow.value = true
    }
  }

  val catalogState: StateFlow<NewSaleCatalogState> =
    combine(
      loadedFlow,
      existingSaleFlow,
      nextInvoiceNoFlow,
      repository.observeModels(),
      repository.observeResellers(),
    ) { isLoaded, existing, nextInv, models, resellers ->
      NewSaleCatalogState(
        isLoaded = isLoaded,
        existingSale = existing,
        nextInvoiceNo = nextInv,
        models = models.filter { it.deleted == 0 },
        resellers = resellers.filter { it.deleted == 0 },
      )
    }.stateIn(
      scope = vmScope,
      started = SharingStarted.WhileSubscribed(5_000L),
      initialValue = NewSaleCatalogState(),
    )

  fun filterModelSuggestions(query: String, catalog: List<ModelEntity>): List<ModelEntity> {
    val trimmed = query.trim()
    val named = catalog.filter { !it.name.isNullOrBlank() }
    return if (trimmed.isEmpty()) {
      named.sortedWith(compareByDescending<ModelEntity> { it.stock > 0 }.thenBy { it.name.orEmpty() })
        .take(6)
    } else {
      named
        .filter { it.name?.contains(trimmed, ignoreCase = true) == true }
        .sortedWith(
          compareByDescending<ModelEntity> {
            it.name?.startsWith(trimmed, ignoreCase = true) == true
          }.thenBy { it.name.orEmpty() },
        )
        .take(6)
    }
  }

  suspend fun saveSale(
    role: UserRole,
    modelName: String,
    selectedCatalogModelId: String?,
    storage: String,
    enteredBuyPrice: String,
    enteredSalePrice: String,
    customerName: String,
    phone: String,
    city: String,
    resellerName: String,
    courier: String,
    trackingId: String,
    isCodPending: Boolean,
    notes: String,
    activeUser: UserEntity?,
  ): SaleEntity {
    val saved =
      repository.saveSaleFromForm(
        editSaleId = editSaleId,
        modelName = modelName,
        selectedCatalogModelId = selectedCatalogModelId,
        storage = storage,
        enteredBuyPrice = if (role.canViewProfitAndCost) enteredBuyPrice.toDoubleOrNull() else null,
        enteredSalePrice = enteredSalePrice.toDoubleOrNull() ?: 0.0,
        canViewProfitAndCost = role.canViewProfitAndCost,
        customerName = customerName,
        phone = phone,
        city = city,
        resellerName = resellerName,
        courier = courier,
        trackingId = trackingId,
        isCodPending = isCodPending,
        notes = notes,
        actorId = activeUser?.id,
        actorName = activeUser?.name,
      )
    syncManager?.syncNow()
    return saved
  }

  companion object {
    fun buyPriceInputFromModel(model: ModelEntity, role: UserRole): String {
      if (!role.canViewProfitAndCost) return ""
      val rounded = model.buyPrice.roundToLong()
      return if (rounded > 0L) rounded.toString() else ""
    }

    fun factory(
      editSaleId: String?,
      repository: DealHeavenRepository,
      syncManager: SyncManager? = null,
    ): ViewModelProvider.Factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
          return NewSaleViewModel(editSaleId, repository, syncManager) as T
        }
      }
  }
}
