package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
  entities = [
    ModelEntity::class,
    VendorEntity::class,
    ResellerEntity::class,
    SaleEntity::class,
    WholesaleOrderEntity::class,
    WholesaleItemEntity::class,
    PaymentEntity::class,
    UserEntity::class,
    AuditLogEntity::class,
    AppSettingEntity::class,
    LocalSettingEntity::class,
  ],
  version = 1,
  exportSchema = false,
)
abstract class DealHeavenDatabase : RoomDatabase() {
  abstract fun saleDao(): SaleDao
  abstract fun wholesaleOrderDao(): WholesaleOrderDao
  abstract fun wholesaleItemDao(): WholesaleItemDao
  abstract fun resellerDao(): ResellerDao
  abstract fun modelDao(): ModelDao
  abstract fun vendorDao(): VendorDao
  abstract fun paymentDao(): PaymentDao
  abstract fun userDao(): UserDao
  abstract fun auditLogDao(): AuditLogDao
  abstract fun settingsDao(): SettingsDao

  companion object {
    @Volatile private var instance: DealHeavenDatabase? = null

    fun getInstance(context: Context): DealHeavenDatabase =
      instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
              context.applicationContext,
              DealHeavenDatabase::class.java,
              "deal_heaven.db",
            ).build().also { instance = it }
        }
  }
}
