package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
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
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.CustomerType
import com.example.data.model.DateFilterPreset
import com.example.ui.components.KiranaCard
import com.example.ui.components.KpiTile
import com.example.ui.theme.AlertRed
import com.example.ui.theme.JetBrainsMonoFontFamily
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
import com.example.util.formatInr
import com.example.util.formatQty
import com.example.util.getDateRangeForPreset
import com.example.util.getMonthRange
import com.example.util.openWhatsAppClickToChat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    data: KiranaShopData,
    onBack: () -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val currency = data.settings.currencySymbol.ifBlank { "₹" }

    val (todayStart, todayEnd) = remember { getDateRangeForPreset(DateFilterPreset.TODAY) }
    val (weekStart, weekEnd) = remember { getDateRangeForPreset(DateFilterPreset.LAST_7_DAYS) }
    val (monthStart, monthEnd) = remember { getDateRangeForPreset(DateFilterPreset.THIS_MONTH) }

    val dailySales = remember(data.bills) { data.bills.filter { it.billDateMillis in todayStart..todayEnd }.sumOf { it.grandTotal } }
    val weeklySales = remember(data.bills) { data.bills.filter { it.billDateMillis in weekStart..weekEnd }.sumOf { it.grandTotal } }
    val monthlySales = remember(data.bills) { data.bills.filter { it.billDateMillis in monthStart..monthEnd }.sumOf { it.grandTotal } }
    val totalCollected = remember(data.payments) { data.payments.filter { it.paymentType != "NEW_UDHAAR" }.sumOf { it.amount } }
    val pendingUdhaar = remember(data.customers) { data.customers.sumOf { it.pendingUdhaar } }

    // Last 7 days bar chart data
    val chartDays = remember(data.bills) {
        val fmt = SimpleDateFormat("dd/MM", Locale.ENGLISH)
        (6 downTo 0).map { daysAgo ->
            val cal = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, -daysAgo)
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }
            val start = cal.timeInMillis
            cal.add(Calendar.DAY_OF_YEAR, 1)
            val end = cal.timeInMillis - 1
            val total = data.bills.filter { it.billDateMillis in start..end }.sumOf { it.grandTotal }
            fmt.format(Date(start)) to total
        }
    }

    // Best-selling products
    val bestSelling = remember(data.billItems) {
        data.billItems.groupBy { it.productName }
            .map { (name, items) -> Triple(name, items.sumOf { it.quantity }, items.sumOf { it.lineTotal }) }
            .sortedByDescending { it.third }
            .take(10)
    }

    val lowStockProducts = remember(data.products) {
        data.products.filter { it.stockQty <= it.lowStockThreshold }
    }

    val societyPurchases = remember(data.bills) {
        data.bills.filter { it.societyName.isNotBlank() }
            .groupBy { it.societyName }
            .mapValues { (_, list) -> list.sumOf { it.grandTotal } }
            .entries.sortedByDescending { it.value }
    }

    // Monthly Customer Statement Generator state
    var selectedSociety by remember(data.societies) { mutableStateOf(data.societies.firstOrNull()) }
    var socExpanded by remember { mutableStateOf(false) }
    val societyResidents = remember(data.customers, selectedSociety) {
        data.customers.filter { it.customerType == CustomerType.SOCIETY.name && it.societyId == selectedSociety?.id }
    }
    var selectedResident by remember(societyResidents) { mutableStateOf(societyResidents.firstOrNull()) }
    var roomExpanded by remember { mutableStateOf(false) }

    val nowCal = remember { Calendar.getInstance() }
    var selectedYear by remember { mutableIntStateOf(nowCal.get(Calendar.YEAR)) }
    var selectedMonth by remember { mutableIntStateOf(nowCal.get(Calendar.MONTH)) }
    val monthNames = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Reports & Monthly Statements") },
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
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KpiTile("Daily Sales", formatInr(dailySales, currency), Icons.Rounded.Assessment, KiranaGreen, KiranaGreenLight, modifier = Modifier.weight(1f))
                        KpiTile("Weekly Sales", formatInr(weeklySales, currency), Icons.Rounded.Assessment, KiranaTeal, KiranaTealLight, modifier = Modifier.weight(1f))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KpiTile("Monthly Sales", formatInr(monthlySales, currency), Icons.Rounded.Assessment, KiranaGreen, KiranaGreenLight, modifier = Modifier.weight(1f))
                        KpiTile("Pending Udhaar", formatInr(pendingUdhaar, currency), Icons.Rounded.Assessment, AlertRed, KiranaGreenSoft, modifier = Modifier.weight(1f))
                    }
                    KpiTile("Total Collection", formatInr(totalCollected, currency), Icons.Rounded.Assessment, KiranaGreen, KiranaGreenLight, modifier = Modifier.fillMaxWidth())
                }
            }

            // 7-Day Sales Bar Chart
            item {
                KiranaCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Last 7 Days Sales Trend", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(12.dp))
                    val maxVal = (chartDays.maxOfOrNull { it.second } ?: 1.0).coerceAtLeast(1.0)
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                    ) {
                        val barCount = chartDays.size
                        val slotWidth = size.width / barCount
                        val barWidth = slotWidth * 0.54f
                        chartDays.forEachIndexed { idx, (_, value) ->
                            val ratio = (value / maxVal).toFloat().coerceIn(0f, 1f)
                            val barHeight = (size.height - 16f) * ratio
                            val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                            drawRoundRect(
                                color = KiranaGreen,
                                topLeft = Offset(left, size.height - barHeight),
                                size = Size(barWidth, barHeight.coerceAtLeast(4f)),
                                cornerRadius = CornerRadius(10f, 10f)
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        chartDays.forEach { (label, _) ->
                            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            // Monthly Customer Statement Generator
            item {
                KiranaCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = KiranaGreenSoft
                ) {
                    Text("Monthly Customer Statement", style = MaterialTheme.typography.titleMedium, color = KiranaGreen)
                    Text(
                        "Select society, room number, and month to generate PDF or WhatsApp statement.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))

                    ExposedDropdownMenuBox(expanded = socExpanded, onExpandedChange = { socExpanded = !socExpanded }) {
                        OutlinedTextField(
                            value = selectedSociety?.name ?: "No societies yet",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Society") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = socExpanded) },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = socExpanded, onDismissRequest = { socExpanded = false }) {
                            data.societies.forEach { soc ->
                                DropdownMenuItem(
                                    text = { Text(soc.name) },
                                    onClick = { selectedSociety = soc; socExpanded = false }
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))

                    ExposedDropdownMenuBox(expanded = roomExpanded, onExpandedChange = { roomExpanded = !roomExpanded }) {
                        OutlinedTextField(
                            value = selectedResident?.let { "Room ${it.buildingName} ${it.roomNumber} (${it.name})".trim() } ?: "No room found",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Room & Customer") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = roomExpanded) },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = roomExpanded, onDismissRequest = { roomExpanded = false }) {
                            societyResidents.forEach { res ->
                                DropdownMenuItem(
                                    text = { Text("Room ${res.buildingName} ${res.roomNumber} - ${res.name}") },
                                    onClick = { selectedResident = res; roomExpanded = false }
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        monthNames.take(6).forEachIndexed { idx, m ->
                            FilterChip(
                                selected = selectedMonth == idx,
                                onClick = { selectedMonth = idx },
                                label = { Text(m) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = KiranaGreenLight)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        monthNames.drop(6).forEachIndexed { idx, m ->
                            val actualIdx = idx + 6
                            FilterChip(
                                selected = selectedMonth == actualIdx,
                                onClick = { selectedMonth = actualIdx },
                                label = { Text(m) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = KiranaGreenLight)
                            )
                        }
                    }

                    selectedResident?.let { resident ->
                        val (mStart, mEnd) = getMonthRange(selectedYear, selectedMonth)
                        val mBills = data.bills.filter { it.customerId == resident.id && it.billDateMillis in mStart..mEnd }
                        val mPayments = data.payments.filter { it.customerId == resident.id && it.paidAtMillis in mStart..mEnd }
                        val mPurchases = mBills.sumOf { it.grandTotal }
                        val mPaid = mPayments.filter { it.paymentType != "NEW_UDHAAR" }.sumOf { it.amount }
                        val periodLabel = "${monthNames[selectedMonth]} $selectedYear"

                        Spacer(Modifier.height(10.dp))
                        HorizontalDivider(color = OutlineHairline)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "$periodLabel: Purchases ${formatInr(mPurchases, currency)} | Paid ${formatInr(mPaid, currency)} | Total Udhaar ${formatInr(resident.pendingUdhaar, currency)}",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Spacer(Modifier.height(10.dp))

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val file = PdfGenerator.generateCustomerStatementPdf(
                                        context, data.settings, resident, mBills, data.billItems, mPayments, periodLabel
                                    )
                                    PdfGenerator.openPdf(context, file)
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Download PDF")
                            }
                            Button(
                                onClick = {
                                    val msg = buildCustomerWhatsAppStatement(
                                        data.settings, resident, mBills, data.billItems, mPayments, periodLabel
                                    )
                                    openWhatsAppClickToChat(context, resident.phone, msg)
                                        .onFailure { onMessage(it.message ?: "No valid WhatsApp number.") }
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen)
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("WhatsApp")
                            }
                        }
                    }
                }
            }

            // Best-Selling Products
            item {
                KiranaCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Best-Selling Products", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    if (bestSelling.isEmpty()) {
                        Text("No sales recorded yet.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        bestSelling.forEach { (name, qty, total) ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("$name (${formatQty(qty)})", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                Text(formatInr(total, currency), style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily), fontWeight = FontWeight.Bold)
                            }
                            HorizontalDivider(color = OutlineHairline)
                        }
                    }
                }
            }

            // Society-wise Purchases & Low Stock
            item {
                KiranaCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Society-wise Purchases", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    if (societyPurchases.isEmpty()) {
                        Text("No society bills yet.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        societyPurchases.forEach { (soc, amt) ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(soc, style = MaterialTheme.typography.bodyMedium)
                                Text(formatInr(amt, currency), style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            item {
                KiranaCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Low-Stock Products (${lowStockProducts.size})", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    if (lowStockProducts.isEmpty()) {
                        Text("All products are well-stocked.", style = MaterialTheme.typography.bodySmall, color = KiranaGreen)
                    } else {
                        lowStockProducts.forEach { p ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(p.name, style = MaterialTheme.typography.bodyMedium)
                                Text("${formatQty(p.stockQty)} ${p.unit} left", style = MaterialTheme.typography.bodyMedium, color = AlertRed, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}
