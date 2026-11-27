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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.CustomerCategory
import com.example.data.model.FavoriteProduct
import com.example.data.model.Product
import com.example.data.model.SupportedUnit
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusBadge
import com.example.ui.components.formatInr
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.WarningOrange

@Composable
fun CatalogScreen(
    products: List<Product>,
    favorites: List<FavoriteProduct>,
    customerCategory: CustomerCategory,
    onAddProduct: (Product, Int) -> Unit,
    onToggleFavorite: (Product) -> Unit,
    onSubmitMissingRequest: (name: String, brand: String, qty: Long, unit: String, notes: String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var selectedBrand by remember { mutableStateOf("All") }
    var detailProduct by remember { mutableStateOf<Product?>(null) }
    var showRequestDialog by remember { mutableStateOf(false) }

    val categories = remember(products) {
        listOf("All") + products.map { it.category }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val brands = remember(products) {
        listOf("All") + products.map { it.brand }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val favIds = remember(favorites) { favorites.map { it.productId }.toSet() }

    val filtered = remember(products, searchQuery, selectedCategory, selectedBrand) {
        products.filter { p ->
            val q = searchQuery.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                p.name.lowercase().contains(q) ||
                p.brand.lowercase().contains(q) ||
                p.sku.lowercase().contains(q) ||
                p.barcode.lowercase().contains(q)
            val matchesCat = selectedCategory == "All" || p.category == selectedCategory
            val matchesBrand = selectedBrand == "All" || p.brand == selectedBrand
            matchesQuery && matchesCat && matchesBrand
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Search & Filter Header
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Wholesale Product Catalog", style = MaterialTheme.typography.titleLarge)
                    StatusBadge(text = customerCategory.badgeShort)
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search product, brand, SKU or barcode (e.g. Parle-G)") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("catalog_search_input")
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(categories) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) }
                        )
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(brands) { brand ->
                        FilterChip(
                            selected = selectedBrand == brand,
                            onClick = { selectedBrand = brand },
                            label = { Text(brand) }
                        )
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (filtered.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Filled.Inventory2,
                        title = "Product Not Found – Send Request to Admin",
                        message = "No catalog product matched \"$searchQuery\". Send a request so Admin can add & price it for you.",
                        action = {
                            Button(onClick = { showRequestDialog = true }) {
                                Text("Request New Product")
                            }
                        }
                    )
                }
            } else {
                items(filtered, key = { it.id }) { product ->
                    val tierPrice = product.priceForCategory(customerCategory)
                    val isFav = favIds.contains(product.id)

                    Card(
                        onClick = { detailProduct = product },
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, OutlineSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(product.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${product.brand} • ${product.packingSize} • SKU ${product.sku}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onToggleFavorite(product) }) {
                                    Icon(
                                        imageVector = if (isFav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                        contentDescription = "Favorite",
                                        tint = if (isFav) ErrorRed else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    if (!product.hasPriceFor(customerCategory)) {
                                        StatusBadge(text = "Price Pending Admin Approval")
                                    } else {
                                        Text(
                                            text = "${formatInr(tierPrice)} / ${product.unit}",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = DeepNavy
                                        )
                                        Text(
                                            text = "MRP ${formatInr(product.mrp)} • GST ${product.gstPercent}% • MOQ ${product.minOrderQty}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = if (product.stockQty > product.lowStockThreshold) "In Stock (${product.stockQty} ${product.unit})"
                                        else if (product.stockQty > 0) "Low Stock (${product.stockQty} left)"
                                        else "Out of Stock",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (product.stockQty > product.lowStockThreshold) EmeraldAccent else WarningOrange
                                    )
                                }

                                Button(
                                    onClick = { onAddProduct(product, product.minOrderQty.toInt().coerceAtLeast(1)) },
                                    colors = ButtonDefaults.buttonColors(containerColor = DeepNavy),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Filled.AddShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Add")
                                }
                            }
                        }
                    }
                }

                item {
                    OutlinedButton(
                        onClick = { showRequestDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("Can't find an item? Send Product Request to Admin")
                    }
                }
            }
        }
    }

    detailProduct?.let { prod ->
        val similar = products.filter { it.id != prod.id && (it.category == prod.category || it.brand == prod.brand) }.take(3)
        var qtyInput by remember(prod.id) { mutableStateOf(prod.minOrderQty.toString()) }
        AlertDialog(
            onDismissRequest = { detailProduct = null },
            title = { Text(prod.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${prod.brand} • ${prod.category} • HSN ${prod.hsnCode}")
                    Text(prod.description, style = MaterialTheme.typography.bodySmall)
                    Text(
                        if (prod.hasPriceFor(customerCategory))
                            "Your ${customerCategory.badgeShort} Rate: ${formatInr(prod.priceForCategory(customerCategory))}/${prod.unit} (GST ${prod.gstPercent}%)"
                        else "Price Pending Admin Approval",
                        fontWeight = FontWeight.SemiBold
                    )
                    if (prod.bulkDiscountQty > 0) {
                        Text(
                            "Bulk Offer: ${prod.bulkDiscountPercent}% extra off on ${prod.bulkDiscountQty}+ ${prod.unit}",
                            style = MaterialTheme.typography.bodySmall,
                            color = EmeraldAccent
                        )
                    }
                    OutlinedTextField(
                        value = qtyInput,
                        onValueChange = { qtyInput = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Order Quantity (${prod.unit})") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (similar.isNotEmpty()) {
                        Text("Similar Products:", style = MaterialTheme.typography.labelMedium)
                        similar.forEach { sim ->
                            Text("• ${sim.name} (${sim.packingSize})", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val qty = qtyInput.toIntOrNull()?.coerceAtLeast(1) ?: 1
                    onAddProduct(prod, qty)
                    detailProduct = null
                }) { Text("Add to Order") }
            },
            dismissButton = {
                TextButton(onClick = { detailProduct = null }) { Text("Close") }
            }
        )
    }

    if (showRequestDialog) {
        var reqName by remember { mutableStateOf(searchQuery) }
        var reqBrand by remember { mutableStateOf("") }
        var reqQty by remember { mutableStateOf("10") }
        var reqUnit by remember { mutableStateOf(SupportedUnit.PACKET.label) }
        var reqNotes by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showRequestDialog = false },
            title = { Text("Request Unlisted Product") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = reqName, onValueChange = { reqName = it }, label = { Text("Product Name *") })
                    OutlinedTextField(value = reqBrand, onValueChange = { reqBrand = it }, label = { Text("Brand") })
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = reqQty,
                            onValueChange = { reqQty = it.filter { c -> c.isDigit() } },
                            label = { Text("Qty") },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = reqUnit,
                            onValueChange = { reqUnit = it },
                            label = { Text("Unit") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(value = reqNotes, onValueChange = { reqNotes = it }, label = { Text("Notes") })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (reqName.isNotBlank()) {
                            onSubmitMissingRequest(
                                reqName,
                                reqBrand,
                                reqQty.toLongOrNull()?.coerceAtLeast(1L) ?: 1L,
                                SupportedUnit.normalize(reqUnit),
                                reqNotes
                            )
                            showRequestDialog = false
                        }
                    }
                ) { Text("Send to Admin") }
            },
            dismissButton = {
                TextButton(onClick = { showRequestDialog = false }) { Text("Cancel") }
            }
        )
    }
}
