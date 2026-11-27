package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.CustomerProfile
import com.example.data.model.Invoice
import com.example.data.model.Order
import com.example.data.model.OrderItem
import com.example.data.model.Product
import com.example.data.model.ProductRequest
import com.example.data.model.Quotation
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
import kotlinx.coroutines.flow.Flow
import java.util.Calendar

@Composable
fun AdminDashboardAndVerificationScreen(
    orders: List<Order>,
    quotations: List<Quotation>,
    invoices: List<Invoice>,
    customers: List<CustomerProfile>,
    products: List<Product>,
    productRequests: List<ProductRequest>,
    observeOrderItems: (String) -> Flow<List<OrderItem>>,
    onAssignMissingPrice: (Order, OrderItem, Double, Double, Double, Double, Double, Double, String, String, Long, Boolean) -> Unit,
    onUpdateVerifiedItem: (Order, OrderItem, String, Long, String, Double, Double, Double, Boolean, String) -> Unit,
    onSendFinalQuotation: (Order, List<OrderItem>, String, () -> Unit) -> Unit,
    onGenerateInvoice: (Order, String) -> Unit,
    onUpdateOrderStatus: (Order, String) -> Unit,
    onResolveRequest: (ProductRequest, String) -> Unit
) {
    var verifyingOrder by remember { mutableStateOf<Order?>(null) }
    var statusFilter by remember { mutableStateOf("ALL") }

    if (verifyingOrder != null) {
        BackHandler { verifyingOrder = null }
        AdminCrossVerificationScreen(
            order = verifyingOrder!!,
            observeOrderItems = observeOrderItems,
            onBack = { verifyingOrder = null },
            onAssignMissingPrice = onAssignMissingPrice,
            onUpdateVerifiedItem = onUpdateVerifiedItem,
            onSendFinalQuotation = { items, notes ->
                onSendFinalQuotation(verifyingOrder!!, items, notes) {
                    verifyingOrder = null
                }
            },
            onGenerateInvoice = { type -> onGenerateInvoice(verifyingOrder!!, type) },
            onUpdateStatus = { st -> onUpdateOrderStatus(verifyingOrder!!, st) }
        )
        return
    }

    val totalSales = invoices.sumOf { it.grandTotal }
    val outstandingPayments = invoices.sumOf { (it.grandTotal - it.paidAmount).coerceAtLeast(0.0) }
    val pendingOrders = orders.count { it.status == "PENDING_VERIFICATION" || it.status == "PRICE_PENDING" }
    val pendingQuotes = quotations.count { it.status == "SENT_TO_CUSTOMER" || it.status == "CHANGE_REQUESTED" }
    val pendingPriceReqs = productRequests.count { it.status == "PENDING" }
    val lowStockCount = products.count { it.stockQty <= it.lowStockThreshold }

    val startOfDay = remember {
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
        }.timeInMillis
    }
    val todaySales = invoices.filter { (it.createdAt?.toDate()?.time ?: 0L) >= startOfDay }.sumOf { it.grandTotal }

    val filteredOrders = remember(orders, statusFilter) {
        when (statusFilter) {
            "ALL" -> orders
            "NEEDS_ACTION" -> orders.filter { it.status in listOf("PENDING_VERIFICATION", "PRICE_PENDING") }
            else -> orders.filter { it.status == statusFilter }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Admin Control Center",
                subtitle = "Real-time Order Verification, Pricing & Billing"
            )
        }

        // KPI Overview Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiCard("Total Sales", formatInr(totalSales), Icons.Filled.TrendingUp, EmeraldAccent, modifier = Modifier.weight(1f))
                    KpiCard("Today's Sales", formatInr(todaySales), Icons.Filled.AttachMoney, RoyalBlue, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiCard("Pending Orders", pendingOrders.toString(), Icons.Filled.PendingActions, WarningOrange, modifier = Modifier.weight(1f))
                    KpiCard("Outstanding", formatInr(outstandingPayments), Icons.Filled.AccountBalanceWallet, ErrorRed, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiCard("Customers", customers.size.toString(), Icons.Filled.Group, DeepNavy, modifier = Modifier.weight(1f))
                    KpiCard("Pending Quotes", pendingQuotes.toString(), Icons.Filled.Description, RoyalBlue, modifier = Modifier.weight(1f))
                    KpiCard("Low Stock", lowStockCount.toString(), Icons.Filled.Inventory, WarningOrange, modifier = Modifier.weight(1f))
                }
            }
        }

        // Missing Product Requests Alert
        if (pendingPriceReqs > 0) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = WarningOrangeSoft),
                    border = BorderStroke(1.dp, WarningOrange),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Customer Product Requests ($pendingPriceReqs Pending)", style = MaterialTheme.typography.titleSmall, color = WarningOrange)
                        productRequests.filter { it.status == "PENDING" }.take(3).forEach { req ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("${req.requestedName} (${req.quantity} ${req.unit}) - ${req.customerName}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                Row {
                                    TextButton(onClick = { onResolveRequest(req, "CREATED") }) { Text("Done") }
                                    TextButton(onClick = { onResolveRequest(req, "REJECTED") }) { Text("Dismiss", color = ErrorRed) }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Order Verification Queue
        item {
            SectionHeader(title = "Order Verification Queue", subtitle = "Tap any order for Cross-Verification & Quotation")
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val filters = listOf("ALL", "NEEDS_ACTION", "PRICE_PENDING", "PENDING_VERIFICATION", "QUOTATION_SENT", "CONFIRMED", "PROCESSING", "DISPATCHED")
                items(filters) { f ->
                    FilterChip(
                        selected = statusFilter == f,
                        onClick = { statusFilter = f },
                        label = { Text(f.replace("_", " ")) }
                    )
                }
            }
        }

        if (filteredOrders.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Filled.ShoppingCart,
                    title = "No orders in this filter",
                    message = "Submitted customer orders appear here immediately for verification and quotation."
                )
            }
        } else {
            items(filteredOrders, key = { it.id }) { order ->
                Card(
                    onClick = { verifyingOrder = order },
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(
                        containerColor = if (order.hasMissingPrices) WarningOrangeSoft.copy(alpha = 0.25f)
                        else MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(1.dp, if (order.hasMissingPrices) WarningOrange else OutlineSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("${order.orderNumber} • ${order.customerName}", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${order.customerCategory} • ${order.itemCount} items",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusBadge(text = order.status)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            StatusBadge(text = order.priceVerificationStatus)
                            Text(
                                formatInr(if (order.verifiedTotal > 0) order.verifiedTotal else order.estimatedTotal),
                                style = MaterialTheme.typography.titleMedium,
                                color = DeepNavy
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminCrossVerificationScreen(
    order: Order,
    observeOrderItems: (String) -> Flow<List<OrderItem>>,
    onBack: () -> Unit,
    onAssignMissingPrice: (Order, OrderItem, Double, Double, Double, Double, Double, Double, String, String, Long, Boolean) -> Unit,
    onUpdateVerifiedItem: (Order, OrderItem, String, Long, String, Double, Double, Double, Boolean, String) -> Unit,
    onSendFinalQuotation: (List<OrderItem>, String) -> Unit,
    onGenerateInvoice: (String) -> Unit,
    onUpdateStatus: (String) -> Unit
) {
    val items by observeOrderItems(order.id).collectAsStateWithLifecycle(initialValue = emptyList())
    var adminNotes by remember(order.id) { mutableStateOf(order.adminNotes) }
    var pricingItem by remember { mutableStateOf<OrderItem?>(null) }
    var editingItem by remember { mutableStateOf<OrderItem?>(null) }

    // Section B (Top): Products with Missing Prices; Section A: Available Prices
    val missingPriceItems = items.filter { it.verifiedRate <= 0.0 || it.priceStatus == "PRICE_PENDING" || it.priceStatus == "UNAVAILABLE" }
    val availablePriceItems = items.filter { it.verifiedRate > 0.0 && it.priceStatus != "PRICE_PENDING" && it.priceStatus != "UNAVAILABLE" }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(color = DeepNavy, contentColor = Color.White, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Cross-Verify ${order.orderNumber}", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    Text("${order.customerName} (${order.customerCategory})", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.8f))
                }
                StatusBadge(text = order.status)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // SECTION B: MISSING PRICES (AT TOP, HIGHLIGHTED ORANGE/RED)
            if (missingPriceItems.isNotEmpty()) {
                item {
                    Surface(
                        color = WarningOrangeSoft,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, WarningOrange),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = ErrorRed)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "SECTION B: PRODUCTS WITH MISSING PRICES (${missingPriceItems.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = ErrorRed
                            )
                        }
                    }
                }
                items(missingPriceItems, key = { it.id }) { item ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = WarningOrangeSoft.copy(alpha = 0.35f)),
                        border = BorderStroke(1.dp, ErrorRed),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(item.originalProductName, style = MaterialTheme.typography.titleMedium, color = ErrorRed)
                                StatusBadge(text = item.priceStatus)
                            }
                            Text("Requested: ${item.originalQty} ${item.originalUnit} • ${item.originalNotes.ifBlank { "No notes" }}", style = MaterialTheme.typography.bodySmall)
                            Button(
                                onClick = { pricingItem = item },
                                colors = ButtonDefaults.buttonColors(containerColor = ErrorRed),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Set All Tier Prices & Save to Catalog")
                            }
                        }
                    }
                }
            }

            // SECTION A: AVAILABLE PRICES + SIDE-BY-SIDE CROSS VERIFICATION
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CompareArrows, contentDescription = null, tint = RoyalBlue)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "SECTION A: SIDE-BY-SIDE CROSS VERIFICATION (${availablePriceItems.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = DeepNavy
                    )
                }
            }

            items(availablePriceItems, key = { it.id }) { item ->
                val hasChanges = item.verifiedQty != item.originalQty ||
                    !item.verifiedUnit.equals(item.originalUnit, true) ||
                    !item.verifiedProductName.equals(item.originalProductName, true) ||
                    item.changeWarning.isNotBlank()
                val lowStock = item.stockAvailable < item.verifiedQty

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, if (hasChanges || lowStock) WarningOrange else OutlineSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            // Original Order Column
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("ORIGINAL ORDER", style = MaterialTheme.typography.labelSmall)
                                    Text(item.originalProductName, style = MaterialTheme.typography.titleSmall)
                                    Text("${item.originalQty} ${item.originalUnit}", style = MaterialTheme.typography.bodySmall)
                                    if (item.originalNotes.isNotBlank()) {
                                        Text("Note: ${item.originalNotes}", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                            // Admin Verified Column
                            Surface(
                                color = EmeraldAccent.copy(alpha = 0.08f),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("ADMIN VERIFIED", style = MaterialTheme.typography.labelSmall, color = DeepNavy)
                                    Text(item.verifiedProductName, style = MaterialTheme.typography.titleSmall)
                                    Text("${item.verifiedQty} ${item.verifiedUnit} @ ${formatInr(item.verifiedRate)}", style = MaterialTheme.typography.bodySmall)
                                    Text("GST ${item.gstPercent}% • Total ${formatInr(item.lineTotal)}", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }

                        if (hasChanges) {
                            Text("Warning: ${item.changeWarning.ifBlank { "Order modified during cross-verification" }}", color = WarningOrange, style = MaterialTheme.typography.bodySmall)
                        }
                        if (lowStock) {
                            Text("Stock insufficient (Available: ${item.stockAvailable} ${item.verifiedUnit})", color = ErrorRed, style = MaterialTheme.typography.bodySmall)
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(onClick = { editingItem = item }, modifier = Modifier.weight(1f)) {
                                Text("Edit / Verify")
                            }
                            Button(
                                onClick = {
                                    onUpdateVerifiedItem(
                                        order, item, item.verifiedProductName, item.verifiedQty, item.verifiedUnit,
                                        item.verifiedRate, item.discountPercent, item.gstPercent, true, item.changeWarning
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (item.approvedByAdmin) EmeraldAccent else DeepNavy
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (item.approvedByAdmin) "Approved" else "Approve")
                            }
                        }
                    }
                }
            }

            // Admin Actions Footer
            item {
                OutlinedTextField(
                    value = adminNotes,
                    onValueChange = { adminNotes = it },
                    label = { Text("Admin Verification Notes / Partial Delivery Info") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { onSendFinalQuotation(items, adminNotes) },
                    enabled = missingPriceItems.isEmpty() && items.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldAccent, contentColor = DeepNavy),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("send_final_quotation_button")
                ) {
                    Icon(Icons.Filled.Send, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Send Final Quotation to User", fontWeight = FontWeight.Bold)
                }

                Spacer(Modifier.height(8.dp))
                Text("Billing & Dispatch Actions", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        Button(onClick = { onGenerateInvoice("GST_INVOICE") }) {
                            Icon(Icons.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Generate GST Invoice")
                        }
                    }
                    item {
                        OutlinedButton(onClick = { onGenerateInvoice("PROFORMA") }) { Text("Proforma Invoice") }
                    }
                    item {
                        OutlinedButton(onClick = { onGenerateInvoice("NON_GST_INVOICE") }) { Text("Non-GST Bill") }
                    }
                    item {
                        OutlinedButton(onClick = { onGenerateInvoice("DELIVERY_CHALLAN") }) { Text("Delivery Challan") }
                    }
                    item {
                        OutlinedButton(onClick = { onUpdateStatus("DISPATCHED") }) { Text("Mark Dispatched") }
                    }
                    item {
                        OutlinedButton(onClick = { onUpdateStatus("DELIVERED") }) { Text("Mark Delivered") }
                    }
                    item {
                        OutlinedButton(onClick = { onUpdateStatus("REJECTED") }) { Text("Reject", color = ErrorRed) }
                    }
                }
            }
        }
    }

    pricingItem?.let { item ->
        var retail by remember { mutableStateOf("100") }
        var semi by remember { mutableStateOf("95") }
        var wholesale by remember { mutableStateOf("90") }
        var distributor by remember { mutableStateOf("85") }
        var special by remember { mutableStateOf("82") }
        var gst by remember { mutableStateOf(item.gstPercent.takeIf { it > 0 }?.toString() ?: "18") }
        var hsn by remember { mutableStateOf(item.hsnCode.ifBlank { "21069099" }) }
        var unit by remember { mutableStateOf(item.originalUnit) }
        var moq by remember { mutableStateOf("5") }
        var addToCatalog by remember { mutableStateOf(true) }

        AlertDialog(
            onDismissRequest = { pricingItem = null },
            title = { Text("Assign Missing Price: ${item.originalProductName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = retail, onValueChange = { retail = it }, label = { Text("Retail ₹") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = semi, onValueChange = { semi = it }, label = { Text("Semi-Whl ₹") }, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = wholesale, onValueChange = { wholesale = it }, label = { Text("Wholesale ₹") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = distributor, onValueChange = { distributor = it }, label = { Text("Distrib ₹") }, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = special, onValueChange = { special = it }, label = { Text("Special ₹") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = gst, onValueChange = { gst = it }, label = { Text("GST %") }, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = hsn, onValueChange = { hsn = it }, label = { Text("HSN") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("Unit") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = moq, onValueChange = { moq = it }, label = { Text("MOQ") }, modifier = Modifier.weight(0.7f))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = addToCatalog, onCheckedChange = { addToCatalog = it })
                        Text("Save pricing to Master Catalog for future orders", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onAssignMissingPrice(
                        order, item,
                        retail.toDoubleOrNull() ?: 0.0,
                        semi.toDoubleOrNull() ?: 0.0,
                        wholesale.toDoubleOrNull() ?: 0.0,
                        distributor.toDoubleOrNull() ?: 0.0,
                        special.toDoubleOrNull() ?: 0.0,
                        gst.toDoubleOrNull() ?: 0.0,
                        hsn, unit,
                        moq.toLongOrNull()?.coerceAtLeast(1L) ?: 1L,
                        addToCatalog
                    )
                    pricingItem = null
                }) { Text("Save Price") }
            },
            dismissButton = {
                TextButton(onClick = { pricingItem = null }) { Text("Cancel") }
            }
        )
    }

    editingItem?.let { item ->
        var name by remember { mutableStateOf(item.verifiedProductName) }
        var qty by remember { mutableStateOf(item.verifiedQty.toString()) }
        var unit by remember { mutableStateOf(item.verifiedUnit) }
        var rate by remember { mutableStateOf(item.verifiedRate.toString()) }
        var disc by remember { mutableStateOf(item.discountPercent.toString()) }
        var gst by remember { mutableStateOf(item.gstPercent.toString()) }
        var warn by remember { mutableStateOf(item.changeWarning) }

        AlertDialog(
            onDismissRequest = { editingItem = null },
            title = { Text("Cross-Verify Line Item") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Confirmed Product") })
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = qty, onValueChange = { qty = it }, label = { Text("Confirmed Qty") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("Unit") }, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = rate, onValueChange = { rate = it }, label = { Text("Rate ₹") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = disc, onValueChange = { disc = it }, label = { Text("Disc %") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = gst, onValueChange = { gst = it }, label = { Text("GST %") }, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = warn, onValueChange = { warn = it }, label = { Text("Change Warning / Reason") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    val newQty = qty.toLongOrNull() ?: item.verifiedQty
                    val autoWarn = warn.ifBlank {
                        if (newQty != item.originalQty) "Quantity changed from ${item.originalQty} to $newQty" else ""
                    }
                    onUpdateVerifiedItem(
                        order, item, name, newQty, unit,
                        rate.toDoubleOrNull() ?: item.verifiedRate,
                        disc.toDoubleOrNull() ?: item.discountPercent,
                        gst.toDoubleOrNull() ?: item.gstPercent,
                        true, autoWarn
                    )
                    editingItem = null
                }) { Text("Confirm") }
            },
            dismissButton = {
                TextButton(onClick = { editingItem = null }) { Text("Cancel") }
            }
        )
    }
}
