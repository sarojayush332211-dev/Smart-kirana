package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.Bill
import com.example.data.model.Customer
import com.example.data.model.CustomerType
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.Product
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.KiranaCard
import com.example.ui.components.StockLevelBadge
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedSoft
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.KiranaAmber
import com.example.ui.theme.KiranaAmberSoft
import com.example.ui.theme.KiranaGreen
import com.example.ui.theme.KiranaGreenLight
import com.example.ui.theme.KiranaGreenSoft
import com.example.ui.theme.KiranaTeal
import com.example.ui.theme.OutlineHairline
import com.example.ui.theme.PureWhite
import com.example.ui.theme.WhatsAppGreen
import com.example.ui.viewmodel.BillingDraftState
import com.example.ui.viewmodel.KiranaShopData
import com.example.util.PdfGenerator
import com.example.util.StockAlertLevel
import com.example.util.buildSingleBillWhatsAppMessage
import com.example.util.evaluateProductStockLevel
import com.example.util.formatInr
import com.example.util.formatQty
import com.example.util.openWhatsAppClickToChat
import kotlin.math.roundToLong

@Composable
fun BillingScreen(
    data: KiranaShopData,
    draft: BillingDraftState,
    lastSavedBill: Bill?,
    onSelectCustomerType: (CustomerType) -> Unit,
    onSelectCustomer: (Customer?) -> Unit,
    onWalkInChanged: (String, String) -> Unit,
    onAddProduct: (Product) -> Unit,
    onUpdateQty: (String, Double) -> Unit,
    onRemoveProduct: (String) -> Unit,
    onUpdateCharges: (String, Boolean?, String) -> Unit,
    onUpdatePayment: (PaymentMethod, PaymentStatus, String) -> Unit,
    onOpenScanner: () -> Unit,
    onSaveBill: () -> Unit,
    onDismissSavedBill: () -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val currency = data.settings.currencySymbol.ifBlank { "₹" }
    var productSearch by remember { mutableStateOf("") }
    var customerSearch by remember { mutableStateOf("") }

    val selectedCustomer = remember(data.customers, draft.selectedCustomerId) {
        data.customers.firstOrNull { it.id == draft.selectedCustomerId }
    }

    val filteredCustomers = remember(data.customers, draft.customerType, customerSearch) {
        data.customers.filter { cust ->
            cust.customerType == draft.customerType.name &&
                (customerSearch.isBlank() ||
                    cust.name.contains(customerSearch, true) ||
                    cust.roomNumber.contains(customerSearch, true) ||
                    cust.societyName.contains(customerSearch, true) ||
                    cust.phone.contains(customerSearch, true))
        }.take(6)
    }

    val matchingProducts = remember(data.products, productSearch) {
        if (productSearch.isBlank()) {
            data.products.take(6)
        } else {
            data.products.filter {
                it.name.contains(productSearch, true) || it.barcode.contains(productSearch, true)
            }.take(8)
        }
    }

    val subtotal = draft.cartItems.sumOf { it.lineTotal }
    val discount = (draft.discountText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, subtotal)
    val taxable = (subtotal - discount).coerceAtLeast(0.0)
    val gstEnabled = draft.gstEnabledOverride ?: data.settings.gstEnabled
    val gstPercent = (draft.gstPercentText.toDoubleOrNull() ?: data.settings.defaultGstPercent).coerceIn(0.0, 28.0)
    val gstAmount = if (gstEnabled) ((taxable * gstPercent / 100.0) * 100.0).roundToLong() / 100.0 else 0.0
    val grandTotal = ((taxable + gstAmount) * 100.0).roundToLong() / 100.0

    val paidDisplay = when (draft.paymentStatus) {
        PaymentStatus.PAID -> grandTotal
        PaymentStatus.PENDING -> 0.0
        PaymentStatus.PARTIAL -> (draft.paidAmountText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, grandTotal)
    }
    val pendingDisplay = (grandTotal - paidDisplay).coerceAtLeast(0.0)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("New Bill", style = MaterialTheme.typography.headlineMedium)
                Button(
                    onClick = onOpenScanner,
                    colors = ButtonDefaults.buttonColors(containerColor = KiranaTeal),
                    modifier = Modifier.testTag("billing_scan_barcode_button")
                ) {
                    Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Scan Barcode")
                }
            }
        }

        // Post-Save Bill Banner with PDF / Print / WhatsApp
        if (lastSavedBill != null) {
            item {
                val savedItems = data.billItems.filter { it.billId == lastSavedBill.id }
                KiranaCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = KiranaGreenSoft
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = KiranaGreen)
                            Column {
                                Text(
                                    "Saved ${lastSavedBill.billNumber}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = KiranaGreen
                                )
                                Text(
                                    "${lastSavedBill.customerName} • ${formatInr(lastSavedBill.grandTotal, currency)}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                        TextButton(onClick = onDismissSavedBill) { Text("Done") }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val file = PdfGenerator.generateBillPdf(context, data.settings, lastSavedBill, savedItems)
                                PdfGenerator.openPdf(context, file)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("PDF")
                        }
                        OutlinedButton(
                            onClick = {
                                val file = PdfGenerator.generateBillPdf(context, data.settings, lastSavedBill, savedItems)
                                PdfGenerator.printPdf(context, file, "Bill ${lastSavedBill.billNumber}")
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Print")
                        }
                        Button(
                            onClick = {
                                val msg = buildSingleBillWhatsAppMessage(data.settings, lastSavedBill, savedItems)
                                openWhatsAppClickToChat(context, lastSavedBill.customerPhone, msg)
                                    .onFailure { onMessage(it.message ?: "No valid mobile number.") }
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Share")
                        }
                    }
                }
            }
        }

        // 1. Customer Type & Selection
        item {
            KiranaCard(modifier = Modifier.fillMaxWidth()) {
                Text("1. Customer", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CustomerType.entries.forEach { type ->
                        FilterChip(
                            selected = draft.customerType == type,
                            onClick = { onSelectCustomerType(type) },
                            label = { Text(type.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = KiranaGreenLight,
                                selectedLabelColor = KiranaGreen
                            )
                        )
                    }
                }

                if (selectedCustomer != null) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(selectedCustomer.name, style = MaterialTheme.typography.titleSmall, color = KiranaGreen)
                            val desc = if (selectedCustomer.societyName.isNotBlank()) {
                                "${selectedCustomer.societyName} • Room ${selectedCustomer.buildingName} ${selectedCustomer.roomNumber} • Udhaar: ${formatInr(selectedCustomer.pendingUdhaar, currency)}"
                            } else {
                                "${selectedCustomer.phone.ifBlank { "No phone" }} • Udhaar: ${formatInr(selectedCustomer.pendingUdhaar, currency)}"
                            }
                            Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { onSelectCustomer(null) }) { Text("Change") }
                    }
                } else {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = customerSearch,
                        onValueChange = { customerSearch = it },
                        label = {
                            Text(
                                if (draft.customerType == CustomerType.SOCIETY) "Search society, room no, or name"
                                else "Search saved customer or leave blank for walk-in"
                            )
                        },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (filteredCustomers.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        filteredCustomers.forEach { cust ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onSelectCustomer(cust)
                                        customerSearch = ""
                                    }
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(cust.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    val sub = if (cust.societyName.isNotBlank()) {
                                        "${cust.societyName} • Room ${cust.buildingName} ${cust.roomNumber}".trim()
                                    } else {
                                        cust.phone.ifBlank { "Normal customer" }
                                    }
                                    Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text("Select", style = MaterialTheme.typography.labelMedium, color = KiranaGreen)
                            }
                            HorizontalDivider(color = OutlineHairline)
                        }
                    }
                    if (draft.customerType == CustomerType.NORMAL) {
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = draft.walkInName,
                                onValueChange = { onWalkInChanged(it, draft.walkInPhone) },
                                label = { Text("Walk-in Name (Optional)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = draft.walkInPhone,
                                onValueChange = { onWalkInChanged(draft.walkInName, it) },
                                label = { Text("Mobile (Optional)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // 2. Add Products by Search
        item {
            KiranaCard(modifier = Modifier.fillMaxWidth()) {
                Text("2. Add Products", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = productSearch,
                    onValueChange = { productSearch = it },
                    label = { Text("Search product by name or barcode") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("billing_product_search")
                )
                Spacer(Modifier.height(8.dp))
                if (matchingProducts.isEmpty()) {
                    Text(
                        "No products found. Add products in the Products tab or scan a new barcode.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    matchingProducts.forEach { prod ->
                        val stockLevel = evaluateProductStockLevel(prod)
                        val isOut = stockLevel == StockAlertLevel.OUT_OF_STOCK
                        val isLow = stockLevel == StockAlertLevel.LOW_STOCK
                        val isFlagged = stockLevel != StockAlertLevel.NORMAL
                        val rowBg = when (stockLevel) {
                            StockAlertLevel.OUT_OF_STOCK -> AlertRedSoft
                            StockAlertLevel.LOW_STOCK -> KiranaAmberSoft
                            StockAlertLevel.NORMAL -> PureWhite
                        }
                        val rowBorder = when (stockLevel) {
                            StockAlertLevel.OUT_OF_STOCK -> AlertRed
                            StockAlertLevel.LOW_STOCK -> KiranaAmber
                            StockAlertLevel.NORMAL -> OutlineHairline
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(rowBg)
                                .then(
                                    if (isFlagged) Modifier.border(1.dp, rowBorder, RoundedCornerShape(10.dp))
                                    else Modifier
                                )
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(prod.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                if (isFlagged) {
                                    StockLevelBadge(
                                        level = stockLevel,
                                        threshold = prod.lowStockThreshold,
                                        unit = prod.unit
                                    )
                                }
                                Text(
                                    "${formatInr(prod.sellingPrice, currency)} / ${prod.unit} • Stock: ${formatQty(prod.stockQty)} (Min ${formatQty(prod.lowStockThreshold)})",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = if (isFlagged) FontWeight.SemiBold else FontWeight.Normal,
                                    color = when {
                                        isOut -> AlertRed
                                        isLow -> KiranaAmber
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = { onAddProduct(prod) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = KiranaGreen),
                                modifier = Modifier.height(38.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add")
                            }
                        }
                        HorizontalDivider(color = OutlineHairline)
                    }
                }
            }
        }

        // 3. Cart Items
        item {
            Text("3. Bill Items (${draft.cartItems.size})", style = MaterialTheme.typography.titleMedium)
        }

        if (draft.cartItems.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Rounded.QrCodeScanner,
                    title = "Cart is Empty",
                    subtitle = "Search products above or tap Scan Barcode to add items to this bill."
                )
            }
        } else {
            items(draft.cartItems, key = { it.product.id }) { cartItem ->
                val postSaleQty = cartItem.product.stockQty - cartItem.quantity
                val postSaleLevel = evaluateProductStockLevel(cartItem.product.copy(stockQty = postSaleQty))
                val isCartFlagged = postSaleLevel != StockAlertLevel.NORMAL
                KiranaCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = when (postSaleLevel) {
                        StockAlertLevel.OUT_OF_STOCK -> AlertRedSoft
                        StockAlertLevel.LOW_STOCK -> KiranaAmberSoft
                        StockAlertLevel.NORMAL -> PureWhite
                    },
                    borderColor = when (postSaleLevel) {
                        StockAlertLevel.OUT_OF_STOCK -> AlertRed
                        StockAlertLevel.LOW_STOCK -> KiranaAmber
                        StockAlertLevel.NORMAL -> OutlineHairline
                    },
                    borderWidth = if (isCartFlagged) 1.5.dp else 1.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cartItem.product.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${formatInr(cartItem.product.sellingPrice, currency)} / ${cartItem.product.unit}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (isCartFlagged) {
                                Text(
                                    text = if (postSaleQty <= 0.0) {
                                        "Alert: Will be out of stock (${formatQty(postSaleQty)} left)"
                                    } else {
                                        "Low-stock alert: ${formatQty(postSaleQty)} ${cartItem.product.unit} left (Min ${formatQty(cartItem.product.lowStockThreshold)})"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (postSaleLevel == StockAlertLevel.OUT_OF_STOCK) AlertRed else KiranaAmber
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { onUpdateQty(cartItem.product.id, cartItem.quantity - 1.0) }) {
                                Icon(Icons.Rounded.RemoveCircleOutline, contentDescription = "Decrease quantity", tint = KiranaGreen)
                            }
                            Text(
                                formatQty(cartItem.quantity),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily)
                            )
                            IconButton(onClick = { onUpdateQty(cartItem.product.id, cartItem.quantity + 1.0) }) {
                                Icon(Icons.Rounded.AddCircleOutline, contentDescription = "Increase quantity", tint = KiranaGreen)
                            }
                            IconButton(onClick = { onRemoveProduct(cartItem.product.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove item", tint = AlertRed)
                            }
                        }
                        Text(
                            formatInr(cartItem.lineTotal, currency),
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // 4. Discount, GST, Payment Method & Save Bill
            item {
                KiranaCard(modifier = Modifier.fillMaxWidth()) {
                    Text("4. Summary & Payment", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))

                    OutlinedTextField(
                        value = draft.discountText,
                        onValueChange = { onUpdateCharges(it, draft.gstEnabledOverride, draft.gstPercentText) },
                        label = { Text("Discount ($currency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Apply GST", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = gstEnabled,
                            onCheckedChange = { onUpdateCharges(draft.discountText, it, draft.gstPercentText) }
                        )
                    }
                    if (gstEnabled) {
                        OutlinedTextField(
                            value = draft.gstPercentText.ifBlank { formatQty(data.settings.defaultGstPercent) },
                            onValueChange = { onUpdateCharges(draft.discountText, true, it) },
                            label = { Text("GST %") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = OutlineHairline)
                    Spacer(Modifier.height(10.dp))

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Subtotal", style = MaterialTheme.typography.bodyMedium)
                        Text(formatInr(subtotal, currency), style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily))
                    }
                    if (discount > 0.0) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Discount", style = MaterialTheme.typography.bodyMedium)
                            Text("-${formatInr(discount, currency)}", style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily))
                        }
                    }
                    if (gstAmount > 0.0) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("GST (${formatQty(gstPercent)}%)", style = MaterialTheme.typography.bodyMedium)
                            Text(formatInr(gstAmount, currency), style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily))
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Grand Total", style = MaterialTheme.typography.titleLarge)
                        Text(
                            formatInr(grandTotal, currency),
                            style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = KiranaGreen,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    Text("Payment Method", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PaymentMethod.entries.forEach { method ->
                            FilterChip(
                                selected = draft.paymentMethod == method,
                                onClick = { onUpdatePayment(method, draft.paymentStatus, draft.paidAmountText) },
                                label = { Text(method.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = KiranaGreenLight,
                                    selectedLabelColor = KiranaGreen
                                )
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Text("Payment Status", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PaymentStatus.entries.forEach { status ->
                            FilterChip(
                                selected = draft.paymentStatus == status,
                                onClick = { onUpdatePayment(draft.paymentMethod, status, draft.paidAmountText) },
                                label = { Text(status.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = KiranaGreenLight,
                                    selectedLabelColor = KiranaGreen
                                )
                            )
                        }
                    }

                    if (draft.paymentStatus == PaymentStatus.PARTIAL) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = draft.paidAmountText,
                            onValueChange = { onUpdatePayment(draft.paymentMethod, PaymentStatus.PARTIAL, it) },
                            label = { Text("Amount Paid Now ($currency)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (pendingDisplay > 0.0) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Remaining Udhaar: ${formatInr(pendingDisplay, currency)}",
                            style = MaterialTheme.typography.titleSmall,
                            color = AlertRed
                        )
                    }

                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = onSaveBill,
                        enabled = !draft.isSaving && draft.cartItems.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("save_bill_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = KiranaGreen)
                    ) {
                        if (draft.isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text("Save Bill (${formatInr(grandTotal, currency)})", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}
