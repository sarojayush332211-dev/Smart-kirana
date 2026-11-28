package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Payment
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Customer
import com.example.data.model.Payment
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentType
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.KiranaCard
import com.example.ui.components.KpiTile
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.KiranaAmber
import com.example.ui.theme.KiranaGreen
import com.example.ui.theme.KiranaGreenLight
import com.example.ui.theme.PureWhite
import com.example.ui.viewmodel.KiranaShopData
import com.example.util.PdfGenerator
import com.example.util.formatDateTime
import com.example.util.formatInr

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UdhaarLedgerScreen(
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
    onOpenCustomerDetail: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val currency = data.settings.currencySymbol.ifBlank { "₹" }
    var tab by remember { mutableStateOf(0) } // 0 = Outstanding Balances, 1 = All Payments
    var paymentTarget by remember { mutableStateOf<Pair<Customer, PaymentType>?>(null) }

    val totalPending = remember(data.customers) { data.customers.sumOf { it.pendingUdhaar } }
    val totalCollected = remember(data.payments) {
        data.payments.filter { it.paymentType != PaymentType.NEW_UDHAAR.name }.sumOf { it.amount }
    }
    val customersWithBalance = remember(data.customers) {
        data.customers.filter { it.pendingUdhaar > 0.0 }.sortedByDescending { it.pendingUdhaar }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Udhaar & Payment Ledger") },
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiTile(
                        title = "Pending Udhaar",
                        value = formatInr(totalPending, currency),
                        icon = Icons.Rounded.AccountBalanceWallet,
                        accentColor = AlertRed,
                        accentContainer = AlertRedContainer,
                        subtitle = "${customersWithBalance.size} accounts",
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        title = "Total Collected",
                        value = formatInr(totalCollected, currency),
                        icon = Icons.Rounded.Payment,
                        accentColor = KiranaGreen,
                        accentContainer = KiranaGreenLight,
                        subtitle = "${data.payments.size} receipts",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = tab == 0,
                        onClick = { tab = 0 },
                        label = { Text("Outstanding (${customersWithBalance.size})") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = KiranaGreenLight,
                            selectedLabelColor = KiranaGreen
                        )
                    )
                    FilterChip(
                        selected = tab == 1,
                        onClick = { tab = 1 },
                        label = { Text("Payment History (${data.payments.size})") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = KiranaGreenLight,
                            selectedLabelColor = KiranaGreen
                        )
                    )
                }
            }

            if (tab == 0) {
                if (customersWithBalance.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.AccountBalanceWallet,
                            title = "No Pending Udhaar",
                            subtitle = "All customer balances are settled. Partial or pending bills appear here automatically."
                        )
                    }
                } else {
                    items(customersWithBalance, key = { it.id }) { cust ->
                        KiranaCard(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onOpenCustomerDetail(cust.id) }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(cust.name, style = MaterialTheme.typography.titleMedium)
                                    val desc = if (cust.societyName.isNotBlank()) {
                                        "${cust.societyName} • Room ${cust.buildingName} ${cust.roomNumber}".trim()
                                    } else {
                                        cust.phone.ifBlank { "Normal customer" }
                                    }
                                    Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        "Purchases: ${formatInr(cust.totalPurchases, currency)} | Paid: ${formatInr(cust.totalPaid, currency)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    formatInr(cust.pendingUdhaar, currency),
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = AlertRed,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { paymentTarget = cust to PaymentType.UDHAAR_SETTLEMENT },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(containerColor = KiranaGreen)
                                ) { Text("Record Payment") }
                                OutlinedButton(
                                    onClick = { paymentTarget = cust to PaymentType.NEW_UDHAAR },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Add Udhaar") }
                            }
                        }
                    }
                }
            } else {
                if (data.payments.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.Payment,
                            title = "No Payments Recorded",
                            subtitle = "Payments received during billing or udhaar settlement appear here with receipts."
                        )
                    }
                } else {
                    items(data.payments, key = { it.id }) { pay ->
                        val cust = data.customers.firstOrNull { it.id == pay.customerId }
                        KiranaCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${pay.customerName} • ${pay.receiptNumber}", style = MaterialTheme.typography.titleSmall)
                                    if (pay.societyName.isNotBlank()) {
                                        Text("${pay.societyName} • Room ${pay.roomNumber}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    Text(
                                        "${pay.paymentType.replace('_', ' ')} • ${pay.paymentMethod} • ${formatDateTime(pay.paidAtMillis)}",
                                        style = MaterialTheme.typography.labelSmall,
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
                                                context,
                                                data.settings,
                                                pay,
                                                cust?.pendingUdhaar ?: 0.0
                                            )
                                            PdfGenerator.openPdf(context, file)
                                        }
                                    ) { Text("Receipt PDF") }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    paymentTarget?.let { (cust, pType) ->
        val unpaidBills = data.bills.filter { it.customerId == cust.id && it.paymentStatus != "PAID" && it.pendingAmount > 0.0 }
        RecordPaymentOrUdhaarDialog(
            customer = cust,
            paymentType = pType,
            unpaidBills = unpaidBills,
            currencySymbol = currency,
            onDismiss = { paymentTarget = null },
            onSubmit = { amt, method, note, targetBillId ->
                onRecordPaymentOrUdhaar(cust.id, amt, method, pType, note, targetBillId) { _ ->
                    paymentTarget = null
                }
            }
        )
    }
}
