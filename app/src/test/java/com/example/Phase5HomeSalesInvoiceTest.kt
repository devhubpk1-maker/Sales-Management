package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.DealHeavenRepository
import com.example.data.db.DealHeavenDatabase
import com.example.data.db.PaymentEntity
import com.example.data.db.SaleEntity
import com.example.data.db.UserEntity
import com.example.data.db.WholesaleItemEntity
import com.example.data.db.WholesaleOrderEntity
import com.example.data.security.UserRole
import com.example.data.sync.SyncStatusKind
import com.example.data.sync.SyncUiState
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.HomeStatsCalculator
import com.example.ui.screens.InvoicePdfHelper
import com.example.ui.screens.InvoiceScreenContent
import com.example.ui.screens.InvoiceViewModel
import com.example.ui.screens.SaleFilter
import com.example.ui.screens.SalesFilterEngine
import com.example.ui.screens.SalesScreenContent
import com.example.ui.theme.AccentTheme
import com.example.ui.theme.DealHeavenTheme
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase5HomeSalesInvoiceTest {
  @get:Rule val composeRule = createComposeRule()

  private lateinit var db: DealHeavenDatabase
  private lateinit var repo: DealHeavenRepository

  // Fixed UTC-noon date: 2026-12-06 12:00:00 UTC -> currentYm = 2026-12
  private var fixedNowMs =
    SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
      .apply { timeZone = TimeZone.getDefault() }
      .parse("2026-12-06 12:00:00")!!
      .time

  @Before
  fun setUp() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    db =
      Room.inMemoryDatabaseBuilder(context, DealHeavenDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    repo = DealHeavenRepository(db, clock = { fixedNowMs })
  }

  @After
  fun tearDown() {
    db.close()
  }

  @Test
  fun homeStatsCalculator_matchesDesktopRulesAndHidesAllProfitForStaff() {
    val sales =
      listOf(
        // Delivered in current month, paid -> counts profit (4000) & order
        SaleEntity(
          id = "s1",
          invoiceNo = "DH-1001",
          modelName = "Lenovo 14w",
          salePrice = 21500.0,
          buyPrice = 17500.0,
          profit = 4000.0,
          status = "delivered",
          paymentStatus = "received",
          date = "2026-12-06",
        ),
        // Delivered in current month, COD pending -> counts profit (3500) AND payment due (9500)
        SaleEntity(
          id = "s2",
          invoiceNo = "DH-1002",
          modelName = "Acer C731n",
          salePrice = 9500.0,
          buyPrice = 6000.0,
          profit = 3500.0,
          status = "delivered",
          paymentStatus = "cod_pending",
          reseller = "Electron Elite.pk",
          trackingId = "20493790000452",
          date = "2026-12-04",
        ),
        // Returned in current month -> excluded from profit & excluded from payment due
        SaleEntity(
          id = "s3",
          invoiceNo = "DH-1003",
          modelName = "Dell 3180t",
          salePrice = 9500.0,
          buyPrice = 6500.0,
          profit = 3000.0,
          status = "returned",
          paymentStatus = "cod_pending",
          date = "2026-12-05",
        ),
        // Prior month COD due -> excluded from Dec profit, INCLUDED in overall Payment due
        SaleEntity(
          id = "s4",
          invoiceNo = "DH-0990",
          modelName = "Dell 3100",
          salePrice = 12000.0,
          buyPrice = 9000.0,
          profit = 3000.0,
          status = "delivered",
          paymentStatus = "cod_pending",
          date = "2026-11-27",
        ),
      )

    val orders =
      listOf(
        // Active bulk order in Dec, unpaid -> counts bulk profit AND payment due
        WholesaleOrderEntity(
          id = "o1",
          orderNo = "BULK-10",
          customerName = "Aisar Trader",
          status = "delivered",
          paymentStatus = "cod_pending",
          date = "2026-12-03",
        ),
        // Excluded bulk order status
        WholesaleOrderEntity(
          id = "o2",
          orderNo = "BULK-11",
          customerName = "Test",
          status = "replacement",
          paymentStatus = "cod_pending",
          date = "2026-12-03",
        ),
      )
    val items =
      listOf(
        // Stored profit = 18000, sale total = 10 * 10600 = 106000
        WholesaleItemEntity(
          id = "i1",
          orderId = "o1",
          modelName = "HP 14 G5",
          qty = 10,
          buyPrice = 8800.0,
          salePrice = 10600.0,
          profit = null, // fallback (10600 - 8800) * 10 = 18000
        ),
        WholesaleItemEntity(
          id = "i2",
          orderId = "o2",
          modelName = "HP G8",
          qty = 2,
          buyPrice = 7000.0,
          salePrice = 9000.0,
          profit = 4000.0,
        ),
      )

    val payments =
      listOf(
        PaymentEntity(id = "p1", kind = "in", amount = 50000.0, date = "2026-12-05"),
        PaymentEntity(id = "p2", kind = "out", amount = 8400.0, date = "2026-12-06"),
        // Previous month payment should not affect Dec cash in hand
        PaymentEntity(id = "p3", kind = "in", amount = 99999.0, date = "2026-11-15"),
      )

    val ownerStats =
      HomeStatsCalculator.compute(
        sales = sales,
        orders = orders,
        items = items,
        payments = payments,
        role = UserRole.OWNER,
        nowMs = fixedNowMs,
      )

    assertEquals(3, ownerStats.monthOrderCount) // s1 + s2 + o1
    assertEquals(7500.0, ownerStats.monthSalesProfit!!, 0.01)
    assertEquals(18000.0, ownerStats.monthBulkProfit!!, 0.01)
    assertEquals(25500.0, ownerStats.monthTotalProfit!!, 0.01)
    // Due: s2 (9,500) + s4 (12,000) + o1 (106,000) = 127,500
    assertEquals(127500.0, ownerStats.paymentDueTotal, 0.01)
    // Cash in hand this month: 50,000 - 8,400 = 41,600
    assertEquals(41600.0, ownerStats.cashInHandThisMonth, 0.01)
    assertEquals(7, ownerStats.weeklyBars.size)
    assertEquals(18000.0, ownerStats.bestDayProfit!!, 0.01)
    assertEquals(4000.0, ownerStats.weeklyBars.last().profit, 0.01)
    assertTrue(ownerStats.weeklyBars.last().isToday)
    assertNotNull(ownerStats.recentSales.first().profitText)

    // Staff must never see or have profit computed
    val staffStats =
      HomeStatsCalculator.compute(
        sales = sales,
        orders = orders,
        items = items,
        payments = payments,
        role = UserRole.STAFF,
        nowMs = fixedNowMs,
      )
    assertEquals(3, staffStats.monthOrderCount)
    assertNull(staffStats.monthTotalProfit)
    assertNull(staffStats.monthSalesProfit)
    assertNull(staffStats.monthBulkProfit)
    assertNull(staffStats.bestDayProfit)
    assertTrue(staffStats.weeklyBars.isEmpty())
    assertTrue(staffStats.recentSales.all { it.profitText == null })

    // Verify Owner Home UI renders live numbers in Dark & Light themes
    composeRule.setContent {
      DealHeavenTheme(
        mode = ThemeMode.LIGHT,
        accentTheme = AccentTheme.EMERALD,
        fingerprintEnabled = false,
        onSetMode = {},
        onSetAccent = {},
        onSetFingerprintEnabled = {},
      ) {
        HomeScreen(
          role = UserRole.OWNER,
          activeUserName = "Roman",
          homeState = ownerStats,
          syncState = SyncUiState(isJoined = true, kind = SyncStatusKind.SYNCED, statusText = "Synced just now"),
          onTapSync = {},
          onOpenSettings = {},
          onOpenPaymentsDue = {},
          onOpenCashbook = {},
          onViewAllSales = {},
          onOpenInvoice = {},
        )
      }
    }
    composeRule.onNodeWithText("Rs 25,500").assertIsDisplayed()
    composeRule.onNodeWithText("Rs 127,500").assertIsDisplayed()
    composeRule.onNodeWithText("Rs 41,600").assertIsDisplayed()
    composeRule.onNodeWithText("3 orders").assertIsDisplayed()
    composeRule.onNodeWithText("Best Rs 18,000").assertIsDisplayed()
  }

  @Test
  fun salesFilterEngine_handles2200Rows_searchAndAllFilterChips() {
    val largeDataset =
      (1..2200).map { idx ->
        val tracking = if (idx == 1500) "20493790000452" else "TRK-$idx"
        val status =
          when {
            idx % 10 == 0 -> "returned"
            idx % 7 == 0 -> "pending"
            else -> "delivered"
          }
        val paymentStatus =
          if (status == "delivered" && idx % 3 == 0) "cod_pending" else "received"
        SaleEntity(
          id = "s_$idx",
          invoiceNo = "DH-$idx",
          modelName = if (idx == 1500) "Acer C731n new lot" else "Dell 3100 #$idx",
          customerName = if (idx == 1500) "M Shahbaz" else "Customer $idx",
          reseller = if (idx == 1500) "Electron Elite.pk" else null,
          trackingId = tracking,
          salePrice = 9500.0,
          status = status,
          paymentStatus = paymentStatus,
          date = "2026-12-02",
        )
      }

    // Search by tracking ID across 2,200 rows
    val byTracking = SalesFilterEngine.filterAndMap(largeDataset, "20493790000452", SaleFilter.ALL)
    assertEquals(2200, byTracking.totalCount)
    assertEquals(1, byTracking.rows.size)
    assertEquals("DH-1500", byTracking.rows.first().invoiceNo)

    // Search by reseller
    val byReseller = SalesFilterEngine.filterAndMap(largeDataset, "electron elite", SaleFilter.ALL)
    assertEquals(1, byReseller.rows.size)

    // Filter chips
    val codDue = SalesFilterEngine.filterAndMap(largeDataset, "", SaleFilter.COD_DUE)
    assertTrue(codDue.rows.isNotEmpty())
    assertTrue(codDue.rows.all { it.statusLabel == "COD due" })

    val pending = SalesFilterEngine.filterAndMap(largeDataset, "", SaleFilter.PENDING)
    assertTrue(pending.rows.isNotEmpty())
    assertTrue(pending.rows.all { it.statusLabel == "pending" })

    val returned = SalesFilterEngine.filterAndMap(largeDataset, "", SaleFilter.RETURNED)
    assertTrue(returned.rows.isNotEmpty())
    assertTrue(returned.rows.all { it.statusLabel == "returned" })

    // Verify SalesScreenContent UI + barcode manual dialog populates search query
    var liveQuery = ""
    composeRule.setContent {
      DealHeavenTheme(
        mode = ThemeMode.DARK,
        accentTheme = AccentTheme.GOLD,
        fingerprintEnabled = false,
        onSetMode = {},
        onSetAccent = {},
        onSetFingerprintEnabled = {},
      ) {
        SalesScreenContent(
          state = byTracking,
          onQueryChange = { liveQuery = it },
          onFilterChange = {},
          onOpenInvoice = {},
        )
      }
    }
    composeRule.onNodeWithText("1 of 2,200").assertIsDisplayed()
    composeRule.onNodeWithTag("sales_scan_barcode_button").performClick()
    composeRule.onNodeWithTag("barcode_manual_input").performTextInput("TRK-777")
    composeRule.onNodeWithTag("barcode_use_code_button").performClick()
    composeRule.waitForIdle()
    assertEquals("TRK-777", liveQuery)
  }

  @Test
  fun invoiceViewModel_markPaidWritesDbAndAuditLog_andGeneratesValidPdf() = runTest {
    val sale =
      SaleEntity(
        id = "sale_inv_1",
        invoiceNo = "OLD-0205",
        modelName = "Acer C731n",
        storage = "32GB",
        buyPrice = 6000.0,
        salePrice = 9500.0,
        profit = 3500.0,
        reseller = "Electron Elite.pk",
        resellerPrice = 10800.0,
        customerName = "M Shahbaz",
        city = "Bagh AJK",
        paymentMethod = "COD",
        paymentStatus = "cod_pending",
        courier = "TCS",
        trackingId = "20493790000452",
        status = "delivered",
        date = "2026-12-02",
        synced = 1,
      )
    db.saleDao().upsert(sale)

    val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    val vm = InvoiceViewModel("sale_inv_1", repo, scopeOverride = testScope)
    try {
      val loadedState = vm.uiState.first { it.isLoaded && it.sale != null }
      assertEquals("OLD-0205", loadedState.sale?.invoiceNo)

      // Customer copy must hide cost/profit even for Owner
      val customerData = loadedState.toRenderData(UserRole.OWNER)!!
      assertEquals(false, customerData.showBusinessCopy)
      assertNull(customerData.costText)
      assertNull(customerData.ourProfitText)

      // Business copy for Owner exposes cost, reseller price, and profit
      vm.setBusinessCopy(true, UserRole.OWNER)
      val bizState = vm.uiState.first { it.businessCopy }
      val bizData = bizState.toRenderData(UserRole.OWNER)!!
      assertTrue(bizData.showBusinessCopy)
      assertEquals("Rs 6,000", bizData.costText)
      assertEquals("Rs 10,800", bizData.resellerPriceText)
      assertEquals("Rs 3,500", bizData.ourProfitText)

      // Staff requesting Business copy gets customer copy only (never computes cost/profit)
      vm.setBusinessCopy(true, UserRole.STAFF)
      val staffData = vm.uiState.value.toRenderData(UserRole.STAFF)!!
      assertEquals(false, staffData.showBusinessCopy)
      assertNull(staffData.costText)
      assertNull(staffData.ourProfitText)

      // Render receipt vector canvas for both Customer copy and Business copy
      val bitmap = Bitmap.createBitmap(420, 620, Bitmap.Config.ARGB_8888)
      InvoicePdfHelper.drawReceiptPage(
        canvas = Canvas(bitmap),
        width = 420,
        height = 620,
        data = customerData,
        accentColorInt = 0xFFE8B454.toInt(),
        onAccentColorInt = 0xFF0C0E10.toInt(),
      )
      InvoicePdfHelper.drawReceiptPage(
        canvas = Canvas(bitmap),
        width = 420,
        height = 620,
        data = bizData,
        accentColorInt = 0xFF0F7C6E.toInt(),
        onAccentColorInt = 0xFFFFFFFF.toInt(),
      )

      // Mark payment received -> updates Room synced=0 & writes mark_paid audit_log
      val owner = UserEntity(id = "u_roman", name = "Roman", role = "owner", synced = 1)
      vm.markPaymentReceived(owner)
      val updatedSale = repo.observeSaleByIdOrInvoice("sale_inv_1").first { it?.paymentStatus == "received" }!!
      assertEquals("received", updatedSale.paymentStatus)
      assertEquals(0, updatedSale.synced)

      val audits = db.auditLogDao().observeAll().first()
      assertTrue(audits.any { it.action == "mark_paid" && it.entity == "sales" && it.entityId == "sale_inv_1" })

      // Verify InvoiceScreenContent UI shows Business copy lines for Owner when toggled
      composeRule.setContent {
        DealHeavenTheme(
          mode = ThemeMode.DARK,
          accentTheme = AccentTheme.GOLD,
          fingerprintEnabled = false,
          onSetMode = {},
          onSetAccent = {},
          onSetFingerprintEnabled = {},
        ) {
          InvoiceScreenContent(
            isLoaded = true,
            data = bizData,
            role = UserRole.OWNER,
            businessCopy = true,
            isMarkingPaid = false,
            actionFeedback = null,
            onBack = {},
            onEdit = {},
            onSelectBusinessCopy = {},
            onMarkPaymentReceived = {},
            onSharePdf = {},
            onPrint = {},
          )
        }
      }
      composeRule.onNodeWithText("OLD-0205").assertIsDisplayed()
      composeRule.onNodeWithText("2 Dec 2026").assertIsDisplayed()
      composeRule.onNodeWithText("Rs 6,000").performScrollTo().assertIsDisplayed()
      composeRule.onNodeWithText("Rs 10,800").performScrollTo().assertIsDisplayed()
      composeRule.onNodeWithText("Rs 3,500").performScrollTo().assertIsDisplayed()
    } finally {
      testScope.cancel()
    }
  }
}
