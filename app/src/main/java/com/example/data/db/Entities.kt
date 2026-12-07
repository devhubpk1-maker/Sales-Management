package com.example.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "models")
data class ModelEntity(
  @PrimaryKey val id: String,
  val name: String? = null,
  val board: String? = null,
  val vendor: String? = null,
  val cpu: String? = null,
  val ram: String? = null,
  val screen: String? = null,
  val touch: String? = null,
  @ColumnInfo(name = "buy_price") val buyPrice: Double = 0.0,
  val stock: Int = 0,
  @ColumnInfo(name = "created_at") val createdAt: String? = null,
  @ColumnInfo(name = "updated_at") val updatedAt: String? = null,
  val deleted: Int = 0,
  val synced: Int = 0,
)

@Entity(tableName = "vendors")
data class VendorEntity(
  @PrimaryKey val id: String,
  val name: String? = null,
  val city: String? = null,
  val phone: String? = null,
  val notes: String? = null,
  @ColumnInfo(name = "created_at") val createdAt: String? = null,
  @ColumnInfo(name = "updated_at") val updatedAt: String? = null,
  val deleted: Int = 0,
  val synced: Int = 0,
)

@Entity(tableName = "resellers")
data class ResellerEntity(
  @PrimaryKey val id: String,
  val name: String? = null,
  val type: String? = null,
  val city: String? = null,
  val phone: String? = null,
  @ColumnInfo(name = "payout_due") val payoutDue: Double = 0.0,
  @ColumnInfo(name = "old_name") val oldName: String? = null,
  @ColumnInfo(name = "created_at") val createdAt: String? = null,
  @ColumnInfo(name = "updated_at") val updatedAt: String? = null,
  val deleted: Int = 0,
  val synced: Int = 0,
)

@Entity(
  tableName = "sales",
  indices = [Index("date"), Index("invoice_no"), Index("reseller")],
)
data class SaleEntity(
  @PrimaryKey val id: String,
  @ColumnInfo(name = "invoice_no") val invoiceNo: String? = null,
  @ColumnInfo(name = "model_name") val modelName: String? = null,
  val storage: String? = null,
  val charger: String? = null,
  val condition: String? = null,
  val display: String? = null,
  val category: String = "chromebook",
  val qty: Int = 1,
  @ColumnInfo(name = "buy_price") val buyPrice: Double = 0.0,
  @ColumnInfo(name = "sale_price") val salePrice: Double = 0.0,
  val profit: Double = 0.0,
  val reseller: String? = null,
  @ColumnInfo(name = "reseller_price") val resellerPrice: Double? = null,
  @ColumnInfo(name = "reseller_profit") val resellerProfit: Double? = null,
  @ColumnInfo(name = "customer_name") val customerName: String? = null,
  val phone: String? = null,
  val city: String? = null,
  val address: String? = null,
  @ColumnInfo(name = "order_type") val orderType: String? = null,
  val platform: String? = null,
  val hunter: String? = null,
  @ColumnInfo(name = "payment_method") val paymentMethod: String? = null,
  @ColumnInfo(name = "payment_status") val paymentStatus: String? = null,
  val courier: String? = null,
  @ColumnInfo(name = "tracking_id") val trackingId: String? = null,
  val status: String? = null,
  val confirmation: String? = null,
  val notes: String? = null,
  val src: String? = null,
  val date: String? = null,
  @ColumnInfo(name = "created_at") val createdAt: String? = null,
  @ColumnInfo(name = "updated_at") val updatedAt: String? = null,
  val deleted: Int = 0,
  val synced: Int = 0,
)

@Entity(tableName = "wholesale_orders", indices = [Index("date")])
data class WholesaleOrderEntity(
  @PrimaryKey val id: String,
  @ColumnInfo(name = "order_no") val orderNo: String? = null,
  @ColumnInfo(name = "customer_name") val customerName: String? = null,
  val phone: String? = null,
  val city: String? = null,
  val status: String? = null,
  @ColumnInfo(name = "payment_status") val paymentStatus: String? = null,
  @ColumnInfo(name = "payment_method") val paymentMethod: String? = null,
  val hunter: String? = null,
  val notes: String? = null,
  val date: String? = null,
  val src: String? = null,
  @ColumnInfo(name = "created_at") val createdAt: String? = null,
  @ColumnInfo(name = "updated_at") val updatedAt: String? = null,
  val deleted: Int = 0,
  val synced: Int = 0,
)

@Entity(tableName = "wholesale_items", indices = [Index("order_id")])
data class WholesaleItemEntity(
  @PrimaryKey val id: String,
  @ColumnInfo(name = "order_id") val orderId: String,
  @ColumnInfo(name = "model_name") val modelName: String? = null,
  val qty: Int = 1,
  @ColumnInfo(name = "buy_price") val buyPrice: Double = 0.0,
  @ColumnInfo(name = "sale_price") val salePrice: Double = 0.0,
  val storage: String? = null,
  val profit: Double? = null,
  @ColumnInfo(name = "updated_at") val updatedAt: String? = null,
  val deleted: Int = 0,
  val synced: Int = 0,
)

@Entity(tableName = "payments", indices = [Index("date")])
data class PaymentEntity(
  @PrimaryKey val id: String,
  val kind: String = "out",
  val amount: Double = 0.0,
  val date: String? = null,
  val party: String? = null,
  val category: String? = null,
  val method: String? = null,
  val reference: String? = null,
  val notes: String? = null,
  @ColumnInfo(name = "sale_id") val saleId: String? = null,
  @ColumnInfo(name = "order_id") val orderId: String? = null,
  @ColumnInfo(name = "created_by") val createdBy: String? = null,
  @ColumnInfo(name = "created_at") val createdAt: String? = null,
  @ColumnInfo(name = "updated_at") val updatedAt: String? = null,
  val deleted: Int = 0,
  val synced: Int = 0,
)

@Entity(tableName = "users")
data class UserEntity(
  @PrimaryKey val id: String,
  val name: String? = null,
  @ColumnInfo(name = "pin_hash") val pinHash: String? = null,
  val role: String? = null,
  val permissions: String? = null,
  @ColumnInfo(name = "created_at") val createdAt: String? = null,
  @ColumnInfo(name = "updated_at") val updatedAt: String? = null,
  val deleted: Int = 0,
  val synced: Int = 0,
)

@Entity(tableName = "audit_log")
data class AuditLogEntity(
  @PrimaryKey val gid: String,
  @ColumnInfo(name = "user_id") val userId: String? = null,
  @ColumnInfo(name = "user_name") val userName: String? = null,
  val action: String? = null,
  val entity: String? = null,
  @ColumnInfo(name = "entity_id") val entityId: String? = null,
  val snapshot: String? = null,
  val at: String? = null,
  val synced: Int = 0,
)

@Entity(tableName = "app_settings")
data class AppSettingEntity(
  @PrimaryKey val key: String,
  val value: String? = null,
  @ColumnInfo(name = "updated_at") val updatedAt: String? = null,
  val synced: Int = 0,
)

@Entity(tableName = "local_settings")
data class LocalSettingEntity(
  @PrimaryKey val key: String,
  val value: String? = null,
)
