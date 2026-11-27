package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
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
import com.example.data.model.Product
import com.example.data.model.ProductRequest
import com.example.data.model.Quotation
import com.example.data.model.QuotationItem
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
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class SmartTradeRepository(
    val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun isBootstrappedAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.email.equals(ADMIN_EMAIL, ignoreCase = true) && user.isEmailVerified
    }

    suspend fun checkIsAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        if (isBootstrappedAdmin()) return true
        return try {
            db.collection("admins").document(user.uid).get().await().exists()
        } catch (_: Exception) {
            false
        }
    }

    fun observeCustomerProfile(uid: String): Flow<CustomerProfile?> =
        db.collection("customers").document(uid)
            .snapshots()
            .map { it.toObject(CustomerProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catchLogged(OperationType.GET, "customers/$uid", uid)

    fun observeActiveProducts(): Flow<List<Product>> =
        db.collection("products")
            .whereEqualTo("active", true)
            .snapshots()
            .map { snap ->
                snap.toObjects(Product::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.name.lowercase() }
            }
            .catchLogged(OperationType.LIST, "products", auth.currentUser?.uid)

    fun observeMyOrders(uid: String): Flow<List<Order>> =
        db.collection("orders")
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(Order::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catchLogged(OperationType.LIST, "orders", uid)

    fun observeOrderItems(orderId: String, uid: String, asAdmin: Boolean): Flow<List<OrderItem>> {
        val query = if (asAdmin) {
            db.collection("orders").document(orderId).collection("items")
        } else {
            db.collection("orders").document(orderId).collection("items").whereEqualTo("userId", uid)
        }
        return query.snapshots()
            .map { snap ->
                snap.toObjects(OrderItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.originalProductName.lowercase() }
            }
            .catchLogged(OperationType.LIST, "orders/$orderId/items", uid)
    }

    fun observeMyQuotations(uid: String): Flow<List<Quotation>> =
        db.collection("quotations")
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(Quotation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catchLogged(OperationType.LIST, "quotations", uid)

    suspend fun getQuotationItems(quotationId: String, uid: String, asAdmin: Boolean): Result<List<QuotationItem>> =
        try {
            val query = if (asAdmin) {
                db.collection("quotations").document(quotationId).collection("items")
            } else {
                db.collection("quotations").document(quotationId).collection("items").whereEqualTo("userId", uid)
            }
            val list = query.get().await()
                .toObjects(QuotationItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "quotations/$quotationId/items")
            Result.failure(e)
        }

    fun observeMyInvoices(uid: String): Flow<List<Invoice>> =
        db.collection("invoices")
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(Invoice::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catchLogged(OperationType.LIST, "invoices", uid)

    suspend fun getInvoiceItems(invoiceId: String, uid: String, asAdmin: Boolean): Result<List<InvoiceItem>> =
        try {
            val query = if (asAdmin) {
                db.collection("invoices").document(invoiceId).collection("items")
            } else {
                db.collection("invoices").document(invoiceId).collection("items").whereEqualTo("userId", uid)
            }
            val list = query.get().await()
                .toObjects(InvoiceItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "invoices/$invoiceId/items")
            Result.failure(e)
        }

    fun observeMyPayments(uid: String): Flow<List<PaymentRecord>> =
        db.collection("payments")
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(PaymentRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catchLogged(OperationType.LIST, "payments", uid)

    fun observeMyProductRequests(uid: String): Flow<List<ProductRequest>> =
        db.collection("product_requests")
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(ProductRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catchLogged(OperationType.LIST, "product_requests", uid)

    fun observeNotifications(uid: String): Flow<List<AppNotification>> =
        db.collection("users").document(uid).collection("notifications")
            .snapshots()
            .map { snap ->
                snap.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catchLogged(OperationType.LIST, "users/$uid/notifications", uid)

    fun observeFavorites(uid: String): Flow<List<FavoriteProduct>> =
        db.collection("users").document(uid).collection("favorites")
            .snapshots()
            .map { snap ->
                snap.toObjects(FavoriteProduct::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catchLogged(OperationType.LIST, "users/$uid/favorites", uid)

    fun observeBusinessSettings(): Flow<BusinessSettings> =
        db.collection("business_settings").document("default")
            .snapshots()
            .map { snap ->
                snap.toObject(BusinessSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: BusinessSettings()
            }
            .catchLogged(OperationType.GET, "business_settings/default", auth.currentUser?.uid)

    suspend fun saveCustomerProfile(
        businessName: String,
        ownerName: String,
        mobile: String,
        email: String,
        gstin: String,
        address: String,
        stateCode: String,
        existingProfile: CustomerProfile?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "customers/$uid"
        return try {
            val docRef = db.collection("customers").document(uid)
            if (existingProfile == null) {
                val payload = mapOf(
                    "userId" to uid,
                    "businessName" to businessName.trim().take(120),
                    "ownerName" to ownerName.trim().take(100),
                    "mobile" to mobile.trim().take(24),
                    "email" to email.trim().take(150),
                    "gstin" to gstin.trim().uppercase().take(20),
                    "address" to address.trim().take(300),
                    "stateCode" to stateCode.trim().take(10).ifBlank { "27" },
                    "customerCategory" to CustomerCategory.RETAIL.name,
                    "creditLimit" to 0.0,
                    "outstandingBalance" to 0.0,
                    "paymentTermsDays" to 0L,
                    "customDiscountPercent" to 0.0,
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                docRef.update(
                    mapOf(
                        "businessName" to businessName.trim().take(120),
                        "ownerName" to ownerName.trim().take(100),
                        "mobile" to mobile.trim().take(24),
                        "email" to email.trim().take(150),
                        "gstin" to gstin.trim().uppercase().take(20),
                        "address" to address.trim().take(300),
                        "stateCode" to stateCode.trim().take(10).ifBlank { "27" },
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleFavorite(product: Product, isCurrentlyFav: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/favorites/${product.id}"
        return try {
            val ref = db.collection("users").document(uid).collection("favorites").document(product.id)
            if (isCurrentlyFav) {
                ref.delete().await()
            } else {
                ref.set(
                    mapOf(
                        "productId" to product.id,
                        "productName" to product.name.take(160),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun submitMissingProductRequest(
        customerName: String,
        requestedName: String,
        brand: String,
        quantity: Long,
        unit: String,
        notes: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val reqId = "req_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "product_requests/$reqId"
        return try {
            val payload = mapOf(
                "userId" to uid,
                "customerName" to customerName.ifBlank { "Customer" }.take(120),
                "requestedName" to requestedName.trim().take(160),
                "brand" to brand.trim().take(80),
                "quantity" to quantity.coerceAtLeast(1L),
                "unit" to unit.take(30),
                "notes" to notes.trim().take(300),
                "status" to "PENDING",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("product_requests").document(reqId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitOrderForVerification(
        profile: CustomerProfile,
        lines: List<DraftOrderLine>,
        deliveryAddress: String,
        deliveryDate: String,
        notes: String,
        saveAsDraft: Boolean
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (lines.isEmpty()) return Result.failure(IllegalArgumentException("Add at least one product."))

        val orderId = "ord_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val orderNumber = "ST-${(1000..9999).random()}"
        val hasMissingPrices = lines.any { !it.hasVerifiedPrice || it.effectiveUnitPrice <= 0.0 || it.notFoundInCatalog }
        val estSubtotal = lines.sumOf { it.lineSubtotal }
        val estGst = lines.sumOf { it.lineGst }
        val estTotal = lines.sumOf { it.lineTotal }
        val status = when {
            saveAsDraft -> "DRAFT"
            hasMissingPrices -> "PRICE_PENDING"
            else -> "PENDING_VERIFICATION"
        }
        val priceVerificationStatus = if (hasMissingPrices) "PRICE_PENDING" else "AVAILABLE"

        return try {
            val batch = db.batch()
            val orderRef = db.collection("orders").document(orderId)
            val orderPayload = mapOf(
                "orderNumber" to orderNumber,
                "userId" to uid,
                "customerName" to profile.businessName.ifBlank { profile.ownerName }.ifBlank { "Customer" }.take(120),
                "customerCategory" to profile.customerCategory,
                "status" to status,
                "priceVerificationStatus" to priceVerificationStatus,
                "itemCount" to lines.size.toLong(),
                "estimatedSubtotal" to estSubtotal,
                "estimatedGst" to estGst,
                "estimatedTotal" to estTotal,
                "verifiedTotal" to 0.0,
                "hasMissingPrices" to hasMissingPrices,
                "hasCrossVerificationChanges" to false,
                "deliveryAddress" to deliveryAddress.trim().take(300),
                "deliveryDate" to deliveryDate.trim().take(40),
                "notes" to notes.trim().take(500),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.set(orderRef, orderPayload)

            lines.forEachIndexed { index, line ->
                val itemId = "itm_${index}_${UUID.randomUUID().toString().replace("-", "").take(8)}"
                val itemRef = orderRef.collection("items").document(itemId)
                val priceStatus = when {
                    line.notFoundInCatalog -> "UNAVAILABLE"
                    !line.hasVerifiedPrice || line.effectiveUnitPrice <= 0.0 -> "PRICE_PENDING"
                    else -> "AVAILABLE"
                }
                val itemMap = mutableMapOf<String, Any>(
                    "orderId" to orderId,
                    "userId" to uid,
                    "originalProductName" to line.productName.take(160),
                    "brand" to line.brand.take(80),
                    "sku" to line.sku.take(60),
                    "originalQty" to line.quantity.toLong().coerceAtLeast(1L),
                    "originalUnit" to line.unit.take(30),
                    "originalNotes" to line.notes.take(300),
                    "verifiedProductName" to line.productName.take(160),
                    "verifiedQty" to line.quantity.toLong().coerceAtLeast(1L),
                    "verifiedUnit" to line.unit.take(30),
                    "verifiedRate" to line.effectiveUnitPrice,
                    "discountPercent" to line.discountPercent,
                    "gstPercent" to line.gstPercent,
                    "hsnCode" to line.hsnCode.take(20),
                    "lineSubtotal" to line.lineSubtotal,
                    "lineGst" to line.lineGst,
                    "lineTotal" to line.lineTotal,
                    "stockAvailable" to line.stockQty.coerceAtLeast(0L),
                    "priceStatus" to priceStatus,
                    "approvedByAdmin" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!line.productId.isNullOrBlank()) {
                    itemMap["originalProductId"] = line.productId
                    itemMap["verifiedProductId"] = line.productId
                }
                batch.set(itemRef, itemMap)
            }
            batch.commit().await()
            Result.success(orderNumber)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "orders/$orderId")
            Result.failure(e)
        }
    }

    suspend fun respondToQuotation(
        quotation: Quotation,
        newStatus: String,
        changeNote: String = ""
    ): Result<Unit> {
        requireUserId()
        return try {
            val updates = mutableMapOf<String, Any>(
                "status" to newStatus,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (changeNote.isNotBlank()) {
                updates["changeRequestNote"] = changeNote.trim().take(500)
            }
            db.collection("quotations").document(quotation.id).update(updates).await()
            if (newStatus == "ACCEPTED" || newStatus == "CONVERTED") {
                db.collection("orders").document(quotation.orderId).update(
                    mapOf(
                        "status" to "CONFIRMED",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "quotations/${quotation.id}")
            Result.failure(e)
        }
    }

    suspend fun recordCustomerPayment(
        invoice: Invoice,
        amount: Double,
        method: String,
        referenceNumber: String,
        notes: String
    ): Result<Unit> {
        val uid = requireUserId()
        val payId = "pay_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        return try {
            db.collection("payments").document(payId).set(
                mapOf(
                    "userId" to uid,
                    "invoiceId" to invoice.id,
                    "invoiceNumber" to invoice.invoiceNumber,
                    "customerName" to invoice.customerName,
                    "amount" to amount.coerceAtLeast(1.0),
                    "method" to method,
                    "referenceNumber" to referenceNumber.trim().take(100),
                    "status" to "RECORDED",
                    "notes" to notes.trim().take(300),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "payments/$payId")
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(uid: String, notificationId: String): Result<Unit> =
        try {
            db.collection("users").document(uid).collection("notifications")
                .document(notificationId)
                .update("read", true)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid/notifications/$notificationId")
            Result.failure(e)
        }

    suspend fun getOrderItemsOnce(orderId: String): Result<List<OrderItem>> =
        try {
            val uid = requireUserId()
            val asAdmin = isBootstrappedAdmin() || checkIsAdmin()
            val query = if (asAdmin) {
                db.collection("orders").document(orderId).collection("items")
            } else {
                db.collection("orders").document(orderId).collection("items").whereEqualTo("userId", uid)
            }
            val list = query.get().await()
                .toObjects(OrderItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "orders/$orderId/items")
            Result.failure(e)
        }

    protected fun <T> Flow<T>.catchLogged(
        op: OperationType,
        path: String,
        uid: String?
    ): Flow<T> = this.catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && (uid == null || auth.currentUser?.uid == uid)) {
            handleFirestoreError(exceptionToLog, op, path)
        }
        throw error
    }

    companion object {
        const val ADMIN_EMAIL = "vijayswholesalepune@gmail.com"
    }
}
