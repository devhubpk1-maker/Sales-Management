package com.example

import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.DealHeavenRepository
import com.example.data.ThemePreferencesRepository
import com.example.data.ThemePrefsState
import com.example.data.db.DealHeavenDatabase
import com.example.data.security.SecurityManager
import com.example.data.sync.KeystoreTokenStore
import com.example.data.sync.OkHttpSupabaseTransport
import com.example.data.sync.SecureTokenStore
import com.example.data.sync.SupabaseAuthManager
import com.example.data.sync.SyncEngine
import com.example.data.sync.SyncManager
import com.example.ui.components.GlassTabBar
import com.example.ui.navigation.MainTab
import com.example.ui.navigation.NavRoutes
import com.example.ui.screens.CashbookScreen
import com.example.ui.screens.DebugDbScreen
import com.example.ui.screens.DebugDbViewModel
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.HomeViewModel
import com.example.ui.screens.InvoiceScreen
import com.example.ui.screens.InvoiceViewModel
import com.example.ui.screens.JoinShopScreen
import com.example.ui.screens.LockScreen
import com.example.ui.screens.NewSaleScreen
import com.example.ui.screens.PaymentsDueScreen
import com.example.ui.screens.PaymentsDueViewModel
import com.example.ui.screens.ResellersScreen
import com.example.ui.screens.SalesScreen
import com.example.ui.screens.SalesViewModel
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WorkbookScreen
import com.example.ui.theme.DealHeavenTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    val prefsRepo = ThemePreferencesRepository(applicationContext)
    val db = DealHeavenDatabase.getInstance(applicationContext)
    val repository = DealHeavenRepository(db)
    val secureTokenStore = KeystoreTokenStore(applicationContext)
    val transport = OkHttpSupabaseTransport()
    val authManager = SupabaseAuthManager(transport = transport, tokenStore = secureTokenStore)
    val syncEngine = SyncEngine(db = db, transport = transport, authManager = authManager)
    val syncManager = SyncManager(repository = repository, authManager = authManager, syncEngine = syncEngine)
    val securityManager = SecurityManager(repository = repository)

    setContent {
      val prefs by prefsRepo.state.collectAsStateWithLifecycle(initialValue = ThemePrefsState())
      val scope = rememberCoroutineScope()

      val lifecycleOwner = LocalLifecycleOwner.current
      DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
          when (event) {
            Lifecycle.Event.ON_START -> {
              syncManager.onAppForeground()
              scope.launch { securityManager.onAppForeground() }
            }
            Lifecycle.Event.ON_STOP -> {
              syncManager.onAppBackground()
              securityManager.onAppBackground()
            }
            else -> Unit
          }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
      }

      DealHeavenTheme(
        mode = prefs.mode,
        accentTheme = prefs.accent,
        fingerprintEnabled = prefs.fingerprintEnabled,
        onSetMode = { mode -> scope.launch { prefsRepo.setMode(mode) } },
        onSetAccent = { accent -> scope.launch { prefsRepo.setAccent(accent) } },
        onSetFingerprintEnabled = { enabled ->
          scope.launch { prefsRepo.setFingerprintEnabled(enabled) }
        },
      ) {
        DealHeavenApp(
          repository = repository,
          syncManager = syncManager,
          securityManager = securityManager,
          initiallyJoined = authManager.isJoined(),
        )
      }
    }
  }
}

@Composable
fun DealHeavenApp(
  repository: DealHeavenRepository,
  syncManager: SyncManager,
  securityManager: SecurityManager,
  initiallyJoined: Boolean,
) {
  val navController = rememberNavController()
  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = backStackEntry?.destination?.route
  val syncState by syncManager.uiState.collectAsStateWithLifecycle()
  val securityState by securityManager.uiState.collectAsStateWithLifecycle()
  val scope = rememberCoroutineScope()
  val role = securityState.role

  // Periodic idle check while unlocked
  LaunchedEffect(securityState.isLocked, securityState.autoLockMinutes) {
    if (!securityState.isLocked) {
      while (isActive) {
        delay(5_000L)
        securityManager.checkIdleTimeout()
      }
    }
  }

  val activeTab =
    remember(currentRoute) {
      when {
        currentRoute == NavRoutes.SALES -> MainTab.SALES
        currentRoute == NavRoutes.CASHBOOK -> MainTab.PAYMENTS
        currentRoute == NavRoutes.RESELLERS ||
          currentRoute?.startsWith("workbook/") == true -> MainTab.RESELLERS
        else -> MainTab.HOME
      }
    }

  val showTabBar =
    !securityState.isLocked &&
      currentRoute in
      setOf(
        NavRoutes.HOME,
        NavRoutes.SALES,
        NavRoutes.CASHBOOK,
        NavRoutes.RESELLERS,
        NavRoutes.PAYMENTS_DUE,
      )

  val switchTab: (MainTab) -> Unit = { tab ->
    navController.navigate(tab.route) {
      popUpTo(NavRoutes.HOME) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  Box(
    modifier =
      Modifier.fillMaxSize().pointerInput(Unit) {
        awaitPointerEventScope {
          while (true) {
            awaitPointerEvent(PointerEventPass.Initial)
            securityManager.recordUserInteraction()
          }
        }
      },
  ) {
    NavHost(
      navController = navController,
      startDestination = if (initiallyJoined) NavRoutes.HOME else NavRoutes.JOIN_SHOP,
      modifier = Modifier.fillMaxSize(),
    ) {
      composable(NavRoutes.JOIN_SHOP) {
        val canPop = navController.previousBackStackEntry != null
        JoinShopScreen(
          syncManager = syncManager,
          initialUrl = syncState.projectUrl.orEmpty(),
          initialEmail = syncState.shopEmail.orEmpty(),
          canGoBack = canPop,
          onJoined = {
            navController.navigate(NavRoutes.HOME) {
              popUpTo(NavRoutes.JOIN_SHOP) { inclusive = true }
              launchSingleTop = true
            }
          },
          onContinueOffline = {
            if (!securityState.hasTeamUsers) {
              securityManager.unlockOfflineOwnerSession()
            }
            if (canPop) {
              navController.popBackStack()
            } else {
              navController.navigate(NavRoutes.HOME) {
                popUpTo(NavRoutes.JOIN_SHOP) { inclusive = true }
                launchSingleTop = true
              }
            }
          },
        )
      }

      composable(NavRoutes.HOME) {
        val homeVm: HomeViewModel = viewModel(factory = HomeViewModel.factory(repository))
        LaunchedEffect(role) { homeVm.setRole(role) }
        val homeState by homeVm.uiState.collectAsStateWithLifecycle()
        HomeScreen(
          role = role,
          activeUserName = securityState.activeUser?.name,
          homeState = homeState,
          syncState = syncState,
          onTapSync = {
            if (!role.canAccessCloudSettings) return@HomeScreen
            if (syncState.isJoined) {
              syncManager.syncNow()
            } else {
              navController.navigate(NavRoutes.JOIN_SHOP)
            }
          },
          onOpenSettings = { navController.navigate(NavRoutes.SETTINGS) },
          onOpenPaymentsDue = { navController.navigate(NavRoutes.PAYMENTS_DUE) },
          onOpenCashbook = { switchTab(MainTab.PAYMENTS) },
          onViewAllSales = { switchTab(MainTab.SALES) },
          onOpenInvoice = { saleKey -> navController.navigate(NavRoutes.invoice(saleKey)) },
        )
      }

      composable(NavRoutes.SALES) {
        val salesVm: SalesViewModel = viewModel(factory = SalesViewModel.factory(repository))
        SalesScreen(
          viewModel = salesVm,
          onOpenInvoice = { saleKey -> navController.navigate(NavRoutes.invoice(saleKey)) },
        )
      }

      composable(NavRoutes.CASHBOOK) { CashbookScreen() }

      composable(NavRoutes.RESELLERS) {
        ResellersScreen(
          role = role,
          onOpenWorkbook = { name -> navController.navigate(NavRoutes.workbook(name)) },
        )
      }

      composable(
        route = NavRoutes.WORKBOOK,
        arguments = listOf(navArgument("resellerName") { type = NavType.StringType }),
      ) { entry ->
        val resellerName = entry.arguments?.getString("resellerName") ?: "Farrukh Abbas"
        WorkbookScreen(
          resellerName = resellerName,
          role = role,
          onBack = { navController.popBackStack() },
          onOpenInvoice = { inv -> navController.navigate(NavRoutes.invoice(inv)) },
          onAddSale = { navController.navigate(NavRoutes.newSale()) },
        )
      }

      composable(
        route = NavRoutes.NEW_SALE,
        arguments =
          listOf(
            navArgument("saleId") {
              type = NavType.StringType
              nullable = true
              defaultValue = null
            },
          ),
      ) { entry ->
        val editSaleId = entry.arguments?.getString("saleId")
        NewSaleScreen(
          role = role,
          onBack = { navController.popBackStack() },
          onSaveSale = { savedId ->
            navController.navigate(NavRoutes.invoice(savedId)) {
              popUpTo(NavRoutes.NEW_SALE) { inclusive = true }
            }
          },
          repository = repository,
          syncManager = syncManager,
          editSaleId = editSaleId,
          activeUser = securityState.activeUser,
        )
      }

      composable(NavRoutes.SETTINGS) {
        SettingsScreen(
          securityState = securityState,
          securityManager = securityManager,
          syncState = syncState,
          onSyncNow = { if (role.canAccessCloudSettings) syncManager.syncNow() },
          onOpenJoinShop = {
            if (role.canAccessCloudSettings) {
              navController.navigate(NavRoutes.JOIN_SHOP)
            }
          },
          onSignOut = {
            if (role.canAccessCloudSettings) {
              syncManager.signOut()
            }
          },
          onBack = { navController.popBackStack() },
          onLockNow = {
            scope.launch { securityManager.lockNow(reason = "manual") }
          },
          onOpenDebugDb = {
            if (role.canAccessCloudSettings) {
              navController.navigate(NavRoutes.DEBUG_DB)
            }
          },
        )
      }

      composable(NavRoutes.DEBUG_DB) {
        val debugVm: DebugDbViewModel = viewModel(factory = DebugDbViewModel.factory(repository))
        DebugDbScreen(
          viewModel = debugVm,
          onBack = { navController.popBackStack() },
        )
      }

      composable(
        route = NavRoutes.INVOICE,
        arguments = listOf(navArgument("invoiceNo") { type = NavType.StringType }),
      ) { entry ->
        val invoiceKey = entry.arguments?.getString("invoiceNo") ?: ""
        val invoiceVm: InvoiceViewModel =
          viewModel(
            key = "invoice_$invoiceKey",
            factory = InvoiceViewModel.factory(invoiceKey, repository),
          )
        InvoiceScreen(
          viewModel = invoiceVm,
          role = role,
          activeUser = securityState.activeUser,
          onBack = { navController.popBackStack() },
          onEdit = { saleId -> navController.navigate(NavRoutes.newSale(saleId)) },
        )
      }

      composable(NavRoutes.PAYMENTS_DUE) {
        val paymentsDueVm: PaymentsDueViewModel =
          viewModel(factory = PaymentsDueViewModel.factory(repository, syncManager))
        PaymentsDueScreen(
          viewModel = paymentsDueVm,
          activeUser = securityState.activeUser,
          onBack = { navController.popBackStack() },
        )
      }
    }

    if (showTabBar) {
      GlassTabBar(
        activeTab = activeTab,
        onSelectTab = switchTab,
        onNewSale = { navController.navigate(NavRoutes.newSale()) },
        modifier = Modifier.align(Alignment.BottomCenter),
      )
    }

    // Lock screen overlay (blocks back navigation while locked unless user is on Join Shop screen)
    if (securityState.isLocked && currentRoute != NavRoutes.JOIN_SHOP) {
      BackHandler { /* Prevent dismissing lock gate via back button */ }
      LockScreen(
        securityState = securityState,
        securityManager = securityManager,
        isJoined = syncState.isJoined,
        onSyncNow = { syncManager.syncNow() },
        onOpenJoinShop = { navController.navigate(NavRoutes.JOIN_SHOP) },
        onUnlocked = {
          if (currentRoute == NavRoutes.SETTINGS || currentRoute == NavRoutes.DEBUG_DB) {
            navController.popBackStack(NavRoutes.HOME, inclusive = false)
          }
        },
      )
    }
  }
}
