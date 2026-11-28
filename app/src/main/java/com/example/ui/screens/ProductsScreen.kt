package com.example.ui.screens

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
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.KiranaCard
import com.example.ui.components.ProductFormDialog
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.KiranaGreen
import com.example.ui.theme.KiranaGreenLight
import com.example.ui.theme.OutlineHairline
import com.example.ui.theme.PureWhite
import com.example.ui.viewmodel.KiranaShopData
import com.example.util.formatDateTime
import com.example.util.formatInr
import com.example.util.formatQty

@Composable
fun ProductsScreen(
    data: KiranaShopData,
    openAddImmediately: Boolean,
    onConsumeOpenAdd: () -> Unit,
    onOpenScanner: () -> Unit,
    onSaveProduct: (Product) -> Unit,
    onDeleteProduct: (String) -> Unit,
    onAdjustStock: (String, Double, InventoryChangeType, String) -> Unit,
    onSaveCategory: (String) -> Unit,
    onAddToBill: (Product) -> Unit
) {
    val currency = data.settings.currencySymbol.ifBlank { "₹" }
    var search by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("ALL") }
    var onlyLowStock by remember { mutableStateOf(false) }

    var showProductForm by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var detailProduct by remember { mutableStateOf<Product?>(null) }
    var adjustProduct by remember { mutableStateOf<Product?>(null) }
    var deleteProductTarget by remember { mutableStateOf<Product?>(null) }
    var showAddCategoryDialog by remember { mutableStateOf(false) }

    LaunchedEffect(openAddImmediately) {
        if (openAddImmediately) {
            editingProduct = null
            showProductForm = true
            onConsumeOpenAdd()
        }
    }

    val lowStockCount = remember(data.products) {
        data.products.count { it.stockQty <= it.lowStockThreshold }
    }

    val filteredProducts = remember(data.products, search, selectedCategory, onlyLowStock) {
        data.products.filter { prod ->
            val matchSearch = search.isBlank() ||
                prod.name.contains(search, true) ||
                prod.barcode.contains(search, true)
            val matchCat = selectedCategory == "ALL" || prod.categoryName == selectedCategory
            val matchLow = !onlyLowStock || prod.stockQty <= prod.lowStockThreshold
            matchSearch && matchCat && matchLow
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
                            )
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
                    val isLow = prod.stockQty <= prod.lowStockThreshold
                    KiranaCard(
                        modifier = Modifier.fillMaxWidth(),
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
                                        .border(1.dp, OutlineHairline, RoundedCornerShape(12.dp)),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (isLow) AlertRedContainer else KiranaGreenLight),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.Inventory2,
                                        contentDescription = null,
                                        tint = if (isLow) AlertRed else KiranaGreen
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(prod.name, style = MaterialTheme.typography.titleMedium)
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
                                        "Stock: ${formatQty(prod.stockQty)} ${prod.unit}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isLow) AlertRed else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            IconButton(onClick = { onAddToBill(prod) }) {
                                Icon(Icons.Rounded.AddShoppingCart, contentDescription = "Add to bill", tint = KiranaGreen)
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
                    KiranaCard(modifier = Modifier.weight(1f)) {
                        Text("Stock", style = MaterialTheme.typography.labelSmall)
                        Text("${formatQty(product.stockQty)} ${product.unit}", style = MaterialTheme.typography.titleMedium)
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

@Composable
private fun StockAdjustDialog(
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
                    "Current Stock: ${formatQty(product.stockQty)} ${product.unit}",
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
                    modifier = Modifier.fillMaxWidth()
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
                colors = ButtonDefaults.buttonColors(containerColor = KiranaGreen)
            ) { Text("Update Stock") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
