package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.model.UiState
import com.example.data.preferences.LowStockPreferences
import com.example.data.repository.KiranaRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutShopkeeper
import com.example.ui.screens.BarcodeScannerScreen
import com.example.ui.screens.BillingScreen
import com.example.ui.screens.CustomerDetailScreen
import com.example.ui.screens.CustomersScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.MoreHubScreen
import com.example.ui.screens.ProductsScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SocietiesScreen
import com.example.ui.screens.UdhaarLedgerScreen
import com.example.ui.theme.KiranaGreen
import com.example.ui.theme.KiranaGreenLight
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SmartKiranaTheme
import com.example.ui.viewmodel.KiranaViewModel
import com.example.util.LowStockNotifier
import com.example.util.buildLowStockSignature
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

object KiranaRoutes {
    const val DASHBOARD = "dashboard"
    const val BILLING = "billing"
    const val PRODUCTS = "products"
    const val SOCIETIES = "societies"
    const val MORE = "more"
    const val SCANNER = "scanner"
    const val CUSTOMERS = "customers"
    const val UDHAAR = "udhaar"
    const val REPORTS = "reports"
    const val SETTINGS = "settings"
    const val CUSTOMER_DETAIL = "customer_detail/{customerId}"
    fun customerDetail(customerId: String) = "customer_detail/$customerId"
}

private data class TopNavDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val topNavDestinations = listOf(
    TopNavDestination(KiranaRoutes.DASHBOARD, "Home", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
    TopNavDestination(KiranaRoutes.BILLING, "Billing", Icons.Rounded.PointOfSale, Icons.Outlined.PointOfSale),
    TopNavDestination(KiranaRoutes.PRODUCTS, "Products", Icons.Rounded.Inventory2, Icons.Outlined.Inventory2),
    TopNavDestination(KiranaRoutes.SOCIETIES, "Societies", Icons.Rounded.Apartment, Icons.Outlined.Apartment),
    TopNavDestination(KiranaRoutes.MORE, "More", Icons.Rounded.GridView, Icons.Outlined.GridView)
)

class MainActivity : ComponentActivity() {
    private var openLowStockRequested by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (intent?.getBooleanExtra(LowStockNotifier.EXTRA_OPEN_LOW_STOCK, false) == true) {
            openLowStockRequested = true
        }
        setContent {
            SmartKiranaTheme {
                AppContent(
                    openLowStockRequested = openLowStockRequested,
                    onConsumeOpenLowStockRequest = { openLowStockRequested = false }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(LowStockNotifier.EXTRA_OPEN_LOW_STOCK, false)) {
            openLowStockRequested = true
        }
    }
}

@Composable
fun AppContent(
    openLowStockRequested: Boolean = false,
    onConsumeOpenLowStockRequest: () -> Unit = {}
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            SmartKiranaAppShell(
                currentUserId = user.uid,
                openLowStockRequested = openLowStockRequested,
                onConsumeOpenLowStockRequest = onConsumeOpenLowStockRequest
            )
        }
    }
}

@Composable
fun SmartKiranaAppShell(
    currentUserId: String,
    openLowStockRequested: Boolean = false,
    onConsumeOpenLowStockRequest: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: KiranaViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                KiranaViewModel(
                    repository = KiranaRepository(db),
                    currentUserId = currentUserId,
                    lowStockPreferences = LowStockPreferences(app)
                )
            }
        }
    )

    val shopState by viewModel.shopState.collectAsStateWithLifecycle()
    val lowStockSettings by viewModel.lowStockSettings.collectAsStateWithLifecycle()
    val lowStockAlerts by viewModel.lowStockAlerts.collectAsStateWithLifecycle()
    val billingDraft by viewModel.billingDraft.collectAsStateWithLifecycle()
    val lastSavedBill by viewModel.lastSavedBill.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    var openAddProductImmediately by remember { mutableStateOf(false) }
    var openLowStockImmediately by remember { mutableStateOf(false) }

    LaunchedEffect(openLowStockRequested, shopState) {
        if (openLowStockRequested && shopState is UiState.Success) {
            openLowStockImmediately = true
            navController.navigate(KiranaRoutes.PRODUCTS) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
            onConsumeOpenLowStockRequest()
        }
    }

    LaunchedEffect(shopState, lowStockAlerts, lowStockSettings.notificationsEnabled) {
        if (shopState !is UiState.Success) return@LaunchedEffect
        if (!lowStockSettings.notificationsEnabled) {
            LowStockNotifier.cancelLowStockNotification(context)
            return@LaunchedEffect
        }
        if (lowStockAlerts.isEmpty()) {
            LowStockNotifier.cancelLowStockNotification(context)
            if (lowStockSettings.lastNotifiedSignature.isNotEmpty()) {
                viewModel.markLowStockNotified("")
            }
            return@LaunchedEffect
        }
        val signature = buildLowStockSignature(lowStockAlerts)
        if (signature != lowStockSettings.lastNotifiedSignature) {
            val posted = LowStockNotifier.postLowStockNotification(context, lowStockAlerts)
            if (posted) {
                viewModel.markLowStockNotified(signature)
            }
        }
    }

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val showChrome = currentRoute in topNavDestinations.map { it.route }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (showChrome && !isWideScreen) {
                    NavigationBar(containerColor = PureWhite) {
                        topNavDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = KiranaGreen,
                                    selectedTextColor = KiranaGreen,
                                    indicatorColor = KiranaGreenLight
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showChrome && isWideScreen) {
                    NavigationRail(containerColor = PureWhite) {
                        topNavDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = KiranaGreen,
                                    selectedTextColor = KiranaGreen,
                                    indicatorColor = KiranaGreenLight
                                )
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (val state = shopState) {
                        is UiState.Loading -> {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    CircularProgressIndicator(color = KiranaGreen)
                                    Text(
                                        "Loading your kirana store...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(top = 12.dp)
                                    )
                                }
                            }
                        }

                        is UiState.Error -> {
                            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(state.message, color = MaterialTheme.colorScheme.error)
                                    Button(
                                        onClick = {
                                            signOutShopkeeper(credentialManager, scope)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = KiranaGreen),
                                        modifier = Modifier.padding(top = 12.dp)
                                    ) {
                                        Text("Sign Out & Retry")
                                    }
                                }
                            }
                        }

                        is UiState.Success -> {
                            val data = state.data
                            NavHost(
                                navController = navController,
                                startDestination = KiranaRoutes.DASHBOARD,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                composable(KiranaRoutes.DASHBOARD) {
                                    DashboardScreen(
                                        data = data,
                                        lowStockAlerts = lowStockAlerts,
                                        lowStockSettings = lowStockSettings,
                                        onNavigateBilling = { navigateTopLevel(KiranaRoutes.BILLING) },
                                        onNavigateScanner = { navController.navigate(KiranaRoutes.SCANNER) },
                                        onNavigateProducts = { openAdd ->
                                            openAddProductImmediately = openAdd
                                            navigateTopLevel(KiranaRoutes.PRODUCTS)
                                        },
                                        onNavigateLowStockProducts = {
                                            openLowStockImmediately = true
                                            navigateTopLevel(KiranaRoutes.PRODUCTS)
                                        },
                                        onNavigateCustomers = { navController.navigate(KiranaRoutes.CUSTOMERS) },
                                        onNavigateSocieties = { navigateTopLevel(KiranaRoutes.SOCIETIES) },
                                        onNavigateUdhaar = { navController.navigate(KiranaRoutes.UDHAAR) },
                                        onNavigateReports = { navController.navigate(KiranaRoutes.REPORTS) },
                                        onNavigateSettings = { navController.navigate(KiranaRoutes.SETTINGS) },
                                        onAdjustStock = viewModel::adjustStock,
                                        onToggleNotifications = viewModel::setLowStockNotificationsEnabled,
                                        onSaveDefaultThreshold = viewModel::updateDefaultLowStockThreshold,
                                        onApplyThresholdToAll = viewModel::applyThresholdToAllProducts,
                                        onDismissLowStockBanner = viewModel::dismissLowStockBanner,
                                        onMessage = viewModel::emitMessage
                                    )
                                }

                                composable(KiranaRoutes.BILLING) {
                                    BillingScreen(
                                        data = data,
                                        draft = billingDraft,
                                        lastSavedBill = lastSavedBill,
                                        onSelectCustomerType = viewModel::setBillingCustomerType,
                                        onSelectCustomer = viewModel::selectBillingCustomer,
                                        onWalkInChanged = viewModel::updateWalkInDetails,
                                        onAddProduct = { p -> viewModel.addProductToCart(p, 1.0) },
                                        onUpdateQty = viewModel::updateCartItemQuantity,
                                        onRemoveProduct = viewModel::removeFromCart,
                                        onUpdateCharges = viewModel::updateBillingCharges,
                                        onUpdatePayment = viewModel::updateBillingPayment,
                                        onOpenScanner = { navController.navigate(KiranaRoutes.SCANNER) },
                                        onSaveBill = { viewModel.saveCurrentBill() },
                                        onDismissSavedBill = viewModel::dismissSavedBillSheet,
                                        onMessage = viewModel::emitMessage
                                    )
                                }

                                composable(KiranaRoutes.SCANNER) {
                                    BarcodeScannerScreen(
                                        products = data.products,
                                        categories = data.categories,
                                        currencySymbol = data.settings.currencySymbol.ifBlank { "₹" },
                                        defaultLowStockThreshold = lowStockSettings.defaultLowStockThreshold,
                                        onAddToBill = { product, qty ->
                                            viewModel.addProductToCart(product, qty)
                                        },
                                        onSaveNewProduct = { prod, onSaved ->
                                            viewModel.saveProduct(prod, onSaved)
                                        },
                                        onGoToBilling = {
                                            navController.popBackStack()
                                            navigateTopLevel(KiranaRoutes.BILLING)
                                        },
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                composable(KiranaRoutes.PRODUCTS) {
                                    ProductsScreen(
                                        data = data,
                                        openAddImmediately = openAddProductImmediately,
                                        onConsumeOpenAdd = { openAddProductImmediately = false },
                                        openLowStockOnly = openLowStockImmediately,
                                        onConsumeOpenLowStock = { openLowStockImmediately = false },
                                        lowStockSettings = lowStockSettings,
                                        lowStockAlerts = lowStockAlerts,
                                        onToggleNotifications = viewModel::setLowStockNotificationsEnabled,
                                        onSaveDefaultThreshold = viewModel::updateDefaultLowStockThreshold,
                                        onApplyThresholdToAll = viewModel::applyThresholdToAllProducts,
                                        onOpenScanner = { navController.navigate(KiranaRoutes.SCANNER) },
                                        onSaveProduct = { prod -> viewModel.saveProduct(prod) },
                                        onDeleteProduct = viewModel::deleteProduct,
                                        onAdjustStock = viewModel::adjustStock,
                                        onSaveCategory = viewModel::saveCategory,
                                        onAddToBill = { prod ->
                                            viewModel.addProductToCart(prod, 1.0)
                                            navigateTopLevel(KiranaRoutes.BILLING)
                                        }
                                    )
                                }

                                composable(KiranaRoutes.SOCIETIES) {
                                    SocietiesScreen(
                                        data = data,
                                        onSaveSociety = { soc -> viewModel.saveSociety(soc) },
                                        onDeleteSociety = viewModel::deleteSociety,
                                        onSaveCustomer = { cust -> viewModel.saveCustomer(cust) },
                                        onOpenCustomerDetail = { custId ->
                                            navController.navigate(KiranaRoutes.customerDetail(custId))
                                        }
                                    )
                                }

                                composable(KiranaRoutes.MORE) {
                                    MoreHubScreen(
                                        onOpenCustomers = { navController.navigate(KiranaRoutes.CUSTOMERS) },
                                        onOpenUdhaar = { navController.navigate(KiranaRoutes.UDHAAR) },
                                        onOpenReports = { navController.navigate(KiranaRoutes.REPORTS) },
                                        onOpenScanner = { navController.navigate(KiranaRoutes.SCANNER) },
                                        onOpenSettings = { navController.navigate(KiranaRoutes.SETTINGS) }
                                    )
                                }

                                composable(KiranaRoutes.CUSTOMERS) {
                                    CustomersScreen(
                                        data = data,
                                        onSaveCustomer = { cust -> viewModel.saveCustomer(cust) },
                                        onDeleteCustomer = { custId -> viewModel.deleteCustomer(custId) },
                                        onOpenCustomerDetail = { custId ->
                                            navController.navigate(KiranaRoutes.customerDetail(custId))
                                        }
                                    )
                                }

                                composable(
                                    route = KiranaRoutes.CUSTOMER_DETAIL,
                                    arguments = listOf(navArgument("customerId") { type = NavType.StringType })
                                ) { entry ->
                                    val customerId = entry.arguments?.getString("customerId").orEmpty()
                                    CustomerDetailScreen(
                                        customerId = customerId,
                                        data = data,
                                        onRecordPaymentOrUdhaar = viewModel::recordPaymentOrUdhaar,
                                        onBack = { navController.popBackStack() },
                                        onMessage = viewModel::emitMessage
                                    )
                                }

                                composable(KiranaRoutes.UDHAAR) {
                                    UdhaarLedgerScreen(
                                        data = data,
                                        onRecordPaymentOrUdhaar = viewModel::recordPaymentOrUdhaar,
                                        onOpenCustomerDetail = { custId ->
                                            navController.navigate(KiranaRoutes.customerDetail(custId))
                                        },
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                composable(KiranaRoutes.REPORTS) {
                                    ReportsScreen(
                                        data = data,
                                        onBack = { navController.popBackStack() },
                                        onMessage = viewModel::emitMessage
                                    )
                                }

                                composable(KiranaRoutes.SETTINGS) {
                                    SettingsScreen(
                                        settings = data.settings,
                                        lowStockSettings = lowStockSettings,
                                        onToggleLowStockNotifications = viewModel::setLowStockNotificationsEnabled,
                                        onSaveDefaultLowStockThreshold = viewModel::updateDefaultLowStockThreshold,
                                        onApplyThresholdToAllProducts = viewModel::applyThresholdToAllProducts,
                                        onSaveSettings = viewModel::saveShopSettings,
                                        onExportBackup = { viewModel.createBackupFile(context) },
                                        onSignOut = { signOutShopkeeper(credentialManager, scope) },
                                        onBack = { navController.popBackStack() },
                                        onMessage = viewModel::emitMessage
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
