package com.example.data

import com.example.data.db.AppSettingEntity
import com.example.data.db.AuditLogEntity
import com.example.data.db.DealHeavenDatabase
import com.example.data.db.LocalSettingEntity
import com.example.data.db.ModelEntity
import com.example.data.db.PaymentEntity
import com.example.data.db.ResellerEntity
import com.example.data.db.SaleEntity
import com.example.data.db.UserEntity
import com.example.data.db.VendorEntity
import com.example.data.db.WholesaleItemEntity
import com.example.data.db.WholesaleOrderEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

class DealHeavenRepository(
  private val db: DealHeavenDatabase,
  private val clock: () -> Long = { System.currentTimeMillis() },
) {
  private val _localChanges = MutableSharedFlow<Unit>(extraBufferCapacity = 64)
  val localChanges: SharedFlow<Unit> = _localChanges.asSharedFlow()

  private fun notifyLocalChange() {
    _localChanges.tryEmit(Unit)
  }

  private val saleDao = db.saleDao()
  private val orderDao = db.wholesaleOrderDao()
  private val itemDao = db.wholesaleItemDao()
  private val resellerDao = db.resellerDao()
  private val modelDao = db.modelDao()
  private val vendorDao = db.vendorDao()
  private val paymentDao = db.paymentDao()
  private val userDao = db.userDao()
  private val auditDao = db.auditLogDao()
  private val settingsDao = db.settingsDao()

  // Reactive streams
  fun observeSales(): Flow<List<SaleEntity>> = saleDao.observeAll()
  fun observeWholesaleOrders(): Flow<List<WholesaleOrderEntity>> = orderDao.observeAll()
  fun observeWholesaleItems(): Flow<List<WholesaleItemEntity>> = itemDao.observeAll()
  fun observeResellers(): Flow<List<ResellerEntity>> = resellerDao.observeAll()
  fun observeModels(): Flow<List<ModelEntity>> = modelDao.observeAll()
  fun observeVendors(): Flow<List<VendorEntity>> = vendorDao.observeAll()
  fun observePayments(): Flow<List<PaymentEntity>> = paymentDao.observeAll()
  fun observeUsers(): Flow<List<UserEntity>> = userDao.observeAll()
  fun observeAuditLogs(): Flow<List<AuditLogEntity>> = auditDao.observeAll()
  fun observeAppSetting(key: String): Flow<AppSettingEntity?> = settingsDao.observeAppSetting(key)
  fun observeLocalSettings(): Flow<List<LocalSettingEntity>> = settingsDao.observeLocalSettings()

  // --- Sales ---
  suspend fun listSales(): List<SaleEntity> = saleDao.list()
  suspend fun getSale(id: String): SaleEntity? = saleDao.get(id)
  fun observeSaleByIdOrInvoice(key: String): Flow<SaleEntity?> = saleDao.observeByIdOrInvoiceNo(key)
  suspend fun getSaleByIdOrInvoice(key: String): SaleEntity? = saleDao.getByIdOrInvoiceNo(key)

  suspend fun nextDhmInvoiceNo(): String {
    val maxNum =
      saleDao.listDhmInvoiceNumbers().maxOfOrNull { inv ->
        inv.trim().uppercase().removePrefix("DHM-").trim().toIntOrNull() ?: 0
      } ?: 0
    return "DHM-${(maxNum + 1).toString().padStart(4, '0')}"
  }

  suspend fun saveSaleFromForm(
    editSaleId: String?,
    modelName: String,
    selectedCatalogModelId: String?,
    storage: String,
    enteredBuyPrice: Double?,
    enteredSalePrice: Double,
    canViewProfitAndCost: Boolean,
    customerName: String?,
    phone: String?,
    city: String?,
    resellerName: String?,
    courier: String?,
    trackingId: String?,
    isCodPending: Boolean,
    notes: String?,
    actorId: String?,
    actorName: String?,
  ): SaleEntity {
    val existing = if (!editSaleId.isNullOrBlank()) saleDao.getByIdOrInvoiceNo(editSaleId) else null
    val models = modelDao.list()
    val catalogMatch =
      selectedCatalogModelId?.let { id -> models.firstOrNull { it.id == id } }
        ?: models.firstOrNull {
          it.name?.trim()?.equals(modelName.trim(), ignoreCase = true) == true
        }

    val resolvedBuyPrice =
      if (canViewProfitAndCost) {
        enteredBuyPrice ?: existing?.buyPrice ?: 0.0
      } else {
        catalogMatch?.buyPrice ?: existing?.buyPrice ?: 0.0
      }
    val resolvedProfit = enteredSalePrice - resolvedBuyPrice
    val resolvedReseller =
      resellerName?.trim()?.takeIf { it.isNotEmpty() && it != "Direct / Walk-in" }
    val paymentStatus = if (isCodPending) "cod_pending" else "received"
    val resolvedMethod =
      if (isCodPending) "COD"
      else existing?.paymentMethod?.takeIf { it.isNotBlank() && !it.equals("COD", ignoreCase = true) }
        ?: "Cash"
    val cleanModel = modelName.trim().ifBlank { existing?.modelName ?: "Chromebook" }

    val saved =
      if (existing != null) {
        updateSale(
          existing.copy(
            modelName = cleanModel,
            storage = storage.ifBlank { existing.storage },
            buyPrice = resolvedBuyPrice,
            salePrice = enteredSalePrice,
            profit = resolvedProfit,
            customerName = customerName?.trim()?.ifBlank { null },
            phone = phone?.trim()?.ifBlank { null },
            city = city?.trim()?.ifBlank { null },
            reseller = resolvedReseller,
            courier = courier?.trim()?.ifBlank { null },
            trackingId = trackingId?.trim()?.ifBlank { null },
            paymentMethod = resolvedMethod,
            paymentStatus = paymentStatus,
            notes = notes?.trim()?.ifBlank { null },
          ),
        )
      } else {
        val nextInv = nextDhmInvoiceNo()
        addSale(
          SaleEntity(
            id = "",
            invoiceNo = nextInv,
            modelName = cleanModel,
            storage = storage.ifBlank { null },
            buyPrice = resolvedBuyPrice,
            salePrice = enteredSalePrice,
            profit = resolvedProfit,
            customerName = customerName?.trim()?.ifBlank { null },
            phone = phone?.trim()?.ifBlank { null },
            city = city?.trim()?.ifBlank { null },
            reseller = resolvedReseller,
            courier = courier?.trim()?.ifBlank { null },
            trackingId = trackingId?.trim()?.ifBlank { null },
            paymentMethod = resolvedMethod,
            paymentStatus = paymentStatus,
            status = "delivered",
            notes = notes?.trim()?.ifBlank { null },
            src = "mobile",
            date = todayYmd(clock()),
          ),
        )
      }

    logAudit(
      action = if (existing != null) "update_sale" else "create_sale",
      entity = "sales",
      entityId = saved.id,
      userId = actorId,
      userName = actorName,
      snapshot =
        org.json.JSONObject()
          .put("invoice_no", saved.invoiceNo ?: "")
          .put("model_name", saved.modelName ?: "")
          .put("sale_price", saved.salePrice)
          .put("payment_status", saved.paymentStatus ?: "")
          .toString(),
    )
    return saved
  }

  suspend fun addSale(sale: SaleEntity): SaleEntity {
    val nowMs = clock()
    val now = nowIsoString(nowMs)
    val record =
      sale.copy(
        id = sale.id.ifBlank { newRecordId(nowMs) },
        date = sale.date ?: todayYmd(nowMs),
        createdAt = sale.createdAt ?: now,
        updatedAt = now,
        deleted = 0,
        synced = 0,
      )
    saleDao.upsert(record)
    notifyLocalChange()
    return record
  }

  suspend fun updateSale(sale: SaleEntity): SaleEntity {
    val now = nowIsoString(clock())
    val record = sale.copy(updatedAt = now, synced = 0)
    saleDao.upsert(record)
    notifyLocalChange()
    return record
  }

  suspend fun markSalePaymentReceived(
    saleId: String,
    actorId: String? = null,
    actorName: String? = null,
  ): SaleEntity? {
    val existing = saleDao.get(saleId) ?: return null
    val nowMs = clock()
    val now = nowIsoString(nowMs)
    val updated =
      existing.copy(
        paymentStatus = "received",
        updatedAt = now,
        synced = 0,
      )
    saleDao.upsert(updated)
    logAudit(
      action = "mark_paid",
      entity = "sales",
      entityId = updated.id,
      userId = actorId,
      userName = actorName,
      snapshot =
        org.json.JSONObject()
          .put("invoice_no", updated.invoiceNo ?: "")
          .put("sale_price", updated.salePrice)
          .put("payment_status", "received")
          .toString(),
    )
    return updated
  }

  suspend fun markWholesaleOrderPaymentReceived(
    orderId: String,
    actorId: String? = null,
    actorName: String? = null,
  ): WholesaleOrderEntity? {
    val existing = orderDao.get(orderId) ?: return null
    val nowMs = clock()
    val now = nowIsoString(nowMs)
    val updated =
      existing.copy(
        paymentStatus = "received",
        updatedAt = now,
        synced = 0,
      )
    orderDao.upsert(updated)
    val orderTotal = itemDao.listByOrder(orderId).sumOf { it.salePrice * it.qty }
    logAudit(
      action = "mark_paid",
      entity = "wholesale_orders",
      entityId = updated.id,
      userId = actorId,
      userName = actorName,
      snapshot =
        org.json.JSONObject()
          .put("order_no", updated.orderNo ?: "")
          .put("total", orderTotal)
          .put("payment_status", "received")
          .toString(),
    )
    return updated
  }

  suspend fun markDuePaymentsReceived(
    saleIds: List<String>,
    orderIds: List<String>,
    actorId: String? = null,
    actorName: String? = null,
  ): Int {
    var count = 0
    for (id in saleIds) {
      if (markSalePaymentReceived(id, actorId, actorName) != null) count++
    }
    for (id in orderIds) {
      if (markWholesaleOrderPaymentReceived(id, actorId, actorName) != null) count++
    }
    return count
  }

  suspend fun softDeleteSale(id: String) {
    saleDao.softDelete(id, nowIsoString(clock()))
    notifyLocalChange()
  }

  // --- Wholesale orders + items ---
  suspend fun listWholesaleOrders(): List<WholesaleOrderEntity> = orderDao.list()
  suspend fun getWholesaleOrder(id: String): WholesaleOrderEntity? = orderDao.get(id)
  suspend fun listWholesaleItems(orderId: String): List<WholesaleItemEntity> = itemDao.listByOrder(orderId)
  suspend fun listAllWholesaleItems(): List<WholesaleItemEntity> = itemDao.listAll()
  suspend fun getWholesaleItem(id: String): WholesaleItemEntity? = itemDao.get(id)

  suspend fun addWholesaleOrder(
    order: WholesaleOrderEntity,
    items: List<WholesaleItemEntity> = emptyList(),
  ): Pair<WholesaleOrderEntity, List<WholesaleItemEntity>> {
    val nowMs = clock()
    val now = nowIsoString(nowMs)
    val savedOrder =
      order.copy(
        id = order.id.ifBlank { newRecordId(nowMs) },
        date = order.date ?: todayYmd(nowMs),
        createdAt = order.createdAt ?: now,
        updatedAt = now,
        deleted = 0,
        synced = 0,
      )
    orderDao.upsert(savedOrder)

    val savedItems =
      items.map { item ->
        item.copy(
          id = item.id.ifBlank { newRecordId(clock()) },
          orderId = savedOrder.id,
          updatedAt = now,
          deleted = 0,
          synced = 0,
        ).also { itemDao.upsert(it) }
      }
    notifyLocalChange()
    return savedOrder to savedItems
  }

  suspend fun updateWholesaleOrder(order: WholesaleOrderEntity): WholesaleOrderEntity {
    val record = order.copy(updatedAt = nowIsoString(clock()), synced = 0)
    orderDao.upsert(record)
    notifyLocalChange()
    return record
  }

  suspend fun softDeleteWholesaleOrder(id: String) {
    val now = nowIsoString(clock())
    orderDao.softDelete(id, now)
    itemDao.softDeleteByOrder(id, now)
    notifyLocalChange()
  }

  suspend fun addWholesaleItem(item: WholesaleItemEntity): WholesaleItemEntity {
    val nowMs = clock()
    val record =
      item.copy(
        id = item.id.ifBlank { newRecordId(nowMs) },
        updatedAt = nowIsoString(nowMs),
        deleted = 0,
        synced = 0,
      )
    itemDao.upsert(record)
    notifyLocalChange()
    return record
  }

  suspend fun updateWholesaleItem(item: WholesaleItemEntity): WholesaleItemEntity {
    val record = item.copy(updatedAt = nowIsoString(clock()), synced = 0)
    itemDao.upsert(record)
    notifyLocalChange()
    return record
  }

  suspend fun softDeleteWholesaleItem(id: String) {
    itemDao.softDelete(id, nowIsoString(clock()))
    notifyLocalChange()
  }

  // --- Resellers ---
  suspend fun listResellers(): List<ResellerEntity> = resellerDao.list()
  suspend fun getReseller(id: String): ResellerEntity? = resellerDao.get(id)

  suspend fun addReseller(reseller: ResellerEntity): ResellerEntity {
    val nowMs = clock()
    val now = nowIsoString(nowMs)
    val record =
      reseller.copy(
        id = reseller.id.ifBlank { newRecordId(nowMs) },
        createdAt = reseller.createdAt ?: now,
        updatedAt = now,
        deleted = 0,
        synced = 0,
      )
    resellerDao.upsert(record)
    notifyLocalChange()
    return record
  }

  suspend fun updateReseller(reseller: ResellerEntity): ResellerEntity {
    val record = reseller.copy(updatedAt = nowIsoString(clock()), synced = 0)
    resellerDao.upsert(record)
    notifyLocalChange()
    return record
  }

  suspend fun softDeleteReseller(id: String) {
    resellerDao.softDelete(id, nowIsoString(clock()))
    notifyLocalChange()
  }

  // --- Models ---
  suspend fun listModels(): List<ModelEntity> = modelDao.list()
  suspend fun getModel(id: String): ModelEntity? = modelDao.get(id)

  suspend fun addModel(model: ModelEntity): ModelEntity {
    val nowMs = clock()
    val now = nowIsoString(nowMs)
    val record =
      model.copy(
        id = model.id.ifBlank { newRecordId(nowMs) },
        createdAt = model.createdAt ?: now,
        updatedAt = now,
        deleted = 0,
        synced = 0,
      )
    modelDao.upsert(record)
    notifyLocalChange()
    return record
  }

  suspend fun updateModel(model: ModelEntity): ModelEntity {
    val record = model.copy(updatedAt = nowIsoString(clock()), synced = 0)
    modelDao.upsert(record)
    notifyLocalChange()
    return record
  }

  suspend fun softDeleteModel(id: String) {
    modelDao.softDelete(id, nowIsoString(clock()))
    notifyLocalChange()
  }

  // --- Vendors ---
  suspend fun listVendors(): List<VendorEntity> = vendorDao.list()
  suspend fun getVendor(id: String): VendorEntity? = vendorDao.get(id)

  suspend fun addVendor(vendor: VendorEntity): VendorEntity {
    val nowMs = clock()
    val now = nowIsoString(nowMs)
    val record =
      vendor.copy(
        id = vendor.id.ifBlank { newRecordId(nowMs) },
        createdAt = vendor.createdAt ?: now,
        updatedAt = now,
        deleted = 0,
        synced = 0,
      )
    vendorDao.upsert(record)
    notifyLocalChange()
    return record
  }

  suspend fun updateVendor(vendor: VendorEntity): VendorEntity {
    val record = vendor.copy(updatedAt = nowIsoString(clock()), synced = 0)
    vendorDao.upsert(record)
    notifyLocalChange()
    return record
  }

  suspend fun softDeleteVendor(id: String) {
    vendorDao.softDelete(id, nowIsoString(clock()))
    notifyLocalChange()
  }

  // --- Payments (Cash book) ---
  suspend fun listPayments(): List<PaymentEntity> = paymentDao.list()
  suspend fun getPayment(id: String): PaymentEntity? = paymentDao.get(id)

  suspend fun addPayment(payment: PaymentEntity): PaymentEntity {
    val nowMs = clock()
    val now = nowIsoString(nowMs)
    val record =
      payment.copy(
        id = payment.id.ifBlank { newRecordId(nowMs) },
        date = payment.date ?: todayYmd(nowMs),
        createdAt = payment.createdAt ?: now,
        updatedAt = now,
        deleted = 0,
        synced = 0,
      )
    paymentDao.upsert(record)
    notifyLocalChange()
    return record
  }

  suspend fun updatePayment(payment: PaymentEntity): PaymentEntity {
    val record = payment.copy(updatedAt = nowIsoString(clock()), synced = 0)
    paymentDao.upsert(record)
    notifyLocalChange()
    return record
  }

  suspend fun softDeletePayment(id: String) {
    paymentDao.softDelete(id, nowIsoString(clock()))
    notifyLocalChange()
  }

  // --- Local settings / sync cursors ---
  suspend fun getLocalSetting(key: String): String? = settingsDao.getLocalSetting(key)

  suspend fun setLocalSetting(key: String, value: String?) {
    settingsDao.upsertLocalSetting(LocalSettingEntity(key = key, value = value))
  }

  suspend fun clearSyncCursors() {
    settingsDao.clearSyncCursors()
  }

  // --- Users, app settings, and audit_log ---
  suspend fun listUsers(): List<UserEntity> = userDao.list()

  suspend fun getUser(id: String): UserEntity? = userDao.get(id)

  suspend fun upsertUser(user: UserEntity): UserEntity {
    val now = nowIsoString(clock())
    val record =
      user.copy(
        id = user.id.ifBlank { newRecordId(clock()) },
        createdAt = user.createdAt ?: now,
        updatedAt = now,
        synced = 0,
      )
    userDao.upsert(record)
    notifyLocalChange()
    return record
  }

  suspend fun updateUserPinHash(userId: String, newPinHash: String): UserEntity? {
    val existing = userDao.get(userId) ?: return null
    val updated = existing.copy(pinHash = newPinHash, updatedAt = nowIsoString(clock()), synced = 0)
    userDao.upsert(updated)
    notifyLocalChange()
    return updated
  }

  suspend fun getAppSetting(key: String): String? = settingsDao.getAppSetting(key)?.value

  suspend fun setAppSetting(key: String, value: String) {
    settingsDao.upsertAppSetting(
      AppSettingEntity(
        key = key,
        value = value,
        updatedAt = nowIsoString(clock()),
        synced = 0,
      ),
    )
    notifyLocalChange()
  }

  suspend fun logAudit(
    action: String,
    entity: String,
    entityId: String? = null,
    userId: String? = null,
    userName: String? = null,
    snapshot: String? = null,
  ): AuditLogEntity {
    val nowMs = clock()
    val entry =
      AuditLogEntity(
        gid = newRecordId(nowMs),
        userId = userId,
        userName = userName,
        action = action,
        entity = entity,
        entityId = entityId,
        snapshot = snapshot,
        at = nowIsoString(nowMs),
        synced = 0,
      )
    auditDao.insertIfAbsent(entry)
    notifyLocalChange()
    return entry
  }
}
