package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.InventoryChangeType
import com.example.data.model.Product
import com.example.data.preferences.LowStockSettings
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
import com.example.ui.theme.AlertRedSoft
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.KiranaAmber
import com.example.ui.theme.KiranaAmberLight
import com.example.ui.theme.KiranaAmberSoft
import com.example.ui.theme.KiranaGreen
import com.example.ui.theme.KiranaGreenLight
import com.example.ui.theme.KiranaGreenSoft
import com.example.ui.theme.OutlineHairline
import com.example.ui.theme.PureWhite
import com.example.util.LowStockItemAlert
import com.example.util.StockAlertLevel
import com.example.util.buildLowStockSummaryLine
import com.example.util.formatQty

@Composable
fun StockLevelBadge(
    level: StockAlertLevel,
    threshold: Double,
    unit: String,
    modifier: Modifier = Modifier
) {
    if (level == StockAlertLevel.NORMAL) return
    val isOut = level == StockAlertLevel.OUT_OF_STOCK
    val bg = if (isOut) AlertRedContainer else KiranaAmberLight
    val fg = if (isOut) AlertRed else KiranaAmber
    val label = if (isOut) {
        "OUT OF STOCK"
    } else {
        "LOW STOCK • ≤ ${formatQty(threshold)} $unit"
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            Icons.Rounded.WarningAmber,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(12.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun LowStockDashboardBanner(
    alerts: List<LowStockItemAlert>,
    hasNotificationPermission: Boolean,
    onRequestPermission: () -> Unit,
    onViewLowStock: () -> Unit,
    onOpenAlertCenter: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (alerts.isEmpty()) return
    val hasOut = alerts.any { it.level == StockAlertLevel.OUT_OF_STOCK }
    val bgColor = if (hasOut) AlertRedSoft else KiranaAmberSoft
    val borderColor = if (hasOut) AlertRed else KiranaAmber
    val iconContainer = if (hasOut) AlertRedContainer else KiranaAmberLight

    KiranaCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("dashboard_low_stock_banner"),
        containerColor = bgColor,
        borderColor = borderColor,
        borderWidth = 1.5.dp,
        onClick = onOpenAlertCenter
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(iconContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.NotificationsActive,
                        contentDescription = "Low-stock alert",
                        tint = borderColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Low-Stock Alert (${alerts.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = borderColor
                    )
                    Text(
                        text = buildLowStockSummaryLine(alerts),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("dismiss_low_stock_banner")
            ) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Dismiss low-stock alert banner",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        alerts.take(3).forEach { alert ->
            val p = alert.product
            val tagColor = if (alert.level == StockAlertLevel.OUT_OF_STOCK) AlertRed else KiranaAmber
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = p.name,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "${formatQty(p.stockQty)} / Min ${formatQty(alert.threshold)} ${p.unit}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    fontWeight = FontWeight.Bold,
                    color = tagColor
                )
            }
        }

        if (alerts.size > 3) {
            Text(
                text = "+${alerts.size - 3} more items need restocking",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp)
            )
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onViewLowStock,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("banner_view_low_stock_button"),
                colors = ButtonDefaults.buttonColors(containerColor = borderColor)
            ) {
                Text("View Low Stock", maxLines = 1)
            }
            OutlinedButton(
                onClick = if (hasNotificationPermission) onOpenAlertCenter else onRequestPermission,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("banner_manage_alerts_button")
            ) {
                Text(
                    text = if (hasNotificationPermission) "Restock & Rules" else "Allow Alerts",
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun LowStockAlertCenterDialog(
    alerts: List<LowStockItemAlert>,
    settings: LowStockSettings,
    hasNotificationPermission: Boolean,
    onRequestPermission: () -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onSaveDefaultThreshold: (Double) -> Unit,
    onApplyThresholdToAll: (Double) -> Unit,
    onSendTestNotification: () -> Unit,
    onQuickRestock: (Product) -> Unit,
    onViewLowStockInProducts: () -> Unit,
    onDismiss: () -> Unit
) {
    var thresholdInput by remember(settings.defaultLowStockThreshold) {
        mutableStateOf(formatQty(settings.defaultLowStockThreshold))
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(22.dp),
            color = PureWhite
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (alerts.isNotEmpty()) KiranaAmberLight else KiranaGreenLight),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (settings.notificationsEnabled) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                                contentDescription = null,
                                tint = if (alerts.isNotEmpty()) KiranaAmber else KiranaGreen
                            )
                        }
                        Column {
                            Text(
                                text = "Low-Stock Notifications",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = buildLowStockSummaryLine(alerts),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close notifications")
                    }
                }

                // Notification Toggle & Permission Row
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = KiranaGreenSoft,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, OutlineHairline, RoundedCornerShape(14.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Automatic Stock Alerts",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    "Notify in-app & phone status bar when items hit threshold",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.notificationsEnabled,
                                onCheckedChange = { enabled ->
                                    onToggleNotifications(enabled)
                                    if (enabled && !hasNotificationPermission) {
                                        onRequestPermission()
                                    }
                                },
                                modifier = Modifier.testTag("alert_center_notifications_switch")
                            )
                        }

                        if (!hasNotificationPermission && settings.notificationsEnabled) {
                            OutlinedButton(
                                onClick = onRequestPermission,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("alert_center_permission_button")
                            ) {
                                Text("Allow Android Status-Bar Notifications")
                            }
                        } else if (alerts.isNotEmpty() && settings.notificationsEnabled) {
                            TextButton(
                                onClick = onSendTestNotification,
                                modifier = Modifier.testTag("alert_center_notify_now_button")
                            ) {
                                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Push Status-Bar Alert Now")
                            }
                        }
                    }
                }

                // Threshold Configuration
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, tint = KiranaGreen, modifier = Modifier.size(18.dp))
                        Text("Default Low-Stock Threshold", style = MaterialTheme.typography.titleSmall)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = thresholdInput,
                            onValueChange = { thresholdInput = it },
                            label = { Text("Min Qty") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("global_threshold_input")
                        )
                        OutlinedButton(
                            onClick = {
                                thresholdInput.toDoubleOrNull()?.let(onSaveDefaultThreshold)
                            },
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("save_default_threshold_button")
                        ) {
                            Text("Save Default")
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            thresholdInput.toDoubleOrNull()?.let(onApplyThresholdToAll)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("apply_threshold_all_button")
                    ) {
                        Text("Apply ≤ ${thresholdInput.ifBlank { "5" }} Threshold to All Products")
                    }
                }

                HorizontalDivider(color = OutlineHairline)

                if (alerts.isEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = KiranaGreen)
                        Text(
                            "Great! All products are currently above their configured stock thresholds.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                } else {
                    Text("Items Below Threshold (${alerts.size})", style = MaterialTheme.typography.titleSmall)
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(alerts, key = { it.product.id }) { alert ->
                            val p = alert.product
                            val isOut = alert.level == StockAlertLevel.OUT_OF_STOCK
                            KiranaCard(
                                modifier = Modifier.fillMaxWidth(),
                                containerColor = if (isOut) AlertRedSoft else KiranaAmberSoft,
                                borderColor = if (isOut) AlertRed else KiranaAmber,
                                borderWidth = 1.dp
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = p.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        StockLevelBadge(
                                            level = alert.level,
                                            threshold = alert.threshold,
                                            unit = p.unit
                                        )
                                        Text(
                                            text = "Available: ${formatQty(p.stockQty)} ${p.unit} • Need +${formatQty(alert.deficitQty.coerceAtLeast(1.0))} ${p.unit}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                            color = if (isOut) AlertRed else KiranaAmber,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Button(
                                        onClick = { onQuickRestock(p) },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = KiranaGreen),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("alert_restock_${p.id}")
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Restock")
                                    }
                                }
                            }
                        }
                    }

                    Button(
                        onClick = onViewLowStockInProducts,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("alert_center_view_products_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = KiranaGreen)
                    ) {
                        Text("Open Filtered Low-Stock Inventory")
                    }
                }
            }
        }
    }
}

@Composable
fun StockAdjustDialog(
    product: Product,
    onDismiss: () -> Unit,
    onConfirm: (Double, InventoryChangeType, String) -> Unit
) {
    var mode by remember { mutableStateOf(InventoryChangeType.PURCHASE) }
    var qtyText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Adjust Stock: ${product.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Current Stock: ${formatQty(product.stockQty)} ${product.unit} (Min threshold: ${formatQty(product.lowStockThreshold)})",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        InventoryChangeType.PURCHASE to "Purchase +",
                        InventoryChangeType.ADJUSTMENT_ADD to "Add +",
                        InventoryChangeType.ADJUSTMENT_SUB to "Deduct -"
                    ).forEach { (type, label) ->
                        FilterChip(
                            selected = mode == type,
                            onClick = { mode = type },
                            label = { Text(label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it },
                    label = { Text("Quantity (${product.unit})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("stock_adjust_qty_input")
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Reason / Supplier Note") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val qty = qtyText.toDoubleOrNull()
                    if (qty != null && qty > 0.0) {
                        onConfirm(qty, mode, note)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = KiranaGreen),
                modifier = Modifier.testTag("confirm_stock_adjust_button")
            ) { Text("Update Stock") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
