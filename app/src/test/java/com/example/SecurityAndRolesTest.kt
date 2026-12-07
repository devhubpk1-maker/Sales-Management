package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.DealHeavenRepository
import com.example.data.db.DealHeavenDatabase
import com.example.data.db.UserEntity
import com.example.data.security.ChangePinResult
import com.example.data.security.PinHasher
import com.example.data.security.PinHasher.toHexLower
import com.example.data.security.PinVerifyResult
import com.example.data.security.SecurityManager
import com.example.data.security.UserRole
import com.example.data.sync.SyncUiState
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.HomeUiState
import com.example.ui.screens.InvoiceRenderData
import com.example.ui.screens.InvoiceScreenContent
import com.example.ui.screens.NewSaleScreen
import com.example.ui.screens.SettingsScreen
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SecurityAndRolesTest {
  @get:Rule val composeRule = createComposeRule()

  private lateinit var db: DealHeavenDatabase
  private lateinit var repo: DealHeavenRepository
  private var nowMs = 1796515200000L

  @Before
  fun setUp() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    db =
      Room.inMemoryDatabaseBuilder(context, DealHeavenDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    repo = DealHeavenRepository(db, clock = { nowMs })
  }

  @After
  fun tearDown() {
    db.close()
  }

  @Test
  fun scryptMatchesRfc7914VectorsAndDesktopUtf8SaltFormat() {
    // RFC 7914 Vector 1: P="", S="", N=16, r=1, p=1, dkLen=64
    val v1 =
      PinHasher.scrypt(
        password = ByteArray(0),
        salt = ByteArray(0),
        n = 16,
        r = 1,
        p = 1,
        dkLen = 64,
      ).toHexLower()
    assertEquals(
      "77d6576238657b203b19ca42c18a0497f16b4844e3074ae8dfdffa3fede21442fcd0069ded0948f8326a753a0fc81f17e8d3e0fb2e0d3628cf35e20c38d18906",
      v1,
    )

    // RFC 7914 Vector 2: P="password", S="NaCl", N=1024, r=8, p=16, dkLen=64
    val v2 =
      PinHasher.scrypt(
        password = "password".toByteArray(Charsets.UTF_8),
        salt = "NaCl".toByteArray(Charsets.UTF_8),
        n = 1024,
        r = 8,
        p = 16,
        dkLen = 64,
      ).toHexLower()
    assertEquals(
      "fdbabe1c9d3472007856e7190d01e9fe7c6ad7cbc8237830e77376634b3731622eaf30d92e22a3886ff109279d9830dac727afb94a83ee6d8360cbdfa2cc0640",
      v2,
    )

    // RFC 7914 Vector 3 (same N=16384, r=8, p=1 parameters as CLAUDE.md!)
    val v3 =
      PinHasher.scrypt(
        password = "pleaseletmein".toByteArray(Charsets.UTF_8),
        salt = "SodiumChloride".toByteArray(Charsets.UTF_8),
        n = 16384,
        r = 8,
        p = 1,
        dkLen = 64,
      ).toHexLower()
    assertEquals(
      "7023bdcb3afd7348461c06cd81fd38ebfda8fbba904f8e3ea9b543f6545da1f2d5432955613f0fcf62d49705242a9af9e61e85dc0d651e40dfcf017b45575887",
      v3,
    )

    // Desktop format: "scrypt$<32-char-hex-salt>$<hash>" with salt passed as UTF-8 text
    val hexSalt = "a1b2c3d4e5f60718293a4b5c6d7e8f90"
    val stored = PinHasher.hashPin("2580", hexSalt)
    assertTrue(stored.startsWith("scrypt$$hexSalt$"))
    assertEquals(64, stored.substringAfterLast('$').length)
    assertTrue(PinHasher.verifyPin("2580", stored))
    assertFalse(PinHasher.verifyPin("2581", stored))
    assertFalse(PinHasher.verifyPin("2580", "scrypt\$wrong\$00"))
  }

  @Test
  fun fiveWrongPinsLocks60s_andWritesAuditLogs_andChangePinSyncs() = runTest {
    val ownerHash = PinHasher.hashPin("1357", "00112233445566778899aabbccddeeff")
    val owner =
      UserEntity(
        id = "u_owner",
        name = "Roman",
        pinHash = ownerHash,
        role = "owner",
        synced = 1,
      )
    db.userDao().upsert(owner)

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    val security =
      SecurityManager(
        repository = repo,
        clock = { nowMs },
        cryptoDispatcher = Dispatchers.Unconfined,
        scope = scope,
      )

    // 4 wrong attempts
    for (attempt in 1..4) {
      val res = security.verifyAndUnlock(owner.id, "9999")
      assertTrue(res is PinVerifyResult.InvalidPin)
      assertEquals(5 - attempt, (res as PinVerifyResult.InvalidPin).remainingAttempts)
      assertEquals(0, res.lockedSeconds)
    }

    // 5th wrong attempt triggers 60s lockout
    val fifth = security.verifyAndUnlock(owner.id, "9999") as PinVerifyResult.InvalidPin
    assertEquals(0, fifth.remainingAttempts)
    assertEquals(60, fifth.lockedSeconds)

    // Even the RIGHT PIN is rejected during the 60s window
    nowMs += 30_000L
    val duringLockout = security.verifyAndUnlock(owner.id, "1357")
    assertTrue(duringLockout is PinVerifyResult.LockedOut)
    assertEquals(30, (duringLockout as PinVerifyResult.LockedOut).remainingSeconds)
    assertTrue(security.uiState.value.isLocked)

    // After 60s passes, the right PIN unlocks
    nowMs += 31_000L
    val unlocked = security.verifyAndUnlock(owner.id, "1357")
    assertTrue(unlocked is PinVerifyResult.Success)
    assertFalse(security.uiState.value.isLocked)
    assertEquals("u_owner", security.uiState.value.activeUser?.id)

    // Change PIN writes new scrypt hash with synced = 0
    nowMs += 1_000L
    assertTrue(security.changeCurrentUserPin("0000", "2468", "2468") is ChangePinResult.Error)
    assertEquals(ChangePinResult.Success, security.changeCurrentUserPin("1357", "2468", "2468"))

    val dbUserAfterChange = db.userDao().get("u_owner")!!
    assertEquals(0, dbUserAfterChange.synced)
    assertTrue(PinHasher.verifyPin("2468", dbUserAfterChange.pinHash))
    assertFalse(PinHasher.verifyPin("1357", dbUserAfterChange.pinHash))

    // Verify audit_log captured failed_login (x5), login, change_pin
    val audits = db.auditLogDao().observeAll().first()
    assertEquals(5, audits.count { it.action == "failed_login" })
    assertEquals(1, audits.count { it.action == "login" })
    assertEquals(1, audits.count { it.action == "change_pin" })

    scope.cancel()
  }

  @Test
  fun autoLock_idleAndBackgroundAndManual_locksAndLogsAudit() = runTest {
    val owner =
      UserEntity(
        id = "u_roman",
        name = "Roman",
        pinHash = PinHasher.hashPin("1234", "11112222333344445555666677778888"),
        role = "owner",
        synced = 1,
      )
    db.userDao().upsert(owner)
    repo.setAppSetting(SecurityManager.APP_SETTING_AUTO_LOCK_MINUTES, "5")

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    val security =
      SecurityManager(
        repository = repo,
        clock = { nowMs },
        cryptoDispatcher = Dispatchers.Unconfined,
        scope = scope,
      )

    assertTrue(security.verifyAndUnlock(owner.id, "1234") is PinVerifyResult.Success)
    assertEquals(5, security.uiState.value.autoLockMinutes)

    // Idle for 4 minutes -> still unlocked
    nowMs += 4 * 60_000L
    assertFalse(security.checkIdleTimeout())
    assertFalse(security.uiState.value.isLocked)

    // User touches screen at 4m, then idle 5m -> locks!
    security.recordUserInteraction()
    nowMs += 4 * 60_000L
    assertFalse(security.checkIdleTimeout())
    nowMs += 60_000L
    assertTrue(security.checkIdleTimeout())
    assertTrue(security.uiState.value.isLocked)

    // Unlock again, go to background for 5m -> onAppForeground locks!
    assertTrue(security.verifyAndUnlock(owner.id, "1234") is PinVerifyResult.Success)
    security.onAppBackground()
    nowMs += 5 * 60_000L
    assertTrue(security.onAppForeground())
    assertTrue(security.uiState.value.isLocked)

    // Manual Lock app now
    assertTrue(security.verifyAndUnlock(owner.id, "1234") is PinVerifyResult.Success)
    security.lockNow("manual")
    assertTrue(security.uiState.value.isLocked)

    val lockAudits = db.auditLogDao().observeAll().first().filter { it.action == "lock" }
    assertEquals(3, lockAudits.size)

    scope.cancel()
  }

  @Test
  fun rolePermissions_staffHidesAllProfitCostAndOwnerSettings() = runTest {
    assertFalse(UserRole.STAFF.canViewProfitAndCost)
    assertFalse(UserRole.STAFF.canAccessCloudSettings)
    assertFalse(UserRole.STAFF.canAccessTeamSettings)
    assertFalse(UserRole.STAFF.canDelete)

    assertTrue(UserRole.PARTNER.canViewProfitAndCost)
    assertTrue(UserRole.PARTNER.canDelete)
    assertFalse(UserRole.PARTNER.canAccessCloudSettings)
    assertFalse(UserRole.PARTNER.canAccessTeamSettings)

    assertTrue(UserRole.OWNER.canViewProfitAndCost)
    assertTrue(UserRole.OWNER.canAccessCloudSettings)
    assertTrue(UserRole.OWNER.canAccessTeamSettings)
    assertTrue(UserRole.OWNER.canDelete)

    // Compose UI assertions: Staff on Home sees no profit cards/charts
    composeRule.setContent {
      DealHeavenTheme(
        mode = ThemeMode.DARK,
        accentTheme = AccentTheme.GOLD,
        fingerprintEnabled = true,
        onSetMode = {},
        onSetAccent = {},
        onSetFingerprintEnabled = {},
      ) {
        HomeScreen(
          role = UserRole.STAFF,
          activeUserName = "Asad",
          homeState = HomeUiState(isLoaded = true, monthOrderCount = 12),
          syncState = SyncUiState(),
          onTapSync = {},
          onOpenSettings = {},
          onOpenPaymentsDue = {},
          onOpenCashbook = {},
          onViewAllSales = {},
          onOpenInvoice = {},
        )
      }
    }
    composeRule.onNodeWithTag("home_staff_hero").assertIsDisplayed()
    assertEquals(0, composeRule.onAllNodesWithText("Profit this month").fetchSemanticsNodes().size)
    assertEquals(0, composeRule.onAllNodesWithText("Profit · last 7 days").fetchSemanticsNodes().size)
  }

  @Test
  fun staffHidesPurchaseProfitBusinessCopyAndCloudTeamSettings() = runTest {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    val security =
      SecurityManager(
        repository = repo,
        clock = { nowMs },
        cryptoDispatcher = Dispatchers.Unconfined,
        scope = scope,
      )
    val staffUser = UserEntity(id = "u_staff", name = "Asad", role = "staff", synced = 1)
    db.userDao().upsert(staffUser)
    security.unlockWithBiometric(staffUser)

    composeRule.setContent {
      DealHeavenTheme(
        mode = ThemeMode.LIGHT,
        accentTheme = AccentTheme.EMERALD,
        fingerprintEnabled = true,
        onSetMode = {},
        onSetAccent = {},
        onSetFingerprintEnabled = {},
      ) {
        SettingsScreen(
          securityState = security.uiState.value,
          securityManager = security,
          syncState = SyncUiState(isJoined = true, shopEmail = "shop@dealheaven.pk"),
          onSyncNow = {},
          onOpenJoinShop = {},
          onSignOut = {},
          onBack = {},
          onLockNow = {},
          onOpenDebugDb = {},
        )
      }
    }
    composeRule.onNodeWithText("Asad · Staff").assertIsDisplayed()
    composeRule.onNodeWithTag("lock_app_button").performScrollTo().assertIsDisplayed()
    assertEquals(0, composeRule.onAllNodesWithText("Cloud sync").fetchSemanticsNodes().size)
    assertEquals(0, composeRule.onAllNodesWithText("Shop team (1)").fetchSemanticsNodes().size)
    assertEquals(0, composeRule.onAllNodesWithText("Local database (Debug)").fetchSemanticsNodes().size)

    scope.cancel()
  }

  @Test
  fun ownerSettings_showsTeamAndCloudSections() = runTest {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    val security =
      SecurityManager(
        repository = repo,
        clock = { nowMs },
        cryptoDispatcher = Dispatchers.Unconfined,
        scope = scope,
      )
    val ownerUser = UserEntity(id = "u_owner", name = "Roman", role = "owner", synced = 1)
    db.userDao().upsert(ownerUser)
    security.unlockWithBiometric(ownerUser)

    composeRule.setContent {
      DealHeavenTheme(
        mode = ThemeMode.DARK,
        accentTheme = AccentTheme.GOLD,
        fingerprintEnabled = true,
        onSetMode = {},
        onSetAccent = {},
        onSetFingerprintEnabled = {},
      ) {
        SettingsScreen(
          securityState = security.uiState.value,
          securityManager = security,
          syncState = SyncUiState(isJoined = true, shopEmail = "shop@dealheaven.pk"),
          onSyncNow = {},
          onOpenJoinShop = {},
          onSignOut = {},
          onBack = {},
          onLockNow = {},
          onOpenDebugDb = {},
        )
      }
    }
    composeRule.onNodeWithText("Roman · Owner").assertIsDisplayed()
    composeRule.onNodeWithTag("settings_team_section").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithTag("settings_cloud_section").performScrollTo().assertIsDisplayed()

    scope.cancel()
  }

  @Test
  fun staffNewSaleAndInvoice_hidePurchasePriceProfitAndBusinessCopy() {
    composeRule.setContent {
      DealHeavenTheme(
        mode = ThemeMode.DARK,
        accentTheme = AccentTheme.SAPPHIRE,
        fingerprintEnabled = false,
        onSetMode = {},
        onSetAccent = {},
        onSetFingerprintEnabled = {},
      ) {
        NewSaleScreen(role = UserRole.STAFF, onBack = {}, onSaveSale = {})
      }
    }
    composeRule.onNodeWithText("Sale (Rs)").assertIsDisplayed()
    assertEquals(0, composeRule.onAllNodesWithText("Purchase (Rs)").fetchSemanticsNodes().size)
    assertEquals(0, composeRule.onAllNodesWithText("Profit").fetchSemanticsNodes().size)
  }

  @Test
  fun staffInvoice_hidesBusinessCopyToggle() {
    composeRule.setContent {
      DealHeavenTheme(
        mode = ThemeMode.DARK,
        accentTheme = AccentTheme.ROSE,
        fingerprintEnabled = false,
        onSetMode = {},
        onSetAccent = {},
        onSetFingerprintEnabled = {},
      ) {
        InvoiceScreenContent(
          isLoaded = true,
          data =
            InvoiceRenderData(
              saleId = "s_1",
              invoiceNo = "DHM-0001",
              dateDisplay = "6 Dec 2026",
              customerDisplay = "Ali · Lahore",
              phone = null,
              modelDisplay = "Dell 3100 · 32GB",
              reseller = null,
              courier = null,
              trackingId = null,
              paymentText = "COD — not received",
              isPaid = false,
              totalAmountText = "Rs 12,000",
              notes = null,
              showBusinessCopy = false,
              costText = null,
              resellerPriceText = null,
              ourProfitText = null,
              isNegativeProfit = false,
              resellerProfitText = null,
            ),
          role = UserRole.STAFF,
          businessCopy = false,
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
    composeRule.onNodeWithText("DEAL HEAVEN").assertIsDisplayed()
    assertEquals(0, composeRule.onAllNodesWithText("Business copy").fetchSemanticsNodes().size)
    assertEquals(0, composeRule.onAllNodesWithText("Our profit").fetchSemanticsNodes().size)
  }

  @Test
  fun advancedSettingsPasswordAndDatabaseCredentialsUpdate() = runTest {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    val security =
      SecurityManager(
        repository = repo,
        clock = { nowMs },
        cryptoDispatcher = Dispatchers.Unconfined,
        scope = scope,
      )

    assertFalse(security.hasAdvancedPassword())

    val setResult = security.setAdvancedPassword(null, "1234", "1234")
    assertEquals(ChangePinResult.Success, setResult)
    assertTrue(security.hasAdvancedPassword())
    assertTrue(security.verifyAdvancedPassword("1234"))
    assertFalse(security.verifyAdvancedPassword("0000"))

    val tokenStore = TestTokenStore()
    val updateRes = security.updateDatabaseCredentials("https://my-shop.supabase.co", "anon-key-999", tokenStore)
    assertTrue(updateRes.isSuccess)

    val cfg = tokenStore.loadConfig()
    assertEquals("https://my-shop.supabase.co", cfg?.projectUrl)
    assertEquals("anon-key-999", cfg?.anonKey)

    scope.cancel()
  }
}

private class TestTokenStore : com.example.data.sync.SecureTokenStore {
  private var config: com.example.data.sync.CloudConfig? = null
  private var refreshToken: String? = null

  override fun saveSession(config: com.example.data.sync.CloudConfig, refreshToken: String) {
    this.config = config
    this.refreshToken = refreshToken
  }
  override fun loadConfig() = config
  override fun loadRefreshToken() = refreshToken
  override fun updateRefreshToken(refreshToken: String) {
    this.refreshToken = refreshToken
  }
  override fun updateDatabaseCredentials(projectUrl: String, anonKey: String) {
    config = config?.copy(projectUrl = projectUrl, anonKey = anonKey)
      ?: com.example.data.sync.CloudConfig(projectUrl = projectUrl, anonKey = anonKey, email = "")
  }
  override fun clearSession() {
    config = null
    refreshToken = null
  }
}
