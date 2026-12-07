package com.example

import com.example.data.ProfitRules
import com.example.data.db.SaleEntity
import com.example.data.db.WholesaleItemEntity
import com.example.data.db.WholesaleOrderEntity
import com.example.data.formatDateYmd
import com.example.data.formatRs
import com.example.data.newRecordId
import com.example.data.nowIsoString
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfitAndHelpersTest {

  @Test
  fun formatRs_formatsPkrAmountsCorrectly() {
    assertEquals("Rs 12,500", formatRs(12500.0))
    assertEquals("Rs 12,500", formatRs(12500L))
    assertEquals("Rs 0", formatRs(0.0))
    assertEquals("−Rs 600", formatRs(-600.0))
    assertEquals("Rs 222,000", formatRs(221999.7))
  }

  @Test
  fun dateAndIdHelpers_followSpec() {
    // 2026-12-06T00:00:00.000Z = 1796515200000L
    val millis = 1796515200000L
    assertEquals("2026-12-06", formatDateYmd(millis, TimeZone.getTimeZone("UTC")))
    assertEquals("2026-12-06T00:00:00.000Z", nowIsoString(millis))

    val id1 = newRecordId(millis)
    val id2 = newRecordId(millis)
    assertTrue(id1.startsWith("x"))
    assertTrue(id1.matches(Regex("^x[0-9a-z]+$")))
    assertFalse(id1 == id2)
  }

  @Test
  fun salesProfitRules_countOnlyDeliveredAndGiftAndUseStoredProfit() {
    val sales =
      listOf(
        // Delivered: uses stored profit (3500) even though 10800 - 6000 = 4800
        SaleEntity(
          id = "s1",
          buyPrice = 6000.0,
          salePrice = 10800.0,
          profit = 3500.0,
          status = "delivered",
        ),
        // Gift: counted (could be negative or custom)
        SaleEntity(id = "s2", buyPrice = 5000.0, salePrice = 0.0, profit = -5000.0, status = "Gift"),
        // Pending / returned / replacement / dead / personal: NOT counted
        SaleEntity(id = "s3", profit = 4000.0, status = "pending"),
        SaleEntity(id = "s4", profit = 4000.0, status = "returned"),
        SaleEntity(id = "s5", profit = 4000.0, status = "replacement"),
        SaleEntity(id = "s6", profit = 4000.0, status = "dead"),
        SaleEntity(id = "s7", profit = 4000.0, status = "personal"),
        // Soft-deleted delivered: NOT counted
        SaleEntity(id = "s8", profit = 9000.0, status = "delivered", deleted = 1),
      )

    assertEquals(-1500.0, ProfitRules.totalSalesProfit(sales), 0.001)
  }

  @Test
  fun wholesaleProfitRules_excludeReturnDeadReplacementPersonalAndUseFallbackLineFormula() {
    val orders =
      listOf(
        WholesaleOrderEntity(id = "o1", status = "delivered"),
        WholesaleOrderEntity(id = "o2", status = "pending"), // counted (not excluded)
        WholesaleOrderEntity(id = "o3", status = "returned"),
        WholesaleOrderEntity(id = "o4", status = "dead"),
        WholesaleOrderEntity(id = "o5", status = "replacement"),
        WholesaleOrderEntity(id = "o6", status = "personal"),
        WholesaleOrderEntity(id = "o7", status = "delivered", deleted = 1),
      )

    val items =
      listOf(
        // o1: stored profit = 14000
        WholesaleItemEntity(
          id = "i1",
          orderId = "o1",
          qty = 10,
          buyPrice = 8000.0,
          salePrice = 10000.0,
          profit = 14000.0,
        ),
        // o1: null profit -> (10500 - 8000) * 4 = 10000
        WholesaleItemEntity(
          id = "i2",
          orderId = "o1",
          qty = 4,
          buyPrice = 8000.0,
          salePrice = 10500.0,
          profit = null,
        ),
        // o1 deleted item: ignored
        WholesaleItemEntity(
          id = "i3",
          orderId = "o1",
          qty = 2,
          buyPrice = 5000.0,
          salePrice = 9000.0,
          profit = null,
          deleted = 1,
        ),
        // o2 pending order: counted (9500 - 7000) * 2 = 5000
        WholesaleItemEntity(
          id = "i4",
          orderId = "o2",
          qty = 2,
          buyPrice = 7000.0,
          salePrice = 9500.0,
          profit = null,
        ),
        // Excluded orders
        WholesaleItemEntity(id = "i5", orderId = "o3", qty = 5, buyPrice = 1000.0, salePrice = 3000.0),
        WholesaleItemEntity(id = "i6", orderId = "o4", qty = 5, buyPrice = 1000.0, salePrice = 3000.0),
        WholesaleItemEntity(id = "i7", orderId = "o5", qty = 5, buyPrice = 1000.0, salePrice = 3000.0),
        WholesaleItemEntity(id = "i8", orderId = "o6", qty = 5, buyPrice = 1000.0, salePrice = 3000.0),
        WholesaleItemEntity(id = "i9", orderId = "o7", qty = 5, buyPrice = 1000.0, salePrice = 3000.0),
      )

    assertEquals(29000.0, ProfitRules.totalWholesaleProfit(orders, items), 0.001)
  }
}
