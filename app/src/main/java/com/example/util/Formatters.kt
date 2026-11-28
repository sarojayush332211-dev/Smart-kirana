package com.example.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.example.data.model.Bill
import com.example.data.model.BillItem
import com.example.data.model.Customer
import com.example.data.model.CustomerType
import com.example.data.model.DateFilterPreset
import com.example.data.model.Payment
import com.example.data.model.ShopSettings
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private fun formatIndianNumber(amount: Double): String {
    val clean = if (kotlin.math.abs(amount) < 0.005) 0.0 else amount
    val negative = clean < 0
    val absVal = kotlin.math.abs(clean)
    val roundedHundredths = kotlin.math.round(absVal * 100.0).toLong()
    val intPart = roundedHundredths / 100L
    val fracPart = (roundedHundredths % 100L).toInt()

    val intStr = intPart.toString()
    val groupedInt = if (intStr.length <= 3) {
        intStr
    } else {
        val lastThree = intStr.takeLast(3)
        val remaining = intStr.dropLast(3)
        val pairs = remaining.reversed().chunked(2).joinToString(",").reversed()
        "$pairs,$lastThree"
    }

    val fracStr = when {
        fracPart == 0 -> ""
        fracPart % 10 == 0 -> ".${fracPart / 10}"
        else -> ".${fracPart.toString().padStart(2, '0')}"
    }
    return (if (negative) "-" else "") + groupedInt + fracStr
}

fun formatInr(amount: Double, symbol: String = "₹"): String {
    return "$symbol${formatIndianNumber(amount)}"
}

fun formatQty(qty: Double): String {
    return if (qty % 1.0 == 0.0) qty.toLong().toString() else String.format(Locale.US, "%.2f", qty)
}

fun formatDateShort(millis: Long): String {
    if (millis <= 0L) return "—"
    return SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date(millis))
}

fun formatDateLong(millis: Long): String {
    if (millis <= 0L) return "—"
    return SimpleDateFormat("dd MMMM yyyy", Locale.ENGLISH).format(Date(millis))
}

fun formatTime(millis: Long): String {
    if (millis <= 0L) return "—"
    return SimpleDateFormat("hh:mm a", Locale.ENGLISH).format(Date(millis))
}

fun formatDateTime(millis: Long): String {
    if (millis <= 0L) return "—"
    return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH).format(Date(millis))
}

fun getDateRangeForPreset(
    preset: DateFilterPreset,
    customStartMillis: Long? = null,
    customEndMillis: Long? = null
): Pair<Long, Long> {
    val cal = Calendar.getInstance()
    return when (preset) {
        DateFilterPreset.ALL -> 0L to Long.MAX_VALUE
        DateFilterPreset.TODAY -> {
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            val start = cal.timeInMillis
            cal.add(Calendar.DAY_OF_YEAR, 1)
            start to (cal.timeInMillis - 1)
        }
        DateFilterPreset.LAST_7_DAYS -> {
            val end = System.currentTimeMillis()
            cal.add(Calendar.DAY_OF_YEAR, -6)
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            cal.timeInMillis to end
        }
        DateFilterPreset.THIS_MONTH -> {
            cal.set(Calendar.DAY_OF_MONTH, 1)
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            val start = cal.timeInMillis
            cal.add(Calendar.MONTH, 1)
            start to (cal.timeInMillis - 1)
        }
        DateFilterPreset.PREVIOUS_MONTH -> {
            cal.set(Calendar.DAY_OF_MONTH, 1)
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            val end = cal.timeInMillis - 1
            cal.add(Calendar.MONTH, -1)
            cal.timeInMillis to end
        }
        DateFilterPreset.CUSTOM -> {
            val start = customStartMillis ?: 0L
            val end = customEndMillis?.let {
                val c = Calendar.getInstance().apply { timeInMillis = it }
                c.set(Calendar.HOUR_OF_DAY, 23)
                c.set(Calendar.MINUTE, 59)
                c.set(Calendar.SECOND, 59)
                c.set(Calendar.MILLISECOND, 999)
                c.timeInMillis
            } ?: Long.MAX_VALUE
            start to end
        }
    }
}

fun getMonthRange(year: Int, monthZeroBased: Int): Pair<Long, Long> {
    val cal = Calendar.getInstance()
    cal.set(year, monthZeroBased, 1, 0, 0, 0)
    cal.set(Calendar.MILLISECOND, 0)
    val start = cal.timeInMillis
    cal.add(Calendar.MONTH, 1)
    return start to (cal.timeInMillis - 1)
}

fun normalizeIndianPhoneForWhatsApp(rawPhone: String): String? {
    val digits = rawPhone.filter { it.isDigit() }
    return when {
        digits.length == 10 -> "91$digits"
        digits.length == 11 && digits.startsWith("0") -> "91${digits.drop(1)}"
        digits.length == 12 && digits.startsWith("91") -> digits
        digits.length in 11..15 -> digits
        else -> null
    }
}

fun buildCustomerWhatsAppStatement(
    settings: ShopSettings,
    customer: Customer,
    bills: List<Bill>,
    allBillItems: List<BillItem>,
    payments: List<Payment>,
    dateRangeLabel: String
): String {
    val currency = settings.currencySymbol.ifBlank { "₹" }
    val sb = StringBuilder()
    sb.appendLine(settings.shopName.ifBlank { "SMART KIRANA MANAGER" }.uppercase(Locale.ENGLISH))
    sb.appendLine("CUSTOMER ACCOUNT STATEMENT")
    sb.appendLine("Period: $dateRangeLabel")
    sb.appendLine("Customer: ${customer.name}")
    if (customer.customerType == CustomerType.SOCIETY.name) {
        if (customer.societyName.isNotBlank()) sb.appendLine("Society: ${customer.societyName}")
        val roomFull = listOf(customer.buildingName, customer.roomNumber)
            .filter { it.isNotBlank() }
            .joinToString("-")
        if (roomFull.isNotBlank()) sb.appendLine("Room: $roomFull")
    }
    sb.appendLine()
    sb.appendLine("PURCHASE HISTORY:")
    if (bills.isEmpty()) {
        sb.appendLine("No bills in selected period.")
    } else {
        bills.sortedByDescending { it.billDateMillis }.forEach { bill ->
            sb.appendLine("${formatDateLong(bill.billDateMillis)} (${bill.billNumber})")
            val items = allBillItems.filter { it.billId == bill.id }
            items.forEach { item ->
                sb.appendLine("${item.productName} ${formatQty(item.quantity)}${item.unit} - ${formatInr(item.lineTotal, currency)}")
            }
            if (bill.discountAmount > 0.0) {
                sb.appendLine("Discount: -${formatInr(bill.discountAmount, currency)}")
            }
            if (bill.gstAmount > 0.0) {
                sb.appendLine("GST (${formatQty(bill.gstPercent)}%): +${formatInr(bill.gstAmount, currency)}")
            }
            sb.appendLine("Bill Total: ${formatInr(bill.grandTotal, currency)}")
            sb.appendLine()
        }
    }

    val periodPurchases = bills.sumOf { it.grandTotal }
    val periodPaid = payments.filter { it.paymentType != "NEW_UDHAAR" }.sumOf { it.amount }
    sb.appendLine("FINANCIAL SUMMARY:")
    sb.appendLine("Period Purchases: ${formatInr(periodPurchases, currency)}")
    sb.appendLine("Period Paid: ${formatInr(periodPaid, currency)}")
    sb.appendLine("Total Overall Purchases: ${formatInr(customer.totalPurchases, currency)}")
    sb.appendLine("Total Overall Paid: ${formatInr(customer.totalPaid, currency)}")
    sb.appendLine("Remaining Balance: ${formatInr(customer.pendingUdhaar, currency)}")
    sb.appendLine()
    sb.append("Thank you for shopping with us!")
    return sb.toString()
}

fun buildSingleBillWhatsAppMessage(
    settings: ShopSettings,
    bill: Bill,
    items: List<BillItem>
): String {
    val currency = settings.currencySymbol.ifBlank { "₹" }
    val sb = StringBuilder()
    sb.appendLine(settings.shopName.ifBlank { "SMART KIRANA MANAGER" }.uppercase(Locale.ENGLISH))
    sb.appendLine("Bill No: ${bill.billNumber}")
    sb.appendLine("Date: ${formatDateTime(bill.billDateMillis)}")
    sb.appendLine("Customer: ${bill.customerName}")
    if (bill.societyName.isNotBlank()) {
        sb.appendLine("Society: ${bill.societyName} | Room: ${bill.roomNumber}")
    }
    sb.appendLine("---")
    items.forEach { item ->
        sb.appendLine("${item.productName} (${formatQty(item.quantity)} ${item.unit} x ${formatInr(item.unitPrice, currency)}) = ${formatInr(item.lineTotal, currency)}")
    }
    sb.appendLine("---")
    if (bill.discountAmount > 0.0) sb.appendLine("Discount: -${formatInr(bill.discountAmount, currency)}")
    if (bill.gstAmount > 0.0) sb.appendLine("GST (${formatQty(bill.gstPercent)}%): ${formatInr(bill.gstAmount, currency)}")
    sb.appendLine("Grand Total: ${formatInr(bill.grandTotal, currency)}")
    sb.appendLine("Paid (${bill.paymentMethod}): ${formatInr(bill.paidAmount, currency)}")
    if (bill.pendingAmount > 0.0) {
        sb.appendLine("Pending Udhaar: ${formatInr(bill.pendingAmount, currency)}")
    }
    sb.append("Thank you for shopping with us!")
    return sb.toString()
}

fun openWhatsAppClickToChat(
    context: Context,
    rawPhone: String,
    message: String
): Result<Unit> {
    val normalized = normalizeIndianPhoneForWhatsApp(rawPhone)
        ?: return Result.failure(IllegalArgumentException("Customer has no valid mobile/WhatsApp number."))
    val encodedMsg = URLEncoder.encode(message, "UTF-8")
    val url = "https://wa.me/$normalized?text=$encodedMsg"
    return try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(IllegalStateException("Could not open WhatsApp on this device."))
    }
}

fun copyTextToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "$label copied to clipboard", Toast.LENGTH_SHORT).show()
}
