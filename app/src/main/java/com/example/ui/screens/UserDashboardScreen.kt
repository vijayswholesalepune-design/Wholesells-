package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AppNotification
import com.example.data.model.CustomerProfile
import com.example.data.model.Order
import com.example.data.model.Quotation
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.KpiCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.components.formatInr
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.NavySurface
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.WarningOrange

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserDashboardScreen(
    profile: CustomerProfile?,
    userDisplayName: String,
    orders: List<Order>,
    quotations: List<Quotation>,
    notifications: List<AppNotification>,
    onSpeakOrderClick: () -> Unit,
    onQuickOrderClick: () -> Unit,
    onRepeatLastOrder: () -> Unit,
    onOpenCatalog: () -> Unit,
    onOpenInvoices: () -> Unit,
    onOpenOrderDetail: (Order) -> Unit,
    onMarkNotificationRead: (String) -> Unit
) {
    var showNotificationsSheet by remember { mutableStateOf(false) }
    val unreadCount = notifications.count { !it.read }
    val pendingQuotations = quotations.count { it.status == "SENT_TO_CUSTOMER" || it.status == "APPROVED" }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Welcome & Business Header Card
        item {
            Card(
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(listOf(DeepNavy, NavySurface, RoyalBlue))
                        )
                        .padding(20.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Welcome back,",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.78f)
                                )
                                Text(
                                    text = profile?.businessName?.ifBlank { userDisplayName }
                                        ?: userDisplayName.ifBlank { "Partner Business" },
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                StatusBadge(text = profile?.categoryEnum()?.label ?: "Retail Customer")
                            }

                            Surface(
                                color = Color.White.copy(alpha = 0.14f),
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clickable { showNotificationsSheet = true }
                                    .testTag("notifications_bell")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Notifications,
                                        contentDescription = "Notifications",
                                        tint = Color.White
                                    )
                                    if (unreadCount > 0) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(6.dp)
                                                .size(16.dp)
                                                .background(EmeraldAccent, CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = unreadCount.coerceAtMost(9).toString(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        // Prominent "Speak Your Order" Hero CTA
                        Button(
                            onClick = onSpeakOrderClick,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldAccent,
                                contentColor = DeepNavy
                            ),
                            shape = MaterialTheme.shapes.large,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .testTag("dashboard_speak_order_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Mic,
                                contentDescription = "Speak Your Order",
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Speak Your Order",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }
        }

        // KPI Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiCard(
                        title = "Credit Limit",
                        value = formatInr(profile?.creditLimit ?: 0.0),
                        icon = Icons.Filled.AccountBalanceWallet,
                        accentColor = EmeraldAccent,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = "Outstanding",
                        value = formatInr(profile?.outstandingBalance ?: 0.0),
                        icon = Icons.Filled.ReceiptLong,
                        accentColor = WarningOrange,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiCard(
                        title = "Total Orders",
                        value = orders.size.toString(),
                        icon = Icons.Filled.ShoppingBag,
                        accentColor = RoyalBlue,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = "Pending Quotes",
                        value = pendingQuotations.toString(),
                        icon = Icons.Filled.Description,
                        accentColor = DeepNavy,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Quick Actions Strip
        item {
            SectionHeader(title = "Quick Actions")
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    QuickActionChip(
                        icon = Icons.Filled.AddShoppingCart,
                        label = "Quick Order",
                        onClick = onQuickOrderClick,
                        tag = "quick_order_chip"
                    )
                }
                item {
                    QuickActionChip(
                        icon = Icons.Filled.Replay,
                        label = "Repeat Last Order",
                        onClick = onRepeatLastOrder,
                        tag = "repeat_order_chip"
                    )
                }
                item {
                    QuickActionChip(
                        icon = Icons.Filled.Inventory2,
                        label = "Product Catalog",
                        onClick = onOpenCatalog,
                        tag = "catalog_chip"
                    )
                }
                item {
                    QuickActionChip(
                        icon = Icons.Filled.ReceiptLong,
                        label = "View Invoices",
                        onClick = onOpenInvoices,
                        tag = "invoices_chip"
                    )
                }
            }
        }

        // Recent Orders
        item {
            SectionHeader(
                title = "Recent Orders",
                subtitle = "Live sync with Vijay Wholesale Pune"
            )
        }

        if (orders.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Filled.Mic,
                    title = "No orders placed yet",
                    message = "Tap 'Speak Your Order' to dictate products in Hindi, English, or Hinglish, or browse the catalog.",
                    action = {
                        Button(onClick = onSpeakOrderClick) {
                            Text("Create First Order")
                        }
                    }
                )
            }
        } else {
            items(orders.take(5), key = { it.id }) { order ->
                Card(
                    onClick = { onOpenOrderDetail(order) },
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, OutlineSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = order.orderNumber,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "${order.itemCount} items • Est. ${formatInr(if (order.verifiedTotal > 0) order.verifiedTotal else order.estimatedTotal)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusBadge(text = order.status)
                    }
                }
            }
        }
    }

    if (showNotificationsSheet) {
        ModalBottomSheet(onDismissRequest = { showNotificationsSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Real-time Notifications", style = MaterialTheme.typography.titleLarge)
                if (notifications.isEmpty()) {
                    Text(
                        "You're all caught up. Updates on quotations, pricing, dispatch & invoices appear here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                } else {
                    notifications.take(15).forEach { n ->
                        Card(
                            onClick = { onMarkNotificationRead(n.id) },
                            colors = CardDefaults.cardColors(
                                containerColor = if (n.read) MaterialTheme.colorScheme.surface
                                else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                            ),
                            border = BorderStroke(1.dp, OutlineSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(n.title, style = MaterialTheme.typography.titleSmall)
                                    StatusBadge(text = n.type)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(n.message, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun QuickActionChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tag: String
) {
    FilledTonalButton(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .height(48.dp)
            .testTag(tag)
    ) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(label)
    }
}
