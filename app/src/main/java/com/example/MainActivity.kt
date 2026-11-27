package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ai.VoiceOrderAiService
import com.example.data.firebase.configureAppCheck
import com.example.data.model.BusinessSettings
import com.example.data.model.CustomerCategory
import com.example.data.model.UiState
import com.example.data.repository.AdminBillingRepository
import com.example.data.repository.SmartTradeRepository
import com.example.data.repository.authStateFlow
import com.example.data.repository.signOutUser
import com.example.ui.screens.AdminCustomersAndStaffScreen
import com.example.ui.screens.AdminDashboardAndVerificationScreen
import com.example.ui.screens.AdminProductsAndPricingScreen
import com.example.ui.screens.AdminReportsAndSettingsScreen
import com.example.ui.screens.AdminStockInventoryScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BusinessProfileScreen
import com.example.ui.screens.CatalogScreen
import com.example.ui.screens.UserDashboardScreen
import com.example.ui.screens.UserDocumentsScreen
import com.example.ui.screens.VoiceAndOrderScreen
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.SmartTradeTheme
import com.example.ui.viewmodel.SmartTradeViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureAppCheck(this, intent)
        setContent {
            SmartTradeTheme {
                SmartTradeApp()
            }
        }
    }
}

private enum class CustomerTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Filled.Home),
    VOICE("Speak", Icons.Filled.Mic),
    CATALOG("Catalog", Icons.Filled.Inventory2),
    DOCS("Bills", Icons.Filled.ReceiptLong),
    PROFILE("Profile", Icons.Filled.Person)
}

private enum class AdminTab(val label: String, val icon: ImageVector) {
    VERIFY("Verify", Icons.Filled.Verified),
    PRODUCTS("Products", Icons.Filled.Storefront),
    STOCK("Stock", Icons.Filled.Inventory),
    PARTIES("Parties", Icons.Filled.Group),
    REPORTS("Reports", Icons.Filled.Analytics)
}

@Composable
private fun SmartTradeApp() {
    val authFlow = remember { Firebase.auth.authStateFlow() }
    val currentUser by authFlow.collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            val vm: SmartTradeViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val appContext = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]!!.applicationContext
                        val dbId = appContext.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(dbId)
                        SmartTradeViewModel(
                            repo = SmartTradeRepository(db),
                            adminRepo = AdminBillingRepository(db),
                            voiceAi = VoiceOrderAiService(),
                            currentUserId = user.uid,
                            userEmail = user.email.orEmpty(),
                            userDisplayName = user.displayName.orEmpty()
                        )
                    }
                }
            )
            AuthenticatedWorkspace(vm = vm)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedWorkspace(vm: SmartTradeViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(vm) {
        vm.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val isAdmin by vm.isAdmin.collectAsStateWithLifecycle()
    val adminWorkspaceActive by vm.adminWorkspaceActive.collectAsStateWithLifecycle()

    val profileState by vm.profileState.collectAsStateWithLifecycle()
    val productsState by vm.productsState.collectAsStateWithLifecycle()
    val myOrdersState by vm.myOrdersState.collectAsStateWithLifecycle()
    val myQuotationsState by vm.myQuotationsState.collectAsStateWithLifecycle()
    val myInvoicesState by vm.myInvoicesState.collectAsStateWithLifecycle()
    val myPaymentsState by vm.myPaymentsState.collectAsStateWithLifecycle()
    val notificationsState by vm.notificationsState.collectAsStateWithLifecycle()
    val favoritesState by vm.favoritesState.collectAsStateWithLifecycle()
    val businessSettingsState by vm.businessSettingsState.collectAsStateWithLifecycle()

    val adminProductsState by vm.adminProductsState.collectAsStateWithLifecycle()
    val adminOrdersState by vm.adminOrdersState.collectAsStateWithLifecycle()
    val adminQuotationsState by vm.adminQuotationsState.collectAsStateWithLifecycle()
    val adminInvoicesState by vm.adminInvoicesState.collectAsStateWithLifecycle()
    val adminCustomersState by vm.adminCustomersState.collectAsStateWithLifecycle()
    val adminRequestsState by vm.adminRequestsState.collectAsStateWithLifecycle()
    val adminPaymentsState by vm.adminPaymentsState.collectAsStateWithLifecycle()
    val stockMovementsState by vm.stockMovementsState.collectAsStateWithLifecycle()
    val priceHistoryState by vm.priceHistoryState.collectAsStateWithLifecycle()
    val productCostsState by vm.productCostsState.collectAsStateWithLifecycle()
    val staffState by vm.staffState.collectAsStateWithLifecycle()

    val draftLines by vm.draftLines.collectAsStateWithLifecycle()
    val voiceProcessing by vm.voiceProcessing.collectAsStateWithLifecycle()
    val lastVoiceTranscript by vm.lastVoiceTranscript.collectAsStateWithLifecycle()
    val lastVoiceSummary by vm.lastVoiceSummary.collectAsStateWithLifecycle()
    val voiceError by vm.voiceError.collectAsStateWithLifecycle()
    val isSubmittingOrder by vm.isSubmittingOrder.collectAsStateWithLifecycle()

    var customerTab by remember { mutableStateOf(CustomerTab.HOME) }
    var adminTab by remember { mutableStateOf(AdminTab.VERIFY) }
    var docsInitialTab by remember { mutableIntStateOf(0) }

    val profile = (profileState as? UiState.Success)?.data
    val catalog = (productsState as? UiState.Success)?.data.orEmpty()
    val myOrders = (myOrdersState as? UiState.Success)?.data.orEmpty()
    val myQuotations = (myQuotationsState as? UiState.Success)?.data.orEmpty()
    val myInvoices = (myInvoicesState as? UiState.Success)?.data.orEmpty()
    val myPayments = (myPaymentsState as? UiState.Success)?.data.orEmpty()
    val notifications = (notificationsState as? UiState.Success)?.data.orEmpty()
    val favorites = (favoritesState as? UiState.Success)?.data.orEmpty()
    val businessSettings = (businessSettingsState as? UiState.Success)?.data ?: BusinessSettings()

    BackHandler(
        enabled = (adminWorkspaceActive && adminTab != AdminTab.VERIFY) ||
            (!adminWorkspaceActive && customerTab != CustomerTab.HOME)
    ) {
        if (adminWorkspaceActive) {
            adminTab = AdminTab.VERIFY
        } else {
            customerTab = CustomerTab.HOME
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = DeepNavy,
                        titleContentColor = Color.White,
                        actionIconContentColor = Color.White
                    ),
                    title = {
                        Column {
                            Text(
                                text = "SmartTrade AI",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (adminWorkspaceActive) "Admin & Billing Console"
                                else profile?.businessName?.ifBlank { "B2B Wholesale Ordering" } ?: "B2B Wholesale Ordering",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        if (!adminWorkspaceActive && draftLines.isNotEmpty()) {
                            Surface(
                                onClick = { customerTab = CustomerTab.VOICE },
                                color = EmeraldAccent,
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier
                                    .padding(end = 6.dp)
                                    .testTag("top_bar_cart_badge")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Filled.ShoppingCart,
                                        contentDescription = "Draft Order",
                                        tint = DeepNavy,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        "${draftLines.size}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = DeepNavy
                                    )
                                }
                            }
                        }

                        if (isAdmin) {
                            Surface(
                                onClick = { vm.switchWorkspace(!adminWorkspaceActive) },
                                color = if (adminWorkspaceActive) EmeraldAccent else Color.White.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier
                                    .padding(end = 8.dp)
                                    .testTag("workspace_switcher_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Filled.AdminPanelSettings,
                                        contentDescription = "Switch Workspace",
                                        tint = if (adminWorkspaceActive) DeepNavy else Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = if (adminWorkspaceActive) "Admin" else "User",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (adminWorkspaceActive) DeepNavy else Color.White
                                    )
                                }
                            }
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        if (adminWorkspaceActive && isAdmin) {
                            AdminTab.entries.forEach { tab ->
                                val pendingCount = if (tab == AdminTab.VERIFY) {
                                    (adminOrdersState as? UiState.Success)?.data?.count {
                                        it.status == "PENDING_VERIFICATION" || it.status == "PRICE_PENDING"
                                    } ?: 0
                                } else 0
                                NavigationBarItem(
                                    selected = adminTab == tab,
                                    onClick = { adminTab = tab },
                                    icon = {
                                        if (pendingCount > 0) {
                                            BadgedBox(badge = { Badge { Text("$pendingCount") } }) {
                                                Icon(tab.icon, contentDescription = tab.label)
                                            }
                                        } else {
                                            Icon(tab.icon, contentDescription = tab.label)
                                        }
                                    },
                                    label = { Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                )
                            }
                        } else {
                            CustomerTab.entries.forEach { tab ->
                                val badgeCount = if (tab == CustomerTab.VOICE) draftLines.size else 0
                                NavigationBarItem(
                                    selected = customerTab == tab,
                                    onClick = { customerTab = tab },
                                    icon = {
                                        if (badgeCount > 0) {
                                            BadgedBox(badge = { Badge { Text("$badgeCount") } }) {
                                                Icon(tab.icon, contentDescription = tab.label)
                                            }
                                        } else {
                                            Icon(tab.icon, contentDescription = tab.label)
                                        }
                                    },
                                    label = { Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                )
                            }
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
                if (useRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        if (adminWorkspaceActive && isAdmin) {
                            AdminTab.entries.forEach { tab ->
                                NavigationRailItem(
                                    selected = adminTab == tab,
                                    onClick = { adminTab = tab },
                                    icon = { Icon(tab.icon, contentDescription = tab.label) },
                                    label = { Text(tab.label) }
                                )
                            }
                        } else {
                            CustomerTab.entries.forEach { tab ->
                                NavigationRailItem(
                                    selected = customerTab == tab,
                                    onClick = { customerTab = tab },
                                    icon = { Icon(tab.icon, contentDescription = tab.label) },
                                    label = { Text(tab.label) }
                                )
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 900.dp)
                            .fillMaxSize()
                    ) {
                        if (profileState is UiState.Loading && productsState is UiState.Loading) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        } else if (adminWorkspaceActive && isAdmin) {
                            val adminOrders = (adminOrdersState as? UiState.Success)?.data.orEmpty()
                            val adminQuotations = (adminQuotationsState as? UiState.Success)?.data.orEmpty()
                            val adminInvoices = (adminInvoicesState as? UiState.Success)?.data.orEmpty()
                            val adminCustomers = (adminCustomersState as? UiState.Success)?.data.orEmpty()
                            val adminProducts = (adminProductsState as? UiState.Success)?.data.orEmpty()
                            val adminRequests = (adminRequestsState as? UiState.Success)?.data.orEmpty()
                            val adminPayments = (adminPaymentsState as? UiState.Success)?.data.orEmpty()
                            val stockMovements = (stockMovementsState as? UiState.Success)?.data.orEmpty()
                            val priceHistory = (priceHistoryState as? UiState.Success)?.data.orEmpty()
                            val productCosts = (productCostsState as? UiState.Success)?.data.orEmpty()
                            val staff = (staffState as? UiState.Success)?.data.orEmpty()

                            when (adminTab) {
                                AdminTab.VERIFY -> AdminDashboardAndVerificationScreen(
                                    orders = adminOrders,
                                    quotations = adminQuotations,
                                    invoices = adminInvoices,
                                    customers = adminCustomers,
                                    products = adminProducts,
                                    productRequests = adminRequests,
                                    observeOrderItems = { orderId -> vm.observeOrderItems(orderId, asAdmin = true) },
                                    onAssignMissingPrice = vm::adminAssignMissingPrice,
                                    onUpdateVerifiedItem = vm::adminUpdateVerifiedItem,
                                    onSendFinalQuotation = vm::adminSendFinalQuotation,
                                    onGenerateInvoice = vm::adminGenerateInvoice,
                                    onUpdateOrderStatus = vm::adminUpdateOrderStatus,
                                    onResolveRequest = vm::adminResolveRequest
                                )

                                AdminTab.PRODUCTS -> AdminProductsAndPricingScreen(
                                    products = adminProducts,
                                    productCosts = productCosts,
                                    priceHistory = priceHistory,
                                    onSaveProduct = vm::adminSaveProduct
                                )

                                AdminTab.STOCK -> AdminStockInventoryScreen(
                                    products = adminProducts,
                                    productCosts = productCosts,
                                    stockMovements = stockMovements,
                                    onRecordStockAdjustment = vm::adminRecordStockAdjustment
                                )

                                AdminTab.PARTIES -> AdminCustomersAndStaffScreen(
                                    customers = adminCustomers,
                                    payments = adminPayments,
                                    staff = staff,
                                    onUpdateCustomerTier = vm::adminUpdateCustomerTier,
                                    onVerifyPayment = vm::adminVerifyPayment,
                                    onSaveStaff = vm::adminSaveStaff
                                )

                                AdminTab.REPORTS -> AdminReportsAndSettingsScreen(
                                    orders = adminOrders,
                                    invoices = adminInvoices,
                                    products = adminProducts,
                                    productCosts = productCosts,
                                    customers = adminCustomers,
                                    businessSettings = businessSettings,
                                    onSaveBusinessSettings = vm::adminSaveBusinessSettings
                                )
                            }
                        } else {
                            when (customerTab) {
                                CustomerTab.HOME -> UserDashboardScreen(
                                    profile = profile,
                                    userDisplayName = vm.userDisplayName,
                                    orders = myOrders,
                                    quotations = myQuotations,
                                    notifications = notifications,
                                    onSpeakOrderClick = { customerTab = CustomerTab.VOICE },
                                    onQuickOrderClick = { customerTab = CustomerTab.VOICE },
                                    onRepeatLastOrder = {
                                        vm.repeatLastOrder()
                                        customerTab = CustomerTab.VOICE
                                    },
                                    onOpenCatalog = { customerTab = CustomerTab.CATALOG },
                                    onOpenInvoices = {
                                        docsInitialTab = 2
                                        customerTab = CustomerTab.DOCS
                                    },
                                    onOpenOrderDetail = {
                                        docsInitialTab = 0
                                        customerTab = CustomerTab.DOCS
                                    },
                                    onMarkNotificationRead = vm::markNotificationRead
                                )

                                CustomerTab.VOICE -> VoiceAndOrderScreen(
                                    profile = profile,
                                    catalog = catalog,
                                    favorites = favorites,
                                    draftLines = draftLines,
                                    voiceProcessing = voiceProcessing,
                                    lastTranscript = lastVoiceTranscript,
                                    lastSummary = lastVoiceSummary,
                                    voiceError = voiceError,
                                    isSubmitting = isSubmittingOrder,
                                    onProcessVoiceOrText = vm::processVoiceOrTextOrder,
                                    onResolveMatch = vm::resolveSuggestedMatch,
                                    onUpdateLine = vm::updateDraftLine,
                                    onRemoveLine = vm::removeDraftLine,
                                    onClearDraft = vm::clearDraft,
                                    onRepeatLastOrder = vm::repeatLastOrder,
                                    onAddBarcodeOrSku = vm::addProductByBarcode,
                                    onImportCsvText = vm::importCsvOrderLines,
                                    onAddCatalogProduct = { prod -> vm.addProductToDraft(prod) },
                                    onSendMissingProductRequest = vm::submitMissingProductRequest,
                                    onSubmitOrder = { addr, date, notes, saveDraft ->
                                        vm.submitOrder(addr, date, notes, saveDraft) {
                                            docsInitialTab = 0
                                            customerTab = CustomerTab.DOCS
                                        }
                                    }
                                )

                                CustomerTab.CATALOG -> CatalogScreen(
                                    products = catalog,
                                    favorites = favorites,
                                    customerCategory = profile?.categoryEnum() ?: CustomerCategory.RETAIL,
                                    onAddProduct = { prod, qty -> vm.addProductToDraft(prod, qty) },
                                    onToggleFavorite = vm::toggleFavorite,
                                    onSubmitMissingRequest = vm::submitMissingProductRequest
                                )

                                CustomerTab.DOCS -> UserDocumentsScreen(
                                    initialTab = docsInitialTab,
                                    orders = myOrders,
                                    quotations = myQuotations,
                                    invoices = myInvoices,
                                    payments = myPayments,
                                    observeOrderItems = { orderId -> vm.observeOrderItems(orderId, asAdmin = false) },
                                    loadQuotationItems = { qId -> vm.loadQuotationItems(qId, asAdmin = false) },
                                    loadInvoiceItems = { invId -> vm.loadInvoiceItems(invId, asAdmin = false) },
                                    onRespondQuotation = vm::respondToQuotation,
                                    onRecordPayment = vm::recordCustomerPayment
                                )

                                CustomerTab.PROFILE -> BusinessProfileScreen(
                                    profile = profile,
                                    userEmail = vm.userEmail,
                                    userDisplayName = vm.userDisplayName,
                                    onSave = vm::saveBusinessProfile,
                                    onSignOut = {
                                        signOutUser(
                                            credentialManager = credentialManager,
                                            scope = scope
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
