package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SaleDao {
  @Query("SELECT * FROM sales WHERE deleted = 0 ORDER BY date DESC, updated_at DESC")
  fun observeAll(): Flow<List<SaleEntity>>

  @Query("SELECT * FROM sales WHERE deleted = 0 ORDER BY date DESC, updated_at DESC")
  suspend fun list(): List<SaleEntity>

  @Query("SELECT * FROM sales WHERE synced = 0")
  suspend fun listUnsynced(): List<SaleEntity>

  @Query("SELECT * FROM sales WHERE id = :id LIMIT 1")
  suspend fun get(id: String): SaleEntity?

  @Query(
    "SELECT * FROM sales WHERE deleted = 0 AND (id = :key OR invoice_no = :key) ORDER BY updated_at DESC LIMIT 1",
  )
  fun observeByIdOrInvoiceNo(key: String): Flow<SaleEntity?>

  @Query(
    "SELECT * FROM sales WHERE deleted = 0 AND (id = :key OR invoice_no = :key) ORDER BY updated_at DESC LIMIT 1",
  )
  suspend fun getByIdOrInvoiceNo(key: String): SaleEntity?

  @Query("SELECT invoice_no FROM sales WHERE invoice_no IS NOT NULL AND invoice_no LIKE 'DHM-%'")
  suspend fun listDhmInvoiceNumbers(): List<String>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(item: SaleEntity)

  @Query(
    "UPDATE sales SET synced = 1 WHERE id = :id AND ((updated_at IS NULL AND :updatedAt IS NULL) OR updated_at = :updatedAt)",
  )
  suspend fun markSyncedIfUnchanged(id: String, updatedAt: String?)

  @Query("UPDATE sales SET deleted = 1, updated_at = :updatedAt, synced = 0 WHERE id = :id")
  suspend fun softDelete(id: String, updatedAt: String)
}

@Dao
interface WholesaleOrderDao {
  @Query("SELECT * FROM wholesale_orders WHERE deleted = 0 ORDER BY date DESC, updated_at DESC")
  fun observeAll(): Flow<List<WholesaleOrderEntity>>

  @Query("SELECT * FROM wholesale_orders WHERE deleted = 0 ORDER BY date DESC, updated_at DESC")
  suspend fun list(): List<WholesaleOrderEntity>

  @Query("SELECT * FROM wholesale_orders WHERE synced = 0")
  suspend fun listUnsynced(): List<WholesaleOrderEntity>

  @Query("SELECT * FROM wholesale_orders WHERE id = :id LIMIT 1")
  suspend fun get(id: String): WholesaleOrderEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(item: WholesaleOrderEntity)

  @Query(
    "UPDATE wholesale_orders SET synced = 1 WHERE id = :id AND ((updated_at IS NULL AND :updatedAt IS NULL) OR updated_at = :updatedAt)",
  )
  suspend fun markSyncedIfUnchanged(id: String, updatedAt: String?)

  @Query(
    "UPDATE wholesale_orders SET deleted = 1, updated_at = :updatedAt, synced = 0 WHERE id = :id",
  )
  suspend fun softDelete(id: String, updatedAt: String)
}

@Dao
interface WholesaleItemDao {
  @Query("SELECT * FROM wholesale_items WHERE deleted = 0")
  fun observeAll(): Flow<List<WholesaleItemEntity>>

  @Query("SELECT * FROM wholesale_items WHERE deleted = 0")
  suspend fun listAll(): List<WholesaleItemEntity>

  @Query("SELECT * FROM wholesale_items WHERE synced = 0")
  suspend fun listUnsynced(): List<WholesaleItemEntity>

  @Query("SELECT * FROM wholesale_items WHERE order_id = :orderId AND deleted = 0")
  suspend fun listByOrder(orderId: String): List<WholesaleItemEntity>

  @Query("SELECT * FROM wholesale_items WHERE id = :id LIMIT 1")
  suspend fun get(id: String): WholesaleItemEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(item: WholesaleItemEntity)

  @Query(
    "UPDATE wholesale_items SET synced = 1 WHERE id = :id AND ((updated_at IS NULL AND :updatedAt IS NULL) OR updated_at = :updatedAt)",
  )
  suspend fun markSyncedIfUnchanged(id: String, updatedAt: String?)

  @Query(
    "UPDATE wholesale_items SET deleted = 1, updated_at = :updatedAt, synced = 0 WHERE id = :id",
  )
  suspend fun softDelete(id: String, updatedAt: String)

  @Query(
    "UPDATE wholesale_items SET deleted = 1, updated_at = :updatedAt, synced = 0 WHERE order_id = :orderId AND deleted = 0",
  )
  suspend fun softDeleteByOrder(orderId: String, updatedAt: String)
}

@Dao
interface ResellerDao {
  @Query("SELECT * FROM resellers WHERE deleted = 0 ORDER BY name ASC")
  fun observeAll(): Flow<List<ResellerEntity>>

  @Query("SELECT * FROM resellers WHERE deleted = 0 ORDER BY name ASC")
  suspend fun list(): List<ResellerEntity>

  @Query("SELECT * FROM resellers WHERE synced = 0")
  suspend fun listUnsynced(): List<ResellerEntity>

  @Query("SELECT * FROM resellers WHERE id = :id LIMIT 1")
  suspend fun get(id: String): ResellerEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(item: ResellerEntity)

  @Query(
    "UPDATE resellers SET synced = 1 WHERE id = :id AND ((updated_at IS NULL AND :updatedAt IS NULL) OR updated_at = :updatedAt)",
  )
  suspend fun markSyncedIfUnchanged(id: String, updatedAt: String?)

  @Query("UPDATE resellers SET deleted = 1, updated_at = :updatedAt, synced = 0 WHERE id = :id")
  suspend fun softDelete(id: String, updatedAt: String)
}

@Dao
interface ModelDao {
  @Query("SELECT * FROM models WHERE deleted = 0 ORDER BY name ASC")
  fun observeAll(): Flow<List<ModelEntity>>

  @Query("SELECT * FROM models WHERE deleted = 0 ORDER BY name ASC")
  suspend fun list(): List<ModelEntity>

  @Query("SELECT * FROM models WHERE synced = 0")
  suspend fun listUnsynced(): List<ModelEntity>

  @Query("SELECT * FROM models WHERE id = :id LIMIT 1")
  suspend fun get(id: String): ModelEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(item: ModelEntity)

  @Query(
    "UPDATE models SET synced = 1 WHERE id = :id AND ((updated_at IS NULL AND :updatedAt IS NULL) OR updated_at = :updatedAt)",
  )
  suspend fun markSyncedIfUnchanged(id: String, updatedAt: String?)

  @Query("UPDATE models SET deleted = 1, updated_at = :updatedAt, synced = 0 WHERE id = :id")
  suspend fun softDelete(id: String, updatedAt: String)
}

@Dao
interface VendorDao {
  @Query("SELECT * FROM vendors WHERE deleted = 0 ORDER BY name ASC")
  fun observeAll(): Flow<List<VendorEntity>>

  @Query("SELECT * FROM vendors WHERE deleted = 0 ORDER BY name ASC")
  suspend fun list(): List<VendorEntity>

  @Query("SELECT * FROM vendors WHERE synced = 0")
  suspend fun listUnsynced(): List<VendorEntity>

  @Query("SELECT * FROM vendors WHERE id = :id LIMIT 1")
  suspend fun get(id: String): VendorEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(item: VendorEntity)

  @Query(
    "UPDATE vendors SET synced = 1 WHERE id = :id AND ((updated_at IS NULL AND :updatedAt IS NULL) OR updated_at = :updatedAt)",
  )
  suspend fun markSyncedIfUnchanged(id: String, updatedAt: String?)

  @Query("UPDATE vendors SET deleted = 1, updated_at = :updatedAt, synced = 0 WHERE id = :id")
  suspend fun softDelete(id: String, updatedAt: String)
}

@Dao
interface PaymentDao {
  @Query("SELECT * FROM payments WHERE deleted = 0 ORDER BY date DESC, updated_at DESC")
  fun observeAll(): Flow<List<PaymentEntity>>

  @Query("SELECT * FROM payments WHERE deleted = 0 ORDER BY date DESC, updated_at DESC")
  suspend fun list(): List<PaymentEntity>

  @Query("SELECT * FROM payments WHERE synced = 0")
  suspend fun listUnsynced(): List<PaymentEntity>

  @Query("SELECT * FROM payments WHERE id = :id LIMIT 1")
  suspend fun get(id: String): PaymentEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(item: PaymentEntity)

  @Query(
    "UPDATE payments SET synced = 1 WHERE id = :id AND ((updated_at IS NULL AND :updatedAt IS NULL) OR updated_at = :updatedAt)",
  )
  suspend fun markSyncedIfUnchanged(id: String, updatedAt: String?)

  @Query("UPDATE payments SET deleted = 1, updated_at = :updatedAt, synced = 0 WHERE id = :id")
  suspend fun softDelete(id: String, updatedAt: String)
}

@Dao
interface UserDao {
  @Query("SELECT * FROM users WHERE deleted = 0 ORDER BY name ASC")
  fun observeAll(): Flow<List<UserEntity>>

  @Query("SELECT * FROM users WHERE deleted = 0 ORDER BY name ASC")
  suspend fun list(): List<UserEntity>

  @Query("SELECT * FROM users WHERE synced = 0")
  suspend fun listUnsynced(): List<UserEntity>

  @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
  suspend fun get(id: String): UserEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(item: UserEntity)

  @Query(
    "UPDATE users SET synced = 1 WHERE id = :id AND ((updated_at IS NULL AND :updatedAt IS NULL) OR updated_at = :updatedAt)",
  )
  suspend fun markSyncedIfUnchanged(id: String, updatedAt: String?)
}

@Dao
interface AuditLogDao {
  @Query("SELECT * FROM audit_log ORDER BY at DESC")
  fun observeAll(): Flow<List<AuditLogEntity>>

  @Query("SELECT * FROM audit_log WHERE synced = 0")
  suspend fun listUnsynced(): List<AuditLogEntity>

  @Query("SELECT * FROM audit_log WHERE gid = :gid LIMIT 1")
  suspend fun get(gid: String): AuditLogEntity?

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertIfAbsent(item: AuditLogEntity)

  @Query("UPDATE audit_log SET synced = 1 WHERE gid = :gid")
  suspend fun markSynced(gid: String)
}

@Dao
interface SettingsDao {
  @Query("SELECT * FROM app_settings")
  suspend fun listAppSettings(): List<AppSettingEntity>

  @Query("SELECT * FROM app_settings WHERE synced = 0")
  suspend fun listUnsyncedAppSettings(): List<AppSettingEntity>

  @Query("SELECT * FROM app_settings WHERE `key` = :key LIMIT 1")
  fun observeAppSetting(key: String): Flow<AppSettingEntity?>

  @Query("SELECT * FROM app_settings WHERE `key` = :key LIMIT 1")
  suspend fun getAppSetting(key: String): AppSettingEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAppSetting(item: AppSettingEntity)

  @Query(
    "UPDATE app_settings SET synced = 1 WHERE `key` = :key AND ((updated_at IS NULL AND :updatedAt IS NULL) OR updated_at = :updatedAt)",
  )
  suspend fun markAppSettingSyncedIfUnchanged(key: String, updatedAt: String?)

  @Query("SELECT * FROM local_settings")
  fun observeLocalSettings(): Flow<List<LocalSettingEntity>>

  @Query("SELECT * FROM local_settings")
  suspend fun listLocalSettings(): List<LocalSettingEntity>

  @Query("SELECT value FROM local_settings WHERE `key` = :key LIMIT 1")
  suspend fun getLocalSetting(key: String): String?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertLocalSetting(item: LocalSettingEntity)

  @Query("DELETE FROM local_settings WHERE `key` LIKE 'sync_cursor_%'")
  suspend fun clearSyncCursors()
}
