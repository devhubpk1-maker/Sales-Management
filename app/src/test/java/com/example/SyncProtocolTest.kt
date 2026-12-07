package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.DealHeavenRepository
import com.example.data.db.AuditLogEntity
import com.example.data.db.DealHeavenDatabase
import com.example.data.db.ModelEntity
import com.example.data.db.PaymentEntity
import com.example.data.db.ResellerEntity
import com.example.data.db.SaleEntity
import com.example.data.db.UserEntity
import com.example.data.db.VendorEntity
import com.example.data.db.WholesaleItemEntity
import com.example.data.db.WholesaleOrderEntity
import com.example.data.nowIsoString
import com.example.data.sync.CloudConfig
import com.example.data.sync.SecureTokenStore
import com.example.data.sync.SupabaseAuthManager
import com.example.data.sync.SupabaseTransport
import com.example.data.sync.SupabaseUrlCleaner
import com.example.data.sync.SyncEngine
import com.example.data.sync.SyncException
import com.example.data.sync.SyncManager
import com.example.data.sync.SyncStatusKind
import com.example.data.sync.TransportResponse
import com.example.data.sync.parseIsoMillis
import java.io.IOException
import java.net.URI
import java.net.URLDecoder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runTest
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SyncProtocolTest {
  private lateinit var context: Context
  private lateinit var dbA: DealHeavenDatabase
  private lateinit var dbB: DealHeavenDatabase

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    dbA =
      Room.inMemoryDatabaseBuilder(context, DealHeavenDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    dbB =
      Room.inMemoryDatabaseBuilder(context, DealHeavenDatabase::class.java)
        .allowMainThreadQueries()
        .build()
  }

  @After
  fun tearDown() {
    dbA.close()
    dbB.close()
  }

  @Test
  fun urlCleanerAndAuth_cleansUrlStoresOnlyRefreshTokenAndMapsErrors() = runTest {
    assertEquals(
      "https://shop123.supabase.co",
      SupabaseUrlCleaner.clean("  shop123.supabase.co/rest/v1/  "),
    )
    assertEquals(
      "https://shop123.supabase.co",
      SupabaseUrlCleaner.clean("https://shop123.supabase.co///"),
    )

    try {
      SupabaseUrlCleaner.clean("not-a-valid-host")
      fail("Expected WrongUrl")
    } catch (_: SyncException.WrongUrl) {
    }

    val server = FakeSupabaseServer()
    val tokenStore = InMemoryTokenStore()
    val auth = SupabaseAuthManager(server, tokenStore)

    val cfg =
      auth.signInWithPassword(
        rawUrl = "myshop.supabase.co/rest/v1/",
        anonKey = "test-anon-key",
        email = "shop@dealheaven.pk",
        password = "super-secret-password",
      )
    assertEquals("https://myshop.supabase.co", cfg.projectUrl)
    assertTrue(auth.isJoined())
    assertNotNull(tokenStore.loadRefreshToken())
    assertFalse(tokenStore.serializedDump().contains("super-secret-password"))

    // Force token refresh exercises grant_type=refresh_token
    val (_, refreshed) = auth.getValidSession(forceRefresh = true)
    assertTrue(refreshed.startsWith("access-"))

    // Invalid credentials error
    try {
      auth.signInWithPassword("myshop.supabase.co", "test-anon-key", "shop@dealheaven.pk", "wrong")
      fail("Expected InvalidCredentials")
    } catch (_: SyncException.InvalidCredentials) {
    }

    // Missing table error -> friendly setup hint
    server.missingTables.add("sales")
    val engine = SyncEngine(dbA, server, auth)
    try {
      engine.syncAll()
      fail("Expected TableMissing")
    } catch (e: SyncException.TableMissing) {
      assertTrue(e.userMessage.contains("supabase-setup.sql"))
    }
    server.missingTables.clear()

    // Expired refresh token -> SessionExpired
    server.expiredRefresh = true
    try {
      auth.getValidSession(forceRefresh = true)
      fail("Expected SessionExpired")
    } catch (_: SyncException.SessionExpired) {
    }
    server.expiredRefresh = false

    // Network failure -> NoInternet
    server.throwNetworkError = true
    try {
      auth.getValidSession(forceRefresh = true)
      fail("Expected NoInternet")
    } catch (_: SyncException.NoInternet) {
    }
  }

  @Test
  fun firstPull_pullsAllTablesDropsSrvAtMarksSyncedAndUsesTwoMinuteOverlapCursor() = runTest {
    val server = FakeSupabaseServer()
    server.seedRow(
      "models",
      JSONObject()
        .put("id", "m1")
        .put("name", "HP Chromebook 11 G8")
        .put("buy_price", 8000.0)
        .put("stock", 6)
        .put("updated_at", "2026-12-06T08:00:00.000Z")
        .put("deleted", 0),
      srvAt = "2026-12-06T08:00:05.000Z",
    )
    server.seedRow(
      "vendors",
      JSONObject()
        .put("id", "v1")
        .put("name", "Asad Lot")
        .put("city", "Lahore")
        .put("updated_at", "2026-12-06T08:00:00.000Z")
        .put("deleted", 0),
      srvAt = "2026-12-06T08:00:05.000Z",
    )
    server.seedRow(
      "resellers",
      JSONObject()
        .put("id", "r1")
        .put("name", "Aisar")
        .put("payout_due", 1500.0)
        .put("updated_at", "2026-12-06T08:00:00.000Z")
        .put("deleted", 0),
      srvAt = "2026-12-06T08:00:05.000Z",
    )
    server.seedRow(
      "sales",
      JSONObject()
        .put("id", "s1")
        .put("invoice_no", "DHM-0001")
        .put("model_name", "HP Chromebook 11 G8")
        .put("qty", 1)
        .put("buy_price", 8000.0)
        .put("sale_price", 12500.0)
        .put("profit", 4500.0)
        .put("status", "delivered")
        .put("date", "2026-12-06")
        .put("updated_at", "2026-12-06T08:00:00.000Z")
        .put("deleted", 0),
      srvAt = "2026-12-06T08:05:00.000Z",
    )
    server.seedRow(
      "wholesale_orders",
      JSONObject()
        .put("id", "wo1")
        .put("order_no", "WH-1")
        .put("customer_name", "Farrukh")
        .put("status", "delivered")
        .put("updated_at", "2026-12-06T08:00:00.000Z")
        .put("deleted", 0),
      srvAt = "2026-12-06T08:00:05.000Z",
    )
    server.seedRow(
      "wholesale_items",
      JSONObject()
        .put("id", "wi1")
        .put("order_id", "wo1")
        .put("model_name", "Dell 3100")
        .put("qty", 2)
        .put("buy_price", 7000.0)
        .put("sale_price", 9500.0)
        .put("updated_at", "2026-12-06T08:00:00.000Z")
        .put("deleted", 0),
      srvAt = "2026-12-06T08:00:05.000Z",
    )
    server.seedRow(
      "payments",
      JSONObject()
        .put("id", "p1")
        .put("kind", "in")
        .put("amount", 12500.0)
        .put("party", "Ali")
        .put("updated_at", "2026-12-06T08:00:00.000Z")
        .put("deleted", 0),
      srvAt = "2026-12-06T08:00:05.000Z",
    )
    server.seedRow(
      "users",
      JSONObject()
        .put("id", "u1")
        .put("name", "Saqlain")
        .put("role", "admin")
        .put("updated_at", "2026-12-06T08:00:00.000Z")
        .put("deleted", 0),
      srvAt = "2026-12-06T08:00:05.000Z",
    )
    server.seedRow(
      "audit_log",
      JSONObject()
        .put("gid", "g1")
        .put("action", "create")
        .put("entity", "sales")
        .put("entity_id", "s1")
        .put("at", "2026-12-06T08:00:00.000Z"),
      srvAt = "2026-12-06T08:00:05.000Z",
    )
    server.seedRow(
      "app_settings",
      JSONObject()
        .put("key", "shop_name")
        .put("value", "Deal Heaven")
        .put("updated_at", "2026-12-06T08:00:00.000Z"),
      srvAt = "2026-12-06T08:00:05.000Z",
    )

    val auth = signedInAuth(server)
    val engine = SyncEngine(dbA, server, auth)
    val summary = engine.syncAll()

    assertEquals(0, summary.pushedRows)
    assertEquals(10, summary.pulledRows)
    assertEquals(1, dbA.saleDao().get("s1")?.synced)
    assertEquals("Deal Heaven", dbA.settingsDao().getAppSetting("shop_name")?.value)
    assertEquals("Saqlain", dbA.userDao().get("u1")?.name)
    assertEquals("g1", dbA.auditLogDao().get("g1")?.gid)
    assertEquals(
      "2026-12-06T08:05:00.000Z",
      dbA.settingsDao().getLocalSetting("sync_cursor_sales"),
    )

    // Second pull should include srv_at=gt.(cursor - 2 minutes) = 2026-12-06T08:03:00.000Z
    server.recordedGetUrls.clear()
    engine.syncAll()
    val salesPullUrl = server.recordedGetUrls.first { it.contains("/rest/v1/sales?") }
    val decoded = URLDecoder.decode(salesPullUrl, "UTF-8")
    assertTrue("Expected 2-min overlap query in $decoded", decoded.contains("srv_at=gt.2026-12-06T08:03:00.000Z"))
  }

  @Test
  fun push_chunksBy1000StripsSyncedColumnAndMarksSynced() = runTest {
    val server = FakeSupabaseServer()
    val auth = signedInAuth(server)
    var nowMs = 1796515200000L
    val repo = DealHeavenRepository(dbA, clock = { nowMs })

    // Add 1,250 unsynced sales locally
    repeat(1250) { idx ->
      nowMs += 10L
      repo.addSale(
        SaleEntity(
          id = "sale_$idx",
          modelName = "HP G8",
          salePrice = 11000.0,
          profit = 3000.0,
          status = "delivered",
        ),
      )
    }

    val engine = SyncEngine(dbA, server, auth)
    val summary = engine.syncAll()

    assertEquals(1250, summary.pushedRows)
    assertEquals(2, server.postRequestsByTable["sales"]?.size)
    assertEquals(1000, server.postRequestsByTable["sales"]?.get(0)?.rowCount)
    assertEquals(250, server.postRequestsByTable["sales"]?.get(1)?.rowCount)

    val firstPost = server.postRequestsByTable["sales"]!!.first()
    assertEquals("resolution=merge-duplicates,return=minimal", firstPost.preferHeader)
    assertFalse(firstPost.sampleRow.has("synced"))
    assertFalse(firstPost.sampleRow.has("srv_at"))

    assertEquals(0, dbA.saleDao().listUnsynced().size)
    assertEquals(1250, server.tableRows("sales").size)
  }

  @Test
  fun editDuringUpload_keepsSyncedZeroUntilNextSync() = runTest {
    val server = FakeSupabaseServer()
    val auth = signedInAuth(server)
    var nowMs = 1796515200000L
    val repo = DealHeavenRepository(dbA, clock = { nowMs })

    val initial =
      repo.addSale(
        SaleEntity(
          id = "edit_race_1",
          modelName = "Dell 3100",
          salePrice = 10000.0,
          profit = 2500.0,
          status = "delivered",
        ),
      )

    // Simulate user editing the exact same sale WHILE the POST upload is in flight
    var editedDuringUpload = false
    server.onBeforePost = { table, _ ->
      if (table == "sales" && !editedDuringUpload) {
        editedDuringUpload = true
        nowMs += 10_000L
        repo.updateSale(initial.copy(salePrice = 12200.0, profit = 4700.0))
      }
    }

    val engine = SyncEngine(dbA, server, auth)
    engine.syncAll()

    // Local row MUST remain synced=0 and keep the newer local price 12200
    val afterFirstSync = dbA.saleDao().get("edit_race_1")
    assertNotNull(afterFirstSync)
    assertEquals(0, afterFirstSync?.synced)
    assertEquals(12200.0, afterFirstSync?.salePrice ?: 0.0, 0.001)
    assertEquals(10000.0, server.getRow("sales", "edit_race_1")?.getDouble("sale_price") ?: 0.0, 0.001)

    // Next sync pushes the edit cleanly and sets synced=1
    engine.syncAll()
    assertEquals(1, dbA.saleDao().get("edit_race_1")?.synced)
    assertEquals(12200.0, server.getRow("sales", "edit_race_1")?.getDouble("sale_price") ?: 0.0, 0.001)
  }

  @Test
  fun conflict_newerUpdatedAtWinsInBothDirections() = runTest {
    val server = FakeSupabaseServer()
    val auth = signedInAuth(server)

    // Case 1: Server has newer updated_at than local unsynced row (actually let's seed local as synced=1
    // OR test with non-push table / after pull; wait: syncAll pushes unsynced first then pulls.
    // Simulate a row that was already synced (or pulled from another device) where local is older vs newer!)
    // Local synced=1 so push doesn't overwrite server first:
    dbA.saleDao().upsert(
      SaleEntity(
        id = "conflict_remote_newer",
        modelName = "Old Local",
        salePrice = 9000.0,
        updatedAt = "2026-12-06T08:00:00.000Z",
        synced = 1,
      ),
    )
    server.seedRow(
      "sales",
      JSONObject()
        .put("id", "conflict_remote_newer")
        .put("model_name", "Newer Remote")
        .put("sale_price", 13000.0)
        .put("updated_at", "2026-12-06T08:05:00.000Z")
        .put("deleted", 0),
      srvAt = "2026-12-06T08:05:01.000Z",
    )

    // Case 2: Local is newer than server (even though server returns it inside the pull window)
    dbA.saleDao().upsert(
      SaleEntity(
        id = "conflict_local_newer",
        modelName = "Newer Local",
        salePrice = 14500.0,
        updatedAt = "2026-12-06T08:10:00.000Z",
        synced = 1,
      ),
    )
    server.seedRow(
      "sales",
      JSONObject()
        .put("id", "conflict_local_newer")
        .put("model_name", "Stale Remote")
        .put("sale_price", 8500.0)
        .put("updated_at", "2026-12-06T08:02:00.000Z")
        .put("deleted", 0),
      srvAt = "2026-12-06T08:02:01.000Z",
    )

    val engine = SyncEngine(dbA, server, auth)
    engine.syncAll()

    assertEquals("Newer Remote", dbA.saleDao().get("conflict_remote_newer")?.modelName)
    assertEquals(13000.0, dbA.saleDao().get("conflict_remote_newer")?.salePrice ?: 0.0, 0.001)

    assertEquals("Newer Local", dbA.saleDao().get("conflict_local_newer")?.modelName)
    assertEquals(14500.0, dbA.saleDao().get("conflict_local_newer")?.salePrice ?: 0.0, 0.001)
  }

  @Test
  fun pagingOver1000Rows_pullsAllPagesAndSetsMaxCursor() = runTest {
    val server = FakeSupabaseServer()
    val baseMs = 1796515200000L
    for (i in 0 until 2350) {
      val ts = nowIsoString(baseMs + i * 1000L)
      server.seedRow(
        "sales",
        JSONObject()
          .put("id", "paged_$i")
          .put("invoice_no", "DHM-${i + 1}")
          .put("model_name", "HP G8")
          .put("sale_price", 10000.0 + i)
          .put("updated_at", ts)
          .put("deleted", 0),
        srvAt = ts,
      )
    }

    val auth = signedInAuth(server)
    val engine = SyncEngine(dbA, server, auth)
    val summary = engine.syncAll()

    assertEquals(2350, summary.pulledRows)
    assertEquals(2350, dbA.saleDao().list().size)

    val salesGets = server.recordedGetUrls.filter { it.contains("/rest/v1/sales?") }
    assertEquals(3, salesGets.size)
    assertTrue(salesGets[0].contains("limit=1000&offset=0"))
    assertTrue(salesGets[1].contains("limit=1000&offset=1000"))
    assertTrue(salesGets[2].contains("limit=1000&offset=2000"))

    val expectedLastSrvAt = nowIsoString(baseMs + 2349 * 1000L)
    assertEquals(expectedLastSrvAt, dbA.settingsDao().getLocalSetting("sync_cursor_sales"))
  }

  @Test
  fun twoPhones_exchangeAddedUpdatedAndSoftDeletedRecords() = runTest {
    val server = FakeSupabaseServer()
    var clockA = 1796515200000L
    var clockB = 1796515205000L

    val repoA = DealHeavenRepository(dbA, clock = { clockA })
    val repoB = DealHeavenRepository(dbB, clock = { clockB })

    val engineA = SyncEngine(dbA, server, signedInAuth(server))
    val engineB = SyncEngine(dbB, server, signedInAuth(server))

    // Phone A adds a sale and wholesale order, then syncs
    val saleA =
      repoA.addSale(
        SaleEntity(
          id = "",
          invoiceNo = "DHM-2001",
          modelName = "Lenovo 14w",
          salePrice = 18500.0,
          profit = 4500.0,
          status = "delivered",
        ),
      )
    val (orderA, _) =
      repoA.addWholesaleOrder(
        order = WholesaleOrderEntity(id = "", orderNo = "WH-200", customerName = "M. Ali", status = "delivered"),
        items = listOf(WholesaleItemEntity(id = "", orderId = "", modelName = "Dell 3100", qty = 5, buyPrice = 7000.0, salePrice = 9000.0)),
      )
    engineA.syncAll()

    // Phone B syncs and receives Phone A's sale + wholesale order + item
    engineB.syncAll()
    val saleOnB = repoB.getSale(saleA.id)
    assertNotNull(saleOnB)
    assertEquals(18500.0, saleOnB?.salePrice ?: 0.0, 0.001)
    assertEquals(1, repoB.listWholesaleOrders().size)
    assertEquals(1, repoB.listWholesaleItems(orderA.id).size)

    // Phone B updates the sale price and adds a payment, then syncs
    clockB += 20_000L
    repoB.updateSale(saleOnB!!.copy(salePrice = 19500.0, profit = 5500.0))
    val paymentB = repoB.addPayment(PaymentEntity(id = "", kind = "in", amount = 19500.0, party = "M. Ali"))
    engineB.syncAll()

    // Phone A syncs and receives Phone B's update and payment
    engineA.syncAll()
    assertEquals(19500.0, repoA.getSale(saleA.id)?.salePrice ?: 0.0, 0.001)
    assertEquals(19500.0, repoA.getPayment(paymentB.id)?.amount ?: 0.0, 0.001)

    // Phone A soft-deletes the sale -> syncs -> Phone B deletes it too
    clockA += 40_000L
    repoA.softDeleteSale(saleA.id)
    engineA.syncAll()
    engineB.syncAll()

    assertEquals(0, repoB.listSales().size)
    assertEquals(1, repoB.getSale(saleA.id)?.deleted)
  }

  @Test
  fun syncManager_joinShopUpdatesLiveStatusAndHandlesErrors() = runTest {
    val server = FakeSupabaseServer()
    val repo = DealHeavenRepository(dbA)
    val auth = SupabaseAuthManager(server, InMemoryTokenStore())
    val engine = SyncEngine(dbA, server, auth)
    val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    val manager = SyncManager(repo, auth, engine, clock = { 1796515200000L }, scope = testScope)

    assertEquals(SyncStatusKind.NOT_JOINED, manager.uiState.value.kind)

    val joinResult =
      manager.joinShop(
        rawUrl = "testshop.supabase.co/rest/v1",
        anonKey = "anon-123",
        email = "shop@dealheaven.pk",
        password = "super-secret-password",
      )
    assertTrue(joinResult.isSuccess)
    assertEquals(SyncStatusKind.SYNCED, manager.uiState.value.kind)
    assertEquals("Synced just now", manager.uiState.value.statusText)
    assertNull(manager.uiState.value.lastError)

    server.throwNetworkError = true
    val failSync = manager.syncNowBlocking()
    assertTrue(failSync.isFailure)
    assertEquals(SyncStatusKind.ERROR, manager.uiState.value.kind)
    assertTrue(manager.uiState.value.statusText.contains("No internet"))

    testScope.cancel()
  }

  private suspend fun signedInAuth(server: FakeSupabaseServer): SupabaseAuthManager {
    val auth = SupabaseAuthManager(server, InMemoryTokenStore())
    auth.signInWithPassword(
      rawUrl = "https://testshop.supabase.co",
      anonKey = "anon-123",
      email = "shop@dealheaven.pk",
      password = "super-secret-password",
    )
    return auth
  }
}

private class InMemoryTokenStore : SecureTokenStore {
  private var config: CloudConfig? = null
  private var refreshToken: String? = null

  override fun saveSession(config: CloudConfig, refreshToken: String) {
    this.config = config
    this.refreshToken = refreshToken
  }

  override fun loadConfig(): CloudConfig? = config

  override fun loadRefreshToken(): String? = refreshToken

  override fun updateRefreshToken(refreshToken: String) {
    this.refreshToken = refreshToken
  }

  override fun updateDatabaseCredentials(projectUrl: String, anonKey: String) {
    config = config?.copy(projectUrl = projectUrl, anonKey = anonKey) ?: CloudConfig(projectUrl = projectUrl, anonKey = anonKey, email = "")
  }

  override fun clearSession() {
    config = null
    refreshToken = null
  }

  fun serializedDump(): String = "${config?.projectUrl}|${config?.anonKey}|${config?.email}|$refreshToken"
}

private data class RecordedPost(
  val preferHeader: String?,
  val rowCount: Int,
  val sampleRow: JSONObject,
)

private class FakeSupabaseServer : SupabaseTransport {
  private val tables = mutableMapOf<String, LinkedHashMap<String, JSONObject>>()
  private var serverClockMs = 1796515200000L
  private var tokenSeq = 1

  val missingTables = mutableSetOf<String>()
  val recordedGetUrls = mutableListOf<String>()
  val postRequestsByTable = mutableMapOf<String, MutableList<RecordedPost>>()
  var expiredRefresh = false
  var throwNetworkError = false
  var onBeforePost: (suspend (table: String, rows: JSONArray) -> Unit)? = null

  fun seedRow(table: String, row: JSONObject, srvAt: String) {
    val copy = JSONObject(row.toString()).put("srv_at", srvAt)
    val pk = primaryKeyFor(table, copy)
    tables.getOrPut(table) { linkedMapOf() }[pk] = copy
  }

  fun getRow(table: String, pk: String): JSONObject? = tables[table]?.get(pk)

  fun tableRows(table: String): Collection<JSONObject> = tables[table]?.values.orEmpty()

  override suspend fun execute(
    method: String,
    url: String,
    headers: Map<String, String>,
    body: String?,
  ): TransportResponse {
    if (throwNetworkError) throw SyncException.NoInternet(IOException("Simulated offline"))

    val uri = URI(url)
    val path = uri.path

    if (path == "/auth/v1/token") {
      val query = uri.rawQuery.orEmpty()
      if (query.contains("grant_type=password")) {
        val req = JSONObject(body ?: "{}")
        return if (req.optString("password") == "super-secret-password") {
          val id = tokenSeq++
          TransportResponse(
            200,
            JSONObject()
              .put("access_token", "access-$id")
              .put("refresh_token", "refresh-$id")
              .put("expires_in", 3600)
              .toString(),
          )
        } else {
          TransportResponse(400, """{"error":"invalid_grant","error_description":"Invalid login credentials"}""")
        }
      }
      if (query.contains("grant_type=refresh_token")) {
        return if (expiredRefresh) {
          TransportResponse(401, """{"error":"invalid_grant","error_description":"Invalid refresh_token"}""")
        } else {
          val id = tokenSeq++
          TransportResponse(
            200,
            JSONObject()
              .put("access_token", "access-$id")
              .put("refresh_token", "refresh-$id")
              .put("expires_in", 3600)
              .toString(),
          )
        }
      }
    }

    if (path.startsWith("/rest/v1/")) {
      val table = path.removePrefix("/rest/v1/").trim('/')
      if (missingTables.contains(table)) {
        return TransportResponse(
          404,
          """{"code":"PGRST205","message":"Could not find the table 'public.$table' in the schema cache"}""",
        )
      }

      if (method == "POST") {
        val arr = JSONArray(body ?: "[]")
        onBeforePost?.invoke(table, arr)

        postRequestsByTable.getOrPut(table) { mutableListOf() }.add(
          RecordedPost(
            preferHeader = headers["Prefer"],
            rowCount = arr.length(),
            sampleRow = if (arr.length() > 0) JSONObject(arr.getJSONObject(0).toString()) else JSONObject(),
          ),
        )

        val store = tables.getOrPut(table) { linkedMapOf() }
        for (i in 0 until arr.length()) {
          val incoming = JSONObject(arr.getJSONObject(i).toString())
          serverClockMs += 1000L
          incoming.put("srv_at", nowIsoString(serverClockMs))
          val pk = primaryKeyFor(table, incoming)
          store[pk] = incoming
        }
        return TransportResponse(201, "")
      }

      if (method == "GET") {
        recordedGetUrls.add(url)
        val params = parseQueryParams(uri.rawQuery.orEmpty())
        val limit = params["limit"]?.toIntOrNull() ?: 1000
        val offset = params["offset"]?.toIntOrNull() ?: 0
        val gtSrvAt = params["srv_at"]?.removePrefix("gt.")
        val gtMs = gtSrvAt?.let { parseIsoMillis(it) }

        val rows =
          tables[table]?.values.orEmpty()
            .filter { row ->
              if (gtMs == null) {
                true
              } else {
                val rowMs = parseIsoMillis(row.optString("srv_at", "")) ?: Long.MIN_VALUE
                rowMs > gtMs
              }
            }
            .sortedBy { parseIsoMillis(it.optString("srv_at", "")) ?: 0L }

        val page =
          if (offset >= rows.size) {
            emptyList()
          } else {
            rows.subList(offset, minOf(offset + limit, rows.size))
          }
        val out = JSONArray()
        page.forEach { out.put(it) }
        return TransportResponse(200, out.toString())
      }
    }

    return TransportResponse(404, """{"message":"Not found"}""")
  }

  private fun primaryKeyFor(table: String, obj: JSONObject): String =
    when (table) {
      "audit_log" -> obj.getString("gid")
      "app_settings" -> obj.getString("key")
      else -> obj.getString("id")
    }

  private fun parseQueryParams(rawQuery: String): Map<String, String> {
    if (rawQuery.isBlank()) return emptyMap()
    return rawQuery.split('&').mapNotNull { part ->
      val idx = part.indexOf('=')
      if (idx <= 0) null
      else URLDecoder.decode(part.substring(0, idx), "UTF-8") to
        URLDecoder.decode(part.substring(idx + 1), "UTF-8")
    }.toMap()
  }
}
