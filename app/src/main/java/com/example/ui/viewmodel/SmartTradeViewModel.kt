package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.VoiceOrderAiService
import com.example.data.model.AppNotification
import com.example.data.model.BusinessSettings
import com.example.data.model.CustomerCategory
import com.example.data.model.CustomerProfile
import com.example.data.model.DraftOrderLine
import com.example.data.model.FavoriteProduct
import com.example.data.model.Invoice
import com.example.data.model.InvoiceItem
import com.example.data.model.Order
import com.example.data.model.OrderItem
import com.example.data.model.PaymentRecord
import com.example.data.model.PriceHistory
import com.example.data.model.Product
import com.example.data.model.ProductCost
import com.example.data.model.ProductRequest
import com.example.data.model.Quotation
import com.example.data.model.QuotationItem
import com.example.data.model.StaffMember
import com.example.data.model.StockMovement
import com.example.data.model.SupportedUnit
import com.example.data.model.UiState
import com.example.data.repository.AdminBillingRepository
import com.example.data.repository.SmartTradeRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

class SmartTradeViewModel(
    private val repo: SmartTradeRepository,
    private val adminRepo: AdminBillingRepository,
    private val voiceAi: VoiceOrderAiService,
    val currentUserId: String,
    val userEmail: String,
    val userDisplayName: String
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _isAdmin = MutableStateFlow(repo.isBootstrappedAdmin())
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private val _adminWorkspaceActive = MutableStateFlow(false)
    val adminWorkspaceActive: StateFlow<Boolean> = _adminWorkspaceActive.asStateFlow()

    // Core Customer-Scoped Streams
    val profileState: StateFlow<UiState<CustomerProfile?>> =
        repo.observeCustomerProfile(currentUserId).toUiStateFlow("profile")

    val productsState: StateFlow<UiState<List<Product>>> =
        repo.observeActiveProducts().toUiStateFlow("products")

    val myOrdersState: StateFlow<UiState<List<Order>>> =
        repo.observeMyOrders(currentUserId).toUiStateFlow("my_orders")

    val myQuotationsState: StateFlow<UiState<List<Quotation>>> =
        repo.observeMyQuotations(currentUserId).toUiStateFlow("my_quotations")

    val myInvoicesState: StateFlow<UiState<List<Invoice>>> =
        repo.observeMyInvoices(currentUserId).toUiStateFlow("my_invoices")

    val myPaymentsState: StateFlow<UiState<List<PaymentRecord>>> =
        repo.observeMyPayments(currentUserId).toUiStateFlow("my_payments")

    val myProductRequestsState: StateFlow<UiState<List<ProductRequest>>> =
        repo.observeMyProductRequests(currentUserId).toUiStateFlow("my_requests")

    val notificationsState: StateFlow<UiState<List<AppNotification>>> =
        repo.observeNotifications(currentUserId).toUiStateFlow("notifications")

    val favoritesState: StateFlow<UiState<List<FavoriteProduct>>> =
        repo.observeFavorites(currentUserId).toUiStateFlow("favorites")

    val businessSettingsState: StateFlow<UiState<BusinessSettings>> =
        repo.observeBusinessSettings().toUiStateFlow("business_settings")

    // Admin Streams (only active when user is verified admin)
    val adminProductsState: StateFlow<UiState<List<Product>>> =
        if (repo.isBootstrappedAdmin()) adminRepo.observeAllProductsAdmin().toUiStateFlow("admin_products")
        else flowOf(UiState.Success(emptyList<Product>())).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Success(emptyList()))

    val adminOrdersState: StateFlow<UiState<List<Order>>> =
        if (repo.isBootstrappedAdmin()) adminRepo.observeAllOrdersAdmin().toUiStateFlow("admin_orders")
        else flowOf(UiState.Success(emptyList<Order>())).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Success(emptyList()))

    val adminQuotationsState: StateFlow<UiState<List<Quotation>>> =
        if (repo.isBootstrappedAdmin()) adminRepo.observeAllQuotationsAdmin().toUiStateFlow("admin_quotations")
        else flowOf(UiState.Success(emptyList<Quotation>())).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Success(emptyList()))

    val adminInvoicesState: StateFlow<UiState<List<Invoice>>> =
        if (repo.isBootstrappedAdmin()) adminRepo.observeAllInvoicesAdmin().toUiStateFlow("admin_invoices")
        else flowOf(UiState.Success(emptyList<Invoice>())).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Success(emptyList()))

    val adminCustomersState: StateFlow<UiState<List<CustomerProfile>>> =
        if (repo.isBootstrappedAdmin()) adminRepo.observeAllCustomersAdmin().toUiStateFlow("admin_customers")
        else flowOf(UiState.Success(emptyList<CustomerProfile>())).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Success(emptyList()))

    val adminRequestsState: StateFlow<UiState<List<ProductRequest>>> =
        if (repo.isBootstrappedAdmin()) adminRepo.observeAllProductRequestsAdmin().toUiStateFlow("admin_requests")
        else flowOf(UiState.Success(emptyList<ProductRequest>())).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Success(emptyList()))

    val adminPaymentsState: StateFlow<UiState<List<PaymentRecord>>> =
        if (repo.isBootstrappedAdmin()) adminRepo.observeAllPaymentsAdmin().toUiStateFlow("admin_payments")
        else flowOf(UiState.Success(emptyList<PaymentRecord>())).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Success(emptyList()))

    val stockMovementsState: StateFlow<UiState<List<StockMovement>>> =
        if (repo.isBootstrappedAdmin()) adminRepo.observeStockMovements().toUiStateFlow("stock_movements")
        else flowOf(UiState.Success(emptyList<StockMovement>())).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Success(emptyList()))

    val priceHistoryState: StateFlow<UiState<List<PriceHistory>>> =
        if (repo.isBootstrappedAdmin()) adminRepo.observePriceHistory().toUiStateFlow("price_history")
        else flowOf(UiState.Success(emptyList<PriceHistory>())).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Success(emptyList()))

    val productCostsState: StateFlow<UiState<List<ProductCost>>> =
        if (repo.isBootstrappedAdmin()) adminRepo.observeProductCosts().toUiStateFlow("product_costs")
        else flowOf(UiState.Success(emptyList<ProductCost>())).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Success(emptyList()))

    val staffState: StateFlow<UiState<List<StaffMember>>> =
        if (repo.isBootstrappedAdmin()) adminRepo.observeStaff().toUiStateFlow("staff")
        else flowOf(UiState.Success(emptyList<StaffMember>())).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Success(emptyList()))

    // Draft Order & AI Voice State
    private val _draftLines = MutableStateFlow<List<DraftOrderLine>>(emptyList())
    val draftLines: StateFlow<List<DraftOrderLine>> = _draftLines.asStateFlow()

    private val _voiceProcessing = MutableStateFlow(false)
    val voiceProcessing: StateFlow<Boolean> = _voiceProcessing.asStateFlow()

    private val _lastVoiceTranscript = MutableStateFlow("")
    val lastVoiceTranscript: StateFlow<String> = _lastVoiceTranscript.asStateFlow()

    private val _lastVoiceSummary = MutableStateFlow("")
    val lastVoiceSummary: StateFlow<String> = _lastVoiceSummary.asStateFlow()

    private val _voiceError = MutableStateFlow<String?>(null)
    val voiceError: StateFlow<String?> = _voiceError.asStateFlow()

    private val _isSubmittingOrder = MutableStateFlow(false)
    val isSubmittingOrder: StateFlow<Boolean> = _isSubmittingOrder.asStateFlow()

    init {
        viewModelScope.launch {
            val adminFlag = repo.checkIsAdmin()
            _isAdmin.value = adminFlag
            if (adminFlag) {
                adminRepo.seedDemoCatalogIfEmpty()
            }
        }
    }

    fun switchWorkspace(toAdmin: Boolean) {
        if (_isAdmin.value) {
            _adminWorkspaceActive.value = toAdmin
        }
    }

    private fun currentCategory(): CustomerCategory {
        val profile = (profileState.value as? UiState.Success)?.data
        return profile?.categoryEnum() ?: CustomerCategory.RETAIL
    }

    private fun currentCatalog(): List<Product> =
        (productsState.value as? UiState.Success)?.data.orEmpty()

    private fun currentProfileOrDefault(): CustomerProfile {
        val p = (profileState.value as? UiState.Success)?.data
        return p ?: CustomerProfile(
            userId = currentUserId,
            businessName = userDisplayName.ifBlank { "My Business" },
            ownerName = userDisplayName.ifBlank { "Partner" },
            email = userEmail,
            customerCategory = CustomerCategory.RETAIL.name
        )
    }

    fun saveBusinessProfile(
        businessName: String,
        ownerName: String,
        mobile: String,
        gstin: String,
        address: String,
        stateCode: String
    ) {
        viewModelScope.launch {
            val existing = (profileState.value as? UiState.Success)?.data
            val res = repo.saveCustomerProfile(
                businessName = businessName,
                ownerName = ownerName,
                mobile = mobile,
                email = userEmail,
                gstin = gstin,
                address = address,
                stateCode = stateCode,
                existingProfile = existing
            )
            res.onSuccess { _events.tryEmit("Business profile saved.") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to save profile.") }
        }
    }

    fun toggleFavorite(product: Product) {
        viewModelScope.launch {
            val favs = (favoritesState.value as? UiState.Success)?.data.orEmpty()
            val isFav = favs.any { it.productId == product.id }
            repo.toggleFavorite(product, isFav)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not update favorite.") }
        }
    }

    fun addProductToDraft(product: Product, qty: Int = product.minOrderQty.toInt().coerceAtLeast(1), unitOverride: String? = null) {
        val cat = currentCategory()
        val custDiscount = currentProfileOrDefault().customDiscountPercent
        val unitPrice = product.priceForCategory(cat)
        val unitLabel = unitOverride?.takeIf { it.isNotBlank() } ?: product.unit
        val existingIdx = _draftLines.value.indexOfFirst { it.productId == product.id && it.unit.equals(unitLabel, true) }

        val updated = _draftLines.value.toMutableList()
        if (existingIdx >= 0) {
            val cur = updated[existingIdx]
            val newQty = cur.quantity + qty
            val bulkDisc = if (product.bulkDiscountQty > 0 && newQty >= product.bulkDiscountQty) product.bulkDiscountPercent else 0.0
            updated[existingIdx] = cur.copy(
                quantity = newQty,
                discountPercent = maxOf(bulkDisc, custDiscount)
            )
        } else {
            val bulkDisc = if (product.bulkDiscountQty > 0 && qty >= product.bulkDiscountQty) product.bulkDiscountPercent else 0.0
            updated.add(
                DraftOrderLine(
                    localId = UUID.randomUUID().toString(),
                    productId = product.id,
                    productName = product.name,
                    brand = product.brand,
                    sku = product.sku,
                    quantity = qty.coerceAtLeast(1),
                    unit = unitLabel,
                    unitPrice = unitPrice,
                    discountPercent = maxOf(bulkDisc, custDiscount),
                    gstPercent = product.gstPercent,
                    hsnCode = product.hsnCode,
                    stockQty = product.stockQty,
                    minOrderQty = product.minOrderQty,
                    hasVerifiedPrice = product.hasPriceFor(cat)
                )
            )
        }
        _draftLines.value = updated
        _events.tryEmit("Added $qty $unitLabel ${product.name}")
    }

    fun addProductByBarcode(barcodeOrSku: String): Boolean {
        val query = barcodeOrSku.trim()
        val match = currentCatalog().firstOrNull {
            it.barcode.equals(query, ignoreCase = true) || it.sku.equals(query, ignoreCase = true)
        }
        return if (match != null) {
            addProductToDraft(match)
            true
        } else {
            _events.tryEmit("No catalog product found for barcode/SKU: $query")
            false
        }
    }

    fun resolveSuggestedMatch(localId: String, chosenProduct: Product) {
        val cat = currentCategory()
        val custDiscount = currentProfileOrDefault().customDiscountPercent
        _draftLines.value = _draftLines.value.map { line ->
            if (line.localId != localId) line
            else {
                val bulkDisc = if (chosenProduct.bulkDiscountQty > 0 && line.quantity >= chosenProduct.bulkDiscountQty) {
                    chosenProduct.bulkDiscountPercent
                } else 0.0
                line.copy(
                    productId = chosenProduct.id,
                    productName = chosenProduct.name,
                    brand = chosenProduct.brand,
                    sku = chosenProduct.sku,
                    unitPrice = chosenProduct.priceForCategory(cat),
                    discountPercent = maxOf(bulkDisc, custDiscount),
                    gstPercent = chosenProduct.gstPercent,
                    hsnCode = chosenProduct.hsnCode,
                    stockQty = chosenProduct.stockQty,
                    minOrderQty = chosenProduct.minOrderQty,
                    hasVerifiedPrice = chosenProduct.hasPriceFor(cat),
                    suggestedMatches = emptyList(),
                    notFoundInCatalog = false
                )
            }
        }
    }

    fun updateDraftLine(localId: String, qty: Int, unit: String, notes: String) {
        val catalogMap = currentCatalog().associateBy { it.id }
        val custDiscount = currentProfileOrDefault().customDiscountPercent
        _draftLines.value = _draftLines.value.map { line ->
            if (line.localId != localId) line
            else {
                val prod = line.productId?.let { catalogMap[it] }
                val bulkDisc = if (prod != null && prod.bulkDiscountQty > 0 && qty >= prod.bulkDiscountQty) {
                    prod.bulkDiscountPercent
                } else 0.0
                line.copy(
                    quantity = qty.coerceAtLeast(1),
                    unit = SupportedUnit.normalize(unit),
                    notes = notes,
                    discountPercent = maxOf(bulkDisc, custDiscount)
                )
            }
        }
    }

    fun removeDraftLine(localId: String) {
        _draftLines.value = _draftLines.value.filterNot { it.localId == localId }
    }

    fun clearDraft() {
        _draftLines.value = emptyList()
    }

    fun processVoiceOrTextOrder(command: String) {
        if (command.isBlank()) return
        _lastVoiceTranscript.value = command
        _voiceError.value = null
        _voiceProcessing.value = true

        viewModelScope.launch {
            val catalog = currentCatalog()
            val draftNames = _draftLines.value.map { it.productName }
            val result = voiceAi.parseVoiceCommand(command, catalog, draftNames)
            _voiceProcessing.value = false

            result.onSuccess { parsed ->
                _lastVoiceSummary.value = parsed.summary
                when (parsed.actionType) {
                    "CLEAR_ORDER" -> {
                        clearDraft()
                        _events.tryEmit("Cleared order list.")
                    }
                    "DOUBLE_ALL" -> {
                        _draftLines.value = _draftLines.value.map { it.copy(quantity = it.quantity * 2) }
                        _events.tryEmit("Doubled all product quantities.")
                    }
                    "REPEAT_LAST_ORDER" -> {
                        repeatLastOrder()
                    }
                    "REMOVE_ITEM" -> {
                        val targets = parsed.items.map { it.rawName.lowercase() }
                        _draftLines.value = _draftLines.value.filterNot { line ->
                            targets.any { t -> line.productName.lowercase().contains(t) }
                        }
                        _events.tryEmit(parsed.summary)
                    }
                    "UPDATE_QUANTITY" -> {
                        val updated = _draftLines.value.toMutableList()
                        parsed.items.forEach { item ->
                            val idx = updated.indexOfFirst {
                                (item.matchedProductId != null && it.productId == item.matchedProductId) ||
                                    it.productName.contains(item.rawName, ignoreCase = true)
                            }
                            if (idx >= 0) {
                                val cur = updated[idx]
                                updated[idx] = cur.copy(quantity = item.quantity, unit = item.unit)
                            }
                        }
                        _draftLines.value = updated
                        _events.tryEmit(parsed.summary)
                    }
                    else -> { // ADD_ITEMS
                        val cat = currentCategory()
                        val custDiscount = currentProfileOrDefault().customDiscountPercent
                        val currentList = _draftLines.value.toMutableList()
                        parsed.items.forEach { item ->
                            val exactProd = item.matchedProductId?.let { id -> catalog.firstOrNull { it.id == id } }
                            val matches = if (exactProd != null) listOf(exactProd) else voiceAi.findSmartMatches(item.rawName, catalog)
                            val primary = exactProd ?: matches.firstOrNull()

                            if (primary != null && (exactProd != null || matches.size == 1 || primary.name.equals(item.rawName, true))) {
                                val existIdx = currentList.indexOfFirst { it.productId == primary.id && it.unit.equals(item.unit, true) }
                                if (existIdx >= 0) {
                                    val cur = currentList[existIdx]
                                    val newQty = cur.quantity + item.quantity
                                    val bulkDisc = if (primary.bulkDiscountQty > 0 && newQty >= primary.bulkDiscountQty) primary.bulkDiscountPercent else 0.0
                                    currentList[existIdx] = cur.copy(
                                        quantity = newQty,
                                        discountPercent = maxOf(bulkDisc, custDiscount)
                                    )
                                } else {
                                    val bulkDisc = if (primary.bulkDiscountQty > 0 && item.quantity >= primary.bulkDiscountQty) primary.bulkDiscountPercent else 0.0
                                    currentList.add(
                                        DraftOrderLine(
                                            localId = UUID.randomUUID().toString(),
                                            productId = primary.id,
                                            productName = primary.name,
                                            brand = primary.brand,
                                            sku = primary.sku,
                                            quantity = item.quantity,
                                            unit = item.unit,
                                            unitPrice = primary.priceForCategory(cat),
                                            discountPercent = maxOf(bulkDisc, custDiscount),
                                            gstPercent = primary.gstPercent,
                                            hsnCode = primary.hsnCode,
                                            stockQty = primary.stockQty,
                                            minOrderQty = primary.minOrderQty,
                                            hasVerifiedPrice = primary.hasPriceFor(cat),
                                            suggestedMatches = if (matches.size > 1 && exactProd == null) matches else emptyList()
                                        )
                                    )
                                }
                            } else if (matches.isNotEmpty()) {
                                // Ambiguous match (e.g. "Parle ji" -> Parle-G 50g / 100g / 200g)
                                val top = matches.first()
                                currentList.add(
                                    DraftOrderLine(
                                        localId = UUID.randomUUID().toString(),
                                        productId = top.id,
                                        productName = top.name,
                                        brand = top.brand,
                                        sku = top.sku,
                                        quantity = item.quantity,
                                        unit = item.unit,
                                        unitPrice = top.priceForCategory(cat),
                                        discountPercent = custDiscount,
                                        gstPercent = top.gstPercent,
                                        hsnCode = top.hsnCode,
                                        stockQty = top.stockQty,
                                        minOrderQty = top.minOrderQty,
                                        hasVerifiedPrice = top.hasPriceFor(cat),
                                        suggestedMatches = matches
                                    )
                                )
                            } else {
                                // Product Not Found -> Send Request to Admin
                                currentList.add(
                                    DraftOrderLine(
                                        localId = UUID.randomUUID().toString(),
                                        productId = null,
                                        productName = item.rawName,
                                        brand = "",
                                        sku = "UNCATALOGUED",
                                        quantity = item.quantity,
                                        unit = item.unit,
                                        unitPrice = 0.0,
                                        discountPercent = 0.0,
                                        gstPercent = 0.0,
                                        hsnCode = "",
                                        stockQty = 0L,
                                        minOrderQty = 1L,
                                        hasVerifiedPrice = false,
                                        notFoundInCatalog = true
                                    )
                                )
                            }
                        }
                        _draftLines.value = currentList
                        _events.tryEmit(parsed.summary)
                    }
                }
            }.onFailure { err ->
                _voiceError.value = err.localizedMessage ?: "AI Voice processing failed."
            }
        }
    }

    fun importCsvOrderLines(rawText: String) {
        val catalog = currentCatalog()
        val cat = currentCategory()
        val custDiscount = currentProfileOrDefault().customDiscountPercent
        val added = mutableListOf<DraftOrderLine>()

        rawText.lines().forEach { row ->
            val cols = row.split(",", "\t", ";").map { it.trim() }.filter { it.isNotEmpty() }
            if (cols.isNotEmpty() && !cols[0].equals("product", true) && !cols[0].equals("name", true)) {
                val name = cols[0]
                val qty = cols.getOrNull(1)?.toIntOrNull()?.coerceAtLeast(1) ?: 1
                val unit = SupportedUnit.normalize(cols.getOrNull(2))
                val match = voiceAi.findSmartMatches(name, catalog).firstOrNull()
                if (match != null) {
                    added.add(
                        DraftOrderLine(
                            localId = UUID.randomUUID().toString(),
                            productId = match.id,
                            productName = match.name,
                            brand = match.brand,
                            sku = match.sku,
                            quantity = qty,
                            unit = unit,
                            unitPrice = match.priceForCategory(cat),
                            discountPercent = custDiscount,
                            gstPercent = match.gstPercent,
                            hsnCode = match.hsnCode,
                            stockQty = match.stockQty,
                            minOrderQty = match.minOrderQty,
                            hasVerifiedPrice = match.hasPriceFor(cat)
                        )
                    )
                } else {
                    added.add(
                        DraftOrderLine(
                            localId = UUID.randomUUID().toString(),
                            productId = null,
                            productName = name,
                            brand = "",
                            sku = "IMPORTED",
                            quantity = qty,
                            unit = unit,
                            unitPrice = 0.0,
                            discountPercent = 0.0,
                            gstPercent = 0.0,
                            hsnCode = "",
                            stockQty = 0L,
                            minOrderQty = 1L,
                            hasVerifiedPrice = false,
                            notFoundInCatalog = true
                        )
                    )
                }
            }
        }
        if (added.isNotEmpty()) {
            _draftLines.value = _draftLines.value + added
            _events.tryEmit("Imported ${added.size} items into draft order.")
        } else {
            _events.tryEmit("No valid rows found in CSV/Excel import.")
        }
    }

    fun repeatLastOrder() {
        viewModelScope.launch {
            val orders = (myOrdersState.value as? UiState.Success)?.data.orEmpty()
            val last = orders.firstOrNull()
            if (last == null) {
                _events.tryEmit("No previous order found to repeat.")
                return@launch
            }
            repo.getOrderItemsOnce(last.id).onSuccess { items ->
                val catalogMap = currentCatalog().associateBy { it.id }
                val cat = currentCategory()
                val custDiscount = currentProfileOrDefault().customDiscountPercent
                val newLines = items.map { item ->
                    val prod = catalogMap[item.verifiedProductId.ifBlank { item.originalProductId }]
                    DraftOrderLine(
                        localId = UUID.randomUUID().toString(),
                        productId = prod?.id ?: item.originalProductId.takeIf { it.isNotBlank() },
                        productName = prod?.name ?: item.originalProductName,
                        brand = prod?.brand ?: item.brand,
                        sku = prod?.sku ?: item.sku,
                        quantity = item.originalQty.toInt().coerceAtLeast(1),
                        unit = item.originalUnit,
                        unitPrice = prod?.priceForCategory(cat) ?: item.verifiedRate,
                        discountPercent = custDiscount,
                        gstPercent = prod?.gstPercent ?: item.gstPercent,
                        hsnCode = prod?.hsnCode ?: item.hsnCode,
                        stockQty = prod?.stockQty ?: 0L,
                        minOrderQty = prod?.minOrderQty ?: 1L,
                        hasVerifiedPrice = prod?.hasPriceFor(cat) ?: (item.verifiedRate > 0.0),
                        notFoundInCatalog = prod == null && item.verifiedRate <= 0.0
                    )
                }
                _draftLines.value = newLines
                _events.tryEmit("Loaded ${newLines.size} items from order ${last.orderNumber}.")
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: "Could not load previous order.")
            }
        }
    }

    fun submitOrder(deliveryAddress: String, deliveryDate: String, notes: String, saveAsDraft: Boolean, onDone: () -> Unit) {
        viewModelScope.launch {
            _isSubmittingOrder.value = true
            val res = repo.submitOrderForVerification(
                profile = currentProfileOrDefault(),
                lines = _draftLines.value,
                deliveryAddress = deliveryAddress,
                deliveryDate = deliveryDate,
                notes = notes,
                saveAsDraft = saveAsDraft
            )
            _isSubmittingOrder.value = false
            res.onSuccess { ordNum ->
                _draftLines.value = emptyList()
                _events.tryEmit(
                    if (saveAsDraft) "Saved draft $ordNum" else "Submitted $ordNum for Admin verification!"
                )
                onDone()
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: "Failed to submit order.")
            }
        }
    }

    fun submitMissingProductRequest(name: String, brand: String, qty: Long, unit: String, notes: String) {
        viewModelScope.launch {
            repo.submitMissingProductRequest(
                customerName = currentProfileOrDefault().businessName.ifBlank { userDisplayName },
                requestedName = name,
                brand = brand,
                quantity = qty,
                unit = unit,
                notes = notes
            ).onSuccess {
                _events.tryEmit("Product request sent to Admin.")
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: "Failed to send request.")
            }
        }
    }

    fun respondToQuotation(quotation: Quotation, status: String, note: String = "") {
        viewModelScope.launch {
            repo.respondToQuotation(quotation, status, note)
                .onSuccess { _events.tryEmit("Quotation ${quotation.quotationNumber} marked $status.") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to update quotation.") }
        }
    }

    fun recordCustomerPayment(invoice: Invoice, amount: Double, method: String, ref: String, notes: String) {
        viewModelScope.launch {
            repo.recordCustomerPayment(invoice, amount, method, ref, notes)
                .onSuccess { _events.tryEmit("Payment recorded for ${invoice.invoiceNumber}.") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to record payment.") }
        }
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch {
            repo.markNotificationRead(currentUserId, id)
        }
    }

    fun observeOrderItems(orderId: String, asAdmin: Boolean): Flow<List<OrderItem>> =
        repo.observeOrderItems(orderId, currentUserId, asAdmin)

    suspend fun loadQuotationItems(quotationId: String, asAdmin: Boolean): List<QuotationItem> =
        repo.getQuotationItems(quotationId, currentUserId, asAdmin).getOrDefault(emptyList())

    suspend fun loadInvoiceItems(invoiceId: String, asAdmin: Boolean): List<InvoiceItem> =
        repo.getInvoiceItems(invoiceId, currentUserId, asAdmin).getOrDefault(emptyList())

    // --- ADMIN ACTIONS ---
    fun adminAssignMissingPrice(
        order: Order,
        item: OrderItem,
        retail: Double,
        semi: Double,
        wholesale: Double,
        distributor: Double,
        special: Double,
        gst: Double,
        hsn: String,
        unit: String,
        moq: Long,
        addToCatalog: Boolean
    ) {
        viewModelScope.launch {
            adminRepo.assignMissingPriceAndSaveCatalog(
                order, item, retail, semi, wholesale, distributor, special, gst, hsn, unit, moq, addToCatalog
            ).onSuccess {
                _events.tryEmit("Price verified & saved to master catalog.")
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: "Failed to save pricing.")
            }
        }
    }

    fun adminUpdateVerifiedItem(
        order: Order,
        item: OrderItem,
        productName: String,
        qty: Long,
        unit: String,
        rate: Double,
        discount: Double,
        gst: Double,
        approved: Boolean,
        warning: String
    ) {
        viewModelScope.launch {
            adminRepo.updateVerifiedOrderItem(
                order, item, productName, qty, unit, rate, discount, gst, approved, warning
            ).onSuccess {
                _events.tryEmit("Verified line item updated.")
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: "Update failed.")
            }
        }
    }

    fun adminSendFinalQuotation(order: Order, items: List<OrderItem>, adminNotes: String, onDone: () -> Unit) {
        viewModelScope.launch {
            val customers = (adminCustomersState.value as? UiState.Success)?.data.orEmpty()
            val customer = customers.firstOrNull { it.userId == order.userId }
            val settings = (businessSettingsState.value as? UiState.Success)?.data ?: BusinessSettings()
            adminRepo.sendFinalQuotationToUser(order, items, customer, settings, adminNotes)
                .onSuccess { qtNum ->
                    _events.tryEmit("Quotation $qtNum sent to ${order.customerName}!")
                    onDone()
                }
                .onFailure {
                    _events.tryEmit(it.localizedMessage ?: "Could not send quotation.")
                }
        }
    }

    fun adminGenerateInvoice(order: Order, invoiceType: String) {
        viewModelScope.launch {
            val items = repo.getOrderItemsOnce(order.id).getOrDefault(emptyList())
            val customers = (adminCustomersState.value as? UiState.Success)?.data.orEmpty()
            val customer = customers.firstOrNull { it.userId == order.userId }
            val settings = (businessSettingsState.value as? UiState.Success)?.data ?: BusinessSettings()
            adminRepo.generateInvoiceFromOrder(order, items, customer, settings, invoiceType)
                .onSuccess { invNum -> _events.tryEmit("Generated $invNum!") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Invoice generation failed.") }
        }
    }

    fun adminUpdateOrderStatus(order: Order, newStatus: String) {
        viewModelScope.launch {
            adminRepo.updateOrderStatus(order, newStatus)
                .onSuccess { _events.tryEmit("Order ${order.orderNumber} -> $newStatus") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Status update failed.") }
        }
    }

    fun adminSaveProduct(productId: String?, product: Product, purchasePrice: Double?) {
        viewModelScope.launch {
            adminRepo.saveProduct(productId, product, purchasePrice)
                .onSuccess { _events.tryEmit("Product ${product.name} saved.") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to save product.") }
        }
    }

    fun adminUpdateCustomerTier(
        customer: CustomerProfile,
        category: CustomerCategory,
        creditLimit: Double,
        paymentTermsDays: Long,
        customDiscountPercent: Double
    ) {
        viewModelScope.launch {
            adminRepo.updateCustomerTierAndCredit(customer, category, creditLimit, paymentTermsDays, customDiscountPercent)
                .onSuccess { _events.tryEmit("${customer.businessName} updated to ${category.label}.") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to update customer.") }
        }
    }

    fun adminVerifyPayment(payment: PaymentRecord) {
        viewModelScope.launch {
            val inv = (adminInvoicesState.value as? UiState.Success)?.data?.firstOrNull { it.id == payment.invoiceId }
            adminRepo.verifyPayment(payment, inv)
                .onSuccess { _events.tryEmit("Payment verified.") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Payment verification failed.") }
        }
    }

    fun adminRecordStockAdjustment(
        product: Product,
        movementType: String,
        delta: Long,
        batch: String,
        warehouse: String,
        notes: String
    ) {
        viewModelScope.launch {
            adminRepo.recordStockAdjustment(product, movementType, delta, batch, warehouse, notes)
                .onSuccess { _events.tryEmit("Stock updated for ${product.name}.") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Stock update failed.") }
        }
    }

    fun adminSaveStaff(email: String, name: String, roleName: String, permissions: List<String>) {
        viewModelScope.launch {
            adminRepo.saveStaffMember(email, name, roleName, permissions)
                .onSuccess { _events.tryEmit("Staff member $name added.") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to add staff.") }
        }
    }

    fun adminSaveBusinessSettings(settings: BusinessSettings) {
        viewModelScope.launch {
            adminRepo.saveBusinessSettings(settings)
                .onSuccess { _events.tryEmit("Business & GST settings updated.") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to save settings.") }
        }
    }

    fun adminResolveRequest(request: ProductRequest, newStatus: String) {
        viewModelScope.launch {
            adminRepo.resolveProductRequest(request, newStatus)
                .onSuccess { _events.tryEmit("Request marked $newStatus.") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to update request.") }
        }
    }

    private fun <T> Flow<T>.toUiStateFlow(label: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w("SmartTradeVM", "Error observing $label", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )
}
