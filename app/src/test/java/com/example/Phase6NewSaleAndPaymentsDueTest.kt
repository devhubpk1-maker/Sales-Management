package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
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
import com.example.data.db.ModelEntity
import com.example.data.db.ResellerEntity
import com.example.data.db.SaleEntity
import com.example.data.db.UserEntity
import com.example.data.db.WholesaleItemEntity
import com.example.data.db.WholesaleOrderEntity
import com.example.data.security.UserRole
import com.example.ui.screens.NewSaleScreen
import com.example.ui.screens.PaymentsDueCalculator
import com.example.ui.screens.PaymentsDueScreen
import com.example.ui.screens.PaymentsDueViewModel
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase6NewSaleAndPaymentsDueTest {
  @get:Rule val composeRule = createComposeRule()

  private lateinit var db: DealHeavenDatabase
  private lateinit var repo: DealHeavenRepository
  private var fixedNowMs = 1796515200000L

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
  fun nextDhmInvoiceNo_incrementsHighestDhmAndIgnoresDesktopPrefixes() = runTest {
    assertEquals("DHM-0001", repo.nextDhmInvoiceNo())

    db.saleDao().upsert(SaleEntity(id = "s_old", invoiceNo = "OLD-0205", date = "2026-12-01"))
    db.saleDao().upsert(SaleEntity(id = "s_desk", invoiceNo = "DH-0999", date = "2026-12-02"))
    assertEquals("DHM-0001", repo.nextDhmInvoiceNo())

    db.saleDao().upsert(SaleEntity(id = "s_m1", invoiceNo = "DHM-0001", date = "2026-12-03"))
    assertEquals("DHM-0002", repo.nextDhmInvoiceNo())

    // Even a soft-deleted DHM row must reserve its number so invoices never collide
    db.saleDao().upsert(
      SaleEntity(id = "s_m42", invoiceNo = "DHM-0041", deleted = 1, date = "2026-12-04"),
    )
    assertEquals("DHM-0042", repo.nextDhmInvoiceNo())
  }

  @Test
  fun newSaleUi_ownerCatalogAutofillResellerCourierBarcode_savesSaleAndAuditLog() = runTest {
    db.modelDao().upsert(
      ModelEntity(id = "m_acer", name = "Acer C731n new lot", buyPrice = 6000.0, stock = 12),
    )
    db.modelDao().upsert(
      ModelEntity(id = "m_hp", name = "HP G8", buyPrice = 7500.0, stock = 5),
    )
    db.resellerDao().upsert(ResellerEntity(id = "r_1", name = "Electron Elite.pk", city = "Lahore"))
    db.saleDao().upsert(SaleEntity(id = "s_prev", invoiceNo = "DHM-0007", date = "2026-12-01"))

    val owner = UserEntity(id = "u_roman", name = "Roman", role = "owner", synced = 1)
    var savedSaleId: String? = null

    composeRule.setContent {
      DealHeavenTheme(
        mode = ThemeMode.DARK,
        accentTheme = AccentTheme.GOLD,
        fingerprintEnabled = false,
        onSetMode = {},
        onSetAccent = {},
        onSetFingerprintEnabled = {},
      ) {
        NewSaleScreen(
          role = UserRole.OWNER,
          onBack = {},
          onSaveSale = { savedSaleId = it },
          repository = repo,
          activeUser = owner,
        )
      }
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithTag("new_sale_invoice_no").assertTextEquals("DHM-0008")

    // Tap catalog model suggestion -> fills Model name + Purchase (Rs)
    composeRule.onNodeWithTag("model_suggestion_m_acer").performClick()
    composeRule.onNodeWithTag("storage_chip_64GB").performClick()
    composeRule.onNodeWithTag("new_sale_sale_input").performScrollTo().performTextInput("9500")
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("new_sale_live_profit").assertTextEquals("Rs 3,500")

    composeRule.onNodeWithTag("new_sale_customer_input").performScrollTo().performTextInput("M Shahbaz")
    composeRule.onNodeWithTag("new_sale_city_input").performScrollTo().performTextInput("Bagh AJK")
    composeRule.onNodeWithTag("new_sale_phone_input").performScrollTo().performTextInput("03001234567")
    composeRule.onNodeWithTag("courier_chip_TCS").performScrollTo().performClick()

    // Select reseller from catalog dropdown
    composeRule.onNodeWithTag("new_sale_reseller_picker").performScrollTo().performClick()
    composeRule.onNodeWithText("Electron Elite.pk").performClick()

    // Scan barcode via manual entry fallback in scanner dialog
    composeRule.onNodeWithTag("new_sale_scan_barcode_button").performScrollTo().performClick()
    composeRule.onNodeWithTag("barcode_manual_input").performTextInput("20493790000452")
    composeRule.onNodeWithTag("barcode_use_code_button").performClick()

    // Toggle COD — due later + notes + Save
    composeRule.onNodeWithTag("new_sale_payment_cod").performScrollTo().performClick()
    composeRule.onNodeWithTag("new_sale_notes_input").performScrollTo().performTextInput("Original charger")
    composeRule.onNodeWithTag("save_sale_button").performClick()

    composeRule.waitUntil(timeoutMillis = 3_000L) { savedSaleId != null }
    val saved = db.saleDao().get(savedSaleId!!)
    assertNotNull(saved)
    saved!!
    assertEquals("DHM-0008", saved.invoiceNo)
    assertEquals("Acer C731n new lot", saved.modelName)
    assertEquals("64GB", saved.storage)
    assertEquals(6000.0, saved.buyPrice, 0.01)
    assertEquals(9500.0, saved.salePrice, 0.01)
    assertEquals(3500.0, saved.profit, 0.01)
    assertEquals("M Shahbaz", saved.customerName)
    assertEquals("03001234567", saved.phone)
    assertEquals("Bagh AJK", saved.city)
    assertEquals("Electron Elite.pk", saved.reseller)
    assertEquals("TCS", saved.courier)
    assertEquals("20493790000452", saved.trackingId)
    assertEquals("cod_pending", saved.paymentStatus)
    assertEquals("delivered", saved.status)
    assertEquals("Original charger", saved.notes)
    assertEquals("mobile", saved.src)
    assertEquals(0, saved.synced)

    val audits = db.auditLogDao().observeAll().first()
    assertTrue(
      audits.any {
        it.action == "create_sale" &&
          it.entity == "sales" &&
          it.entityId == saved.id &&
          it.userName == "Roman" &&
          it.synced == 0
      },
    )
  }

  @Test
  fun newSaleUi_staffHidesCostAndProfit_usesCatalogBuyPriceOnSave() = runTest {
    db.modelDao().upsert(ModelEntity(id = "m_hp", name = "HP G8", buyPrice = 7500.0, stock = 4))
    val staff = UserEntity(id = "u_staff", name = "Asad", role = "staff", synced = 1)
    var savedSaleId: String? = null

    composeRule.setContent {
      DealHeavenTheme(
        mode = ThemeMode.LIGHT,
        accentTheme = AccentTheme.EMERALD,
        fingerprintEnabled = false,
        onSetMode = {},
        onSetAccent = {},
        onSetFingerprintEnabled = {},
      ) {
        NewSaleScreen(
          role = UserRole.STAFF,
          onBack = {},
          onSaveSale = { savedSaleId = it },
          repository = repo,
          activeUser = staff,
        )
      }
    }

    composeRule.waitForIdle()
    // Purchase & profit must be completely absent for Staff
    assertEquals(0, composeRule.onAllNodesWithText("Purchase (Rs)").fetchSemanticsNodes().size)
    assertEquals(0, composeRule.onAllNodesWithText("Profit").fetchSemanticsNodes().size)

    composeRule.onNodeWithTag("model_suggestion_m_hp").performClick()
    composeRule.onNodeWithTag("new_sale_sale_input").performScrollTo().performTextInput("11000")
    composeRule.onNodeWithTag("new_sale_customer_input").performScrollTo().performTextInput("Bilal")
    composeRule.onNodeWithTag("save_sale_button").performClick()

    composeRule.waitUntil(timeoutMillis = 3_000L) { savedSaleId != null }
    val saved = db.saleDao().get(savedSaleId!!)!!
    assertEquals("DHM-0001", saved.invoiceNo)
    assertEquals("HP G8", saved.modelName)
    assertEquals(7500.0, saved.buyPrice, 0.01) // Taken from models catalog automatically
    assertEquals(11000.0, saved.salePrice, 0.01)
    assertEquals(3500.0, saved.profit, 0.01)
    assertEquals("received", saved.paymentStatus)
    assertEquals(0, saved.synced)
  }

  @Test
  fun paymentsDue_singleReceivedAndMultiSelectBatchMarkAsPaid_updatesSalesOrdersAndAudits() = runTest {
    // 2 delivered cod_pending sales + 1 non-delivered sale + 1 already received sale
    db.saleDao().upsert(
      SaleEntity(
        id = "s_due_1",
        invoiceNo = "DHM-0010",
        modelName = "Acer C731n",
        reseller = "Electron Elite.pk",
        courier = "TCS",
        trackingId = "20493790000452",
        salePrice = 9500.0,
        status = "delivered",
        paymentStatus = "cod_pending",
        date = "2026-12-05",
        synced = 1,
      ),
    )
    db.saleDao().upsert(
      SaleEntity(
        id = "s_due_2",
        invoiceNo = "DH-0991",
        modelName = "HP G8",
        customerName = "Walk-in COD",
        courier = "Leopards",
        salePrice = 11500.0,
        status = "delivered",
        paymentStatus = "cod_pending",
        date = "2026-12-03",
        synced = 1,
      ),
    )
    db.saleDao().upsert(
      SaleEntity(
        id = "s_pending_ignored",
        invoiceNo = "DH-0992",
        modelName = "Dell 3100",
        salePrice = 14000.0,
        status = "pending",
        paymentStatus = "cod_pending",
        date = "2026-12-04",
      ),
    )
    db.saleDao().upsert(
      SaleEntity(
        id = "s_paid_ignored",
        invoiceNo = "DH-0993",
        modelName = "Lenovo 300e",
        salePrice = 12000.0,
        status = "delivered",
        paymentStatus = "received",
        date = "2026-12-04",
      ),
    )

    // 1 delivered cod_pending bulk order (10 * 10600 = 106,000) + 1 returned bulk order ignored
    db.wholesaleOrderDao().upsert(
      WholesaleOrderEntity(
        id = "o_due_1",
        orderNo = "BULK-10",
        customerName = "Aisar Trader",
        status = "delivered",
        paymentStatus = "cod_pending",
        date = "2026-12-06",
        synced = 1,
      ),
    )
    db.wholesaleItemDao().upsert(
      WholesaleItemEntity(
        id = "wi_1",
        orderId = "o_due_1",
        modelName = "HP 14 G5",
        qty = 10,
        buyPrice = 8800.0,
        salePrice = 10600.0,
      ),
    )
    db.wholesaleOrderDao().upsert(
      WholesaleOrderEntity(
        id = "o_returned",
        orderNo = "BULK-11",
        customerName = "Returned Shop",
        status = "returned",
        paymentStatus = "cod_pending",
        date = "2026-12-06",
      ),
    )

    val calculated =
      PaymentsDueCalculator.buildDueRows(
        db.saleDao().list(),
        db.wholesaleOrderDao().list(),
        db.wholesaleItemDao().listAll(),
      )
    assertEquals(3, calculated.size)
    assertEquals(127000.0, calculated.sumOf { it.amount }, 0.01)

    val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    val vm =
      PaymentsDueViewModel(
        repository = repo,
        syncManager = null,
        scopeOverride = testScope,
        flowDispatcher = Dispatchers.Unconfined,
      )
    val owner = UserEntity(id = "u_roman", name = "Roman", role = "owner", synced = 1)

    try {
      composeRule.setContent {
        DealHeavenTheme(
          mode = ThemeMode.DARK,
          accentTheme = AccentTheme.GOLD,
          fingerprintEnabled = false,
          onSetMode = {},
          onSetAccent = {},
          onSetFingerprintEnabled = {},
        ) {
          PaymentsDueScreen(viewModel = vm, activeUser = owner, onBack = {})
        }
      }

      composeRule.waitForIdle()
      composeRule.onNodeWithTag("payments_due_total").assertTextEquals("Rs 127,000")
      composeRule.onNodeWithTag("payments_due_count").assertTextEquals("3")

      // 1) One-tap "Received" on a single sale row
      composeRule.onNodeWithTag("due_received_sale:s_due_2").performScrollTo().performClick()
      composeRule.waitUntil(timeoutMillis = 3_000L) {
        vm.uiState.value.rows.size == 2
      }
      assertEquals("received", db.saleDao().get("s_due_2")?.paymentStatus)
      assertEquals(0, db.saleDao().get("s_due_2")?.synced)
      composeRule.onNodeWithTag("payments_due_total").assertTextEquals("Rs 115,500")

      // 2) Select multiple remaining rows (sale s_due_1 + bulk order o_due_1) and click "Mark as paid"
      composeRule.onNodeWithTag("payments_due_select_toggle").performClick()
      composeRule.onNodeWithTag("due_row_sale:s_due_1").performScrollTo().performClick()
      composeRule.onNodeWithTag("due_row_order:o_due_1").performScrollTo().performClick()
      composeRule.onNodeWithTag("mark_selected_paid_button").performClick()

      composeRule.waitUntil(timeoutMillis = 3_000L) {
        vm.uiState.value.rows.isEmpty()
      }
      composeRule.onNodeWithTag("payments_due_total").assertTextEquals("Rs 0")
      composeRule.onNodeWithText("All settled.").assertIsDisplayed()

      assertEquals("received", db.saleDao().get("s_due_1")?.paymentStatus)
      assertEquals(0, db.saleDao().get("s_due_1")?.synced)
      assertEquals("received", db.wholesaleOrderDao().get("o_due_1")?.paymentStatus)
      assertEquals(0, db.wholesaleOrderDao().get("o_due_1")?.synced)

      val audits = db.auditLogDao().observeAll().first()
      assertEquals(3, audits.count { it.action == "mark_paid" })
      assertTrue(audits.any { it.entity == "sales" && it.entityId == "s_due_1" })
      assertTrue(audits.any { it.entity == "sales" && it.entityId == "s_due_2" })
      assertTrue(audits.any { it.entity == "wholesale_orders" && it.entityId == "o_due_1" })
    } finally {
      testScope.cancel()
    }
  }
}
