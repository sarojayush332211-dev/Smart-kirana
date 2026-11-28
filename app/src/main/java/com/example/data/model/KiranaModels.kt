package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class CustomerType(val label: String) {
    NORMAL("Normal Customer"),
    SOCIETY("Society Customer");

    companion object {
        fun fromRaw(raw: String?): CustomerType =
            entries.firstOrNull { it.name == raw } ?: NORMAL
    }
}

enum class PaymentMethod(val label: String) {
    CASH("Cash"),
    UPI("UPI"),
    OTHER("Other");

    companion object {
        fun fromRaw(raw: String?): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: CASH
    }
}

enum class PaymentStatus(val label: String) {
    PAID("Paid"),
    PARTIAL("Partially Paid"),
    PENDING("Pending");

    companion object {
        fun fromRaw(raw: String?): PaymentStatus =
            entries.firstOrNull { it.name == raw } ?: PAID
    }
}

enum class PaymentType(val label: String) {
    BILL_PAYMENT("Bill Payment"),
    UDHAAR_SETTLEMENT("Udhaar Payment"),
    NEW_UDHAAR("New Udhaar");

    companion object {
        fun fromRaw(raw: String?): PaymentType =
            entries.firstOrNull { it.name == raw } ?: UDHAAR_SETTLEMENT
    }
}

enum class InventoryChangeType(val label: String) {
    SALE("Sale"),
    PURCHASE("Stock Purchase"),
    ADJUSTMENT_ADD("Manual Add"),
    ADJUSTMENT_SUB("Manual Deduct"),
    OPENING("Opening Stock");

    companion object {
        fun fromRaw(raw: String?): InventoryChangeType =
            entries.firstOrNull { it.name == raw } ?: OPENING
    }
}

enum class InvoiceFormat(val label: String) {
    STANDARD("Standard A4 Invoice"),
    THERMAL_COMPACT("Compact Receipt");

    companion object {
        fun fromRaw(raw: String?): InvoiceFormat =
            entries.firstOrNull { it.name == raw } ?: STANDARD
    }
}

enum class DateFilterPreset(val label: String) {
    ALL("All Time"),
    TODAY("Today"),
    LAST_7_DAYS("Last 7 Days"),
    THIS_MONTH("This Month"),
    PREVIOUS_MONTH("Previous Month"),
    CUSTOM("Custom Range")
}

@Keep
@IgnoreExtraProperties
data class ShopSettings(
    @DocumentId val id: String = "shop",
    val userId: String = "",
    val shopName: String = "My Kirana Store",
    val shopAddress: String = "",
    val shopPhone: String = "",
    val shopLogoUri: String = "",
    val gstEnabled: Boolean = false,
    val defaultGstPercent: Double = 5.0,
    val invoicePrefix: String = "SKM",
    val invoiceFormat: String = InvoiceFormat.STANDARD.name,
    val currencySymbol: String = "₹",
    val defaultLanguage: String = "English",
    val supportPhonePrimary: String = "",
    val supportPhoneSecondary: String = "",
    val supportEmail: String = "",
    val allowNegativeStock: Boolean = false,
    val nextBillSeq: Long = 1L,
    val nextReceiptSeq: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Category(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val colorHex: String = "#16794B",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val barcode: String = "",
    val categoryId: String = "",
    val categoryName: String = "General",
    val purchasePrice: Double = 0.0,
    val sellingPrice: Double = 0.0,
    val stockQty: Double = 0.0,
    val lowStockThreshold: Double = 5.0,
    val unit: String = "pcs",
    val imageUri: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Society(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val area: String = "",
    val wings: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Customer(
    @DocumentId val id: String = "",
    val userId: String = "",
    val customerType: String = CustomerType.NORMAL.name,
    val name: String = "",
    val phone: String = "",
    val societyId: String = "",
    val societyName: String = "",
    val buildingName: String = "",
    val roomNumber: String = "",
    val customerCode: String = "",
    val totalPurchases: Double = 0.0,
    val totalPaid: Double = 0.0,
    val pendingUdhaar: Double = 0.0,
    val billCount: Long = 0L,
    val lastPurchaseMillis: Long = 0L,
    val lastPaymentMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Bill(
    @DocumentId val id: String = "",
    val userId: String = "",
    val billNumber: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val customerType: String = CustomerType.NORMAL.name,
    val customerPhone: String = "",
    val societyId: String = "",
    val societyName: String = "",
    val buildingName: String = "",
    val roomNumber: String = "",
    val itemCount: Long = 0L,
    val subtotal: Double = 0.0,
    val discountAmount: Double = 0.0,
    val gstPercent: Double = 0.0,
    val gstAmount: Double = 0.0,
    val grandTotal: Double = 0.0,
    val paidAmount: Double = 0.0,
    val pendingAmount: Double = 0.0,
    val paymentMethod: String = PaymentMethod.CASH.name,
    val paymentStatus: String = PaymentStatus.PAID.name,
    val billDateMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BillItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val billId: String = "",
    val billNumber: String = "",
    val customerId: String = "",
    val productId: String = "",
    val productName: String = "",
    val unit: String = "pcs",
    val quantity: Double = 0.0,
    val unitPrice: Double = 0.0,
    val lineTotal: Double = 0.0,
    val billDateMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Payment(
    @DocumentId val id: String = "",
    val userId: String = "",
    val receiptNumber: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val societyName: String = "",
    val roomNumber: String = "",
    val billId: String = "",
    val billNumber: String = "",
    val amount: Double = 0.0,
    val paymentMethod: String = PaymentMethod.CASH.name,
    val paymentType: String = PaymentType.UDHAAR_SETTLEMENT.name,
    val note: String = "",
    val paidAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class InventoryTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val productId: String = "",
    val productName: String = "",
    val barcode: String = "",
    val changeType: String = InventoryChangeType.OPENING.name,
    val quantityDelta: Double = 0.0,
    val stockBefore: Double = 0.0,
    val stockAfter: Double = 0.0,
    val referenceId: String = "",
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class CartItem(
    val product: Product,
    val quantity: Double
) {
    val lineTotal: Double get() = product.sellingPrice * quantity
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
