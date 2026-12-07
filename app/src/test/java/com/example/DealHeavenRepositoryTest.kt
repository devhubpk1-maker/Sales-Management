package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.DealHeavenRepository
import com.example.data.db.DealHeavenDatabase
import com.example.data.db.ModelEntity
import com.example.data.db.PaymentEntity
import com.example.data.db.ResellerEntity
import com.example.data.db.SaleEntity
import com.example.data.db.VendorEntity
import com.example.data.db.WholesaleItemEntity
import com.example.data.db.WholesaleOrderEntity
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DealHeavenRepositoryTest {
  private lateinit var db: DealHeavenDatabase
  private var currentClock = 1796515200000L // 2026-12-06T00:00:00.000Z
  private lateinit var repo: DealHeavenRepository

  @Before
  fun setUp() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    db = Room.inMemoryDatabaseBuilder(context, DealHeavenDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    repo = DealHeavenRepository(db, clock = { currentClock })
  }

  @After
  fun tearDown() {
    db.close()
  }

  @Test
  fun salesCrud_setsUpdatedAtAndSyncedZeroAndSoftDeletes() = runTest {
    val added =
      repo.addSale(
        SaleEntity(
          id = "",
          invoiceNo = "DHM-0001",
          modelName = "HP G8",
          salePrice = 11500.0,
          profit = 3500.0,
          status = "delivered",
        ),
      )

    assertTrue(added.id.startsWith("x"))
    assertEquals(0, added.synced)
    assertEquals(0, added.deleted)
    assertEquals("2026-12-06T00:00:00.000Z", added.updatedAt)

    // Simulate synced = 1, then update and verify synced resets to 0 and updatedAt advances
    db.saleDao().upsert(added.copy(synced = 1))
    currentClock += 5_000L
    val updated = repo.updateSale(added.copy(synced = 1, salePrice = 12000.0, profit = 4000.0))
    assertEquals(0, updated.synced)
    assertEquals("2026-12-06T00:00:05.000Z", updated.updatedAt)
    assertEquals(1, repo.listSales().size)
    assertEquals(12000.0, repo.getSale(added.id)?.salePrice ?: 0.0, 0.001)

    // Soft-delete excludes from listSales() but retains row with deleted=1, synced=0
    currentClock += 5_000L
    repo.softDeleteSale(added.id)
    assertEquals(0, repo.listSales().size)
    val rawDeleted = repo.getSale(added.id)
    assertNotNull(rawDeleted)
    assertEquals(1, rawDeleted?.deleted)
    assertEquals(0, rawDeleted?.synced)
    assertEquals("2026-12-06T00:00:10.000Z", rawDeleted?.updatedAt)
  }

  @Test
  fun wholesaleOrdersAndItems_crudAndCascadeSoftDelete() = runTest {
    val (order, items) =
      repo.addWholesaleOrder(
        order = WholesaleOrderEntity(id = "", orderNo = "WH-101", customerName = "Farrukh Abbas", status = "delivered"),
        items = listOf(
          WholesaleItemEntity(id = "", orderId = "", modelName = "Dell 3100", qty = 3, buyPrice = 7000.0, salePrice = 9500.0),
        ),
      )

    assertEquals(1, repo.listWholesaleOrders().size)
    assertEquals(1, repo.listWholesaleItems(order.id).size)
    assertEquals(0, order.synced)
    assertEquals(0, items.first().synced)

    currentClock += 2_000L
    repo.updateWholesaleItem(items.first().copy(qty = 4))
    assertEquals(4, repo.listWholesaleItems(order.id).first().qty)

    currentClock += 2_000L
    repo.softDeleteWholesaleOrder(order.id)
    assertEquals(0, repo.listWholesaleOrders().size)
    assertEquals(0, repo.listWholesaleItems(order.id).size)
    assertEquals(1, repo.getWholesaleOrder(order.id)?.deleted)
    assertEquals(1, repo.getWholesaleItem(items.first().id)?.deleted)
  }

  @Test
  fun resellersModelsVendorsPaymentsAndLocalSettings_crud() = runTest {
    val reseller = repo.addReseller(ResellerEntity(id = "", name = "Aisar Trader", city = "Lahore"))
    val model = repo.addModel(ModelEntity(id = "", name = "Lenovo 14w", buyPrice = 15000.0, stock = 4))
    val vendor = repo.addVendor(VendorEntity(id = "", name = "Asad Lot", city = "Lahore"))
    val payment = repo.addPayment(PaymentEntity(id = "", kind = "in", amount = 21500.0, party = "Shahzad"))

    assertEquals(1, repo.listResellers().size)
    assertEquals(1, repo.listModels().size)
    assertEquals(1, repo.listVendors().size)
    assertEquals(1, repo.listPayments().size)

    currentClock += 1_000L
    repo.updateReseller(reseller.copy(payoutDue = 5000.0))
    repo.updateModel(model.copy(stock = 3))
    repo.updateVendor(vendor.copy(phone = "0300-1234567"))
    repo.updatePayment(payment.copy(notes = "Verified"))

    assertEquals(5000.0, repo.getReseller(reseller.id)?.payoutDue ?: 0.0, 0.001)
    assertEquals(3, repo.getModel(model.id)?.stock)
    assertEquals("0300-1234567", repo.getVendor(vendor.id)?.phone)
    assertEquals("Verified", repo.getPayment(payment.id)?.notes)

    repo.softDeleteReseller(reseller.id)
    repo.softDeleteModel(model.id)
    repo.softDeleteVendor(vendor.id)
    repo.softDeletePayment(payment.id)

    assertEquals(0, repo.listResellers().size)
    assertEquals(0, repo.listModels().size)
    assertEquals(0, repo.listVendors().size)
    assertEquals(0, repo.listPayments().size)

    repo.setLocalSetting("sync_cursor_sales", "2026-12-06T00:00:00.000Z")
    assertEquals("2026-12-06T00:00:00.000Z", repo.getLocalSetting("sync_cursor_sales"))
  }
}
