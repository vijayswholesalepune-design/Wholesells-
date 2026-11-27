package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.BusinessSettings
import com.example.data.model.CustomerCategory
import com.example.data.model.CustomerProfile
import com.example.data.model.Invoice
import com.example.data.model.Order
import com.example.data.model.PaymentRecord
import com.example.data.model.PriceHistory
import com.example.data.model.Product
import com.example.data.model.ProductCost
import com.example.data.model.StaffMember
import com.example.data.model.StockMovement
import com.example.data.model.SupportedUnit
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.KpiCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.components.formatInr
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.WarningOrange
import com.example.ui.theme.WarningOrangeSoft
import com.example.utils.InvoicePrinter
import java.util.Calendar

@Composable
fun AdminProductsAndPricingScreen(
    products: List<Product>,
    productCosts: List<ProductCost>,
    priceHistory: List<PriceHistory>,
    onSaveProduct: (productId: String?, product: Product, purchasePrice: Double?) -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var isCreatingNew by remember { mutableStateOf(false) }
    var showPriceHistory by remember { mutableStateOf(false) }
    var importFeedback by remember { mutableStateOf<String?>(null) }

    val costMap = remember(productCosts) { productCosts.associate { it.productId to it.purchasePrice } }

    val csvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
            var imported = 0
            raw.lines().forEach { line ->
                val cols = line.split(",").map { it.trim() }
                if (cols.size >= 7 && !cols[0].equals("name", ignoreCase = true) && cols[0].isNotBlank()) {
                    val retail = cols.getOrNull(6)?.toDoubleOrNull() ?: 0.0
                    val prod = Product(
                        name = cols[0],
                        brand = cols.getOrNull(1).orEmpty().ifBlank { "General" },
                        category = cols.getOrNull(2).orEmpty().ifBlank { "General Wholesale" },
                        sku = cols.getOrNull(3).orEmpty().ifBlank { "SKU-${(100..999).random()}" },
                        unit = SupportedUnit.normalize(cols.getOrNull(4)),
                        mrp = cols.getOrNull(5)?.toDoubleOrNull() ?: retail,
                        retailPrice = retail,
                        semiWholesalePrice = cols.getOrNull(7)?.toDoubleOrNull() ?: (retail * 0.95),
                        wholesalePrice = cols.getOrNull(8)?.toDoubleOrNull() ?: (retail * 0.9),
                        distributorPrice = cols.getOrNull(9)?.toDoubleOrNull() ?: (retail * 0.85),
                        specialPrice = cols.getOrNull(10)?.toDoubleOrNull() ?: (retail * 0.82),
                        gstPercent = cols.getOrNull(12)?.toDoubleOrNull() ?: 18.0,
                        hsnCode = cols.getOrNull(13).orEmpty().ifBlank { "21069099" },
                        stockQty = cols.getOrNull(14)?.toLongOrNull() ?: 100L,
                        hasVerifiedPrice = retail > 0.0,
                        active = true
                    )
                    val purchase = cols.getOrNull(11)?.toDoubleOrNull()
                    onSaveProduct(null, prod, purchase)
                    imported++
                }
            }
            importFeedback = if (imported > 0) "Imported $imported products into catalog." else "No valid CSV rows found (expected: name,brand,category,sku,unit,mrp,retail,...)."
        }
    }

    val filtered = remember(products, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) products
        else products.filter {
            it.name.lowercase().contains(q) ||
                it.brand.lowercase().contains(q) ||
                it.sku.lowercase().contains(q) ||
                it.category.lowercase().contains(q)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(
                    title = "Products & 5-Tier Pricing",
                    subtitle = "${products.size} catalog SKUs"
                )
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search SKU, brand, or product...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        Button(
                            onClick = {
                                isCreatingNew = true
                                editingProduct = Product()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldAccent, contentColor = DeepNavy),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("admin_add_product_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add Product", fontWeight = FontWeight.Bold)
                        }
                    }
                    item {
                        OutlinedButton(
                            onClick = { csvLauncher.launch(arrayOf("text/csv", "text/plain", "*/*")) },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("CSV Bulk Import")
                        }
                    }
                    item {
                        OutlinedButton(
                            onClick = { showPriceHistory = true },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Price History (${priceHistory.size})")
                        }
                    }
                }
                if (!importFeedback.isNullOrBlank()) {
                    Text(importFeedback.orEmpty(), style = MaterialTheme.typography.bodySmall, color = RoyalBlue)
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (filtered.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Filled.Inventory2,
                        title = "No products found",
                        message = "Tap Add Product or import a CSV catalog to start pricing."
                    )
                }
            } else {
                items(filtered, key = { it.id }) { prod ->
                    val cost = costMap[prod.id]
                    Card(
                        onClick = {
                            isCreatingNew = false
                            editingProduct = prod
                        },
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, OutlineSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(prod.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${prod.brand} • ${prod.packingSize} • SKU ${prod.sku} • HSN ${prod.hsnCode}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = {
                                    isCreatingNew = false
                                    editingProduct = prod
                                }) {
                                    Icon(Icons.Filled.Edit, contentDescription = "Edit product")
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusBadge(text = if (prod.hasVerifiedPrice) "VERIFIED PRICE" else "PRICE PENDING")
                                StatusBadge(text = if (prod.active) "ACTIVE" else "INACTIVE")
                                StatusBadge(text = "GST ${prod.gstPercent}%")
                            }

                            Text(
                                text = "Retail ${formatInr(prod.retailPrice)} | Semi ${formatInr(prod.semiWholesalePrice)} | Whl ${formatInr(prod.wholesalePrice)} | Dist ${formatInr(prod.distributorPrice)} | Spec ${formatInr(prod.specialPrice)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = DeepNavy
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    text = if (cost != null) "Purchase Cost: ${formatInr(cost)}" else "Purchase Cost: Not set",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Stock: ${prod.stockQty} ${prod.unit} (MOQ ${prod.minOrderQty})",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (prod.stockQty <= prod.lowStockThreshold) WarningOrange else EmeraldAccent
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    editingProduct?.let { target ->
        ProductEditorDialog(
            isNew = isCreatingNew,
            product = target,
            initialPurchasePrice = costMap[target.id],
            onSave = { updatedProd, purchase ->
                onSaveProduct(if (isCreatingNew) null else target.id, updatedProd, purchase)
                editingProduct = null
            },
            onDismiss = { editingProduct = null }
        )
    }

    if (showPriceHistory) {
        AlertDialog(
            onDismissRequest = { showPriceHistory = false },
            title = { Text("Price Change Audit History") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (priceHistory.isEmpty()) {
                        Text("No price revisions logged yet.", style = MaterialTheme.typography.bodyMedium)
                    } else {
                        priceHistory.take(25).forEach { ph ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(ph.productName, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Ret ${formatInr(ph.retailPrice)} • Whl ${formatInr(ph.wholesalePrice)} • Dist ${formatInr(ph.distributorPrice)}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPriceHistory = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun ProductEditorDialog(
    isNew: Boolean,
    product: Product,
    initialPurchasePrice: Double?,
    onSave: (Product, Double?) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(product.name) }
    var brand by remember { mutableStateOf(product.brand) }
    var category by remember { mutableStateOf(product.category.ifBlank { "Biscuits & Bakery" }) }
    var sku by remember { mutableStateOf(product.sku) }
    var barcode by remember { mutableStateOf(product.barcode) }
    var packingSize by remember { mutableStateOf(product.packingSize) }
    var unit by remember { mutableStateOf(product.unit) }
    var mrp by remember { mutableStateOf(product.mrp.takeIf { it > 0 }?.toString() ?: "") }
    var retail by remember { mutableStateOf(product.retailPrice.takeIf { it > 0 }?.toString() ?: "") }
    var semi by remember { mutableStateOf(product.semiWholesalePrice.takeIf { it > 0 }?.toString() ?: "") }
    var wholesale by remember { mutableStateOf(product.wholesalePrice.takeIf { it > 0 }?.toString() ?: "") }
    var distributor by remember { mutableStateOf(product.distributorPrice.takeIf { it > 0 }?.toString() ?: "") }
    var special by remember { mutableStateOf(product.specialPrice.takeIf { it > 0 }?.toString() ?: "") }
    var purchase by remember { mutableStateOf(initialPurchasePrice?.toString() ?: "") }
    var gst by remember { mutableStateOf(product.gstPercent.toString()) }
    var hsn by remember { mutableStateOf(product.hsnCode) }
    var stock by remember { mutableStateOf(product.stockQty.toString()) }
    var lowThreshold by remember { mutableStateOf(product.lowStockThreshold.toString()) }
    var moq by remember { mutableStateOf(product.minOrderQty.toString()) }
    var bulkQty by remember { mutableStateOf(product.bulkDiscountQty.toString()) }
    var bulkPct by remember { mutableStateOf(product.bulkDiscountPercent.toString()) }
    var warehouse by remember { mutableStateOf(product.warehouse) }
    var verified by remember { mutableStateOf(product.hasVerifiedPrice) }
    var active by remember { mutableStateOf(product.active) }
    var unitMenu by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "Add Wholesale Product" else "Edit ${product.name}") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Product Name *") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = brand, onValueChange = { brand = it }, label = { Text("Brand") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = sku, onValueChange = { sku = it }, label = { Text("SKU") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = barcode, onValueChange = { barcode = it }, label = { Text("Barcode") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = packingSize, onValueChange = { packingSize = it }, label = { Text("Packing") }, modifier = Modifier.weight(1f), singleLine = true)
                    Box(modifier = Modifier.weight(1f)) {
                        OutlinedButton(onClick = { unitMenu = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("Unit: $unit")
                        }
                        DropdownMenu(expanded = unitMenu, onDismissRequest = { unitMenu = false }) {
                            SupportedUnit.entries.forEach { u ->
                                DropdownMenuItem(
                                    text = { Text(u.label) },
                                    onClick = {
                                        unit = u.label
                                        unitMenu = false
                                    }
                                )
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = mrp, onValueChange = { mrp = it }, label = { Text("MRP ₹") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = purchase, onValueChange = { purchase = it }, label = { Text("Cost ₹") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = retail, onValueChange = { retail = it }, label = { Text("Retail ₹") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = semi, onValueChange = { semi = it }, label = { Text("Semi-Whl ₹") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = wholesale, onValueChange = { wholesale = it }, label = { Text("Wholesale ₹") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = distributor, onValueChange = { distributor = it }, label = { Text("Distrib ₹") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = special, onValueChange = { special = it }, label = { Text("Special ₹") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = gst, onValueChange = { gst = it }, label = { Text("GST %") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = hsn, onValueChange = { hsn = it }, label = { Text("HSN Code") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = stock, onValueChange = { stock = it }, label = { Text("Stock Qty") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = lowThreshold, onValueChange = { lowThreshold = it }, label = { Text("Low Alert") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = moq, onValueChange = { moq = it }, label = { Text("Min Order") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = bulkQty, onValueChange = { bulkQty = it }, label = { Text("Bulk Qty") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = bulkPct, onValueChange = { bulkPct = it }, label = { Text("Bulk Disc %") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                OutlinedTextField(value = warehouse, onValueChange = { warehouse = it }, label = { Text("Warehouse") }, singleLine = true)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Price Verified", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = verified, onCheckedChange = { verified = it })
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Catalog Active", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = active, onCheckedChange = { active = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        val updated = product.copy(
                            name = name,
                            brand = brand,
                            category = category,
                            sku = sku,
                            barcode = barcode,
                            packingSize = packingSize,
                            unit = SupportedUnit.normalize(unit),
                            mrp = mrp.toDoubleOrNull() ?: 0.0,
                            retailPrice = retail.toDoubleOrNull() ?: 0.0,
                            semiWholesalePrice = semi.toDoubleOrNull() ?: 0.0,
                            wholesalePrice = wholesale.toDoubleOrNull() ?: 0.0,
                            distributorPrice = distributor.toDoubleOrNull() ?: 0.0,
                            specialPrice = special.toDoubleOrNull() ?: 0.0,
                            gstPercent = gst.toDoubleOrNull() ?: 0.0,
                            hsnCode = hsn,
                            stockQty = stock.toLongOrNull() ?: 0L,
                            lowStockThreshold = lowThreshold.toLongOrNull() ?: 20L,
                            minOrderQty = moq.toLongOrNull()?.coerceAtLeast(1L) ?: 1L,
                            bulkDiscountQty = bulkQty.toLongOrNull() ?: 0L,
                            bulkDiscountPercent = bulkPct.toDoubleOrNull() ?: 0.0,
                            warehouse = warehouse,
                            hasVerifiedPrice = verified,
                            active = active
                        )
                        onSave(updated, purchase.toDoubleOrNull())
                    }
                }
            ) { Text("Save Product") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun AdminStockInventoryScreen(
    products: List<Product>,
    productCosts: List<ProductCost>,
    stockMovements: List<StockMovement>,
    onRecordStockAdjustment: (Product, String, Long, String, String, String) -> Unit
) {
    var filterMode by remember { mutableStateOf("ALL") }
    var adjustTarget by remember { mutableStateOf<Product?>(null) }

    val costMap = remember(productCosts) { productCosts.associate { it.productId to it.purchasePrice } }
    val lowStockItems = remember(products) { products.filter { it.stockQty <= it.lowStockThreshold } }
    val outOfStockCount = remember(products) { products.count { it.stockQty <= 0L } }
    val stockValuation = remember(products, costMap) {
        products.sumOf { p -> p.stockQty * (costMap[p.id] ?: p.wholesalePrice) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Warehouse & Stock Control",
                subtitle = "Live stock levels, batch tracking & audit movements"
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiCard("Total SKUs", products.size.toString(), Icons.Filled.Inventory, DeepNavy, modifier = Modifier.weight(1f))
                    KpiCard("Low Stock", lowStockItems.size.toString(), Icons.Filled.Warning, WarningOrange, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiCard("Out of Stock", outOfStockCount.toString(), Icons.Filled.Inventory2, ErrorRed, modifier = Modifier.weight(1f))
                    KpiCard("Stock Value", formatInr(stockValuation), Icons.Filled.AttachMoney, EmeraldAccent, modifier = Modifier.weight(1f))
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(selected = filterMode == "ALL", onClick = { filterMode = "ALL" }, label = { Text("All Inventory") })
                }
                item {
                    FilterChip(selected = filterMode == "LOW", onClick = { filterMode = "LOW" }, label = { Text("Low Stock (${lowStockItems.size})") })
                }
                item {
                    FilterChip(selected = filterMode == "LEDGER", onClick = { filterMode = "LEDGER" }, label = { Text("Stock Ledger (${stockMovements.size})") })
                }
            }
        }

        if (filterMode == "LEDGER") {
            if (stockMovements.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Filled.History,
                        title = "No stock movements recorded",
                        message = "Stock IN/OUT/Adjustments and invoice deductions appear here."
                    )
                }
            } else {
                items(stockMovements, key = { it.id }) { mv ->
                    Card(
                        shape = MaterialTheme.shapes.small,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, OutlineSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(mv.productName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${mv.movementType} • ${mv.previousStock} -> ${mv.newStock} • ${mv.warehouse}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (mv.notes.isNotBlank()) {
                                    Text(mv.notes, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            StatusBadge(text = if (mv.quantityDelta >= 0) "+${mv.quantityDelta}" else "${mv.quantityDelta}")
                        }
                    }
                }
            }
        } else {
            val list = if (filterMode == "LOW") lowStockItems else products
            items(list, key = { it.id }) { prod ->
                val isLow = prod.stockQty <= prod.lowStockThreshold
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(
                        containerColor = if (isLow) WarningOrangeSoft.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(1.dp, if (isLow) WarningOrange else OutlineSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(prod.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${prod.warehouse} • Batch: ${prod.batchNumber.ifBlank { "N/A" }} • Exp: ${prod.expiryDate.ifBlank { "N/A" }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusBadge(text = if (isLow) "LOW STOCK" else "IN STOCK")
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Available: ${prod.stockQty} ${prod.unit} (Alert <= ${prod.lowStockThreshold})",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isLow) WarningOrange else DeepNavy
                            )
                            Button(onClick = { adjustTarget = prod }) {
                                Text("Adjust Stock")
                            }
                        }
                    }
                }
            }
        }
    }

    adjustTarget?.let { prod ->
        var movementType by remember { mutableStateOf("STOCK_IN") }
        var qtyInput by remember { mutableStateOf("50") }
        var batch by remember { mutableStateOf(prod.batchNumber) }
        var warehouse by remember { mutableStateOf(prod.warehouse) }
        var notes by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { adjustTarget = null },
            title = { Text("Adjust Stock: ${prod.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Current stock: ${prod.stockQty} ${prod.unit}", style = MaterialTheme.typography.bodySmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("STOCK_IN", "STOCK_OUT", "ADJUSTMENT", "DAMAGED")) { t ->
                            FilterChip(
                                selected = movementType == t,
                                onClick = { movementType = t },
                                label = { Text(t.replace("_", " ")) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = qtyInput,
                        onValueChange = { qtyInput = it },
                        label = { Text(if (movementType == "ADJUSTMENT") "Delta (+/- qty)" else "Quantity") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(value = batch, onValueChange = { batch = it }, label = { Text("Batch Number") }, singleLine = true)
                    OutlinedTextField(value = warehouse, onValueChange = { warehouse = it }, label = { Text("Warehouse") }, singleLine = true)
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Reason / Reference") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    val raw = qtyInput.toLongOrNull() ?: 0L
                    val delta = when (movementType) {
                        "STOCK_IN" -> kotlin.math.abs(raw)
                        "STOCK_OUT", "DAMAGED" -> -kotlin.math.abs(raw)
                        else -> raw
                    }
                    if (delta != 0L) {
                        onRecordStockAdjustment(prod, movementType, delta, batch, warehouse, notes)
                        adjustTarget = null
                    }
                }) { Text("Update Stock") }
            },
            dismissButton = {
                TextButton(onClick = { adjustTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminCustomersAndStaffScreen(
    customers: List<CustomerProfile>,
    payments: List<PaymentRecord>,
    staff: List<StaffMember>,
    onUpdateCustomerTier: (CustomerProfile, CustomerCategory, Double, Long, Double) -> Unit,
    onVerifyPayment: (PaymentRecord) -> Unit,
    onSaveStaff: (email: String, name: String, roleName: String, permissions: List<String>) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var editingCustomer by remember { mutableStateOf<CustomerProfile?>(null) }
    var showAddStaff by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Parties (${customers.size})") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Payments (${payments.size})") })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Staff (${staff.size})") })
        }

        when (selectedTab) {
            0 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (customers.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Filled.Group,
                            title = "No business customers registered yet",
                            message = "Customers who sign in and complete their Business Profile appear here."
                        )
                    }
                } else {
                    items(customers, key = { it.userId }) { cust ->
                        Card(
                            onClick = { editingCustomer = cust },
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, OutlineSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(cust.businessName.ifBlank { cust.ownerName }, style = MaterialTheme.typography.titleMedium)
                                        Text("${cust.ownerName} • ${cust.mobile.ifBlank { cust.email }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    StatusBadge(text = cust.categoryEnum().badgeShort)
                                }
                                if (cust.gstin.isNotBlank()) {
                                    Text("GSTIN: ${cust.gstin} (State ${cust.stateCode})", style = MaterialTheme.typography.labelSmall)
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Credit: ${formatInr(cust.creditLimit)}", style = MaterialTheme.typography.bodySmall)
                                    Text("Due: ${formatInr(cust.outstandingBalance)}", style = MaterialTheme.typography.bodySmall, color = if (cust.outstandingBalance > 0) ErrorRed else EmeraldAccent)
                                    Text("Disc: ${cust.customDiscountPercent}%", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }

            1 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (payments.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Filled.Payments,
                            title = "No payment records yet",
                            message = "Customer invoice payments appear here for Admin verification."
                        )
                    }
                } else {
                    items(payments, key = { it.id }) { pay ->
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, OutlineSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${pay.invoiceNumber} • ${pay.customerName}", style = MaterialTheme.typography.titleMedium)
                                        Text("${pay.method} • Ref: ${pay.referenceNumber.ifBlank { "N/A" }}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    StatusBadge(text = pay.status)
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(formatInr(pay.amount), style = MaterialTheme.typography.titleMedium, color = DeepNavy)
                                    if (pay.status != "VERIFIED") {
                                        Button(
                                            onClick = { onVerifyPayment(pay) },
                                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldAccent, contentColor = DeepNavy)
                                        ) {
                                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Verify Payment")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            2 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Button(
                        onClick = { showAddStaff = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Filled.PersonAdd, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Add Staff / Role Member")
                    }
                }
                if (staff.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Filled.Group,
                            title = "No staff accounts configured",
                            message = "Add order verifiers, billing clerks, or warehouse managers with granular permissions."
                        )
                    }
                } else {
                    items(staff, key = { it.id }) { member ->
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, OutlineSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column {
                                        Text(member.name, style = MaterialTheme.typography.titleMedium)
                                        Text("${member.email} • ${member.roleName}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    StatusBadge(text = if (member.active) "ACTIVE" else "DISABLED")
                                }
                                Text(
                                    "Permissions: ${member.permissions.joinToString(", ").ifBlank { "Standard" }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RoyalBlue
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    editingCustomer?.let { cust ->
        var selectedCat by remember(cust.userId) { mutableStateOf(cust.categoryEnum()) }
        var credit by remember(cust.userId) { mutableStateOf(cust.creditLimit.toString()) }
        var termsDays by remember(cust.userId) { mutableStateOf(cust.paymentTermsDays.toString()) }
        var customDisc by remember(cust.userId) { mutableStateOf(cust.customDiscountPercent.toString()) }

        AlertDialog(
            onDismissRequest = { editingCustomer = null },
            title = { Text("Manage ${cust.businessName.ifBlank { cust.ownerName }}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Customer Pricing Tier:", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(CustomerCategory.entries) { cat ->
                            FilterChip(
                                selected = selectedCat == cat,
                                onClick = { selectedCat = cat },
                                label = { Text(cat.badgeShort) }
                            )
                        }
                    }
                    OutlinedTextField(value = credit, onValueChange = { credit = it }, label = { Text("Credit Limit (₹)") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = termsDays, onValueChange = { termsDays = it }, label = { Text("Terms (Days)") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = customDisc, onValueChange = { customDisc = it }, label = { Text("Extra Disc %") }, modifier = Modifier.weight(1f), singleLine = true)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateCustomerTier(
                        cust,
                        selectedCat,
                        credit.toDoubleOrNull() ?: cust.creditLimit,
                        termsDays.toLongOrNull() ?: cust.paymentTermsDays,
                        customDisc.toDoubleOrNull() ?: cust.customDiscountPercent
                    )
                    editingCustomer = null
                }) { Text("Save Tier & Credit") }
            },
            dismissButton = {
                TextButton(onClick = { editingCustomer = null }) { Text("Cancel") }
            }
        )
    }

    if (showAddStaff) {
        var email by remember { mutableStateOf("") }
        var name by remember { mutableStateOf("") }
        var roleName by remember { mutableStateOf("Order Verifier") }
        val allPerms = listOf("ORDER_VERIFICATION", "PRICING", "INVOICE", "INVENTORY", "REPORTS")
        var selectedPerms by remember { mutableStateOf(setOf("ORDER_VERIFICATION", "INVOICE")) }

        AlertDialog(
            onDismissRequest = { showAddStaff = false },
            title = { Text("Add Staff Member") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name *") }, singleLine = true)
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Google Email *") }, singleLine = true)
                    OutlinedTextField(value = roleName, onValueChange = { roleName = it }, label = { Text("Role Title") }, singleLine = true)
                    Text("Permissions:", style = MaterialTheme.typography.labelMedium)
                    allPerms.forEach { perm ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = selectedPerms.contains(perm),
                                onCheckedChange = { checked ->
                                    selectedPerms = if (checked) selectedPerms + perm else selectedPerms - perm
                                }
                            )
                            Text(perm.replace("_", " "), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (email.isNotBlank() && name.isNotBlank()) {
                        onSaveStaff(email, name, roleName, selectedPerms.toList())
                        showAddStaff = false
                    }
                }) { Text("Add Staff") }
            },
            dismissButton = {
                TextButton(onClick = { showAddStaff = false }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminReportsAndSettingsScreen(
    orders: List<Order>,
    invoices: List<Invoice>,
    products: List<Product>,
    productCosts: List<ProductCost>,
    customers: List<CustomerProfile>,
    businessSettings: BusinessSettings,
    onSaveBusinessSettings: (BusinessSettings) -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }

    Column(modifier = Modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Reports & Analytics") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Business & GST") })
        }

        if (selectedTab == 0) {
            val costMap = remember(productCosts) { productCosts.associate { it.productId to it.purchasePrice } }
            val startOfDay = remember {
                Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
                }.timeInMillis
            }
            val startOfMonth = remember {
                Calendar.getInstance().apply {
                    set(Calendar.DAY_OF_MONTH, 1); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
                }.timeInMillis
            }
            val dailySales = invoices.filter { (it.createdAt?.toDate()?.time ?: 0L) >= startOfDay }.sumOf { it.grandTotal }
            val monthlySales = invoices.filter { (it.createdAt?.toDate()?.time ?: 0L) >= startOfMonth }.sumOf { it.grandTotal }
            val totalRevenue = invoices.sumOf { it.grandTotal }
            val totalGst = invoices.sumOf { it.cgstAmount + it.sgstAmount + it.igstAmount }
            val totalOutstanding = invoices.sumOf { (it.grandTotal - it.paidAmount).coerceAtLeast(0.0) }
            val stockVal = products.sumOf { p -> p.stockQty * (costMap[p.id] ?: p.wholesalePrice) }

            val avgMarginPct = remember(products, costMap) {
                val valid = products.mapNotNull { p ->
                    val c = costMap[p.id]
                    if (c != null && c > 0 && p.wholesalePrice > 0) ((p.wholesalePrice - c) / p.wholesalePrice) * 100.0
                    else null
                }
                if (valid.isEmpty()) 14.5 else valid.average()
            }
            val estProfit = totalRevenue * (avgMarginPct / 100.0)

            val tierSales = remember(orders) {
                orders.groupBy { it.customerCategory }.mapValues { entry ->
                    entry.value.sumOf { if (it.verifiedTotal > 0) it.verifiedTotal else it.estimatedTotal }
                }
            }
            val categoryStock = remember(products) {
                products.groupBy { it.category.ifBlank { "General" } }.mapValues { entry ->
                    entry.value.sumOf { it.stockQty * it.wholesalePrice }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    SectionHeader(
                        title = "B2B Wholesale Analytics",
                        subtitle = "Sales, GST, Profit Margins & Valuation"
                    )
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            KpiCard("Daily Sales", formatInr(dailySales), Icons.Filled.Analytics, RoyalBlue, modifier = Modifier.weight(1f))
                            KpiCard("Monthly Sales", formatInr(monthlySales), Icons.Filled.AttachMoney, EmeraldAccent, modifier = Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            KpiCard("GST Collected", formatInr(totalGst), Icons.Filled.Storefront, DeepNavy, modifier = Modifier.weight(1f))
                            KpiCard("Est. Profit (${"%.1f".format(avgMarginPct)}%)", formatInr(estProfit), Icons.Filled.AttachMoney, EmeraldAccent, modifier = Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            KpiCard("Receivables", formatInr(totalOutstanding), Icons.Filled.AccountBalanceWallet, WarningOrange, modifier = Modifier.weight(1f))
                            KpiCard("Stock Valuation", formatInr(stockVal), Icons.Filled.Inventory, DeepNavy, modifier = Modifier.weight(1f))
                        }
                    }
                }

                item {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, OutlineSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Orders by Customer Category", style = MaterialTheme.typography.titleMedium)
                            if (tierSales.isEmpty()) {
                                Text("No order analytics yet.", style = MaterialTheme.typography.bodySmall)
                            } else {
                                tierSales.forEach { (tier, amt) ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(CustomerCategory.fromRaw(tier).label, style = MaterialTheme.typography.bodySmall)
                                        Text(formatInr(amt), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, OutlineSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Inventory Valuation by Category", style = MaterialTheme.typography.titleMedium)
                            categoryStock.forEach { (cat, valAmt) ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(cat, style = MaterialTheme.typography.bodySmall)
                                    Text(formatInr(valAmt), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                val csv = buildString {
                                    appendLine("InvoiceNumber,Type,Customer,Taxable,CGST,SGST,IGST,GrandTotal,Paid,Status")
                                    invoices.forEach { i ->
                                        appendLine("${i.invoiceNumber},${i.invoiceType},\"${i.customerName}\",${i.taxableAmount},${i.cgstAmount},${i.sgstAmount},${i.igstAmount},${i.grandTotal},${i.paidAmount},${i.paymentStatus}")
                                    }
                                }
                                InvoicePrinter.shareText(context, "SmartTrade AI Sales & GST Report", csv)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export CSV Report")
                        }
                        OutlinedButton(
                            onClick = {
                                val msg = "*${businessSettings.businessName} - Sales Summary*\n" +
                                    "Total Revenue: ${formatInr(totalRevenue)}\n" +
                                    "GST Collected: ${formatInr(totalGst)}\n" +
                                    "Outstanding: ${formatInr(totalOutstanding)}\n" +
                                    "Active Customers: ${customers.size}"
                                InvoicePrinter.shareOnWhatsApp(context, null, msg)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("WhatsApp Report")
                        }
                    }
                }
            }
        } else {
            var bizName by remember(businessSettings) { mutableStateOf(businessSettings.businessName) }
            var tagline by remember(businessSettings) { mutableStateOf(businessSettings.tagline) }
            var gstin by remember(businessSettings) { mutableStateOf(businessSettings.gstin) }
            var stateCode by remember(businessSettings) { mutableStateOf(businessSettings.stateCode) }
            var phone by remember(businessSettings) { mutableStateOf(businessSettings.phone) }
            var email by remember(businessSettings) { mutableStateOf(businessSettings.email) }
            var upiId by remember(businessSettings) { mutableStateOf(businessSettings.upiId) }
            var address by remember(businessSettings) { mutableStateOf(businessSettings.address) }
            var terms by remember(businessSettings) { mutableStateOf(businessSettings.defaultTerms) }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SectionHeader(
                    title = "Company, GST & Invoice Settings",
                    subtitle = "Used on Quotations, GST Invoices & Thermal Receipts"
                )
                OutlinedTextField(value = bizName, onValueChange = { bizName = it }, label = { Text("Company Name") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = tagline, onValueChange = { tagline = it }, label = { Text("Tagline") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(value = gstin, onValueChange = { gstin = it.uppercase() }, label = { Text("Company GSTIN") }, modifier = Modifier.weight(1.4f))
                    OutlinedTextField(value = stateCode, onValueChange = { stateCode = it }, label = { Text("State Code") }, modifier = Modifier.weight(0.6f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = upiId, onValueChange = { upiId = it }, label = { Text("UPI ID") }, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Business Email") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Registered Address") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = terms, onValueChange = { terms = it }, label = { Text("Default Quotation & Invoice Terms") }, minLines = 3, modifier = Modifier.fillMaxWidth())

                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = {
                        onSaveBusinessSettings(
                            businessSettings.copy(
                                businessName = bizName,
                                tagline = tagline,
                                gstin = gstin,
                                stateCode = stateCode,
                                phone = phone,
                                email = email,
                                upiId = upiId,
                                address = address,
                                defaultTerms = terms
                            )
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DeepNavy),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Text("Save Business & GST Settings")
                }
            }
        }
    }
}
