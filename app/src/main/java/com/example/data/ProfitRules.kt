package com.example.data

import com.example.data.db.SaleEntity
import com.example.data.db.WholesaleItemEntity
import com.example.data.db.WholesaleOrderEntity

object ProfitRules {
  private val COUNTED_SALE_STATUSES = setOf("delivered", "gift")
  private val EXCLUDED_WHOLESALE_STATUSES = setOf("returned", "dead", "replacement", "personal")

  fun isCountedSaleStatus(status: String?): Boolean =
    status?.trim()?.lowercase() in COUNTED_SALE_STATUSES

  fun isCountedWholesaleStatus(status: String?): Boolean {
    val normalized = status?.trim()?.lowercase()
    return normalized == null || normalized !in EXCLUDED_WHOLESALE_STATUSES
  }

  fun saleProfit(sale: SaleEntity): Double {
    if (sale.deleted != 0) return 0.0
    return if (isCountedSaleStatus(sale.status)) sale.profit else 0.0
  }

  fun totalSalesProfit(sales: List<SaleEntity>): Double = sales.sumOf { saleProfit(it) }

  fun wholesaleLineProfit(item: WholesaleItemEntity): Double {
    if (item.deleted != 0) return 0.0
    return item.profit ?: ((item.salePrice - item.buyPrice) * item.qty)
  }

  fun wholesaleOrderProfit(
    order: WholesaleOrderEntity,
    items: List<WholesaleItemEntity>,
  ): Double {
    if (order.deleted != 0 || !isCountedWholesaleStatus(order.status)) return 0.0
    return items.asSequence()
      .filter { it.orderId == order.id && it.deleted == 0 }
      .sumOf { wholesaleLineProfit(it) }
  }

  fun totalWholesaleProfit(
    orders: List<WholesaleOrderEntity>,
    items: List<WholesaleItemEntity>,
  ): Double {
    val countedOrderIds =
      orders.asSequence()
        .filter { it.deleted == 0 && isCountedWholesaleStatus(it.status) }
        .map { it.id }
        .toSet()

    return items.asSequence()
      .filter { it.deleted == 0 && it.orderId in countedOrderIds }
      .sumOf { wholesaleLineProfit(it) }
  }

  fun totalCombinedProfit(
    sales: List<SaleEntity>,
    orders: List<WholesaleOrderEntity>,
    items: List<WholesaleItemEntity>,
  ): Double = totalSalesProfit(sales) + totalWholesaleProfit(orders, items)
}
