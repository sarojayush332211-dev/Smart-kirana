package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.util.Log
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.Category
import com.example.data.model.Product
import com.example.ui.components.KiranaCard
import com.example.ui.components.ProductFormDialog
import com.example.ui.components.StockLevelBadge
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedSoft
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.KiranaAmber
import com.example.ui.theme.KiranaAmberSoft
import com.example.ui.theme.KiranaGreen
import com.example.ui.theme.KiranaGreenLight
import com.example.ui.theme.KiranaGreenSoft
import com.example.ui.theme.PureWhite
import com.example.util.StockAlertLevel
import com.example.util.evaluateProductStockLevel
import com.example.util.formatInr
import com.example.util.formatQty
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BarcodeScannerScreen(
    products: List<Product>,
    categories: List<Category>,
    currencySymbol: String,
    defaultLowStockThreshold: Double = 5.0,
    onAddToBill: (Product, Double) -> Unit,
    onSaveNewProduct: (Product, onSaved: (String) -> Unit) -> Unit,
    onGoToBilling: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    var isScanningActive by remember { mutableStateOf(hasCameraPermission) }
    var lastScannedBarcode by remember { mutableStateOf<String?>(null) }
    var manualBarcode by remember { mutableStateOf("") }
    var matchedProduct by remember { mutableStateOf<Product?>(null) }
    var quantityText by remember { mutableStateOf("1") }
    var showAddUnknownProductDialog by remember { mutableStateOf<String?>(null) }

    fun handleDetectedBarcode(rawCode: String) {
        val code = rawCode.trim()
        if (code.isEmpty()) return
        // Duplicate scan guard during a single scan session
        if (code == lastScannedBarcode && (matchedProduct != null || showAddUnknownProductDialog != null)) {
            return
        }
        lastScannedBarcode = code
        isScanningActive = false // Pause scanning once an item is captured until "Scan Again"
        val found = products.firstOrNull { it.barcode.equals(code, ignoreCase = true) }
        if (found != null) {
            matchedProduct = found
            quantityText = "1"
            showAddUnknownProductDialog = null
        } else {
            // UNKNOWN BARCODE WORKFLOW: automatically open Add Product form with barcode prefilled
            matchedProduct = null
            showAddUnknownProductDialog = code
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Barcode Scanner") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    Button(
                        onClick = onGoToBilling,
                        colors = ButtonDefaults.buttonColors(containerColor = KiranaGreen),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Text("View Bill")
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
            // Camera Preview Card
            item {
                KiranaCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Supported: EAN-13, EAN-8, UPC-A, UPC-E, Code 128",
                        style = MaterialTheme.typography.labelMedium,
                        color = KiranaGreen
                    )
                    Spacer(Modifier.height(10.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(250.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            !hasCameraPermission -> {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(16.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.CameraAlt,
                                        contentDescription = null,
                                        tint = KiranaGreen,
                                        modifier = Modifier.size(40.dp)
                                    )
                                    Text(
                                        "Camera permission is required to scan product barcodes.",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Button(
                                        onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                                        colors = ButtonDefaults.buttonColors(containerColor = KiranaGreen),
                                        modifier = Modifier.testTag("grant_camera_button")
                                    ) {
                                        Text("Allow Rear Camera")
                                    }
                                }
                            }
                            isScanningActive -> {
                                RearCameraBarcodePreview(
                                    onBarcodeDetected = { code -> handleDetectedBarcode(code) }
                                )
                                // Scanner targeting reticle
                                Box(
                                    modifier = Modifier
                                        .size(width = 230.dp, height = 110.dp)
                                        .border(2.dp, KiranaGreen, RoundedCornerShape(12.dp))
                                )
                            }
                            else -> {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.QrCodeScanner,
                                        contentDescription = null,
                                        tint = KiranaGreen,
                                        modifier = Modifier.size(44.dp)
                                    )
                                    Text(
                                        if (lastScannedBarcode != null) "Scanned: $lastScannedBarcode" else "Scanner Paused",
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                if (!hasCameraPermission) {
                                    permissionLauncher.launch(Manifest.permission.CAMERA)
                                } else {
                                    lastScannedBarcode = null
                                    matchedProduct = null
                                    isScanningActive = true
                                }
                            },
                            enabled = !isScanningActive,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("start_scanner_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = KiranaGreen)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Start")
                        }
                        OutlinedButton(
                            onClick = { isScanningActive = false },
                            enabled = isScanningActive,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("stop_scanner_button")
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Stop")
                        }
                        OutlinedButton(
                            onClick = {
                                lastScannedBarcode = null
                                matchedProduct = null
                                if (hasCameraPermission) {
                                    isScanningActive = true
                                } else {
                                    permissionLauncher.launch(Manifest.permission.CAMERA)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("scan_again_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Again")
                        }
                    }
                }
            }

            // Manual Barcode Entry (Also helpful on emulators or damaged labels)
            item {
                KiranaCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Manual Barcode Entry", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = manualBarcode,
                            onValueChange = { manualBarcode = it },
                            label = { Text("Enter barcode number") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("manual_barcode_input")
                        )
                        Button(
                            onClick = {
                                val code = manualBarcode.trim()
                                if (code.isNotEmpty()) {
                                    lastScannedBarcode = null
                                    handleDetectedBarcode(code)
                                }
                            },
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("manual_barcode_lookup_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = KiranaGreen)
                        ) {
                            Icon(Icons.Rounded.Search, contentDescription = "Lookup barcode")
                        }
                    }
                }
            }

            // Matched Product Card (Database trusted price lookup + Quantity + Add to Bill)
            matchedProduct?.let { prod ->
                item {
                    val qty = quantityText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                    val lineTotal = prod.sellingPrice * qty
                    val stockLevel = evaluateProductStockLevel(prod)
                    KiranaCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = when (stockLevel) {
                            StockAlertLevel.OUT_OF_STOCK -> AlertRedSoft
                            StockAlertLevel.LOW_STOCK -> KiranaAmberSoft
                            StockAlertLevel.NORMAL -> KiranaGreenSoft
                        },
                        borderColor = when (stockLevel) {
                            StockAlertLevel.OUT_OF_STOCK -> AlertRed
                            StockAlertLevel.LOW_STOCK -> KiranaAmber
                            StockAlertLevel.NORMAL -> KiranaGreen
                        },
                        borderWidth = if (stockLevel != StockAlertLevel.NORMAL) 1.5.dp else 1.dp
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("PRODUCT FOUND", style = MaterialTheme.typography.labelSmall, color = KiranaGreen, fontWeight = FontWeight.Bold)
                                Text(prod.name, style = MaterialTheme.typography.titleLarge)
                                Text(
                                    "Barcode: ${prod.barcode} • ${prod.categoryName}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(KiranaGreenLight)
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    "${formatInr(prod.sellingPrice, currencySymbol)} / ${prod.unit}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = KiranaGreen,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        if (stockLevel != StockAlertLevel.NORMAL) {
                            Spacer(Modifier.height(8.dp))
                            StockLevelBadge(
                                level = stockLevel,
                                threshold = prod.lowStockThreshold,
                                unit = prod.unit
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Available Stock: ${formatQty(prod.stockQty)} / Min ${formatQty(prod.lowStockThreshold)} ${prod.unit}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (stockLevel != StockAlertLevel.NORMAL) FontWeight.Bold else FontWeight.Normal,
                            color = when (stockLevel) {
                                StockAlertLevel.OUT_OF_STOCK -> AlertRed
                                StockAlertLevel.LOW_STOCK -> KiranaAmber
                                StockAlertLevel.NORMAL -> MaterialTheme.colorScheme.onSurface
                            }
                        )
                        Spacer(Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = quantityText,
                                onValueChange = { quantityText = it },
                                label = { Text("Quantity (${prod.unit})") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("scanned_qty_input")
                            )
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Item Total", style = MaterialTheme.typography.labelSmall)
                                Text(
                                    formatInr(lineTotal, currencySymbol),
                                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = KiranaGreen,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    if (qty > 0.0) {
                                        onAddToBill(prod, qty)
                                        matchedProduct = null
                                        lastScannedBarcode = null
                                    }
                                },
                                enabled = qty > 0.0,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("add_scanned_to_bill_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = KiranaGreen)
                            ) {
                                Icon(Icons.Rounded.AddShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Add to Bill")
                            }
                        }
                    }
                }
            }
        }
    }

    // Unknown Barcode Workflow: automatically open Add Product form with barcode prefilled
    showAddUnknownProductDialog?.let { unknownCode ->
        ProductFormDialog(
            initialProduct = null,
            prefilledBarcode = unknownCode,
            categories = categories,
            defaultLowStockThreshold = defaultLowStockThreshold,
            onDismiss = { showAddUnknownProductDialog = null },
            onSave = { newProd ->
                onSaveNewProduct(newProd) { savedId ->
                    showAddUnknownProductDialog = null
                    matchedProduct = newProd.copy(id = savedId)
                    quantityText = "1"
                }
            }
        )
    }
}

@OptIn(ExperimentalGetImage::class)
@Composable
private fun RearCameraBarcodePreview(
    onBarcodeDetected: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val executor = remember { Executors.newSingleThreadExecutor() }
    val scanner = remember {
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(
                Barcode.FORMAT_EAN_13,
                Barcode.FORMAT_EAN_8,
                Barcode.FORMAT_UPC_A,
                Barcode.FORMAT_UPC_E,
                Barcode.FORMAT_CODE_128
            )
            .build()
        BarcodeScanning.getClient(options)
    }

    DisposableEffect(Unit) {
        onDispose {
            scanner.close()
            executor.shutdown()
        }
    }

    AndroidView(
        factory = { ctx ->
            val previewView = PreviewView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                scaleType = PreviewView.ScaleType.FILL_CENTER
            }
            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
            cameraProviderFuture.addListener({
                try {
                    val cameraProvider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    val imageAnalysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                    imageAnalysis.setAnalyzer(executor) { imageProxy ->
                        val mediaImage = imageProxy.image
                        if (mediaImage != null) {
                            val inputImage = InputImage.fromMediaImage(
                                mediaImage,
                                imageProxy.imageInfo.rotationDegrees
                            )
                            scanner.process(inputImage)
                                .addOnSuccessListener { barcodes ->
                                    val code = barcodes.firstOrNull()?.rawValue
                                    if (!code.isNullOrBlank()) {
                                        onBarcodeDetected(code)
                                    }
                                }
                                .addOnCompleteListener {
                                    imageProxy.close()
                                }
                        } else {
                            imageProxy.close()
                        }
                    }
                    val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        cameraSelector,
                        preview,
                        imageAnalysis
                    )
                } catch (e: Exception) {
                    Log.e("BarcodeScanner", "CameraX bind failed", e)
                }
            }, ContextCompat.getMainExecutor(ctx))
            previewView
        },
        modifier = Modifier.fillMaxSize()
    )
}
