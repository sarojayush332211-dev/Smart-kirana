package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.data.model.Bill
import com.example.data.model.BillItem
import com.example.data.model.Customer
import com.example.data.model.CustomerType
import com.example.data.model.InvoiceFormat
import com.example.data.model.Payment
import com.example.data.model.ShopSettings
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object PdfGenerator {

    fun generateBillPdf(
        context: Context,
        settings: ShopSettings,
        bill: Bill,
        items: List<BillItem>
    ): File {
        val isCompact = settings.invoiceFormat == InvoiceFormat.THERMAL_COMPACT.name
        val pageWidth = if (isCompact) 360 else 595
        val estimatedHeight = (340 + items.size * 24).coerceAtLeast(if (isCompact) 480 else 842)
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, estimatedHeight, 1).create()
        val page = doc.startPage(pageInfo)
        val c: Canvas = page.canvas
        val currency = settings.currencySymbol.ifBlank { "₹" }

        val titlePaint = Paint().apply {
            color = Color.rgb(22, 121, 75)
            textSize = if (isCompact) 16f else 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val boldPaint = Paint().apply {
            color = Color.BLACK
            textSize = if (isCompact) 11f else 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint().apply {
            color = Color.DKGRAY
            textSize = if (isCompact) 10f else 11.5f
        }
        val linePaint = Paint().apply {
            color = Color.LTGRAY
            strokeWidth = 1f
        }

        val left = 24f
        val right = pageWidth - 24f
        var y = 36f

        c.drawText(settings.shopName.ifBlank { "Smart Kirana Manager" }, left, y, titlePaint)
        y += 18f
        if (settings.shopAddress.isNotBlank()) {
            c.drawText(settings.shopAddress.take(65), left, y, bodyPaint)
            y += 14f
        }
        if (settings.shopPhone.isNotBlank()) {
            c.drawText("Phone: ${settings.shopPhone}", left, y, bodyPaint)
            y += 14f
        }

        y += 6f
        c.drawLine(left, y, right, y, linePaint)
        y += 18f

        c.drawText("INVOICE: ${bill.billNumber}", left, y, boldPaint)
        c.drawText(formatDateTime(bill.billDateMillis), right - 150f, y, bodyPaint)
        y += 16f
        c.drawText("Customer: ${bill.customerName}", left, y, bodyPaint)
        y += 14f
        if (bill.societyName.isNotBlank()) {
            c.drawText("Society: ${bill.societyName} | Room: ${bill.roomNumber}", left, y, bodyPaint)
            y += 14f
        }
        if (bill.customerPhone.isNotBlank()) {
            c.drawText("Mobile: ${bill.customerPhone}", left, y, bodyPaint)
            y += 14f
        }

        y += 8f
        c.drawLine(left, y, right, y, linePaint)
        y += 16f

        val qtyX = right - 170f
        val priceX = right - 105f
        val totalX = right - 50f
        c.drawText("Item", left, y, boldPaint)
        c.drawText("Qty", qtyX, y, boldPaint)
        c.drawText("Rate", priceX, y, boldPaint)
        c.drawText("Total", totalX, y, boldPaint)
        y += 8f
        c.drawLine(left, y, right, y, linePaint)
        y += 16f

        items.forEach { item ->
            val maxNameChars = if (isCompact) 20 else 36
            c.drawText(item.productName.take(maxNameChars), left, y, bodyPaint)
            c.drawText("${formatQty(item.quantity)} ${item.unit}", qtyX, y, bodyPaint)
            c.drawText(formatInr(item.unitPrice, currency), priceX, y, bodyPaint)
            c.drawText(formatInr(item.lineTotal, currency), totalX, y, bodyPaint)
            y += 18f
        }

        y += 6f
        c.drawLine(left, y, right, y, linePaint)
        y += 18f

        c.drawText("Subtotal:", priceX - 40f, y, bodyPaint)
        c.drawText(formatInr(bill.subtotal, currency), totalX, y, bodyPaint)
        y += 15f
        if (bill.discountAmount > 0.0) {
            c.drawText("Discount:", priceX - 40f, y, bodyPaint)
            c.drawText("-${formatInr(bill.discountAmount, currency)}", totalX, y, bodyPaint)
            y += 15f
        }
        if (bill.gstAmount > 0.0) {
            c.drawText("GST (${formatQty(bill.gstPercent)}%):", priceX - 40f, y, bodyPaint)
            c.drawText(formatInr(bill.gstAmount, currency), totalX, y, bodyPaint)
            y += 15f
        }
        c.drawText("Grand Total:", priceX - 40f, y, boldPaint)
        c.drawText(formatInr(bill.grandTotal, currency), totalX, y, boldPaint)
        y += 18f

        c.drawText("Paid (${bill.paymentMethod}): ${formatInr(bill.paidAmount, currency)}", left, y, bodyPaint)
        y += 14f
        c.drawText("Pending Balance: ${formatInr(bill.pendingAmount, currency)}", left, y, boldPaint)
        y += 14f
        c.drawText("Status: ${bill.paymentStatus}", left, y, boldPaint)
        y += 26f
        c.drawText("Thank you for shopping with ${settings.shopName.ifBlank { "us" }}!", left, y, bodyPaint)

        doc.finishPage(page)

        val dir = File(context.cacheDir, "pdfs").apply { mkdirs() }
        val file = File(dir, "Bill_${bill.billNumber.replace(" ", "_")}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun generateCustomerStatementPdf(
        context: Context,
        settings: ShopSettings,
        customer: Customer,
        bills: List<Bill>,
        allBillItems: List<BillItem>,
        payments: List<Payment>,
        periodLabel: String
    ): File {
        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val currency = settings.currencySymbol.ifBlank { "₹" }

        val titlePaint = Paint().apply {
            color = Color.rgb(22, 121, 75)
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val boldPaint = Paint().apply {
            color = Color.BLACK
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint().apply {
            color = Color.DKGRAY
            textSize = 10.5f
        }
        val linePaint = Paint().apply {
            color = Color.LTGRAY
            strokeWidth = 1f
        }

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var c = page.canvas
        val left = 32f
        val right = pageWidth - 32f
        var y = 40f

        fun ensureSpace(needed: Float) {
            if (y + needed > pageHeight - 40f) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                c = page.canvas
                y = 40f
            }
        }

        c.drawText(settings.shopName.ifBlank { "SMART KIRANA MANAGER" }, left, y, titlePaint)
        y += 18f
        c.drawText("CUSTOMER ACCOUNT STATEMENT ($periodLabel)", left, y, boldPaint)
        y += 16f
        if (settings.shopPhone.isNotBlank() || settings.shopAddress.isNotBlank()) {
            c.drawText("${settings.shopAddress}  |  Ph: ${settings.shopPhone}", left, y, bodyPaint)
            y += 14f
        }
        y += 4f
        c.drawLine(left, y, right, y, linePaint)
        y += 16f

        c.drawText("Customer: ${customer.name}   |   Mobile: ${customer.phone.ifBlank { "—" }}", left, y, boldPaint)
        y += 14f
        if (customer.customerType == CustomerType.SOCIETY.name) {
            c.drawText("Society: ${customer.societyName}   |   Wing/Room: ${customer.buildingName} ${customer.roomNumber}", left, y, bodyPaint)
            y += 16f
        }

        val periodPurchases = bills.sumOf { it.grandTotal }
        val periodPaid = payments.filter { it.paymentType != "NEW_UDHAAR" }.sumOf { it.amount }
        c.drawText(
            "Period Purchases: ${formatInr(periodPurchases, currency)}   |   Period Paid: ${formatInr(periodPaid, currency)}   |   Total Pending Udhaar: ${formatInr(customer.pendingUdhaar, currency)}",
            left,
            y,
            boldPaint
        )
        y += 12f
        c.drawLine(left, y, right, y, linePaint)
        y += 18f

        c.drawText("PURCHASE HISTORY (${bills.size} Bills)", left, y, boldPaint)
        y += 16f

        if (bills.isEmpty()) {
            c.drawText("No purchases found in this date range.", left, y, bodyPaint)
            y += 18f
        } else {
            bills.sortedByDescending { it.billDateMillis }.forEach { bill ->
                ensureSpace(48f)
                c.drawText(
                    "${formatDateTime(bill.billDateMillis)}  |  ${bill.billNumber}  |  Total: ${formatInr(bill.grandTotal, currency)}  (Paid: ${formatInr(bill.paidAmount, currency)}, Bal: ${formatInr(bill.pendingAmount, currency)})",
                    left,
                    y,
                    boldPaint
                )
                y += 14f
                val items = allBillItems.filter { it.billId == bill.id }
                items.forEach { item ->
                    ensureSpace(16f)
                    c.drawText(
                        "   • ${item.productName}: ${formatQty(item.quantity)} ${item.unit} x ${formatInr(item.unitPrice, currency)} = ${formatInr(item.lineTotal, currency)}",
                        left,
                        y,
                        bodyPaint
                    )
                    y += 13f
                }
                y += 6f
            }
        }

        ensureSpace(40f)
        y += 6f
        c.drawLine(left, y, right, y, linePaint)
        y += 18f
        c.drawText("PAYMENT RECEIPTS (${payments.size})", left, y, boldPaint)
        y += 16f
        if (payments.isEmpty()) {
            c.drawText("No payment records in this period.", left, y, bodyPaint)
        } else {
            payments.sortedByDescending { it.paidAtMillis }.forEach { pay ->
                ensureSpace(18f)
                c.drawText(
                    "${formatDateTime(pay.paidAtMillis)}  |  ${pay.receiptNumber}  |  ${pay.paymentMethod}  |  ${formatInr(pay.amount, currency)}  (${pay.note})",
                    left,
                    y,
                    bodyPaint
                )
                y += 14f
            }
        }

        doc.finishPage(page)
        val dir = File(context.cacheDir, "pdfs").apply { mkdirs() }
        val safeName = customer.name.replace(Regex("[^a-zA-Z0-9]"), "_").take(24)
        val file = File(dir, "Statement_${safeName}_${System.currentTimeMillis()}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun generatePaymentReceiptPdf(
        context: Context,
        settings: ShopSettings,
        payment: Payment,
        remainingUdhaar: Double
    ): File {
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(420, 420, 1).create())
        val c = page.canvas
        val currency = settings.currencySymbol.ifBlank { "₹" }
        val titlePaint = Paint().apply {
            color = Color.rgb(22, 121, 75)
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val boldPaint = Paint().apply {
            color = Color.BLACK
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint().apply {
            color = Color.DKGRAY
            textSize = 11.5f
        }
        var y = 40f
        val left = 24f
        c.drawText(settings.shopName.ifBlank { "Smart Kirana Manager" }, left, y, titlePaint)
        y += 20f
        c.drawText("PAYMENT RECEIPT: ${payment.receiptNumber}", left, y, boldPaint)
        y += 18f
        c.drawText("Date: ${formatDateTime(payment.paidAtMillis)}", left, y, bodyPaint)
        y += 18f
        c.drawText("Customer: ${payment.customerName}", left, y, bodyPaint)
        y += 16f
        if (payment.societyName.isNotBlank()) {
            c.drawText("Society: ${payment.societyName} | Room: ${payment.roomNumber}", left, y, bodyPaint)
            y += 16f
        }
        c.drawText("Amount: ${formatInr(payment.amount, currency)} (${payment.paymentMethod})", left, y, boldPaint)
        y += 18f
        c.drawText("Type: ${payment.paymentType}", left, y, bodyPaint)
        y += 16f
        c.drawText("Remaining Pending Balance: ${formatInr(remainingUdhaar, currency)}", left, y, boldPaint)
        y += 20f
        c.drawText("Note: ${payment.note}", left, y, bodyPaint)
        doc.finishPage(page)

        val dir = File(context.cacheDir, "pdfs").apply { mkdirs() }
        val file = File(dir, "Receipt_${payment.receiptNumber}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    fun openPdf(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(viewIntent)
        } catch (_: Exception) {
            shareFile(context, file, "application/pdf", "Open or Share PDF")
        }
    }

    fun printPdf(context: Context, file: File, jobName: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: android.os.Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(file.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                try {
                    FileInputStream(file).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobName, adapter, null)
    }
}
