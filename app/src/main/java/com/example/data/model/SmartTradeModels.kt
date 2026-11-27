package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class CustomerCategory(val label: String, val badgeShort: String) {
    RETAIL("Retail Customer", "Retail"),
    SEMI_WHOLESALE("Semi-Wholesale Customer", "Semi-Wholesale"),
    WHOLESALE("Wholesale Customer", "Wholesale"),
    DISTRIBUTOR("Distributor", "Distributor"),
    SPECIAL("Special Customer", "Special");

    companion object {
        fun fromRaw(raw: String?): CustomerCategory =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: RETAIL
    }
}

enum class SupportedUnit(val label: String, val aliases: List<String>) {
    PIECE("Piece", listOf("pc", "pcs", "piece", "pieces", "nag")),
    PACKET("Packet", listOf("pkt", "packet", "packets", "pack", "pouch")),
    BOX("Box", listOf("box", "boxes", "peti", "case")),
    CARTON("Carton", listOf("ctn", "carton", "cartons")),
    KG("Kg", listOf("kg", "kgs", "kilo", "kilogram", "kilograms")),
    GRAM("Gram", listOf("g", "gm", "gms", "gram", "grams")),
    LITRE("Litre", listOf("l", "ltr", "litre", "litres", "liter", "liters")),
    MILLILITRE("Millilitre", listOf("ml", "millilitre", "millilitres")),
    DOZEN("Dozen", listOf("dz", "dozen", "dozens", "darjan")),
    BUNDLE("Bundle", listOf("bdl", "bundle", "bundles"));

    companion object {
        fun normalize(raw: String?): String {
            val cleaned = raw?.trim()?.lowercase().orEmpty()
            return entries.firstOrNull { unit ->
                unit.label.lowercase() == cleaned || unit.aliases.contains(cleaned)
            }?.label ?: if (raw.isNullOrBlank()) PACKET.label else raw.trim().replaceFirstChar { it.uppercase() }
        }
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class CustomerProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val businessName: String = "",
    val ownerName: String = "",
    val mobile: String = "",
    val email: String = "",
    val gstin: String = "",
    val address: String = "",
    val stateCode: String = "27",
    val customerCategory: String = CustomerCategory.RETAIL.name,
    val creditLimit: Double = 0.0,
    val outstandingBalance: Double = 0.0,
    val paymentTermsDays: Long = 0L,
    val customDiscountPercent: Double = 0.0,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun categoryEnum(): CustomerCategory = CustomerCategory.fromRaw(customerCategory)
}

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val name: String = "",
    val brand: String = "",
    val category: String = "",
    val subcategory: String = "",
    val sku: String = "",
    val barcode: String = "",
    val description: String = "",
    val packingSize: String = "",
    val unit: String = SupportedUnit.PACKET.label,
    val mrp: Double = 0.0,
    val retailPrice: Double = 0.0,
    val semiWholesalePrice: Double = 0.0,
    val wholesalePrice: Double = 0.0,
    val distributorPrice: Double = 0.0,
    val specialPrice: Double = 0.0,
    val gstPercent: Double = 0.0,
    val hsnCode: String = "",
    val stockQty: Long = 0L,
    val lowStockThreshold: Long = 20L,
    val minOrderQty: Long = 1L,
    val bulkDiscountQty: Long = 0L,
    val bulkDiscountPercent: Double = 0.0,
    val hasVerifiedPrice: Boolean = true,
    val active: Boolean = true,
    val warehouse: String = "Pune Main Warehouse",
    val batchNumber: String = "",
    val expiryDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun priceForCategory(category: CustomerCategory): Double {
        if (!hasVerifiedPrice) return 0.0
        val raw = when (category) {
            CustomerCategory.RETAIL -> retailPrice
            CustomerCategory.SEMI_WHOLESALE -> semiWholesalePrice
            CustomerCategory.WHOLESALE -> wholesalePrice
            CustomerCategory.DISTRIBUTOR -> distributorPrice
            CustomerCategory.SPECIAL -> specialPrice
        }
        return if (raw > 0.0) raw else 0.0
    }

    fun hasPriceFor(category: CustomerCategory): Boolean =
        hasVerifiedPrice && priceForCategory(category) > 0.0
}

@Keep
@IgnoreExtraProperties
data class ProductCost(
    @DocumentId val id: String = "",
    val productId: String = "",
    val purchasePrice: Double = 0.0,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PriceHistory(
    @DocumentId val id: String = "",
    val productId: String = "",
    val productName: String = "",
    val retailPrice: Double = 0.0,
    val semiWholesalePrice: Double = 0.0,
    val wholesalePrice: Double = 0.0,
    val distributorPrice: Double = 0.0,
    val specialPrice: Double = 0.0,
    val updatedByUid: String = "",
    val effectiveDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ProductRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val customerName: String = "",
    val requestedName: String = "",
    val brand: String = "",
    val quantity: Long = 1L,
    val unit: String = SupportedUnit.PACKET.label,
    val notes: String = "",
    val status: String = "PENDING",
    val linkedProductId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Order(
    @DocumentId val id: String = "",
    val orderNumber: String = "",
    val userId: String = "",
    val customerName: String = "",
    val customerCategory: String = CustomerCategory.RETAIL.name,
    val status: String = "PENDING_VERIFICATION",
    val priceVerificationStatus: String = "AVAILABLE",
    val itemCount: Long = 0L,
    val estimatedSubtotal: Double = 0.0,
    val estimatedGst: Double = 0.0,
    val estimatedTotal: Double = 0.0,
    val verifiedTotal: Double = 0.0,
    val hasMissingPrices: Boolean = false,
    val hasCrossVerificationChanges: Boolean = false,
    val deliveryAddress: String = "",
    val deliveryDate: String = "",
    val notes: String = "",
    val adminNotes: String = "",
    val quotationId: String = "",
    val invoiceId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OrderItem(
    @DocumentId val id: String = "",
    val orderId: String = "",
    val userId: String = "",
    val originalProductId: String = "",
    val originalProductName: String = "",
    val brand: String = "",
    val sku: String = "",
    val originalQty: Long = 1L,
    val originalUnit: String = SupportedUnit.PACKET.label,
    val originalNotes: String = "",
    val verifiedProductId: String = "",
    val verifiedProductName: String = "",
    val verifiedQty: Long = 1L,
    val verifiedUnit: String = SupportedUnit.PACKET.label,
    val verifiedRate: Double = 0.0,
    val discountPercent: Double = 0.0,
    val gstPercent: Double = 0.0,
    val hsnCode: String = "",
    val lineSubtotal: Double = 0.0,
    val lineGst: Double = 0.0,
    val lineTotal: Double = 0.0,
    val stockAvailable: Long = 0L,
    val priceStatus: String = "AVAILABLE", // AVAILABLE, PRICE_PENDING, VERIFIED, UNAVAILABLE
    val changeWarning: String = "",
    val approvedByAdmin: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Quotation(
    @DocumentId val id: String = "",
    val quotationNumber: String = "",
    val orderId: String = "",
    val userId: String = "",
    val customerName: String = "",
    val customerGstin: String = "",
    val customerAddress: String = "",
    val customerCategory: String = CustomerCategory.RETAIL.name,
    val businessName: String = "",
    val businessGstin: String = "",
    val businessAddress: String = "",
    val subtotal: Double = 0.0,
    val discountTotal: Double = 0.0,
    val gstTotal: Double = 0.0,
    val grandTotal: Double = 0.0,
    val status: String = "SENT_TO_CUSTOMER",
    val changeRequestNote: String = "",
    val terms: String = "",
    val validUntilMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class QuotationItem(
    @DocumentId val id: String = "",
    val quotationId: String = "",
    val userId: String = "",
    val productId: String = "",
    val productName: String = "",
    val hsnCode: String = "",
    val quantity: Long = 1L,
    val unit: String = SupportedUnit.PACKET.label,
    val rate: Double = 0.0,
    val discountPercent: Double = 0.0,
    val gstPercent: Double = 0.0,
    val lineTotal: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Invoice(
    @DocumentId val id: String = "",
    val invoiceNumber: String = "",
    val invoiceType: String = "GST_INVOICE",
    val orderId: String = "",
    val quotationId: String = "",
    val userId: String = "",
    val customerName: String = "",
    val customerGstin: String = "",
    val customerAddress: String = "",
    val customerStateCode: String = "27",
    val businessName: String = "",
    val businessGstin: String = "",
    val businessAddress: String = "",
    val businessStateCode: String = "27",
    val interState: Boolean = false,
    val taxableAmount: Double = 0.0,
    val cgstAmount: Double = 0.0,
    val sgstAmount: Double = 0.0,
    val igstAmount: Double = 0.0,
    val discountTotal: Double = 0.0,
    val grandTotal: Double = 0.0,
    val paidAmount: Double = 0.0,
    val paymentStatus: String = "UNPAID",
    val dueDateMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class InvoiceItem(
    @DocumentId val id: String = "",
    val invoiceId: String = "",
    val userId: String = "",
    val productId: String = "",
    val productName: String = "",
    val hsnCode: String = "",
    val quantity: Long = 1L,
    val unit: String = SupportedUnit.PACKET.label,
    val rate: Double = 0.0,
    val discountPercent: Double = 0.0,
    val gstPercent: Double = 0.0,
    val taxableAmount: Double = 0.0,
    val gstAmount: Double = 0.0,
    val lineTotal: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaymentRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val invoiceId: String = "",
    val invoiceNumber: String = "",
    val customerName: String = "",
    val amount: Double = 0.0,
    val method: String = "UPI",
    val referenceNumber: String = "",
    val status: String = "RECORDED",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StockMovement(
    @DocumentId val id: String = "",
    val productId: String = "",
    val productName: String = "",
    val movementType: String = "STOCK_IN",
    val quantityDelta: Long = 0L,
    val previousStock: Long = 0L,
    val newStock: Long = 0L,
    val batchNumber: String = "",
    val warehouse: String = "",
    val referenceId: String = "",
    val notes: String = "",
    val performedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val title: String = "",
    val message: String = "",
    val type: String = "INFO",
    val referenceId: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FavoriteProduct(
    @DocumentId val id: String = "",
    val productId: String = "",
    val productName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StaffMember(
    @DocumentId val id: String = "",
    val email: String = "",
    val name: String = "",
    val roleName: String = "Verifier",
    val permissions: List<String> = emptyList(),
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BusinessSettings(
    @DocumentId val id: String = "",
    val businessName: String = "Vijay Wholesale Pune",
    val tagline: String = "B2B FMCG & Kirana Distribution Hub",
    val gstin: String = "27AABCV4829L1Z8",
    val address: String = "Market Yard, Gultekdi, Pune, Maharashtra 411037",
    val stateCode: String = "27",
    val phone: String = "+91 98220 45120",
    val email: String = "vijayswholesalepune@gmail.com",
    val upiId: String = "vijaywholesale@okicici",
    val defaultTerms: String = "1. Goods once sold will not be taken back.\n2. Quotation valid for 7 days.\n3. Interest @18% p.a. on overdue invoices.",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val actorEmail: String = "",
    val action: String = "",
    val targetPath: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

// Client-side Draft Line Item for Smart Order Creation & Voice Ordering
data class DraftOrderLine(
    val localId: String,
    val productId: String?,
    val productName: String,
    val brand: String,
    val sku: String,
    val quantity: Int,
    val unit: String,
    val unitPrice: Double,
    val discountPercent: Double,
    val gstPercent: Double,
    val hsnCode: String,
    val stockQty: Long,
    val minOrderQty: Long,
    val hasVerifiedPrice: Boolean,
    val notes: String = "",
    val suggestedMatches: List<Product> = emptyList(),
    val notFoundInCatalog: Boolean = false
) {
    val effectiveUnitPrice: Double
        get() = if (hasVerifiedPrice && unitPrice > 0.0) unitPrice else 0.0
    val lineSubtotal: Double
        get() = quantity * effectiveUnitPrice * (1.0 - discountPercent / 100.0)
    val lineGst: Double
        get() = lineSubtotal * (gstPercent / 100.0)
    val lineTotal: Double
        get() = lineSubtotal + lineGst
    val isStockInsufficient: Boolean
        get() = productId != null && stockQty < quantity
    val isBelowMoq: Boolean
        get() = productId != null && quantity < minOrderQty
}

data class VoiceParsedAction(
    val actionType: String, // ADD_ITEMS, UPDATE_QUANTITY, REMOVE_ITEM, DOUBLE_ALL, REPEAT_LAST_ORDER, CLEAR_ORDER
    val summary: String,
    val items: List<VoiceParsedItem>
)

data class VoiceParsedItem(
    val rawName: String,
    val matchedProductId: String?,
    val quantity: Int,
    val unit: String
)
