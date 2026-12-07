package com.example.data.sync

import com.example.data.db.AppSettingEntity
import com.example.data.db.AuditLogEntity
import com.example.data.db.ModelEntity
import com.example.data.db.PaymentEntity
import com.example.data.db.ResellerEntity
import com.example.data.db.SaleEntity
import com.example.data.db.UserEntity
import com.example.data.db.VendorEntity
import com.example.data.db.WholesaleItemEntity
import com.example.data.db.WholesaleOrderEntity
import org.json.JSONObject

private fun JSONObject.putNullable(key: String, value: Any?) {
  if (value == null) put(key, JSONObject.NULL) else put(key, value)
}

private fun JSONObject.optNullableString(key: String): String? =
  if (!has(key) || isNull(key)) null else get(key).toString()

private fun JSONObject.optNullableDouble(key: String): Double? =
  if (!has(key) || isNull(key)) null else optDouble(key)

object SupabaseSerializer {

  // --- Models ---
  fun modelToJson(m: ModelEntity): JSONObject =
    JSONObject().apply {
      put("id", m.id)
      putNullable("name", m.name)
      putNullable("board", m.board)
      putNullable("vendor", m.vendor)
      putNullable("cpu", m.cpu)
      putNullable("ram", m.ram)
      putNullable("screen", m.screen)
      putNullable("touch", m.touch)
      put("buy_price", m.buyPrice)
      put("stock", m.stock)
      putNullable("created_at", m.createdAt)
      putNullable("updated_at", m.updatedAt)
      put("deleted", m.deleted)
    }

  fun jsonToModel(j: JSONObject): ModelEntity =
    ModelEntity(
      id = j.getString("id"),
      name = j.optNullableString("name"),
      board = j.optNullableString("board"),
      vendor = j.optNullableString("vendor"),
      cpu = j.optNullableString("cpu"),
      ram = j.optNullableString("ram"),
      screen = j.optNullableString("screen"),
      touch = j.optNullableString("touch"),
      buyPrice = j.optNullableDouble("buy_price") ?: 0.0,
      stock = j.optInt("stock", 0),
      createdAt = j.optNullableString("created_at"),
      updatedAt = j.optNullableString("updated_at"),
      deleted = j.optInt("deleted", 0),
      synced = 1,
    )

  // --- Vendors ---
  fun vendorToJson(v: VendorEntity): JSONObject =
    JSONObject().apply {
      put("id", v.id)
      putNullable("name", v.name)
      putNullable("city", v.city)
      putNullable("phone", v.phone)
      putNullable("notes", v.notes)
      putNullable("created_at", v.createdAt)
      putNullable("updated_at", v.updatedAt)
      put("deleted", v.deleted)
    }

  fun jsonToVendor(j: JSONObject): VendorEntity =
    VendorEntity(
      id = j.getString("id"),
      name = j.optNullableString("name"),
      city = j.optNullableString("city"),
      phone = j.optNullableString("phone"),
      notes = j.optNullableString("notes"),
      createdAt = j.optNullableString("created_at"),
      updatedAt = j.optNullableString("updated_at"),
      deleted = j.optInt("deleted", 0),
      synced = 1,
    )

  // --- Resellers ---
  fun resellerToJson(r: ResellerEntity): JSONObject =
    JSONObject().apply {
      put("id", r.id)
      putNullable("name", r.name)
      putNullable("type", r.type)
      putNullable("city", r.city)
      putNullable("phone", r.phone)
      put("payout_due", r.payoutDue)
      putNullable("old_name", r.oldName)
      putNullable("created_at", r.createdAt)
      putNullable("updated_at", r.updatedAt)
      put("deleted", r.deleted)
    }

  fun jsonToReseller(j: JSONObject): ResellerEntity =
    ResellerEntity(
      id = j.getString("id"),
      name = j.optNullableString("name"),
      type = j.optNullableString("type"),
      city = j.optNullableString("city"),
      phone = j.optNullableString("phone"),
      payoutDue = j.optNullableDouble("payout_due") ?: 0.0,
      oldName = j.optNullableString("old_name"),
      createdAt = j.optNullableString("created_at"),
      updatedAt = j.optNullableString("updated_at"),
      deleted = j.optInt("deleted", 0),
      synced = 1,
    )

  // --- Sales ---
  fun saleToJson(s: SaleEntity): JSONObject =
    JSONObject().apply {
      put("id", s.id)
      putNullable("invoice_no", s.invoiceNo)
      putNullable("model_name", s.modelName)
      putNullable("storage", s.storage)
      putNullable("charger", s.charger)
      putNullable("condition", s.condition)
      putNullable("display", s.display)
      put("category", s.category)
      put("qty", s.qty)
      put("buy_price", s.buyPrice)
      put("sale_price", s.salePrice)
      put("profit", s.profit)
      putNullable("reseller", s.reseller)
      putNullable("reseller_price", s.resellerPrice)
      putNullable("reseller_profit", s.resellerProfit)
      putNullable("customer_name", s.customerName)
      putNullable("phone", s.phone)
      putNullable("city", s.city)
      putNullable("address", s.address)
      putNullable("order_type", s.orderType)
      putNullable("platform", s.platform)
      putNullable("hunter", s.hunter)
      putNullable("payment_method", s.paymentMethod)
      putNullable("payment_status", s.paymentStatus)
      putNullable("courier", s.courier)
      putNullable("tracking_id", s.trackingId)
      putNullable("status", s.status)
      putNullable("confirmation", s.confirmation)
      putNullable("notes", s.notes)
      putNullable("src", s.src)
      putNullable("date", s.date)
      putNullable("created_at", s.createdAt)
      putNullable("updated_at", s.updatedAt)
      put("deleted", s.deleted)
    }

  fun jsonToSale(j: JSONObject): SaleEntity =
    SaleEntity(
      id = j.getString("id"),
      invoiceNo = j.optNullableString("invoice_no"),
      modelName = j.optNullableString("model_name"),
      storage = j.optNullableString("storage"),
      charger = j.optNullableString("charger"),
      condition = j.optNullableString("condition"),
      display = j.optNullableString("display"),
      category = j.optNullableString("category") ?: "chromebook",
      qty = if (j.isNull("qty")) 1 else j.optInt("qty", 1),
      buyPrice = j.optNullableDouble("buy_price") ?: 0.0,
      salePrice = j.optNullableDouble("sale_price") ?: 0.0,
      profit = j.optNullableDouble("profit") ?: 0.0,
      reseller = j.optNullableString("reseller"),
      resellerPrice = j.optNullableDouble("reseller_price"),
      resellerProfit = j.optNullableDouble("reseller_profit"),
      customerName = j.optNullableString("customer_name"),
      phone = j.optNullableString("phone"),
      city = j.optNullableString("city"),
      address = j.optNullableString("address"),
      orderType = j.optNullableString("order_type"),
      platform = j.optNullableString("platform"),
      hunter = j.optNullableString("hunter"),
      paymentMethod = j.optNullableString("payment_method"),
      paymentStatus = j.optNullableString("payment_status"),
      courier = j.optNullableString("courier"),
      trackingId = j.optNullableString("tracking_id"),
      status = j.optNullableString("status"),
      confirmation = j.optNullableString("confirmation"),
      notes = j.optNullableString("notes"),
      src = j.optNullableString("src"),
      date = j.optNullableString("date"),
      createdAt = j.optNullableString("created_at"),
      updatedAt = j.optNullableString("updated_at"),
      deleted = j.optInt("deleted", 0),
      synced = 1,
    )

  // --- Wholesale orders ---
  fun wholesaleOrderToJson(o: WholesaleOrderEntity): JSONObject =
    JSONObject().apply {
      put("id", o.id)
      putNullable("order_no", o.orderNo)
      putNullable("customer_name", o.customerName)
      putNullable("phone", o.phone)
      putNullable("city", o.city)
      putNullable("status", o.status)
      putNullable("payment_status", o.paymentStatus)
      putNullable("payment_method", o.paymentMethod)
      putNullable("hunter", o.hunter)
      putNullable("notes", o.notes)
      putNullable("date", o.date)
      putNullable("src", o.src)
      putNullable("created_at", o.createdAt)
      putNullable("updated_at", o.updatedAt)
      put("deleted", o.deleted)
    }

  fun jsonToWholesaleOrder(j: JSONObject): WholesaleOrderEntity =
    WholesaleOrderEntity(
      id = j.getString("id"),
      orderNo = j.optNullableString("order_no"),
      customerName = j.optNullableString("customer_name"),
      phone = j.optNullableString("phone"),
      city = j.optNullableString("city"),
      status = j.optNullableString("status"),
      paymentStatus = j.optNullableString("payment_status"),
      paymentMethod = j.optNullableString("payment_method"),
      hunter = j.optNullableString("hunter"),
      notes = j.optNullableString("notes"),
      date = j.optNullableString("date"),
      src = j.optNullableString("src"),
      createdAt = j.optNullableString("created_at"),
      updatedAt = j.optNullableString("updated_at"),
      deleted = j.optInt("deleted", 0),
      synced = 1,
    )

  // --- Wholesale items ---
  fun wholesaleItemToJson(i: WholesaleItemEntity): JSONObject =
    JSONObject().apply {
      put("id", i.id)
      put("order_id", i.orderId)
      putNullable("model_name", i.modelName)
      put("qty", i.qty)
      put("buy_price", i.buyPrice)
      put("sale_price", i.salePrice)
      putNullable("storage", i.storage)
      putNullable("profit", i.profit)
      putNullable("updated_at", i.updatedAt)
      put("deleted", i.deleted)
    }

  fun jsonToWholesaleItem(j: JSONObject): WholesaleItemEntity =
    WholesaleItemEntity(
      id = j.getString("id"),
      orderId = j.getString("order_id"),
      modelName = j.optNullableString("model_name"),
      qty = if (j.isNull("qty")) 1 else j.optInt("qty", 1),
      buyPrice = j.optNullableDouble("buy_price") ?: 0.0,
      salePrice = j.optNullableDouble("sale_price") ?: 0.0,
      storage = j.optNullableString("storage"),
      profit = j.optNullableDouble("profit"),
      updatedAt = j.optNullableString("updated_at"),
      deleted = j.optInt("deleted", 0),
      synced = 1,
    )

  // --- Payments ---
  fun paymentToJson(p: PaymentEntity): JSONObject =
    JSONObject().apply {
      put("id", p.id)
      put("kind", p.kind)
      put("amount", p.amount)
      putNullable("date", p.date)
      putNullable("party", p.party)
      putNullable("category", p.category)
      putNullable("method", p.method)
      putNullable("reference", p.reference)
      putNullable("notes", p.notes)
      putNullable("sale_id", p.saleId)
      putNullable("order_id", p.orderId)
      putNullable("created_by", p.createdBy)
      putNullable("created_at", p.createdAt)
      putNullable("updated_at", p.updatedAt)
      put("deleted", p.deleted)
    }

  fun jsonToPayment(j: JSONObject): PaymentEntity =
    PaymentEntity(
      id = j.getString("id"),
      kind = j.optNullableString("kind") ?: "out",
      amount = j.optNullableDouble("amount") ?: 0.0,
      date = j.optNullableString("date"),
      party = j.optNullableString("party"),
      category = j.optNullableString("category"),
      method = j.optNullableString("method"),
      reference = j.optNullableString("reference"),
      notes = j.optNullableString("notes"),
      saleId = j.optNullableString("sale_id"),
      orderId = j.optNullableString("order_id"),
      createdBy = j.optNullableString("created_by"),
      createdAt = j.optNullableString("created_at"),
      updatedAt = j.optNullableString("updated_at"),
      deleted = j.optInt("deleted", 0),
      synced = 1,
    )

  // --- Users ---
  fun userToJson(u: UserEntity): JSONObject =
    JSONObject().apply {
      put("id", u.id)
      putNullable("name", u.name)
      putNullable("pin_hash", u.pinHash)
      putNullable("role", u.role)
      putNullable("permissions", u.permissions)
      putNullable("created_at", u.createdAt)
      putNullable("updated_at", u.updatedAt)
      put("deleted", u.deleted)
    }

  fun jsonToUser(j: JSONObject): UserEntity =
    UserEntity(
      id = j.getString("id"),
      name = j.optNullableString("name"),
      pinHash = j.optNullableString("pin_hash"),
      role = j.optNullableString("role"),
      permissions = j.optNullableString("permissions"),
      createdAt = j.optNullableString("created_at"),
      updatedAt = j.optNullableString("updated_at"),
      deleted = j.optInt("deleted", 0),
      synced = 1,
    )

  // --- Audit log ---
  fun auditToJson(a: AuditLogEntity): JSONObject =
    JSONObject().apply {
      put("gid", a.gid)
      putNullable("user_id", a.userId)
      putNullable("user_name", a.userName)
      putNullable("action", a.action)
      putNullable("entity", a.entity)
      putNullable("entity_id", a.entityId)
      putNullable("snapshot", a.snapshot)
      putNullable("at", a.at)
    }

  fun jsonToAudit(j: JSONObject): AuditLogEntity =
    AuditLogEntity(
      gid = j.getString("gid"),
      userId = j.optNullableString("user_id"),
      userName = j.optNullableString("user_name"),
      action = j.optNullableString("action"),
      entity = j.optNullableString("entity"),
      entityId = j.optNullableString("entity_id"),
      snapshot = j.optNullableString("snapshot"),
      at = j.optNullableString("at"),
      synced = 1,
    )

  // --- App settings ---
  fun appSettingToJson(s: AppSettingEntity): JSONObject =
    JSONObject().apply {
      put("key", s.key)
      putNullable("value", s.value)
      putNullable("updated_at", s.updatedAt)
    }

  fun jsonToAppSetting(j: JSONObject): AppSettingEntity =
    AppSettingEntity(
      key = j.getString("key"),
      value = j.optNullableString("value"),
      updatedAt = j.optNullableString("updated_at"),
      synced = 1,
    )
}
