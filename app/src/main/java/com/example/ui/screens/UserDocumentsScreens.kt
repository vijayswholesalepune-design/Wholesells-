package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Invoice
import com.example.data.model.InvoiceItem
import com.example.data.model.Order
import com.example.data.model.OrderItem
import com.example.data.model.PaymentRecord
import com.example.data.model.Quotation
import com.example.data.model.QuotationItem
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusBadge
import com.example.ui.components.formatInr
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.OutlineSubtle
import com.example.utils.InvoicePrinter
import com.example.utils.PrintFormat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserDocumentsScreen(
    initialTab: Int,
    orders: List<Order>,
    quotations: List<Quotation>,
    invoices: List<Invoice>,
    payments: List<PaymentRecord>,
    observeOrderItems: (String) -> Flow<List<OrderItem>>,
    loadQuotationItems: suspend (String) -> List<QuotationItem>,
    loadInvoiceItems: suspend (String) -> List<InvoiceItem>,
    onRespondQuotation: (Quotation, String, String) -> Unit,
    onRecordPayment: (Invoice, Double, String, String, String) -> Unit
) {
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 2)) }
    var selectedOrder by remember { mutableStateOf<Order?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Orders (${orders.size})") }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Quotes (${quotations.size})") }
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("Invoices (${invoices.size})") }
            )
        }

        when (selectedTab) {
            0 -> OrdersListTab(
                orders = orders,
                onInspectOrder = { selectedOrder = it }
            )
            1 -> QuotationsListTab(
                quotations = quotations,
                loadQuotationItems = loadQuotationItems,
                onRespond = onRespondQuotation
            )
            2 -> InvoicesAndPaymentsTab(
                invoices = invoices,
                payments = payments,
                loadInvoiceItems = loadInvoiceItems,
                onRecordPayment = onRecordPayment
            )
        }
    }

    selectedOrder?.let { ord ->
        val items by observeOrderItems(ord.id).collectAsStateWithLifecycle(initialValue = emptyList())
        AlertDialog(
            onDismissRequest = { selectedOrder = null },
            title = { Text("Order ${ord.orderNumber}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Status:", style = MaterialTheme.typography.bodySmall)
                        StatusBadge(text = ord.status)
                    }
                    Text("Total Items: ${items.size}", style = MaterialTheme.typography.labelMedium)
                    items.forEach { it ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text("${it.verifiedProductName} • ${it.verifiedQty} ${it.verifiedUnit}", fontWeight = FontWeight.SemiBold)
                                Text(
                                    if (it.verifiedRate > 0) "Rate: ${formatInr(it.verifiedRate)} | Total: ${formatInr(it.lineTotal)}"
                                    else "Price Pending Admin Approval",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (it.changeWarning.isNotBlank()) {
                                    Text("Admin note: ${it.changeWarning}", style = MaterialTheme.typography.labelSmall, color = DeepNavy)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedOrder = null }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun OrdersListTab(
    orders: List<Order>,
    onInspectOrder: (Order) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (orders.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Filled.ShoppingBag,
                    title = "No Orders Yet",
                    message = "Use Speak Your Order or Catalog to create and submit an order for Admin verification."
                )
            }
        } else {
            items(orders, key = { it.id }) { order ->
                Card(
                    onClick = { onInspectOrder(order) },
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, OutlineSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(order.orderNumber, style = MaterialTheme.typography.titleMedium)
                            StatusBadge(text = order.status)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                "${order.itemCount} items • Price: ${order.priceVerificationStatus.replace("_", " ")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                formatInr(if (order.verifiedTotal > 0) order.verifiedTotal else order.estimatedTotal),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuotationsListTab(
    quotations: List<Quotation>,
    loadQuotationItems: suspend (String) -> List<QuotationItem>,
    onRespond: (Quotation, String, String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var printTarget by remember { mutableStateOf<Pair<Quotation, List<QuotationItem>>?>(null) }
    var changeRequestTarget by remember { mutableStateOf<Quotation?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (quotations.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Filled.Description,
                    title = "No Quotations Received",
                    message = "Once Admin cross-verifies your order and sets final rates, your official quotation appears here."
                )
            }
        } else {
            items(quotations, key = { it.id }) { q ->
                var itemsList by remember(q.id) { mutableStateOf<List<QuotationItem>>(emptyList()) }
                LaunchedEffect(q.id) { itemsList = loadQuotationItems(q.id) }

                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, OutlineSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text(q.quotationNumber, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "From ${q.businessName} • Valid until ${InvoicePrinter.formatDate(q.validUntilMillis)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusBadge(text = q.status)
                        }

                        itemsList.forEach { it ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${it.productName} (${it.quantity} ${it.unit})", style = MaterialTheme.typography.bodySmall)
                                Text(formatInr(it.lineTotal), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                            }
                        }

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Grand Total (incl. GST)", style = MaterialTheme.typography.labelMedium)
                            Text(formatInr(q.grandTotal), style = MaterialTheme.typography.titleMedium, color = DeepNavy)
                        }

                        if (q.status == "SENT_TO_CUSTOMER" || q.status == "APPROVED") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = { onRespond(q, "ACCEPTED", "") },
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldAccent, contentColor = DeepNavy),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Accept")
                                }
                                OutlinedButton(
                                    onClick = { changeRequestTarget = q },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Revise")
                                }
                                OutlinedButton(
                                    onClick = { onRespond(q, "REJECTED", "") },
                                    modifier = Modifier.weight(0.9f)
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = null, tint = ErrorRed, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Reject", color = ErrorRed)
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        val loaded = itemsList.ifEmpty { loadQuotationItems(q.id) }
                                        printTarget = q to loaded
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("PDF / Print")
                            }
                            OutlinedButton(
                                onClick = {
                                    InvoicePrinter.shareOnWhatsApp(
                                        context,
                                        null,
                                        "Quotation ${q.quotationNumber} from ${q.businessName}\nTotal: ${formatInr(q.grandTotal)}\nStatus: ${q.status}"
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("WhatsApp")
                            }
                        }
                    }
                }
            }
        }
    }

    printTarget?.let { (q, items) ->
        PrintFormatPickerDialog(
            title = "Print / Save ${q.quotationNumber}",
            onSelect = { fmt ->
                InvoicePrinter.printQuotation(context, q, items, fmt)
                printTarget = null
            },
            onDismiss = { printTarget = null }
        )
    }

    changeRequestTarget?.let { q ->
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { changeRequestTarget = null },
            title = { Text("Request Price / Qty Change") },
            text = {
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Specify requested quantity or price revision") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onRespond(q, "CHANGE_REQUESTED", note)
                    changeRequestTarget = null
                }) { Text("Submit Request") }
            },
            dismissButton = {
                TextButton(onClick = { changeRequestTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun InvoicesAndPaymentsTab(
    invoices: List<Invoice>,
    payments: List<PaymentRecord>,
    loadInvoiceItems: suspend (String) -> List<InvoiceItem>,
    onRecordPayment: (Invoice, Double, String, String, String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var printTarget by remember { mutableStateOf<Pair<Invoice, List<InvoiceItem>>?>(null) }
    var payTarget by remember { mutableStateOf<Invoice?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (invoices.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Filled.ReceiptLong,
                    title = "No Invoices Generated",
                    message = "Once your quotation is confirmed, GST & Non-GST invoices appear here with A4 PDF and thermal printing."
                )
            }
        } else {
            items(invoices, key = { it.id }) { inv ->
                val balance = (inv.grandTotal - inv.paidAmount).coerceAtLeast(0.0)
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, OutlineSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text(inv.invoiceNumber, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${inv.invoiceType.replace("_", " ")} • ${inv.businessName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusBadge(text = inv.paymentStatus)
                        }

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                if (inv.interState) "Taxable ${formatInr(inv.taxableAmount)} + IGST ${formatInr(inv.igstAmount)}"
                                else "Taxable ${formatInr(inv.taxableAmount)} + CGST ${formatInr(inv.cgstAmount)} + SGST ${formatInr(inv.sgstAmount)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Grand Total: ${formatInr(inv.grandTotal)}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Balance: ${formatInr(balance)}", style = MaterialTheme.typography.labelMedium, color = if (balance > 0) ErrorRed else EmeraldAccent)
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        val loaded = loadInvoiceItems(inv.id)
                                        printTarget = inv to loaded
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Print / PDF")
                            }
                            OutlinedButton(
                                onClick = {
                                    InvoicePrinter.shareOnWhatsApp(
                                        context,
                                        null,
                                        "Invoice ${inv.invoiceNumber} (${inv.businessName})\nAmount: ${formatInr(inv.grandTotal)}\nBalance Due: ${formatInr(balance)}"
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("WhatsApp")
                            }
                            if (balance > 0.0) {
                                Button(
                                    onClick = { payTarget = inv },
                                    colors = ButtonDefaults.buttonColors(containerColor = DeepNavy),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Pay")
                                }
                            }
                        }
                    }
                }
            }
        }

        if (payments.isNotEmpty()) {
            item {
                Spacer(Modifier.height(6.dp))
                Text("Payment History (${payments.size})", style = MaterialTheme.typography.titleMedium)
            }
            items(payments, key = { it.id }) { p ->
                Card(
                    shape = MaterialTheme.shapes.small,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("${p.invoiceNumber} • ${p.method}", style = MaterialTheme.typography.titleSmall)
                            Text("Ref: ${p.referenceNumber.ifBlank { "N/A" }}", style = MaterialTheme.typography.bodySmall)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(formatInr(p.amount), fontWeight = FontWeight.Bold)
                            StatusBadge(text = p.status)
                        }
                    }
                }
            }
        }
    }

    printTarget?.let { (inv, items) ->
        PrintFormatPickerDialog(
            title = "Print / Save ${inv.invoiceNumber}",
            onSelect = { fmt ->
                InvoicePrinter.printInvoice(context, inv, items, fmt)
                printTarget = null
            },
            onDismiss = { printTarget = null }
        )
    }

    payTarget?.let { inv ->
        val balance = (inv.grandTotal - inv.paidAmount).coerceAtLeast(0.0)
        var amountStr by remember(inv.id) { mutableStateOf("%.2f".format(balance)) }
        var method by remember { mutableStateOf("UPI") }
        var ref by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { payTarget = null },
            title = { Text("Record Payment (${inv.invoiceNumber})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = amountStr,
                        onValueChange = { amountStr = it },
                        label = { Text("Amount (₹)") }
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("UPI", "BANK_TRANSFER", "RAZORPAY", "CASH").forEach { m ->
                            androidx.compose.material3.FilterChip(
                                selected = method == m,
                                onClick = { method = m },
                                label = { Text(m.replace("_", " ")) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = ref,
                        onValueChange = { ref = it },
                        label = { Text("UTR / Transaction Reference") }
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes") }
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = amountStr.toDoubleOrNull() ?: balance
                    onRecordPayment(inv, amt, method, ref, notes)
                    payTarget = null
                }) { Text("Submit Payment") }
            },
            dismissButton = {
                TextButton(onClick = { payTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun PrintFormatPickerDialog(
    title: String,
    onSelect: (PrintFormat) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Choose printer or PDF template format:", style = MaterialTheme.typography.bodySmall)
                PrintFormat.entries.forEach { fmt ->
                    OutlinedButton(
                        onClick = { onSelect(fmt) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Filled.Print, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(fmt.label)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
