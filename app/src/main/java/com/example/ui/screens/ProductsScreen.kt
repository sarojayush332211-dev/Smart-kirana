package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.model.InventoryChangeType
import com.example.data.model.InventoryTransaction
import com.example.data.model.Product
import com.example.data.preferences.LowStockSettings
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.KiranaCard
import com.example.ui.components.LowStockAlertCenterDialog
import com.example.ui.components.ProductFormDialog
import com.example.ui.components.StockAdjustDialog
import com.example.ui.components.StockLevelBadge
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
import com.example.ui.theme.AlertRedSoft
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.KiranaAmber
import com.example.ui.theme.KiranaAmberLight
import com.example.ui.theme.KiranaAmberSoft
import com.example.ui.theme.KiranaGreen
import com.example.ui.theme.KiranaGreenLight
import com.example.ui.theme.OutlineHairline
import com.example.ui.theme.PureWhite
import com.example.ui.viewmodel.KiranaShopData
import com.example.util.LowStockItemAlert
import com.example.util.LowStockNotifier
import com.example.util.StockAlertLevel
import com.example.util.evaluateProductStockLevel
import com.example.util.formatDateTime
import com.example.util.formatInr
import com.example.util.formatQty
import com.example.util.isProductLowStock

@Composable
fun ProductsScreen(
    data: KiranaShopData,
    openAddImmediately: Boolean,
    onConsumeOpenAdd: () -> Unit,
    openLowStockOnly: Boolean = false,
    onConsumeOpenLowStock: () -> Unit = {},
    lowStockSettings: LowStockSettings = LowStockSettings(),
    lowStockAlerts: List<LowStockItemAlert> = emptyList(),
    onToggleNotifications: (Boolean) -> Unit = {},
    onSaveDefaultThreshold: (Double) -> Unit = {},
    onApplyThresholdToAll: (Double) -> Unit = {},
    onOpenScanner: () -> Unit,
    onSaveProduct: (Product) -> Unit,
    onDeleteProduct: (String) -> Unit,
    onAdjustStock: (String, Double, InventoryChangeType, String) -> Unit,
    onSaveCategory: (String) -> Unit,
    onAddToBill: (Product) -> Unit
) {
    val context = LocalContext.current
    val currency = data.settings.currencySymbol.ifBlank { "₹" }
    var search by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("ALL") }
    var onlyLowStock by remember { mutableStateOf(false) }

    var showProductForm by remember { mutableStateOf(false) }
    var showAlertCenter by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var detailProduct by remember { mutableStateOf<Product?>(null) }
    var adjustProduct by remember { mutableStateOf<Product?>(null) }
    var deleteProductTarget by remember { mutableStateOf<Product?>(null) }
    var showAddCategoryDialog by remember { mutableStateOf(false) }

    var hasNotifPermission by remember {
        mutableStateOf(LowStockNotifier.hasNotificationPermission(context))
    }
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted || LowStockNotifier.hasNotificationPermission(context)
    }

    LaunchedEffect(openAddImmediately) {
        if (openAddImmediately) {
            editingProduct = null
            showProductForm = true
            onConsumeOpenAdd()
        }
    }

    LaunchedEffect(openLowStockOnly) {
        if (openLowStockOnly) {
            onlyLowStock = true
            onConsumeOpenLowStock()
        }
    }

    val lowStockCount = remember(data.products) {
        data.products.count { isProductLowStock(it) }
    }

    val filteredProducts = remember(data.products, search, selectedCategory, onlyLowStock) {
        val base = data.products.filter { prod ->
            val matchSearch = search.isBlank() ||
                prod.name.contains(search, true) ||
                prod.barcode.contains(search, true)
            val matchCat = selectedCategory == "ALL" || prod.categoryName == selectedCategory
            val matchLow = !onlyLowStock || isProductLowStock(prod)
            matchSearch && matchCat && matchLow
        }
        if (onlyLowStock) {
            base.sortedWith(
                compareBy<Product> { prod ->
                    when (evaluateProductStockLevel(prod)) {
                        StockAlertLevel.OUT_OF_STOCK -> 0
                        StockAlertLevel.LOW_STOCK -> 1
                        StockAlertLevel.NORMAL -> 2
                    }
                }.thenBy { it.stockQty }.thenBy { it.name.lowercase() }
            )
        } else {
            base
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingProduct = null
                    showProductForm = true
                },
                containerColor = KiranaGreen,
                contentColor = PureWhite,
                modifier = Modifier.testTag("add_product_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add product")
            }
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
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Products & Inventory", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            "${data.products.size} products • $lowStockCount low stock",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { showAddCategoryDialog = true }) {
                            Text("+ Category")
                        }
                        IconButton(onClick = onOpenScanner) {
                            Icon(Icons.Rounded.QrCodeScanner, contentDescription = "Scan barcode", tint = KiranaGreen)
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    label = { Text("Search by product name or barcode") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("products_search_input")
                )
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = onlyLowStock,
                            onClick = { onlyLowStock = !onlyLowStock },
                            leadingIcon = { Icon(Icons.Rounded.WarningAmber, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Low Stock ($lowStockCount)") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AlertRedContainer,
                                selectedLabelColor = AlertRed
                            ),
                            modifier = Modifier.testTag("products_low_stock_filter_chip")
                        )
                    }
                    item {
                        FilterChip(
                            selected = false,
                            onClick = { showAlertCenter = true },
                            leadingIcon = { Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Threshold ≤ ${formatQty(lowStockSettings.defaultLowStockThreshold)}") },
                            modifier = Modifier.testTag("products_threshold_chip")
                        )
                    }
                    item {
                        FilterChip(
                            selected = selectedCategory == "ALL",
                            onClick = { selectedCategory = "ALL" },
                            label = { Text("All") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = KiranaGreenLight,
                                selectedLabelColor = KiranaGreen
                            )
                        )
                    }
                    items(data.categories, key = { it.id }) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat.name,
                            onClick = { selectedCategory = cat.name },
                            label = { Text(cat.name) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = KiranaGreenLight,
                                selectedLabelColor = KiranaGreen
                            )
                        )
                    }
                }
            }

            if (filteredProducts.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Rounded.Inventory2,
                        title = "No Matching Products",
                        subtitle = "Add your store items with barcode, purchase price, selling price, and stock.",
                        actionLabel = "Add First Product",
                        onAction = {
                            editingProduct = null
                            showProductForm = true
                        }
                    )
                }
            } else {
                items(filteredProducts, key = { it.id }) { prod ->
                    val stockLevel = evaluateProductStockLevel(prod)
                    val isOut = stockLevel == StockAlertLevel.OUT_OF_STOCK
                    val isLow = stockLevel == StockAlertLevel.LOW_STOCK
                    val isFlagged = stockLevel != StockAlertLevel.NORMAL
                    val cardContainer = when (stockLevel) {
                        StockAlertLevel.OUT_OF_STOCK -> AlertRedSoft
                        StockAlertLevel.LOW_STOCK -> KiranaAmberSoft
                        StockAlertLevel.NORMAL -> PureWhite
                    }
                    val cardBorder = when (stockLevel) {
                        StockAlertLevel.OUT_OF_STOCK -> AlertRed
                        StockAlertLevel.LOW_STOCK -> KiranaAmber
                        StockAlertLevel.NORMAL -> OutlineHairline
                    }
                    KiranaCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("product_card_${prod.id}"),
                        containerColor = cardContainer,
                        borderColor = cardBorder,
                        borderWidth = if (isFlagged) 1.5.dp else 1.dp,
                        onClick = { detailProduct = prod }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (prod.imageUri.isNotBlank()) {
                                AsyncImage(
                                    model = prod.imageUri,
                                    contentDescription = prod.name,
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(if (isFlagged) 1.5.dp else 1.dp, cardBorder, RoundedCornerShape(12.dp)),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                val iconBg = when (stockLevel) {
                                    StockAlertLevel.OUT_OF_STOCK -> AlertRedContainer
                                    StockAlertLevel.LOW_STOCK -> KiranaAmberLight
                                    StockAlertLevel.NORMAL -> KiranaGreenLight
                                }
                                val iconFg = when (stockLevel) {
                                    StockAlertLevel.OUT_OF_STOCK -> AlertRed
                                    StockAlertLevel.LOW_STOCK -> KiranaAmber
                                    StockAlertLevel.NORMAL -> KiranaGreen
                                }
                                Box(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(iconBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        if (isFlagged) Icons.Rounded.WarningAmber else Icons.Rounded.Inventory2,
                                        contentDescription = null,
                                        tint = iconFg
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(prod.name, style = MaterialTheme.typography.titleMedium)
                                if (isFlagged) {
                                    StockLevelBadge(
                                        level = stockLevel,
                                        threshold = prod.lowStockThreshold,
                                        unit = prod.unit
                                    )
                                }
                                Text(
                                    "${prod.categoryName}${if (prod.barcode.isNotBlank()) " • ${prod.barcode}" else ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "Sell: ${formatInr(prod.sellingPrice, currency)}/${prod.unit}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = KiranaGreen,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (isFlagged) {
                                            "Stock: ${formatQty(prod.stockQty)} / Min ${formatQty(prod.lowStockThreshold)} ${prod.unit}"
                                        } else {
                                            "Stock: ${formatQty(prod.stockQty)} ${prod.unit}"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isFlagged) FontWeight.Bold else FontWeight.Normal,
                                        color = when {
                                            isOut -> AlertRed
                                            isLow -> KiranaAmber
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }

                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                IconButton(onClick = { onAddToBill(prod) }) {
                                    Icon(Icons.Rounded.AddShoppingCart, contentDescription = "Add to bill", tint = KiranaGreen)
                                }
                                if (isFlagged) {
                                    TextButton(
                                        onClick = { adjustProduct = prod },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier.testTag("restock_product_${prod.id}")
                                    ) {
                                        Text(
                                            "+ Restock",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isOut) AlertRed else KiranaAmber
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showProductForm) {
        ProductFormDialog(
            initialProduct = editingProduct,
            prefilledBarcode = null,
            categories = data.categories,
            defaultLowStockThreshold = lowStockSettings.defaultLowStockThreshold,
            onDismiss = { showProductForm = false },
            onScanBarcodeRequested = {
                showProductForm = false
                onOpenScanner()
            },
            onSave = { prod ->
                onSaveProduct(prod)
                showProductForm = false
            }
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
                LowStockNotifier.postLowStockNotification(context, lowStockAlerts)
            },
            onQuickRestock = { prod ->
                showAlertCenter = false
                adjustProduct = prod
            },
            onViewLowStockInProducts = {
                onlyLowStock = true
                showAlertCenter = false
            },
            onDismiss = { showAlertCenter = false }
        )
    }

    detailProduct?.let { prod ->
        val txList = data.inventoryTransactions.filter { it.productId == prod.id }
        ProductDetailDialog(
            product = prod,
            transactions = txList,
            currencySymbol = currency,
            onDismiss = { detailProduct = null },
            onEdit = {
                detailProduct = null
                editingProduct = prod
                showProductForm = true
            },
            onAdjustStock = {
                detailProduct = null
                adjustProduct = prod
            },
            onDelete = {
                detailProduct = null
                deleteProductTarget = prod
            }
        )
    }

    adjustProduct?.let { prod ->
        StockAdjustDialog(
            product = prod,
            onDismiss = { adjustProduct = null },
            onConfirm = { delta, type, note ->
                onAdjustStock(prod.id, delta, type, note)
                adjustProduct = null
            }
        )
    }

    deleteProductTarget?.let { prod ->
        ConfirmDeleteDialog(
            title = "Delete Product?",
            message = "Remove '${prod.name}' from your store catalog?",
            onConfirm = {
                onDeleteProduct(prod.id)
                deleteProductTarget = null
            },
            onDismiss = { deleteProductTarget = null }
        )
    }

    if (showAddCategoryDialog) {
        var catName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddCategoryDialog = false },
            title = { Text("Add Category") },
            text = {
                OutlinedTextField(
                    value = catName,
                    onValueChange = { catName = it },
                    label = { Text("Category Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (catName.isNotBlank()) {
                            onSaveCategory(catName.trim())
                            showAddCategoryDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = KiranaGreen)
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddCategoryDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ProductDetailDialog(
    product: Product,
    transactions: List<InventoryTransaction>,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onAdjustStock: () -> Unit,
    onDelete: () -> Unit
) {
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
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(product.name, style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "${product.categoryName} • Barcode: ${product.barcode.ifBlank { "None" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KiranaCard(modifier = Modifier.weight(1f)) {
                        Text("Purchase", style = MaterialTheme.typography.labelSmall)
                        Text(formatInr(product.purchasePrice, currencySymbol), style = MaterialTheme.typography.titleMedium)
                    }
                    KiranaCard(modifier = Modifier.weight(1f)) {
                        Text("Selling", style = MaterialTheme.typography.labelSmall)
                        Text(formatInr(product.sellingPrice, currencySymbol), style = MaterialTheme.typography.titleMedium, color = KiranaGreen)
                    }
                    val stockLevel = evaluateProductStockLevel(product)
                    val stockBg = when (stockLevel) {
                        StockAlertLevel.OUT_OF_STOCK -> AlertRedSoft
                        StockAlertLevel.LOW_STOCK -> KiranaAmberSoft
                        StockAlertLevel.NORMAL -> PureWhite
                    }
                    val stockBorder = when (stockLevel) {
                        StockAlertLevel.OUT_OF_STOCK -> AlertRed
                        StockAlertLevel.LOW_STOCK -> KiranaAmber
                        StockAlertLevel.NORMAL -> OutlineHairline
                    }
                    KiranaCard(
                        modifier = Modifier.weight(1f),
                        containerColor = stockBg,
                        borderColor = stockBorder,
                        borderWidth = if (stockLevel != StockAlertLevel.NORMAL) 1.5.dp else 1.dp
                    ) {
                        Text("Stock", style = MaterialTheme.typography.labelSmall)
                        Text(
                            "${formatQty(product.stockQty)} ${product.unit}",
                            style = MaterialTheme.typography.titleMedium,
                            color = when (stockLevel) {
                                StockAlertLevel.OUT_OF_STOCK -> AlertRed
                                StockAlertLevel.LOW_STOCK -> KiranaAmber
                                StockAlertLevel.NORMAL -> MaterialTheme.colorScheme.onSurface
                            },
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Min: ${formatQty(product.lowStockThreshold)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onAdjustStock,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = KiranaGreen)
                    ) {
                        Icon(Icons.Rounded.SwapVert, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Adjust Stock")
                    }
                    OutlinedButton(onClick = onEdit, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Edit")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete product", tint = AlertRed)
                    }
                }

                HorizontalDivider(color = OutlineHairline)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.History, contentDescription = null, tint = KiranaGreen, modifier = Modifier.size(18.dp))
                    Text("Stock Movement History (${transactions.size})", style = MaterialTheme.typography.titleSmall)
                }

                if (transactions.isEmpty()) {
                    Text(
                        "No stock movements recorded yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    transactions.take(15).forEach { tx ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tx.note.ifBlank { tx.changeType }, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                Text(
                                    formatDateTime((tx.createdAt?.seconds ?: 0L) * 1000L),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                "${if (tx.quantityDelta > 0) "+" else ""}${formatQty(tx.quantityDelta)} (${formatQty(tx.stockAfter)})",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = if (tx.quantityDelta >= 0) KiranaGreen else AlertRed,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        HorizontalDivider(color = OutlineHairline)
                    }
                }
            }
        }
    }
}
