package com.example.data.repository

import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.BusinessSettings
import com.example.data.model.CustomerCategory
import com.example.data.model.CustomerProfile
import com.example.data.model.Invoice
import com.example.data.model.Order
import com.example.data.model.OrderItem
import com.example.data.model.PaymentRecord
import com.example.data.model.PriceHistory
import com.example.data.model.Product
import com.example.data.model.ProductCost
import com.example.data.model.ProductRequest
import com.example.data.model.Quotation
import com.example.data.model.StaffMember
import com.example.data.model.StockMovement
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.tasks.await
import java.util.UUID

class AdminBillingRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireAdminUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Admin must be signed in.")

    fun observeAllProductsAdmin(): Flow<List<Product>> =
        db.collection("products").mapToList<Product>("products")

    fun observeAllOrdersAdmin(): Flow<List<Order>> =
        db.collection("orders").mapToList<Order>("orders")

    fun observeAllQuotationsAdmin(): Flow<List<Quotation>> =
        db.collection("quotations").mapToList<Quotation>("quotations")

    fun observeAllInvoicesAdmin(): Flow<List<Invoice>> =
        db.collection("invoices").mapToList<Invoice>("invoices")

    fun observeAllCustomersAdmin(): Flow<List<CustomerProfile>> =
        db.collection("customers").mapToList<CustomerProfile>("customers")

    fun observeAllProductRequestsAdmin(): Flow<List<ProductRequest>> =
        db.collection("product_requests").mapToList<ProductRequest>("product_requests")

    fun observeAllPaymentsAdmin(): Flow<List<PaymentRecord>> =
        db.collection("payments").mapToList<PaymentRecord>("payments")

    fun observeStockMovements(): Flow<List<StockMovement>> =
        db.collection("stock_movements").mapToList<StockMovement>("stock_movements")

    fun observePriceHistory(): Flow<List<PriceHistory>> =
        db.collection("price_history").mapToList<PriceHistory>("price_history")

    fun observeProductCosts(): Flow<List<ProductCost>> =
        db.collection("product_costs").mapToList<ProductCost>("product_costs")

    fun observeStaff(): Flow<List<StaffMember>> =
        db.collection("staff").mapToList<StaffMember>("staff")

    suspend fun saveProduct(
        productId: String?,
        product: Product,
        purchasePrice: Double?
    ): Result<String> {
        val adminUid = requireAdminUid()
        val id = productId?.takeIf { it.isNotBlank() }
            ?: "prd_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        return try {
            val batch = db.batch()
            val ref = db.collection("products").document(id)
            val data = mutableMapOf<String, Any>(
                "name" to product.name.trim().take(160),
                "brand" to product.brand.trim().take(80),
                "category" to product.category.trim().ifBlank { "General Wholesale" }.take(80),
                "subcategory" to product.subcategory.trim().take(80),
                "sku" to product.sku.trim().ifBlank { "SKU-${(1000..9999).random()}" }.take(60),
                "barcode" to product.barcode.trim().take(64),
                "description" to product.description.trim().take(500),
                "packingSize" to product.packingSize.trim().take(60),
                "unit" to product.unit.trim().ifBlank { "Packet" }.take(30),
                "mrp" to product.mrp.coerceAtLeast(0.0),
                "retailPrice" to product.retailPrice.coerceAtLeast(0.0),
                "semiWholesalePrice" to product.semiWholesalePrice.coerceAtLeast(0.0),
                "wholesalePrice" to product.wholesalePrice.coerceAtLeast(0.0),
                "distributorPrice" to product.distributorPrice.coerceAtLeast(0.0),
                "specialPrice" to product.specialPrice.coerceAtLeast(0.0),
                "gstPercent" to product.gstPercent.coerceIn(0.0, 40.0),
                "hsnCode" to product.hsnCode.trim().take(20),
                "stockQty" to product.stockQty.coerceAtLeast(0L),
                "lowStockThreshold" to product.lowStockThreshold.coerceAtLeast(0L),
                "minOrderQty" to product.minOrderQty.coerceAtLeast(1L),
                "bulkDiscountQty" to product.bulkDiscountQty.coerceAtLeast(0L),
                "bulkDiscountPercent" to product.bulkDiscountPercent.coerceIn(0.0, 100.0),
                "hasVerifiedPrice" to product.hasVerifiedPrice,
                "active" to product.active,
                "warehouse" to product.warehouse.trim().take(80),
                "batchNumber" to product.batchNumber.trim().take(60),
                "expiryDate" to product.expiryDate.trim().take(30),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (productId == null) {
                data["createdAt"] = FieldValue.serverTimestamp()
                batch.set(ref, data)
            } else {
                batch.update(ref, data)
            }

            if (purchasePrice != null && purchasePrice >= 0.0) {
                batch.set(
                    db.collection("product_costs").document(id),
                    mapOf(
                        "productId" to id,
                        "purchasePrice" to purchasePrice,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val histId = "ph_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            batch.set(
                db.collection("price_history").document(histId),
                mapOf(
                    "productId" to id,
                    "productName" to product.name.trim().take(160),
                    "retailPrice" to product.retailPrice,
                    "semiWholesalePrice" to product.semiWholesalePrice,
                    "wholesalePrice" to product.wholesalePrice,
                    "distributorPrice" to product.distributorPrice,
                    "specialPrice" to product.specialPrice,
                    "updatedByUid" to adminUid,
                    "effectiveDate" to "Immediate",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            batch.commit().await()
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "products/$id")
            Result.failure(e)
        }
    }

    suspend fun assignMissingPriceAndSaveCatalog(
        order: Order,
        item: OrderItem,
        retailPrice: Double,
        semiWholesalePrice: Double,
        wholesalePrice: Double,
        distributorPrice: Double,
        specialPrice: Double,
        gstPercent: Double,
        hsnCode: String,
        unit: String,
        minOrderQty: Long,
        addToCatalog: Boolean
    ): Result<Unit> {
        val adminUid = requireAdminUid()
        return try {
            val batch = db.batch()
            var prodId = item.verifiedProductId.ifBlank { item.originalProductId }
            val category = CustomerCategory.fromRaw(order.customerCategory)
            val appliedRate = when (category) {
                CustomerCategory.RETAIL -> retailPrice
                CustomerCategory.SEMI_WHOLESALE -> semiWholesalePrice
                CustomerCategory.WHOLESALE -> wholesalePrice
                CustomerCategory.DISTRIBUTOR -> distributorPrice
                CustomerCategory.SPECIAL -> specialPrice
            }.takeIf { it > 0 } ?: wholesalePrice

            if (addToCatalog) {
                if (prodId.isBlank()) {
                    prodId = "prd_${UUID.randomUUID().toString().replace("-", "").take(12)}"
                    batch.set(
                        db.collection("products").document(prodId),
                        mapOf(
                            "name" to item.verifiedProductName.ifBlank { item.originalProductName }.take(160),
                            "brand" to item.brand.ifBlank { "General" }.take(80),
                            "category" to "General Wholesale",
                            "sku" to item.sku.ifBlank { "SKU-${(100..999).random()}" }.take(60),
                            "unit" to unit.take(30),
                            "mrp" to (retailPrice * 1.15).coerceAtLeast(retailPrice),
                            "retailPrice" to retailPrice,
                            "semiWholesalePrice" to semiWholesalePrice,
                            "wholesalePrice" to wholesalePrice,
                            "distributorPrice" to distributorPrice,
                            "specialPrice" to specialPrice,
                            "gstPercent" to gstPercent,
                            "hsnCode" to hsnCode.take(20),
                            "stockQty" to 100L,
                            "lowStockThreshold" to 20L,
                            "minOrderQty" to minOrderQty.coerceAtLeast(1L),
                            "hasVerifiedPrice" to true,
                            "active" to true,
                            "warehouse" to "Pune Main Warehouse",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    batch.update(
                        db.collection("products").document(prodId),
                        mapOf(
                            "retailPrice" to retailPrice,
                            "semiWholesalePrice" to semiWholesalePrice,
                            "wholesalePrice" to wholesalePrice,
                            "distributorPrice" to distributorPrice,
                            "specialPrice" to specialPrice,
                            "gstPercent" to gstPercent,
                            "hsnCode" to hsnCode.take(20),
                            "unit" to unit.take(30),
                            "minOrderQty" to minOrderQty.coerceAtLeast(1L),
                            "hasVerifiedPrice" to true,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            val sub = item.verifiedQty * appliedRate * (1.0 - item.discountPercent / 100.0)
            val gst = sub * (gstPercent / 100.0)
            val total = sub + gst

            val itemUpdates = mutableMapOf<String, Any>(
                "verifiedRate" to appliedRate,
                "gstPercent" to gstPercent,
                "hsnCode" to hsnCode.take(20),
                "verifiedUnit" to unit.take(30),
                "lineSubtotal" to sub,
                "lineGst" to gst,
                "lineTotal" to total,
                "priceStatus" to "VERIFIED",
                "changeWarning" to if (item.verifiedRate <= 0.0) "Price assigned by Admin" else "Price updated",
                "approvedByAdmin" to true,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (prodId.isNotBlank()) {
                itemUpdates["verifiedProductId"] = prodId
            }
            batch.update(
                db.collection("orders").document(order.id).collection("items").document(item.id),
                itemUpdates
            )

            // Notify customer of price update
            val notifId = "ntf_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            batch.set(
                db.collection("users").document(order.userId).collection("notifications").document(notifId),
                mapOf(
                    "title" to "Price Updated",
                    "message" to "${item.verifiedProductName} price verified at ₹${"%.2f".format(appliedRate)}/$unit for order ${order.orderNumber}.",
                    "type" to "PRICE_UPDATED",
                    "referenceId" to order.id,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            batch.set(
                db.collection("audit_logs").document("aud_${UUID.randomUUID().toString().replace("-", "").take(12)}"),
                mapOf(
                    "actorUid" to adminUid,
                    "actorEmail" to (auth.currentUser?.email ?: ""),
                    "action" to "ASSIGN_MISSING_PRICE",
                    "targetPath" to "orders/${order.id}/items/${item.id}",
                    "details" to "Set ₹$appliedRate on ${item.verifiedProductName}",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "orders/${order.id}/items/${item.id}")
            Result.failure(e)
        }
    }

    suspend fun updateVerifiedOrderItem(
        order: Order,
        item: OrderItem,
        verifiedProductName: String,
        verifiedQty: Long,
        verifiedUnit: String,
        verifiedRate: Double,
        discountPercent: Double,
        gstPercent: Double,
        approved: Boolean,
        changeWarning: String
    ): Result<Unit> {
        requireAdminUid()
        return try {
            val sub = verifiedQty * verifiedRate * (1.0 - discountPercent / 100.0)
            val gst = sub * (gstPercent / 100.0)
            val total = sub + gst
            val status = when {
                verifiedRate <= 0.0 -> "PRICE_PENDING"
                approved -> "VERIFIED"
                else -> "AVAILABLE"
            }
            db.collection("orders").document(order.id).collection("items").document(item.id)
                .update(
                    mapOf(
                        "verifiedProductName" to verifiedProductName.take(160),
                        "verifiedQty" to verifiedQty.coerceAtLeast(0L),
                        "verifiedUnit" to verifiedUnit.take(30),
                        "verifiedRate" to verifiedRate.coerceAtLeast(0.0),
                        "discountPercent" to discountPercent.coerceIn(0.0, 100.0),
                        "gstPercent" to gstPercent.coerceIn(0.0, 40.0),
                        "lineSubtotal" to sub,
                        "lineGst" to gst,
                        "lineTotal" to total,
                        "priceStatus" to status,
                        "changeWarning" to changeWarning.take(200),
                        "approvedByAdmin" to approved,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "orders/${order.id}/items/${item.id}")
            Result.failure(e)
        }
    }

    suspend fun sendFinalQuotationToUser(
        order: Order,
        items: List<OrderItem>,
        customer: CustomerProfile?,
        settings: BusinessSettings,
        adminNotes: String
    ): Result<String> {
        val adminUid = requireAdminUid()
        if (items.isEmpty()) return Result.failure(IllegalArgumentException("No order items to quote."))
        if (items.any { it.verifiedRate <= 0.0 }) {
            return Result.failure(IllegalStateException("Assign all missing prices before sending the final quotation."))
        }
        val quotId = "qt_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val quotNumber = "QT-${(1000..9999).random()}"
        val subtotal = items.sumOf { it.lineSubtotal }
        val discountTotal = items.sumOf { (it.verifiedQty * it.verifiedRate) - it.lineSubtotal }
        val gstTotal = items.sumOf { it.lineGst }
        val grandTotal = items.sumOf { it.lineTotal }
        val hasChanges = items.any {
            it.verifiedQty != it.originalQty ||
                !it.verifiedUnit.equals(it.originalUnit, ignoreCase = true) ||
                !it.verifiedProductName.equals(it.originalProductName, ignoreCase = true) ||
                it.changeWarning.isNotBlank()
        }

        return try {
            val batch = db.batch()
            val qRef = db.collection("quotations").document(quotId)
            batch.set(
                qRef,
                mapOf(
                    "quotationNumber" to quotNumber,
                    "orderId" to order.id,
                    "userId" to order.userId,
                    "customerName" to order.customerName,
                    "customerGstin" to (customer?.gstin ?: ""),
                    "customerAddress" to (customer?.address ?: order.deliveryAddress),
                    "customerCategory" to order.customerCategory,
                    "businessName" to settings.businessName,
                    "businessGstin" to settings.gstin,
                    "businessAddress" to settings.address,
                    "subtotal" to subtotal,
                    "discountTotal" to discountTotal.coerceAtLeast(0.0),
                    "gstTotal" to gstTotal,
                    "grandTotal" to grandTotal,
                    "status" to "SENT_TO_CUSTOMER",
                    "terms" to settings.defaultTerms,
                    "validUntilMillis" to (System.currentTimeMillis() + 7L * 24L * 3600L * 1000L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            items.forEachIndexed { idx, it ->
                val qItemRef = qRef.collection("items").document("qi_$idx")
                val qItemMap = mutableMapOf<String, Any>(
                    "quotationId" to quotId,
                    "userId" to order.userId,
                    "productName" to it.verifiedProductName,
                    "hsnCode" to it.hsnCode,
                    "quantity" to it.verifiedQty.coerceAtLeast(1L),
                    "unit" to it.verifiedUnit,
                    "rate" to it.verifiedRate,
                    "discountPercent" to it.discountPercent,
                    "gstPercent" to it.gstPercent,
                    "lineTotal" to it.lineTotal,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                if (it.verifiedProductId.isNotBlank()) {
                    qItemMap["productId"] = it.verifiedProductId
                }
                batch.set(qItemRef, qItemMap)
            }

            batch.update(
                db.collection("orders").document(order.id),
                mapOf(
                    "status" to "QUOTATION_SENT",
                    "priceVerificationStatus" to "VERIFIED",
                    "verifiedTotal" to grandTotal,
                    "hasMissingPrices" to false,
                    "hasCrossVerificationChanges" to hasChanges,
                    "adminNotes" to adminNotes.trim().take(500),
                    "quotationId" to quotId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            val notifId = "ntf_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            batch.set(
                db.collection("users").document(order.userId).collection("notifications").document(notifId),
                mapOf(
                    "title" to "Final Quotation Ready ($quotNumber)",
                    "message" to "Order ${order.orderNumber} verified. Total ₹${"%.2f".format(grandTotal)}. Tap to review & accept.",
                    "type" to "QUOTATION_RECEIVED",
                    "referenceId" to quotId,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            batch.set(
                db.collection("audit_logs").document("aud_${UUID.randomUUID().toString().replace("-", "").take(12)}"),
                mapOf(
                    "actorUid" to adminUid,
                    "actorEmail" to (auth.currentUser?.email ?: ""),
                    "action" to "SEND_QUOTATION",
                    "targetPath" to "quotations/$quotId",
                    "details" to "Generated $quotNumber for ${order.orderNumber} (₹$grandTotal)",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            batch.commit().await()
            Result.success(quotNumber)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "quotations/$quotId")
            Result.failure(e)
        }
    }

    suspend fun generateInvoiceFromOrder(
        order: Order,
        items: List<OrderItem>,
        customer: CustomerProfile?,
        settings: BusinessSettings,
        invoiceType: String
    ): Result<String> {
        val adminUid = requireAdminUid()
        if (items.isEmpty()) return Result.failure(IllegalArgumentException("Order has no items."))
        val invId = "inv_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val prefix = when (invoiceType) {
            "PROFORMA" -> "PI"
            "CREDIT_NOTE" -> "CN"
            "DEBIT_NOTE" -> "DN"
            "DELIVERY_CHALLAN" -> "DC"
            "NON_GST_INVOICE" -> "NG"
            else -> "INV"
        }
        val invNumber = "$prefix-2026-${(1000..9999).random()}"
        val custState = customer?.stateCode?.ifBlank { "27" } ?: "27"
        val bizState = settings.stateCode.ifBlank { "27" }
        val isInterState = custState != bizState
        val isTaxExempt = invoiceType == "NON_GST_INVOICE" || invoiceType == "DELIVERY_CHALLAN"

        val taxableAmount = items.sumOf { it.lineSubtotal }
        val discountTotal = items.sumOf { (it.verifiedQty * it.verifiedRate) - it.lineSubtotal }.coerceAtLeast(0.0)
        val totalGst = if (isTaxExempt) 0.0 else items.sumOf { it.lineGst }
        val cgst = if (isInterState || isTaxExempt) 0.0 else totalGst / 2.0
        val sgst = if (isInterState || isTaxExempt) 0.0 else totalGst / 2.0
        val igst = if (isInterState && !isTaxExempt) totalGst else 0.0
        val grandTotal = taxableAmount + totalGst

        return try {
            val batch = db.batch()
            val invRef = db.collection("invoices").document(invId)
            batch.set(
                invRef,
                mapOf(
                    "invoiceNumber" to invNumber,
                    "invoiceType" to invoiceType,
                    "orderId" to order.id,
                    "quotationId" to order.quotationId,
                    "userId" to order.userId,
                    "customerName" to order.customerName,
                    "customerGstin" to (customer?.gstin ?: ""),
                    "customerAddress" to (customer?.address ?: order.deliveryAddress),
                    "customerStateCode" to custState,
                    "businessName" to settings.businessName,
                    "businessGstin" to settings.gstin,
                    "businessAddress" to settings.address,
                    "businessStateCode" to bizState,
                    "interState" to isInterState,
                    "taxableAmount" to taxableAmount,
                    "cgstAmount" to cgst,
                    "sgstAmount" to sgst,
                    "igstAmount" to igst,
                    "discountTotal" to discountTotal,
                    "grandTotal" to grandTotal,
                    "paidAmount" to 0.0,
                    "paymentStatus" to "UNPAID",
                    "dueDateMillis" to (System.currentTimeMillis() + ((customer?.paymentTermsDays ?: 15L) * 86_400_000L)),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            items.forEachIndexed { idx, it ->
                val lineGst = if (isTaxExempt) 0.0 else it.lineGst
                val itemMap = mutableMapOf<String, Any>(
                    "invoiceId" to invId,
                    "userId" to order.userId,
                    "productName" to it.verifiedProductName,
                    "hsnCode" to it.hsnCode,
                    "quantity" to it.verifiedQty.coerceAtLeast(1L),
                    "unit" to it.verifiedUnit,
                    "rate" to it.verifiedRate,
                    "discountPercent" to it.discountPercent,
                    "gstPercent" to if (isTaxExempt) 0.0 else it.gstPercent,
                    "taxableAmount" to it.lineSubtotal,
                    "gstAmount" to lineGst,
                    "lineTotal" to (it.lineSubtotal + lineGst),
                    "createdAt" to FieldValue.serverTimestamp()
                )
                if (it.verifiedProductId.isNotBlank()) {
                    itemMap["productId"] = it.verifiedProductId
                    // Auto deduct stock on confirmed GST/Non-GST Invoice
                    if (invoiceType == "GST_INVOICE" || invoiceType == "NON_GST_INVOICE") {
                        val prodRef = db.collection("products").document(it.verifiedProductId)
                        val newStock = (it.stockAvailable - it.verifiedQty).coerceAtLeast(0L)
                        batch.update(
                            prodRef,
                            mapOf(
                                "stockQty" to newStock,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        val mvId = "mv_${UUID.randomUUID().toString().replace("-", "").take(12)}"
                        batch.set(
                            db.collection("stock_movements").document(mvId),
                            mapOf(
                                "productId" to it.verifiedProductId,
                                "productName" to it.verifiedProductName,
                                "movementType" to "STOCK_OUT",
                                "quantityDelta" to -it.verifiedQty,
                                "previousStock" to it.stockAvailable,
                                "newStock" to newStock,
                                "referenceId" to invNumber,
                                "notes" to "Auto-deducted on invoice $invNumber",
                                "performedByUid" to adminUid,
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
                batch.set(invRef.collection("items").document("ii_$idx"), itemMap)
            }

            batch.update(
                db.collection("orders").document(order.id),
                mapOf(
                    "status" to if (invoiceType == "PROFORMA") "CONFIRMED" else "PROCESSING",
                    "invoiceId" to invId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (order.quotationId.isNotBlank()) {
                batch.update(
                    db.collection("quotations").document(order.quotationId),
                    mapOf("status" to "CONVERTED", "updatedAt" to FieldValue.serverTimestamp())
                )
            }
            if (customer != null && (invoiceType == "GST_INVOICE" || invoiceType == "NON_GST_INVOICE")) {
                batch.update(
                    db.collection("customers").document(customer.userId),
                    mapOf(
                        "outstandingBalance" to (customer.outstandingBalance + grandTotal),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.set(
                db.collection("users").document(order.userId).collection("notifications")
                    .document("ntf_${UUID.randomUUID().toString().replace("-", "").take(12)}"),
                mapOf(
                    "title" to "Invoice Generated ($invNumber)",
                    "message" to "Your $invoiceType for ₹${"%.2f".format(grandTotal)} is ready for download and printing.",
                    "type" to "INVOICE_GENERATED",
                    "referenceId" to invId,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            batch.commit().await()
            Result.success(invNumber)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "invoices/$invId")
            Result.failure(e)
        }
    }

    suspend fun updateOrderStatus(order: Order, newStatus: String): Result<Unit> {
        requireAdminUid()
        return try {
            val batch = db.batch()
            batch.update(
                db.collection("orders").document(order.id),
                mapOf("status" to newStatus, "updatedAt" to FieldValue.serverTimestamp())
            )
            val notifType = when (newStatus) {
                "APPROVED" -> "ORDER_APPROVED"
                "REJECTED" -> "ORDER_REJECTED"
                "DISPATCHED" -> "ORDER_DISPATCHED"
                else -> "INFO"
            }
            batch.set(
                db.collection("users").document(order.userId).collection("notifications")
                    .document("ntf_${UUID.randomUUID().toString().replace("-", "").take(12)}"),
                mapOf(
                    "title" to "Order ${order.orderNumber}: ${newStatus.replace("_", " ")}",
                    "message" to "Your wholesale order status is now $newStatus.",
                    "type" to notifType,
                    "referenceId" to order.id,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "orders/${order.id}")
            Result.failure(e)
        }
    }

    suspend fun updateCustomerTierAndCredit(
        customer: CustomerProfile,
        category: CustomerCategory,
        creditLimit: Double,
        paymentTermsDays: Long,
        customDiscountPercent: Double
    ): Result<Unit> {
        requireAdminUid()
        return try {
            db.collection("customers").document(customer.userId).update(
                mapOf(
                    "customerCategory" to category.name,
                    "creditLimit" to creditLimit.coerceAtLeast(0.0),
                    "paymentTermsDays" to paymentTermsDays.coerceIn(0L, 365L),
                    "customDiscountPercent" to customDiscountPercent.coerceIn(0.0, 100.0),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "customers/${customer.userId}")
            Result.failure(e)
        }
    }

    suspend fun verifyPayment(payment: PaymentRecord, invoice: Invoice?): Result<Unit> {
        requireAdminUid()
        return try {
            val batch = db.batch()
            batch.update(
                db.collection("payments").document(payment.id),
                mapOf("status" to "VERIFIED", "updatedAt" to FieldValue.serverTimestamp())
            )
            if (invoice != null) {
                val newPaid = (invoice.paidAmount + payment.amount).coerceAtMost(invoice.grandTotal)
                val status = when {
                    newPaid >= invoice.grandTotal - 0.01 -> "PAID"
                    newPaid > 0.0 -> "PARTIAL"
                    else -> "UNPAID"
                }
                batch.update(
                    db.collection("invoices").document(invoice.id),
                    mapOf(
                        "paidAmount" to newPaid,
                        "paymentStatus" to status,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                val custSnap = db.collection("customers").document(invoice.userId).get().await()
                val curBal = custSnap.getDouble("outstandingBalance") ?: 0.0
                batch.update(
                    db.collection("customers").document(invoice.userId),
                    mapOf(
                        "outstandingBalance" to (curBal - payment.amount).coerceAtLeast(0.0),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.set(
                db.collection("users").document(payment.userId).collection("notifications")
                    .document("ntf_${UUID.randomUUID().toString().replace("-", "").take(12)}"),
                mapOf(
                    "title" to "Payment Verified",
                    "message" to "Payment of ₹${"%.2f".format(payment.amount)} for ${payment.invoiceNumber} has been verified.",
                    "type" to "PAYMENT_RECEIVED",
                    "referenceId" to payment.invoiceId,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "payments/${payment.id}")
            Result.failure(e)
        }
    }

    suspend fun recordStockAdjustment(
        product: Product,
        movementType: String,
        quantityDelta: Long,
        batchNumber: String,
        warehouse: String,
        notes: String
    ): Result<Unit> {
        val adminUid = requireAdminUid()
        val prev = product.stockQty
        val next = (prev + quantityDelta).coerceAtLeast(0L)
        return try {
            val batch = db.batch()
            batch.update(
                db.collection("products").document(product.id),
                mapOf(
                    "stockQty" to next,
                    "batchNumber" to batchNumber.ifBlank { product.batchNumber },
                    "warehouse" to warehouse.ifBlank { product.warehouse },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val mvId = "mv_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            batch.set(
                db.collection("stock_movements").document(mvId),
                mapOf(
                    "productId" to product.id,
                    "productName" to product.name,
                    "movementType" to movementType,
                    "quantityDelta" to quantityDelta,
                    "previousStock" to prev,
                    "newStock" to next,
                    "batchNumber" to batchNumber,
                    "warehouse" to warehouse.ifBlank { product.warehouse },
                    "notes" to notes.trim().take(300),
                    "performedByUid" to adminUid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "products/${product.id}")
            Result.failure(e)
        }
    }

    suspend fun saveStaffMember(
        email: String,
        name: String,
        roleName: String,
        permissions: List<String>
    ): Result<Unit> {
        requireAdminUid()
        val staffId = "stf_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        return try {
            db.collection("staff").document(staffId).set(
                mapOf(
                    "email" to email.trim().take(150),
                    "name" to name.trim().take(100),
                    "roleName" to roleName.trim().take(60),
                    "permissions" to permissions.take(10),
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "staff/$staffId")
            Result.failure(e)
        }
    }

    suspend fun saveBusinessSettings(settings: BusinessSettings): Result<Unit> {
        requireAdminUid()
        return try {
            db.collection("business_settings").document("default").set(
                mapOf(
                    "businessName" to settings.businessName.trim().take(120),
                    "tagline" to settings.tagline.trim().take(160),
                    "gstin" to settings.gstin.trim().uppercase().take(20),
                    "address" to settings.address.trim().take(300),
                    "stateCode" to settings.stateCode.trim().take(10),
                    "phone" to settings.phone.trim().take(24),
                    "email" to settings.email.trim().take(150),
                    "upiId" to settings.upiId.trim().take(100),
                    "defaultTerms" to settings.defaultTerms.trim().take(1000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "business_settings/default")
            Result.failure(e)
        }
    }

    suspend fun resolveProductRequest(request: ProductRequest, newStatus: String, linkedProductId: String = ""): Result<Unit> {
        requireAdminUid()
        return try {
            val map = mutableMapOf<String, Any>(
                "status" to newStatus,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (linkedProductId.isNotBlank()) map["linkedProductId"] = linkedProductId
            db.collection("product_requests").document(request.id).update(map).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "product_requests/${request.id}")
            Result.failure(e)
        }
    }

    suspend fun seedDemoCatalogIfEmpty(): Result<Int> {
        requireAdminUid()
        return try {
            val existing = db.collection("products").limit(1).get().await()
            if (!existing.isEmpty) return Result.success(0)

            val demoProducts = listOf(
                Triple(
                    Product(
                        name = "Parle-G Gold 100g",
                        brand = "Parle",
                        category = "Biscuits & Bakery",
                        subcategory = "Glucose Biscuits",
                        sku = "PG-100G",
                        barcode = "8901719110016",
                        description = "Classic Parle-G Gold glucose biscuits wholesale pack",
                        packingSize = "100g x 24 Pkts",
                        unit = "Packet",
                        mrp = 10.0,
                        retailPrice = 10.0,
                        semiWholesalePrice = 9.5,
                        wholesalePrice = 9.0,
                        distributorPrice = 8.6,
                        specialPrice = 8.4,
                        gstPercent = 18.0,
                        hsnCode = "19053100",
                        stockQty = 850,
                        lowStockThreshold = 100,
                        minOrderQty = 10,
                        bulkDiscountQty = 100,
                        bulkDiscountPercent = 2.0,
                        hasVerifiedPrice = true,
                        batchNumber = "B26-PG11",
                        expiryDate = "2027-08-15"
                    ),
                    7.6,
                    "prd_parleg_100"
                ),
                Triple(
                    Product(
                        name = "Parle-G Family Pack 200g",
                        brand = "Parle",
                        category = "Biscuits & Bakery",
                        subcategory = "Glucose Biscuits",
                        sku = "PG-200G",
                        barcode = "8901719110023",
                        description = "Parle-G 200g family pack for retail & kirana",
                        packingSize = "200g",
                        unit = "Packet",
                        mrp = 20.0,
                        retailPrice = 19.5,
                        semiWholesalePrice = 18.5,
                        wholesalePrice = 17.5,
                        distributorPrice = 16.8,
                        specialPrice = 16.5,
                        gstPercent = 18.0,
                        hsnCode = "19053100",
                        stockQty = 420,
                        lowStockThreshold = 60,
                        minOrderQty = 5,
                        hasVerifiedPrice = true,
                        batchNumber = "B26-PG22",
                        expiryDate = "2027-09-01"
                    ),
                    15.2,
                    "prd_parleg_200"
                ),
                Triple(
                    Product(
                        name = "Parle-G Mini 50g",
                        brand = "Parle",
                        category = "Biscuits & Bakery",
                        subcategory = "Glucose Biscuits",
                        sku = "PG-50G",
                        barcode = "8901719110009",
                        description = "Parle-G 50g mini value pack",
                        packingSize = "50g",
                        unit = "Packet",
                        mrp = 5.0,
                        retailPrice = 5.0,
                        semiWholesalePrice = 4.75,
                        wholesalePrice = 4.5,
                        distributorPrice = 4.25,
                        specialPrice = 4.15,
                        gstPercent = 18.0,
                        hsnCode = "19053100",
                        stockQty = 1200,
                        lowStockThreshold = 150,
                        minOrderQty = 20,
                        hasVerifiedPrice = true,
                        batchNumber = "B26-PG05",
                        expiryDate = "2027-07-30"
                    ),
                    3.8,
                    "prd_parleg_50"
                ),
                Triple(
                    Product(
                        name = "Britannia Marie Gold 250g",
                        brand = "Britannia",
                        category = "Biscuits & Bakery",
                        subcategory = "Marie Biscuits",
                        sku = "BMG-250",
                        barcode = "8901063014015",
                        description = "Britannia Marie Gold crispy tea-time biscuits",
                        packingSize = "250g",
                        unit = "Packet",
                        mrp = 35.0,
                        retailPrice = 34.0,
                        semiWholesalePrice = 32.0,
                        wholesalePrice = 30.5,
                        distributorPrice = 29.0,
                        specialPrice = 28.5,
                        gstPercent = 18.0,
                        hsnCode = "19053100",
                        stockQty = 310,
                        lowStockThreshold = 50,
                        minOrderQty = 5,
                        hasVerifiedPrice = true,
                        batchNumber = "B26-MG08",
                        expiryDate = "2027-06-20"
                    ),
                    26.0,
                    "prd_marigold"
                ),
                Triple(
                    Product(
                        name = "Madhur Pure Sugar",
                        brand = "Madhur",
                        category = "Staples & Grains",
                        subcategory = "Sugar",
                        sku = "MDR-SUG-1K",
                        barcode = "8906001245012",
                        description = "Sulphur-free hygienic refined sugar",
                        packingSize = "1 Kg",
                        unit = "Kg",
                        mrp = 54.0,
                        retailPrice = 50.0,
                        semiWholesalePrice = 47.0,
                        wholesalePrice = 44.5,
                        distributorPrice = 43.0,
                        specialPrice = 42.0,
                        gstPercent = 5.0,
                        hsnCode = "17019990",
                        stockQty = 640,
                        lowStockThreshold = 100,
                        minOrderQty = 10,
                        bulkDiscountQty = 50,
                        bulkDiscountPercent = 3.0,
                        hasVerifiedPrice = true,
                        batchNumber = "B26-SG02",
                        expiryDate = "2028-01-10"
                    ),
                    39.5,
                    "prd_sugar_1kg"
                ),
                Triple(
                    Product(
                        name = "Gold Flake Kings Box",
                        brand = "ITC",
                        category = "FMCG Impulse",
                        subcategory = "Packaged Boxes",
                        sku = "ITC-GFK-BX",
                        barcode = "8901725120018",
                        description = "Gold Flake Kings wholesale master box",
                        packingSize = "10 Packs Box",
                        unit = "Box",
                        mrp = 1700.0,
                        retailPrice = 1650.0,
                        semiWholesalePrice = 1610.0,
                        wholesalePrice = 1575.0,
                        distributorPrice = 1540.0,
                        specialPrice = 1525.0,
                        gstPercent = 28.0,
                        hsnCode = "24022090",
                        stockQty = 95,
                        lowStockThreshold = 15,
                        minOrderQty = 1,
                        hasVerifiedPrice = true,
                        batchNumber = "B26-GF19",
                        expiryDate = "2027-12-31"
                    ),
                    1460.0,
                    "prd_goldflake_box"
                ),
                Triple(
                    Product(
                        name = "Fortune Sunlite Refined Oil 1L",
                        brand = "Fortune",
                        category = "Edible Oils",
                        subcategory = "Sunflower Oil",
                        sku = "FRT-SUN-1L",
                        barcode = "8906007280017",
                        description = "Fortune Sunlite refined sunflower oil 1 Litre pouch",
                        packingSize = "1 Litre",
                        unit = "Litre",
                        mrp = 155.0,
                        retailPrice = 148.0,
                        semiWholesalePrice = 142.0,
                        wholesalePrice = 136.0,
                        distributorPrice = 132.0,
                        specialPrice = 130.0,
                        gstPercent = 5.0,
                        hsnCode = "15121910",
                        stockQty = 280,
                        lowStockThreshold = 40,
                        minOrderQty = 6,
                        hasVerifiedPrice = true,
                        batchNumber = "B26-FO14",
                        expiryDate = "2027-05-18"
                    ),
                    124.0,
                    "prd_fortune_1l"
                ),
                Triple(
                    Product(
                        name = "Tata Salt Iodized 1Kg",
                        brand = "Tata",
                        category = "Staples & Grains",
                        subcategory = "Salt",
                        sku = "TAT-SLT-1K",
                        barcode = "8904043901015",
                        description = "Tata vacuum evaporated iodized salt",
                        packingSize = "1 Kg",
                        unit = "Packet",
                        mrp = 28.0,
                        retailPrice = 27.0,
                        semiWholesalePrice = 25.5,
                        wholesalePrice = 24.0,
                        distributorPrice = 23.0,
                        specialPrice = 22.5,
                        gstPercent = 0.0,
                        hsnCode = "25010010",
                        stockQty = 900,
                        lowStockThreshold = 120,
                        minOrderQty = 10,
                        hasVerifiedPrice = true,
                        batchNumber = "B26-TS04",
                        expiryDate = "2028-11-30"
                    ),
                    20.5,
                    "prd_tatasalt_1k"
                ),
                Triple(
                    Product(
                        name = "Aashirvaad Shudh Chakki Atta 5Kg",
                        brand = "ITC Aashirvaad",
                        category = "Staples & Grains",
                        subcategory = "Wheat Flour",
                        sku = "ASH-ATT-5K",
                        barcode = "8901725132011",
                        description = "100% whole wheat chakki atta 5kg bag",
                        packingSize = "5 Kg",
                        unit = "Packet",
                        mrp = 275.0,
                        retailPrice = 260.0,
                        semiWholesalePrice = 248.0,
                        wholesalePrice = 238.0,
                        distributorPrice = 230.0,
                        specialPrice = 226.0,
                        gstPercent = 5.0,
                        hsnCode = "11010000",
                        stockQty = 18,
                        lowStockThreshold = 25,
                        minOrderQty = 2,
                        hasVerifiedPrice = true,
                        batchNumber = "B26-AA31",
                        expiryDate = "2027-04-01"
                    ),
                    214.0,
                    "prd_aashirvaad_5k"
                ),
                Triple(
                    Product(
                        name = "Red Label Natural Care Tea 500g",
                        brand = "Brooke Bond",
                        category = "Beverages",
                        subcategory = "Tea",
                        sku = "RLB-TEA-500",
                        barcode = "8901030702014",
                        description = "Brooke Bond Red Label 500g carton",
                        packingSize = "500g",
                        unit = "Carton",
                        mrp = 310.0,
                        retailPrice = 0.0,
                        semiWholesalePrice = 0.0,
                        wholesalePrice = 0.0,
                        distributorPrice = 0.0,
                        specialPrice = 0.0,
                        gstPercent = 5.0,
                        hsnCode = "09023020",
                        stockQty = 75,
                        lowStockThreshold = 20,
                        minOrderQty = 2,
                        hasVerifiedPrice = false, // Demonstrates Missing Price Detection & Admin Approval!
                        batchNumber = "B26-RL09",
                        expiryDate = "2027-10-12"
                    ),
                    245.0,
                    "prd_redlabel_500"
                )
            )

            val batch = db.batch()
            demoProducts.forEach { (p, cost, id) ->
                batch.set(
                    db.collection("products").document(id),
                    mapOf(
                        "name" to p.name,
                        "brand" to p.brand,
                        "category" to p.category,
                        "subcategory" to p.subcategory,
                        "sku" to p.sku,
                        "barcode" to p.barcode,
                        "description" to p.description,
                        "packingSize" to p.packingSize,
                        "unit" to p.unit,
                        "mrp" to p.mrp,
                        "retailPrice" to p.retailPrice,
                        "semiWholesalePrice" to p.semiWholesalePrice,
                        "wholesalePrice" to p.wholesalePrice,
                        "distributorPrice" to p.distributorPrice,
                        "specialPrice" to p.specialPrice,
                        "gstPercent" to p.gstPercent,
                        "hsnCode" to p.hsnCode,
                        "stockQty" to p.stockQty,
                        "lowStockThreshold" to p.lowStockThreshold,
                        "minOrderQty" to p.minOrderQty,
                        "bulkDiscountQty" to p.bulkDiscountQty,
                        "bulkDiscountPercent" to p.bulkDiscountPercent,
                        "hasVerifiedPrice" to p.hasVerifiedPrice,
                        "active" to true,
                        "warehouse" to p.warehouse,
                        "batchNumber" to p.batchNumber,
                        "expiryDate" to p.expiryDate,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    db.collection("product_costs").document(id),
                    mapOf(
                        "productId" to id,
                        "purchasePrice" to cost,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            // Default business settings
            val bs = BusinessSettings()
            batch.set(
                db.collection("business_settings").document("default"),
                mapOf(
                    "businessName" to bs.businessName,
                    "tagline" to bs.tagline,
                    "gstin" to bs.gstin,
                    "address" to bs.address,
                    "stateCode" to bs.stateCode,
                    "phone" to bs.phone,
                    "email" to bs.email,
                    "upiId" to bs.upiId,
                    "defaultTerms" to bs.defaultTerms,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(demoProducts.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "products")
            Result.failure(e)
        }
    }

    private inline fun <reified T> com.google.firebase.firestore.Query.mapToList(path: String): Flow<List<T>> =
        this.snapshots()
            .let { flow ->
                kotlinx.coroutines.flow.flow {
                    flow.collect { snap ->
                        emit(snap.toObjects(T::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
                    }
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser != null) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                }
                throw error
            }
}
