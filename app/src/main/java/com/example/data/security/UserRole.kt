package com.example.data.security

enum class UserRole(val key: String, val displayLabel: String) {
  OWNER("owner", "Owner"),
  PARTNER("partner", "Partner"),
  STAFF("staff", "Staff");

  /** Staff must never see or compute buy price, profit, reseller profit, or bulk-order cost/profit. */
  val canViewProfitAndCost: Boolean
    get() = this != STAFF

  /** Only owner can access Settings -> cloud & team. */
  val canAccessCloudSettings: Boolean
    get() = this == OWNER

  val canAccessTeamSettings: Boolean
    get() = this == OWNER

  /** Staff cannot delete anything. */
  val canDelete: Boolean
    get() = this != STAFF

  companion object {
    fun fromRaw(raw: String?): UserRole =
      when (raw?.trim()?.lowercase()) {
        "owner" -> OWNER
        "partner" -> PARTNER
        "staff" -> STAFF
        else -> STAFF
      }
  }
}
