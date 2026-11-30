package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AddBox
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Bill
import com.example.data.model.DateFilterPreset
import com.example.data.model.InventoryChangeType
import com.example.data.model.Product
import com.example.data.preferences.LowStockSettings
import com.example.ui.components.BillDetailDialog
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.KiranaCard
import com.example.ui.components.KpiTile
import com.example.ui.components.LowStockAlertCenterDialog
import com.example.ui.components.LowStockDashboardBanner
import com.example.ui.components.PaymentStatusPill
import com.example.ui.components.StockAdjustDialog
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
import com.example.ui.viewmodel.KiranaShopData
import com.example.util.LowStockItemAlert
import com.example.util.LowStockNotifier
import com.example.util.StockAlertLevel
import com.example.util.buildLowStockSignature
import com.example.util.formatDateTime
import com.example.util.formatInr
import com.example.util.getDateRangeForPreset

@Composable
fun DashboardScreen(
    data: KiranaShopData,
    lowStockAlerts: List<LowStockItemAlert>,
    lowStockSettings: LowStockSettings,
    onNavigateBilling: () -> Unit,
    onNavigateScanner: () -> Unit,
    onNavigateProducts: (openAddProduct: Boolean) -> Unit,
    onNavigateLowStockProducts: () -> Unit,
    onNavigateCustomers: () -> Unit,
    onNavigateSocieties: () -> Unit,
    onNavigateUdhaar: () -> Unit,
    onNavigateReports: () -> Unit,
    onNavigateSettings: () -> Unit,
    onAdjustStock: (String, Double, InventoryChangeType, String) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onSaveDefaultThreshold: (Double) -> Unit,
    onApplyThresholdToAll: (Double) -> Unit,
    onDismissLowStockBanner: (String) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val currency = data.settings.currencySymbol.ifBlank { "₹" }
    val (todayStart, todayEnd) = remember { getDateRangeForPreset(DateFilterPreset.TODAY) }
    val todayBills = remember(data.bills, todayStart, todayEnd) {
        data.bills.filter { it.billDateMillis in todayStart..todayEnd }
    }
    val todaySales = remember(todayBills) { todayBills.sumOf { it.grandTotal } }
    val totalProducts = data.products.size
    val outOfStockCount = remember(lowStockAlerts) {
        lowStockAlerts.count { it.level == StockAlertLevel.OUT_OF_STOCK }
    }
    val totalCustomerUdhaar = remember(data.customers) {
        data.customers.sumOf { it.pendingUdhaar }
    }
    val totalCollected = remember(data.bills, data.payments) {
        data.payments.filter { it.paymentType != "NEW_UDHAAR" }.sumOf { it.amount }
    }
    val alertSignature = remember(lowStockAlerts) { buildLowStockSignature(lowStockAlerts) }

    var hasNotifPermission by remember {
        mutableStateOf(LowStockNotifier.hasNotificationPermission(context))
    }
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted || LowStockNotifier.hasNotificationPermission(context)
        if (granted && lowStockAlerts.isNotEmpty() && lowStockSettings.notificationsEnabled) {
            LowStockNotifier.postLowStockNotification(context, lowStockAlerts)
        }
    }

    var selectedBillForDetail by remember { mutableStateOf<Bill?>(null) }
    var showAlertCenter by remember { mutableStateOf(false) }
    var restockTarget by remember { mutableStateOf<Product?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Store Top Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(KiranaGreenSoft)
                    .border(1.dp, OutlineHairline, RoundedCornerShape(18.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(KiranaGreen),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Storefront,
                            contentDescription = "Shop",
                            tint = PureWhite,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column {
                        Text(
                            text = data.settings.shopName.ifBlank { "Smart Kirana Manager" },
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = data.settings.shopPhone.ifBlank { "Single-Shop Billing & Ledger" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { showAlertCenter = true },
                        modifier = Modifier.testTag("dashboard_alerts_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (lowStockAlerts.isNotEmpty()) {
                                    Badge(
                                        containerColor = if (outOfStockCount > 0) AlertRed else KiranaAmber,
                                        contentColor = PureWhite
                                    ) {
                                        Text(
                                            text = if (lowStockAlerts.size > 99) "99+" else lowStockAlerts.size.toString()
                                        )
                                    }
                                }
                            }
                        ) {
                            Icon(
                                if (lowStockAlerts.isNotEmpty()) Icons.Rounded.NotificationsActive else Icons.Rounded.Notifications,
                                contentDescription = "Low-stock notifications (${lowStockAlerts.size})",
                                tint = if (lowStockAlerts.isNotEmpty()) KiranaAmber else KiranaGreen
                            )
                        }
                    }
                    IconButton(
                        onClick = onNavigateSettings,
                        modifier = Modifier.testTag("dashboard_settings_button")
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Shop Settings", tint = KiranaGreen)
                    }
                }
            }
        }

        // Low-Stock Threshold Notification Banner
        if (lowStockAlerts.isNotEmpty() &&
            lowStockSettings.notificationsEnabled &&
            lowStockSettings.dismissedBannerSignature != alertSignature
        ) {
            item {
                LowStockDashboardBanner(
                    alerts = lowStockAlerts,
                    hasNotificationPermission = hasNotifPermission,
                    onRequestPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    onViewLowStock = onNavigateLowStockProducts,
                    onOpenAlertCenter = { showAlertCenter = true },
                    onDismiss = { onDismissLowStockBanner(alertSignature) }
                )
            }
        }

        // Primary CTA Row (New Bill & Scan Barcode)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onNavigateBilling,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("quick_new_bill_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = KiranaGreen)
                ) {
                    Icon(Icons.Rounded.PointOfSale, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("New Bill", style = MaterialTheme.typography.titleSmall)
                }
                Button(
                    onClick = onNavigateScanner,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("quick_scan_barcode_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = KiranaTeal)
                ) {
                    Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Scan Barcode", style = MaterialTheme.typography.titleSmall)
                }
            }
        }

        // 6 KPI Metrics Grid (2 columns x 3 rows)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiTile(
                        title = "Today's Sales",
                        value = formatInr(todaySales, currency),
                        icon = Icons.Rounded.CurrencyRupee,
                        accentColor = KiranaGreen,
                        accentContainer = KiranaGreenLight,
                        subtitle = "${todayBills.size} bills today",
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateReports
                    )
                    KpiTile(
                        title = "Today's Bills",
                        value = todayBills.size.toString(),
                        icon = Icons.Rounded.ReceiptLong,
                        accentColor = KiranaTeal,
                        accentContainer = KiranaTealLight,
                        subtitle = "Total: ${data.bills.size} bills",
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateBilling
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiTile(
                        title = "Total Products",
                        value = totalProducts.toString(),
                        icon = Icons.Rounded.Inventory2,
                        accentColor = KiranaGreen,
                        accentContainer = KiranaGreenLight,
                        subtitle = "${data.categories.size} categories",
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateProducts(false) }
                    )
                    KpiTile(
                        title = "Low-Stock Items",
                        value = lowStockAlerts.size.toString(),
                        icon = Icons.Rounded.WarningAmber,
                        accentColor = when {
                            outOfStockCount > 0 -> AlertRed
                            lowStockAlerts.isNotEmpty() -> KiranaAmber
                            else -> KiranaGreen
                        },
                        accentContainer = when {
                            outOfStockCount > 0 -> AlertRedContainer
                            lowStockAlerts.isNotEmpty() -> KiranaAmberLight
                            else -> KiranaGreenLight
                        },
                        subtitle = when {
                            outOfStockCount > 0 -> "$outOfStockCount out of stock"
                            lowStockAlerts.isNotEmpty() -> "Tap to restock"
                            else -> "All stocked"
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("kpi_low_stock_tile"),
                        onClick = onNavigateLowStockProducts
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiTile(
                        title = "Customer Udhaar",
                        value = formatInr(totalCustomerUdhaar, currency),
                        icon = Icons.Rounded.AccountBalanceWallet,
                        accentColor = KiranaAmber,
                        accentContainer = KiranaAmberLight,
                        subtitle = "Pending balance",
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateUdhaar
                    )
                    KpiTile(
                        title = "Total Collected",
                        value = formatInr(totalCollected, currency),
                        icon = Icons.Rounded.CurrencyRupee,
                        accentColor = KiranaGreen,
                        accentContainer = KiranaGreenLight,
                        subtitle = "${data.payments.size} payments",
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateUdhaar
                    )
                }
            }
        }

        // Quick Action Shortcuts (All 7 requested quick actions)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Quick Actions", style = MaterialTheme.typography.titleMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val actions = listOf(
                        Triple("Add Product", Icons.Rounded.AddBox, Pair(KiranaGreen, { onNavigateProducts(true) })),
                        Triple("Customers", Icons.Rounded.People, Pair(KiranaTeal, onNavigateCustomers)),
                        Triple("Societies", Icons.Rounded.Apartment, Pair(KiranaGreen, onNavigateSocieties)),
                        Triple("Udhaar Ledger", Icons.Rounded.AccountBalanceWallet, Pair(KiranaAmber, onNavigateUdhaar)),
                        Triple("Sales Reports", Icons.Rounded.Assessment, Pair(KiranaTeal, onNavigateReports)),
                        Triple("New Bill", Icons.Rounded.PointOfSale, Pair(KiranaGreen, onNavigateBilling)),
                        Triple("Scan Barcode", Icons.Rounded.QrCodeScanner, Pair(KiranaGreen, onNavigateScanner))
                    )
                    items(actions) { (label, icon, pair) ->
                        QuickActionPill(
                            label = label,
                            icon = icon,
                            tint = pair.first,
                            onClick = pair.second
                        )
                    }
                }
            }
        }

        // Recent Bills
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Recent Bills", style = MaterialTheme.typography.titleMedium)
                Text(
                    "${data.bills.size} total",
                    style = MaterialTheme.typography.labelMedium,
                    color = KiranaGreen
                )
            }
        }

        if (data.bills.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Rounded.ReceiptLong,
                    title = "No Bills Yet",
                    subtitle = "Create your first bill or scan a product barcode to get started.",
                    actionLabel = "Create New Bill",
                    onAction = onNavigateBilling
                )
            }
        } else {
            items(data.bills.take(5), key = { it.id }) { bill ->
                KiranaCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { selectedBillForDetail = bill }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    bill.billNumber,
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = KiranaGreen
                                )
                                PaymentStatusPill(bill.paymentStatus)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(bill.customerName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            val sub = if (bill.societyName.isNotBlank()) {
                                "${bill.societyName} • Room ${bill.roomNumber} • ${formatDateTime(bill.billDateMillis)}"
                            } else {
                                formatDateTime(bill.billDateMillis)
                            }
                            Text(
                                sub,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                formatInr(bill.grandTotal, currency),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                fontWeight = FontWeight.Bold
                            )
                            if (bill.pendingAmount > 0.0) {
                                Text(
                                    "Due ${formatInr(bill.pendingAmount, currency)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AlertRed
                                )
                            }
                        }
                    }
                }
            }
        }

        // Recent Transactions (Payments & Udhaar)
        item {
            Text("Recent Transactions", style = MaterialTheme.typography.titleMedium)
        }

        if (data.payments.isEmpty()) {
            item {
                KiranaCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "No payment or udhaar transactions recorded yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(data.payments.take(5), key = { it.id }) { pay ->
                KiranaCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${pay.customerName} (${pay.receiptNumber})",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                "${pay.paymentType.replace('_', ' ')} • ${pay.paymentMethod} • ${formatDateTime(pay.paidAtMillis)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            formatInr(pay.amount, currency),
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = if (pay.paymentType == "NEW_UDHAAR") KiranaAmber else KiranaGreen,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    selectedBillForDetail?.let { bill ->
        val itemsForBill = data.billItems.filter { it.billId == bill.id }
        BillDetailDialog(
            settings = data.settings,
            bill = bill,
            items = itemsForBill,
            onDismiss = { selectedBillForDetail = null },
            onMessage = onMessage
        )
    }

    if (showAlertCenter) {
        LowStockAlertCenterDialog(
            alerts = lowStockAlerts,
            settings = lowStockSettings,
            hasNotificationPermission = hasNotifPermission,
            onRequestPermission = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            onToggleNotifications = onToggleNotifications,
            onSaveDefaultThreshold = onSaveDefaultThreshold,
            onApplyThresholdToAll = onApplyThresholdToAll,
            onSendTestNotification = {
                val sent = LowStockNotifier.postLowStockNotification(context, lowStockAlerts)
                onMessage(if (sent) "Status-bar alert sent." else "Allow notification permission to send alerts.")
            },
            onQuickRestock = { prod ->
                showAlertCenter = false
                restockTarget = prod
            },
            onViewLowStockInProducts = {
                showAlertCenter = false
                onNavigateLowStockProducts()
            },
            onDismiss = { showAlertCenter = false }
        )
    }

    restockTarget?.let { prod ->
        StockAdjustDialog(
            product = prod,
            onDismiss = { restockTarget = null },
            onConfirm = { delta, type, note ->
                onAdjustStock(prod.id, delta, type, note)
                restockTarget = null
            }
        )
    }
}

@Composable
private fun QuickActionPill(
    label: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(98.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(PureWhite)
            .border(1.dp, OutlineHairline, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(tint.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
