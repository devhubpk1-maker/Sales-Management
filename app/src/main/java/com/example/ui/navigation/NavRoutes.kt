package com.example.ui.navigation

object NavRoutes {
  const val HOME = "home"
  const val SALES = "sales"
  const val CASHBOOK = "cashbook"
  const val RESELLERS = "resellers"
  const val WORKBOOK = "workbook/{resellerName}"
  const val NEW_SALE = "new_sale?saleId={saleId}"
  const val SETTINGS = "settings"
  const val LOCK = "lock"
  const val INVOICE = "invoice/{invoiceNo}"
  const val PAYMENTS_DUE = "payments_due"
  const val DEBUG_DB = "debug_db"
  const val JOIN_SHOP = "join_shop"

  fun workbook(resellerName: String): String =
    "workbook/${android.net.Uri.encode(resellerName)}"

  fun invoice(invoiceNo: String): String =
    "invoice/${android.net.Uri.encode(invoiceNo)}"

  fun newSale(saleId: String? = null): String =
    if (saleId.isNullOrBlank()) "new_sale"
    else "new_sale?saleId=${android.net.Uri.encode(saleId)}"
}

enum class MainTab(
  val route: String,
  val label: String,
  val testTag: String,
) {
  HOME(NavRoutes.HOME, "Home", "tab_home"),
  SALES(NavRoutes.SALES, "Sales", "tab_sales"),
  PAYMENTS(NavRoutes.CASHBOOK, "Payments", "tab_payments"),
  RESELLERS(NavRoutes.RESELLERS, "Resellers", "tab_resellers"),
}
