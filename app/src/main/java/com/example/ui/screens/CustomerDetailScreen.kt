package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Payment
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Bill
import com.example.data.model.Customer
import com.example.data.model.CustomerType
import com.example.data.model.DateFilterPreset
import com.example.data.model.Payment
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentType
import com.example.ui.components.BillDetailDialog
import com.example.ui.components.KiranaCard
import com.example.ui.components.KpiTile
import com.example.ui.components.PaymentStatusPill
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.KiranaAmber
import com.example.ui.theme.KiranaAmberLight
import com.example.ui.theme.KiranaGreen
import com.example.ui.theme.KiranaGreenLight
import com.example.ui.theme.KiranaGreenSoft
import com.example.ui.theme.KiranaTeal
import com.example.ui.theme.KiranaTealLight
import com.example.ui.theme.OutlineHairline
import com.example.ui.theme.PureWhite
import com.example.ui.theme.WhatsAppGreen
import com.example.ui.viewmodel.KiranaShopData
import com.example.util.PdfGenerator
import com.example.util.buildCustomerWhatsAppStatement
import com.example.util.copyTextToClipboard
import com.example.util.formatDateShort
import com.example.util.formatDateTime
import com.example.util.formatInr
import com.example.util.formatQty
import com.example.util.getDateRangeForPreset
import com.example.util.openWhatsAppClickToChat

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerDetailScreen(
    customerId: String,
    data: KiranaShopData,
    onRecordPaymentOrUdhaar: (
        customerId: String,
        amount: Double,
        method: PaymentMethod,
        type: PaymentType,
        note: String,
        targetBillId: String,
        onSuccess: (Payment) -> Unit
    ) -> Unit,
    onBack: () -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val currency = data.settings.currencySymbol.ifBlank { "₹" }
    val customer = data.customers.firstOrNull { it.id == customerId }

    var datePreset by remember { mutableStateOf(DateFilterPreset.ALL) }
    var customStartMillis by remember { mutableStateOf<Long?>(null) }
    var customEndMillis by remember { mutableStateOf<Long?>(null) }
    var showDateRangePicker by remember { mutableStateOf(false) }

    var selectedBillDetail by remember { mutableStateOf<Bill?>(null) }
    var showPaymentDialog by remember { mutableStateOf<PaymentType?>(null) }

    if (customer == null) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Customer Account") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    }
                )
            }
        ) { p ->
            Box(Modifier.fillMaxSize().padding(p), contentAlignment = Alignment.Center) {
                Text("Customer not found.")
            }
        }
        return
    }

    val allCustomerBills = remember(data.bills, customer.id) {
        data.bills.filter { it.customerId == customer.id }.sortedByDescending { it.billDateMillis }
    }
    val allCustomerPayments = remember(data.payments, customer.id) {
        data.payments.filter { it.customerId == customer.id }.sortedByDescending { it.paidAtMillis }
    }

    val (rangeStart, rangeEnd) = remember(datePreset, customStartMillis, customEndMillis) {
        getDateRangeForPreset(datePreset, customStartMillis, customEndMillis)
    }

    val filteredBills = remember(allCustomerBills, rangeStart, rangeEnd) {
        allCustomerBills.filter { it.billDateMillis in rangeStart..rangeEnd }
    }
    val filteredPayments = remember(allCustomerPayments, rangeStart, rangeEnd) {
        allCustomerPayments.filter { it.paidAtMillis in rangeStart..rangeEnd }
    }

    val dateRangeLabel = when (datePreset) {
        DateFilterPreset.CUSTOM -> "${formatDateShort(rangeStart)} - ${formatDateShort(rangeEnd)}"
        else -> datePreset.label
    }

    // Real financial summary calculated from saved transactions
    val totalPurchasesCalc = allCustomerBills.sumOf { it.grandTotal } +
        allCustomerPayments.filter { it.paymentType == PaymentType.NEW_UDHAAR.name }.sumOf { it.amount }
    val totalPaidCalc = allCustomerPayments.filter { it.paymentType != PaymentType.NEW_UDHAAR.name }.sumOf { it.amount }
    val pendingUdhaarCalc = (totalPurchasesCalc - totalPaidCalc).coerceAtLeast(0.0)
    val lastPurchaseMillis = allCustomerBills.firstOrNull()?.billDateMillis ?: customer.lastPurchaseMillis
    val lastPaymentMillis = allCustomerPayments.firstOrNull { it.paymentType != PaymentType.NEW_UDHAAR.name }?.paidAtMillis
        ?: customer.lastPaymentMillis

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(customer.name, maxLines = 1)
                        if (customer.customerType == CustomerType.SOCIETY.name) {
                            Text(
                                "${customer.societyName} • Room ${customer.buildingName} ${customer.roomNumber}".trim(),
                                style = MaterialTheme.typography.bodySmall,
                                color = KiranaGreen
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PureWhite)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Customer Info Header Card
            item {
                KiranaCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = KiranaGreenSoft
                ) {
                    Text(customer.name, style = MaterialTheme.typography.headlineSmall)
                    if (customer.customerType == CustomerType.SOCIETY.name) {
                        Text(
                            "Society: ${customer.societyName} • Room: ${customer.buildingName} ${customer.roomNumber}".trim(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = KiranaGreen,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        "WhatsApp / Mobile: ${customer.phone.ifBlank { "Not registered" }}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Last Purchase: ${formatDateShort(lastPurchaseMillis)}", style = MaterialTheme.typography.labelSmall)
                        Text("Last Payment: ${formatDateShort(lastPaymentMillis)}", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            // Financial Summary Grid (Calculated strictly from saved transactions)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        KpiTile(
                            title = "Total Purchases",
                            value = formatInr(totalPurchasesCalc, currency),
                            icon = Icons.Rounded.ReceiptLong,
                            accentColor = KiranaTeal,
                            accentContainer = KiranaTealLight,
                            subtitle = "${allCustomerBills.size} bills",
                            modifier = Modifier.weight(1f)
                        )
                        KpiTile(
                            title = "Total Paid",
                            value = formatInr(totalPaidCalc, currency),
                            icon = Icons.Rounded.Payment,
                            accentColor = KiranaGreen,
                            accentContainer = KiranaGreenLight,
                            subtitle = "${allCustomerPayments.size} entries",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    KpiTile(
                        title = "Total Pending Udhaar",
                        value = formatInr(pendingUdhaarCalc, currency),
                        icon = Icons.Rounded.AccountBalanceWallet,
                        accentColor = if (pendingUdhaarCalc > 0) AlertRed else KiranaGreen,
                        accentContainer = if (pendingUdhaarCalc > 0) AlertRedContainer else KiranaGreenLight,
                        subtitle = if (pendingUdhaarCalc > 0) "Balance due from customer" else "All clear!",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // ONE-CLICK WHATSAPP ACCOUNT STATEMENT + Copy + PDF
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val statement = buildCustomerWhatsAppStatement(
                                settings = data.settings,
                                customer = customer.copy(
                                    totalPurchases = totalPurchasesCalc,
                                    totalPaid = totalPaidCalc,
                                    pendingUdhaar = pendingUdhaarCalc
                                ),
                                bills = filteredBills,
                                allBillItems = data.billItems,
                                payments = filteredPayments,
                                dateRangeLabel = dateRangeLabel
                            )
                            openWhatsAppClickToChat(context, customer.phone, statement)
                                .onFailure { onMessage(it.message ?: "No valid WhatsApp number.") }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("share_whatsapp_statement_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            stringResource(R.string.action_share_whatsapp),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val statement = buildCustomerWhatsAppStatement(
                                    settings = data.settings,
                                    customer = customer.copy(
                                        totalPurchases = totalPurchasesCalc,
                                        totalPaid = totalPaidCalc,
                                        pendingUdhaar = pendingUdhaarCalc
                                    ),
                                    bills = filteredBills,
                                    allBillItems = data.billItems,
                                    payments = filteredPayments,
                                    dateRangeLabel = dateRangeLabel
                                )
                                copyTextToClipboard(context, "Customer Statement", statement)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Copy")
                        }
                        OutlinedButton(
                            onClick = {
                                val file = PdfGenerator.generateCustomerStatementPdf(
                                    context = context,
                                    settings = data.settings,
                                    customer = customer.copy(
                                        totalPurchases = totalPurchasesCalc,
                                        totalPaid = totalPaidCalc,
                                        pendingUdhaar = pendingUdhaarCalc
                                    ),
                                    bills = filteredBills,
                                    allBillItems = data.billItems,
                                    payments = filteredPayments,
                                    periodLabel = dateRangeLabel
                                )
                                PdfGenerator.openPdf(context, file)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("download_statement_pdf_button")
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Statement PDF")
                        }
                    }
                }
            }

            // Record Payment / Record New Udhaar Actions
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { showPaymentDialog = PaymentType.UDHAAR_SETTLEMENT },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("record_payment_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = KiranaGreen)
                    ) {
                        Text("Record Payment")
                    }
                    OutlinedButton(
                        onClick = { showPaymentDialog = PaymentType.NEW_UDHAAR },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("record_new_udhaar_button")
                    ) {
                        Text("Add Udhaar")
                    }
                }
            }

            // Date Filters
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Filter Purchase History ($dateRangeLabel)", style = MaterialTheme.typography.titleMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(DateFilterPreset.entries) { preset ->
                            FilterChip(
                                selected = datePreset == preset,
                                onClick = {
                                    if (preset == DateFilterPreset.CUSTOM) {
                                        showDateRangePicker = true
                                    } else {
                                        datePreset = preset
                                    }
                                },
                                label = { Text(preset.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = KiranaGreenLight,
                                    selectedLabelColor = KiranaGreen
                                )
                            )
                        }
                    }
                }
            }

            // Complete Date-Wise Purchase History
            item {
                Text("Purchase History (${filteredBills.size} Bills)", style = MaterialTheme.typography.titleMedium)
            }

            if (filteredBills.isEmpty()) {
                item {
                    KiranaCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "No bills found for $dateRangeLabel.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(filteredBills, key = { it.id }) { bill ->
                    val items = data.billItems.filter { it.billId == bill.id }
                    KiranaCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { selectedBillDetail = bill }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    bill.billNumber,
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = KiranaGreen
                                )
                                Text(
                                    formatDateTime(bill.billDateMillis),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            PaymentStatusPill(bill.paymentStatus)
                        }

                        Spacer(Modifier.height(8.dp))
                        HorizontalDivider(color = OutlineHairline)
                        Spacer(Modifier.height(8.dp))

                        items.forEach { item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "${item.productName} (${formatQty(item.quantity)} ${item.unit} × ${formatInr(item.unitPrice, currency)})",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    formatInr(item.lineTotal, currency),
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        HorizontalDivider(color = OutlineHairline)
                        Spacer(Modifier.height(6.dp))

                        if (bill.discountAmount > 0.0 || bill.gstAmount > 0.0) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    "Disc: -${formatInr(bill.discountAmount, currency)} | GST: ${formatInr(bill.gstAmount, currency)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                "Final: ${formatInr(bill.grandTotal, currency)} (${bill.paymentMethod})",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                "Paid: ${formatInr(bill.paidAmount, currency)} | Bal: ${formatInr(bill.pendingAmount, currency)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (bill.pendingAmount > 0) AlertRed else KiranaGreen,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Payment History
            item {
                Text("Payment & Ledger History (${filteredPayments.size})", style = MaterialTheme.typography.titleMedium)
            }

            if (filteredPayments.isEmpty()) {
                item {
                    KiranaCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "No payment receipts in this period.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(filteredPayments, key = { it.id }) { pay ->
                    KiranaCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${pay.receiptNumber} • ${pay.paymentType.replace('_', ' ')}", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${formatDateTime(pay.paidAtMillis)} • ${pay.paymentMethod}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (pay.note.isNotBlank()) {
                                    Text(pay.note, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    formatInr(pay.amount, currency),
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = if (pay.paymentType == PaymentType.NEW_UDHAAR.name) KiranaAmber else KiranaGreen,
                                    fontWeight = FontWeight.Bold
                                )
                                TextButton(
                                    onClick = {
                                        val file = PdfGenerator.generatePaymentReceiptPdf(
                                            context, data.settings, pay, pendingUdhaarCalc
                                        )
                                        PdfGenerator.openPdf(context, file)
                                    }
                                ) { Text("Receipt PDF") }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    selectedBillDetail?.let { bill ->
        val items = data.billItems.filter { it.billId == bill.id }
        BillDetailDialog(
            settings = data.settings,
            bill = bill,
            items = items,
            onDismiss = { selectedBillDetail = null },
            onMessage = onMessage
        )
    }

    showPaymentDialog?.let { pType ->
        val unpaidBills = allCustomerBills.filter { it.paymentStatus != "PAID" && it.pendingAmount > 0.0 }
        RecordPaymentOrUdhaarDialog(
            customer = customer.copy(pendingUdhaar = pendingUdhaarCalc),
            paymentType = pType,
            unpaidBills = unpaidBills,
            currencySymbol = currency,
            onDismiss = { showPaymentDialog = null },
            onSubmit = { amt, method, note, targetBillId ->
                onRecordPaymentOrUdhaar(customer.id, amt, method, pType, note, targetBillId) { _ ->
                    showPaymentDialog = null
                }
            }
        )
    }

    if (showDateRangePicker) {
        val state = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { showDateRangePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        customStartMillis = state.selectedStartDateMillis
                        customEndMillis = state.selectedEndDateMillis
                        datePreset = DateFilterPreset.CUSTOM
                        showDateRangePicker = false
                    }
                ) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { showDateRangePicker = false }) { Text("Cancel") }
            }
        ) {
            DateRangePicker(state = state, modifier = Modifier.height(420.dp))
        }
    }
}

@Composable
fun RecordPaymentOrUdhaarDialog(
    customer: Customer,
    paymentType: PaymentType,
    unpaidBills: List<Bill>,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSubmit: (Double, PaymentMethod, String, String) -> Unit
) {
    val isSettlement = paymentType == PaymentType.UDHAAR_SETTLEMENT
    var amountText by remember {
        mutableStateOf(if (isSettlement && customer.pendingUdhaar > 0) formatQty(customer.pendingUdhaar) else "")
    }
    var method by remember { mutableStateOf(PaymentMethod.CASH) }
    var note by remember { mutableStateOf("") }
    var selectedBillId by remember { mutableStateOf(unpaidBills.firstOrNull()?.id ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (isSettlement) "Record Payment (${customer.name})" else "Add Udhaar (${customer.name})")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Current Pending Udhaar: ${formatInr(customer.pendingUdhaar, currencySymbol)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AlertRed,
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount ($currencySymbol) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("payment_amount_input")
                )
                if (isSettlement && customer.pendingUdhaar > 0) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { amountText = formatQty(customer.pendingUdhaar) }) {
                            Text("Full (${formatInr(customer.pendingUdhaar, currencySymbol)})")
                        }
                        OutlinedButton(onClick = { amountText = formatQty(customer.pendingUdhaar / 2.0) }) {
                            Text("50%")
                        }
                    }
                }
                if (isSettlement && unpaidBills.isNotEmpty()) {
                    Text("Apply to Unpaid Bill (Optional):", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = selectedBillId.isEmpty(),
                                onClick = { selectedBillId = "" },
                                label = { Text("General Ledger") }
                            )
                        }
                        items(unpaidBills, key = { it.id }) { b ->
                            FilterChip(
                                selected = selectedBillId == b.id,
                                onClick = { selectedBillId = b.id },
                                label = { Text("${b.billNumber} (${formatInr(b.pendingAmount, currencySymbol)})") }
                            )
                        }
                    }
                }
                Text("Payment Method:", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PaymentMethod.entries.forEach { m ->
                        FilterChip(
                            selected = method == m,
                            onClick = { method = m },
                            label = { Text(m.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) Text(error!!, color = AlertRed, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountText.toDoubleOrNull()
                    if (amt == null || amt <= 0.0) {
                        error = "Enter a valid amount greater than 0."
                    } else {
                        onSubmit(amt, method, note, selectedBillId)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = KiranaGreen),
                modifier = Modifier.testTag("confirm_payment_button")
            ) { Text("Save & Receipt") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
