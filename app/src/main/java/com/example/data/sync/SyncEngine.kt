package com.example.data.sync

import com.example.data.db.DealHeavenDatabase
import com.example.data.db.LocalSettingEntity
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import org.json.JSONArray
import org.json.JSONObject

data class SyncSummary(
  val pushedRows: Int,
  val pulledRows: Int,
)

class SyncEngine(
  private val db: DealHeavenDatabase,
  private val transport: SupabaseTransport,
  private val authManager: SupabaseAuthManager,
) {
  companion object {
    const val PAGE_SIZE = 1000
    const val OVERLAP_MS = 120_000L // 2 minutes
  }

  private val saleDao = db.saleDao()
  private val orderDao = db.wholesaleOrderDao()
  private val itemDao = db.wholesaleItemDao()
  private val resellerDao = db.resellerDao()
  private val modelDao = db.modelDao()
  private val vendorDao = db.vendorDao()
  private val paymentDao = db.paymentDao()
  private val userDao = db.userDao()
  private val auditDao = db.auditLogDao()
  private val settingsDao = db.settingsDao()

  suspend fun syncAll(): SyncSummary {
    val (config, accessToken) = authManager.getValidSession()
    var pushed = 0
    var pulled = 0

    // 1. Push every table (chunks of 1000, mark synced=1 only if updated_at unchanged)
    pushed += pushTable("models", config, accessToken,
      listUnsynced = { modelDao.listUnsynced() },
      toJson = { SupabaseSerializer.modelToJson(it) },
      markSynced = { modelDao.markSyncedIfUnchanged(it.id, it.updatedAt) },
    )
    pushed += pushTable("vendors", config, accessToken,
      listUnsynced = { vendorDao.listUnsynced() },
      toJson = { SupabaseSerializer.vendorToJson(it) },
      markSynced = { vendorDao.markSyncedIfUnchanged(it.id, it.updatedAt) },
    )
    pushed += pushTable("resellers", config, accessToken,
      listUnsynced = { resellerDao.listUnsynced() },
      toJson = { SupabaseSerializer.resellerToJson(it) },
      markSynced = { resellerDao.markSyncedIfUnchanged(it.id, it.updatedAt) },
    )
    pushed += pushTable("sales", config, accessToken,
      listUnsynced = { saleDao.listUnsynced() },
      toJson = { SupabaseSerializer.saleToJson(it) },
      markSynced = { saleDao.markSyncedIfUnchanged(it.id, it.updatedAt) },
    )
    pushed += pushTable("wholesale_orders", config, accessToken,
      listUnsynced = { orderDao.listUnsynced() },
      toJson = { SupabaseSerializer.wholesaleOrderToJson(it) },
      markSynced = { orderDao.markSyncedIfUnchanged(it.id, it.updatedAt) },
    )
    pushed += pushTable("wholesale_items", config, accessToken,
      listUnsynced = { itemDao.listUnsynced() },
      toJson = { SupabaseSerializer.wholesaleItemToJson(it) },
      markSynced = { itemDao.markSyncedIfUnchanged(it.id, it.updatedAt) },
    )
    pushed += pushTable("payments", config, accessToken,
      listUnsynced = { paymentDao.listUnsynced() },
      toJson = { SupabaseSerializer.paymentToJson(it) },
      markSynced = { paymentDao.markSyncedIfUnchanged(it.id, it.updatedAt) },
    )
    pushed += pushTable("users", config, accessToken,
      listUnsynced = { userDao.listUnsynced() },
      toJson = { SupabaseSerializer.userToJson(it) },
      markSynced = { userDao.markSyncedIfUnchanged(it.id, it.updatedAt) },
    )
    pushed += pushTable("audit_log", config, accessToken,
      listUnsynced = { auditDao.listUnsynced() },
      toJson = { SupabaseSerializer.auditToJson(it) },
      markSynced = { auditDao.markSynced(it.gid) },
    )
    pushed += pushTable("app_settings", config, accessToken,
      listUnsynced = { settingsDao.listUnsyncedAppSettings() },
      toJson = { SupabaseSerializer.appSettingToJson(it) },
      markSynced = { settingsDao.markAppSettingSyncedIfUnchanged(it.key, it.updatedAt) },
    )

    // 2. Pull every table (paging 1000, srv_at cursor minus 2 minutes, LWW by updated_at)
    pulled += pullTable("models", config, accessToken) { json ->
      val remote = SupabaseSerializer.jsonToModel(json)
      val local = modelDao.get(remote.id)
      if (local == null || isRemoteNewer(remote.updatedAt, local.updatedAt)) {
        modelDao.upsert(remote)
      }
    }
    pulled += pullTable("vendors", config, accessToken) { json ->
      val remote = SupabaseSerializer.jsonToVendor(json)
      val local = vendorDao.get(remote.id)
      if (local == null || isRemoteNewer(remote.updatedAt, local.updatedAt)) {
        vendorDao.upsert(remote)
      }
    }
    pulled += pullTable("resellers", config, accessToken) { json ->
      val remote = SupabaseSerializer.jsonToReseller(json)
      val local = resellerDao.get(remote.id)
      if (local == null || isRemoteNewer(remote.updatedAt, local.updatedAt)) {
        resellerDao.upsert(remote)
      }
    }
    pulled += pullTable("sales", config, accessToken) { json ->
      val remote = SupabaseSerializer.jsonToSale(json)
      val local = saleDao.get(remote.id)
      if (local == null || isRemoteNewer(remote.updatedAt, local.updatedAt)) {
        saleDao.upsert(remote)
      }
    }
    pulled += pullTable("wholesale_orders", config, accessToken) { json ->
      val remote = SupabaseSerializer.jsonToWholesaleOrder(json)
      val local = orderDao.get(remote.id)
      if (local == null || isRemoteNewer(remote.updatedAt, local.updatedAt)) {
        orderDao.upsert(remote)
      }
    }
    pulled += pullTable("wholesale_items", config, accessToken) { json ->
      val remote = SupabaseSerializer.jsonToWholesaleItem(json)
      val local = itemDao.get(remote.id)
      if (local == null || isRemoteNewer(remote.updatedAt, local.updatedAt)) {
        itemDao.upsert(remote)
      }
    }
    pulled += pullTable("payments", config, accessToken) { json ->
      val remote = SupabaseSerializer.jsonToPayment(json)
      val local = paymentDao.get(remote.id)
      if (local == null || isRemoteNewer(remote.updatedAt, local.updatedAt)) {
        paymentDao.upsert(remote)
      }
    }
    pulled += pullTable("users", config, accessToken) { json ->
      val remote = SupabaseSerializer.jsonToUser(json)
      val local = userDao.get(remote.id)
      if (local == null || isRemoteNewer(remote.updatedAt, local.updatedAt)) {
        userDao.upsert(remote)
      }
    }
    pulled += pullTable("audit_log", config, accessToken) { json ->
      val remote = SupabaseSerializer.jsonToAudit(json)
      if (auditDao.get(remote.gid) == null) {
        auditDao.insertIfAbsent(remote)
      }
    }
    pulled += pullTable("app_settings", config, accessToken) { json ->
      val remote = SupabaseSerializer.jsonToAppSetting(json)
      val local = settingsDao.getAppSetting(remote.key)
      if (local == null || isRemoteNewer(remote.updatedAt, local.updatedAt)) {
        settingsDao.upsertAppSetting(remote)
      }
    }

    return SyncSummary(pushedRows = pushed, pulledRows = pulled)
  }

  private suspend fun <T> pushTable(
    table: String,
    config: CloudConfig,
    accessToken: String,
    listUnsynced: suspend () -> List<T>,
    toJson: (T) -> JSONObject,
    markSynced: suspend (T) -> Unit,
  ): Int {
    val rows = listUnsynced()
    if (rows.isEmpty()) return 0

    var pushed = 0
    for (chunk in rows.chunked(PAGE_SIZE)) {
      val array = JSONArray()
      chunk.forEach { array.put(toJson(it)) }

      val resp =
        executeWithAuthRetry(config, accessToken) { activeToken ->
          transport.execute(
            method = "POST",
            url = "${config.projectUrl}/rest/v1/$table",
            headers =
              mapOf(
                "apikey" to config.anonKey,
                "Authorization" to "Bearer $activeToken",
                "Content-Type" to "application/json",
                "Prefer" to "resolution=merge-duplicates,return=minimal",
              ),
            body = array.toString(),
          )
        }

      if (resp.statusCode !in 200..299) {
        throw mapRestError(table, resp)
      }

      chunk.forEach { markSynced(it) }
      pushed += chunk.size
    }
    return pushed
  }

  private suspend fun pullTable(
    table: String,
    config: CloudConfig,
    accessToken: String,
    applyRow: suspend (JSONObject) -> Unit,
  ): Int {
    val cursorKey = "sync_cursor_$table"
    val existingCursor = settingsDao.getLocalSetting(cursorKey)
    val sinceParam =
      existingCursor?.takeIf { it.isNotBlank() }?.let { subtractTwoMinutesIso(it) }

    var offset = 0
    var pulled = 0
    var maxSrvAt: String? = existingCursor

    while (true) {
      val query = buildString {
        append("select=*&order=srv_at.asc&limit=$PAGE_SIZE&offset=$offset")
        if (sinceParam != null) {
          append("&srv_at=gt.")
          append(URLEncoder.encode(sinceParam, "UTF-8"))
        }
      }

      val resp =
        executeWithAuthRetry(config, accessToken) { activeToken ->
          transport.execute(
            method = "GET",
            url = "${config.projectUrl}/rest/v1/$table?$query",
            headers =
              mapOf(
                "apikey" to config.anonKey,
                "Authorization" to "Bearer $activeToken",
              ),
          )
        }

      if (resp.statusCode !in 200..299) {
        throw mapRestError(table, resp)
      }

      val array = JSONArray(resp.body.ifBlank { "[]" })
      for (i in 0 until array.length()) {
        val obj = array.getJSONObject(i)
        val srvAt = if (obj.has("srv_at") && !obj.isNull("srv_at")) obj.getString("srv_at") else null
        if (srvAt != null && (maxSrvAt == null || isTimestampAfter(srvAt, maxSrvAt!!))) {
          maxSrvAt = srvAt
        }
        // Drop srv_at before passing to local persistence
        obj.remove("srv_at")
        applyRow(obj)
        pulled++
      }

      if (array.length() < PAGE_SIZE) break
      offset += PAGE_SIZE
    }

    if (!maxSrvAt.isNullOrBlank()) {
      settingsDao.upsertLocalSetting(LocalSettingEntity(key = cursorKey, value = maxSrvAt))
    }
    return pulled
  }

  private suspend fun executeWithAuthRetry(
    config: CloudConfig,
    initialToken: String,
    block: suspend (String) -> TransportResponse,
  ): TransportResponse {
    val first = block(initialToken)
    if (first.statusCode != 401) return first
    val (_, refreshedToken) = authManager.getValidSession(forceRefresh = true)
    return block(refreshedToken)
  }

  private fun mapRestError(table: String, resp: TransportResponse): SyncException {
    val lower = resp.body.lowercase()
    return when {
      resp.statusCode == 404 ||
        lower.contains("pgrst205") ||
        lower.contains("42p01") ||
        lower.contains("does not exist") ||
        lower.contains("could not find the table") -> SyncException.TableMissing(table)
      resp.statusCode == 401 -> SyncException.SessionExpired()
      lower.contains("invalid api key") -> SyncException.InvalidAnonKey()
      else -> SyncException.ServerError("Sync failed on $table (${resp.statusCode}): ${resp.body.take(120)}")
    }
  }
}

internal fun isRemoteNewer(remoteUpdatedAt: String?, localUpdatedAt: String?): Boolean {
  if (localUpdatedAt.isNullOrBlank()) return true
  if (remoteUpdatedAt.isNullOrBlank()) return false
  val remoteMs = parseIsoMillis(remoteUpdatedAt)
  val localMs = parseIsoMillis(localUpdatedAt)
  return if (remoteMs != null && localMs != null) {
    remoteMs > localMs
  } else {
    remoteUpdatedAt > localUpdatedAt
  }
}

internal fun isTimestampAfter(candidate: String, currentMax: String): Boolean {
  val candMs = parseIsoMillis(candidate)
  val maxMs = parseIsoMillis(currentMax)
  return if (candMs != null && maxMs != null) {
    candMs > maxMs
  } else {
    candidate > currentMax
  }
}

internal fun subtractTwoMinutesIso(iso: String): String {
  val ms = parseIsoMillis(iso) ?: return iso
  val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
  sdf.timeZone = TimeZone.getTimeZone("UTC")
  return sdf.format(Date(ms - SyncEngine.OVERLAP_MS))
}

internal fun parseIsoMillis(raw: String): Long? {
  var s = raw.trim()
  if (s.isEmpty()) return null
  s = s.replace(' ', 'T')
  if (s.endsWith("+00:00")) s = s.dropLast(6) + "Z"
  if (s.endsWith("+00")) s = s.dropLast(3) + "Z"

  // Normalize fractional seconds to exactly 3 digits (milliseconds) for SimpleDateFormat
  val dotIdx = s.indexOf('.')
  if (dotIdx != -1) {
    val tzIdx = s.indexOfAny(charArrayOf('Z', '+', '-'), startIndex = dotIdx)
    val fracEnd = if (tzIdx == -1) s.length else tzIdx
    val frac = s.substring(dotIdx + 1, fracEnd).filter { it.isDigit() }
    val millis = frac.padEnd(3, '0').take(3)
    val tzPart = if (tzIdx == -1) "Z" else s.substring(tzIdx)
    s = s.substring(0, dotIdx + 1) + millis + tzPart
  }

  val patterns =
    listOf(
      "yyyy-MM-dd'T'HH:mm:ss.SSSX",
      "yyyy-MM-dd'T'HH:mm:ssX",
      "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
      "yyyy-MM-dd'T'HH:mm:ss'Z'",
    )
  for (pattern in patterns) {
    try {
      val sdf = SimpleDateFormat(pattern, Locale.US)
      sdf.timeZone = TimeZone.getTimeZone("UTC")
      val parsed = sdf.parse(s)
      if (parsed != null) return parsed.time
    } catch (_: Exception) {
    }
  }
  return null
}
