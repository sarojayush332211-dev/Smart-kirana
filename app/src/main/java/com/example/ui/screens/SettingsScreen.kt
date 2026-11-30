package com.example.ui.screens

import android.Manifest
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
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
import coil.compose.AsyncImage
import com.example.data.model.InvoiceFormat
import com.example.data.model.ShopSettings
import com.example.data.preferences.LowStockSettings
import com.example.ui.components.KiranaCard
import com.example.ui.theme.AlertRed
import com.example.ui.theme.KiranaAmber
import com.example.ui.theme.KiranaGreen
import com.example.ui.theme.KiranaGreenLight
import com.example.ui.theme.OutlineHairline
import com.example.ui.theme.PureWhite
import com.example.util.LowStockNotifier
import com.example.util.PdfGenerator
import com.example.util.formatQty
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: ShopSettings,
    lowStockSettings: LowStockSettings = LowStockSettings(),
    onToggleLowStockNotifications: (Boolean) -> Unit = {},
    onSaveDefaultLowStockThreshold: (Double) -> Unit = {},
    onApplyThresholdToAllProducts: (Double) -> Unit = {},
    onSaveSettings: (ShopSettings) -> Unit,
    onExportBackup: () -> File?,
    onSignOut: () -> Unit,
    onBack: () -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var shopName by remember(settings) { mutableStateOf(settings.shopName) }
    var shopAddress by remember(settings) { mutableStateOf(settings.shopAddress) }
    var shopPhone by remember(settings) { mutableStateOf(settings.shopPhone) }
    var shopLogoUri by remember(settings) { mutableStateOf(settings.shopLogoUri) }
    var gstEnabled by remember(settings) { mutableStateOf(settings.gstEnabled) }
    var gstPercent by remember(settings) { mutableStateOf(formatQty(settings.defaultGstPercent)) }
    var invoicePrefix by remember(settings) { mutableStateOf(settings.invoicePrefix) }
    var invoiceFormat by remember(settings) { mutableStateOf(InvoiceFormat.fromRaw(settings.invoiceFormat)) }
    var currencySymbol by remember(settings) { mutableStateOf(settings.currencySymbol.ifBlank { "₹" }) }
    var language by remember(settings) { mutableStateOf(settings.defaultLanguage.ifBlank { "English" }) }
    var allowNegativeStock by remember(settings) { mutableStateOf(settings.allowNegativeStock) }
    var supportPhone1 by remember(settings) { mutableStateOf(settings.supportPhonePrimary) }
    var supportPhone2 by remember(settings) { mutableStateOf(settings.supportPhoneSecondary) }
    var supportEmail by remember(settings) { mutableStateOf(settings.supportEmail) }
    var defaultThresholdInput by remember(lowStockSettings.defaultLowStockThreshold) {
        mutableStateOf(formatQty(lowStockSettings.defaultLowStockThreshold))
    }
    var hasNotifPermission by remember {
        mutableStateOf(LowStockNotifier.hasNotificationPermission(context))
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted || LowStockNotifier.hasNotificationPermission(context)
    }

    val logoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) shopLogoUri = uri.toString()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Shop Settings & Support") },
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
                KiranaCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Shop Profile", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (shopLogoUri.isNotBlank()) {
                            AsyncImage(
                                model = shopLogoUri,
                                contentDescription = "Shop Logo",
                                modifier = Modifier
                                    .size(58.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(1.dp, OutlineHairline, RoundedCornerShape(12.dp)),
                                contentScale = ContentScale.Crop
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                        ) {
                            Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (shopLogoUri.isBlank()) "Select Shop Logo" else "Change Logo")
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = shopName,
                        onValueChange = { shopName = it },
                        label = { Text("Shop Name *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = shopAddress,
                        onValueChange = { shopAddress = it },
                        label = { Text("Shop Address") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = shopPhone,
                        onValueChange = { shopPhone = it },
                        label = { Text("Shop Mobile Number") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item {
                KiranaCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Billing, GST & Inventory Rules", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Enable GST by Default")
                        Switch(checked = gstEnabled, onCheckedChange = { gstEnabled = it })
                    }
                    if (gstEnabled) {
                        OutlinedTextField(
                            value = gstPercent,
                            onValueChange = { gstPercent = it },
                            label = { Text("Default GST %") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = invoicePrefix,
                            onValueChange = { invoicePrefix = it },
                            label = { Text("Bill Prefix") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = currencySymbol,
                            onValueChange = { currencySymbol = it },
                            label = { Text("Currency") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Invoice Format", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        InvoiceFormat.entries.forEach { fmt ->
                            FilterChip(
                                selected = invoiceFormat == fmt,
                                onClick = { invoiceFormat = fmt },
                                label = { Text(fmt.label) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = KiranaGreenLight)
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Default Language", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("English", "Hindi", "Gujarati", "Marathi").forEach { lang ->
                            FilterChip(
                                selected = language == lang,
                                onClick = { language = lang },
                                label = { Text(lang) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = KiranaGreenLight)
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Allow Negative Stock", style = MaterialTheme.typography.bodyMedium)
                            Text("Keep OFF to prevent billing out-of-stock items", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = allowNegativeStock, onCheckedChange = { allowNegativeStock = it })
                    }
                }
            }

            item {
                KiranaCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = KiranaAmber)
                        Text("Low-Stock Alerts & Thresholds", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Low-Stock Notifications", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Highlight items below threshold & send status-bar alerts",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = lowStockSettings.notificationsEnabled,
                            onCheckedChange = { enabled ->
                                onToggleLowStockNotifications(enabled)
                                if (enabled && !hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            modifier = Modifier.testTag("settings_low_stock_notif_switch")
                        )
                    }
                    if (!hasNotifPermission && lowStockSettings.notificationsEnabled) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_allow_notifications_button")
                        ) {
                            Text("Grant Android Notification Permission")
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = defaultThresholdInput,
                            onValueChange = { defaultThresholdInput = it },
                            label = { Text("Default Min Threshold") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_default_threshold_input")
                        )
                        OutlinedButton(
                            onClick = {
                                val parsed = defaultThresholdInput.toDoubleOrNull()
                                if (parsed != null && parsed >= 0.0) {
                                    onSaveDefaultLowStockThreshold(parsed)
                                } else {
                                    onMessage("Enter a valid non-negative quantity.")
                                }
                            },
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("settings_save_threshold_button")
                        ) {
                            Text("Save")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            val parsed = defaultThresholdInput.toDoubleOrNull()
                            if (parsed != null && parsed >= 0.0) {
                                onApplyThresholdToAllProducts(parsed)
                            } else {
                                onMessage("Enter a valid non-negative quantity.")
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_apply_threshold_all_button")
                    ) {
                        Text("Apply ≤ ${defaultThresholdInput.ifBlank { "5" }} Threshold to All Products")
                    }
                }
            }

            item {
                KiranaCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.SupportAgent, contentDescription = null, tint = KiranaGreen)
                        Text("Support & Editable Contact Numbers", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = supportPhone1,
                        onValueChange = { supportPhone1 = it },
                        label = { Text("Primary Support Phone") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = supportPhone2,
                        onValueChange = { supportPhone2 = it },
                        label = { Text("Secondary Support Phone") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = supportEmail,
                        onValueChange = { supportEmail = it },
                        label = { Text("Support Email") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item {
                Button(
                    onClick = {
                        onSaveSettings(
                            settings.copy(
                                shopName = shopName.trim().ifEmpty { "Smart Kirana Store" },
                                shopAddress = shopAddress.trim(),
                                shopPhone = shopPhone.trim(),
                                shopLogoUri = shopLogoUri,
                                gstEnabled = gstEnabled,
                                defaultGstPercent = gstPercent.toDoubleOrNull()?.coerceIn(0.0, 28.0) ?: 5.0,
                                invoicePrefix = invoicePrefix.trim().ifEmpty { "SKM" },
                                invoiceFormat = invoiceFormat.name,
                                currencySymbol = currencySymbol.trim().ifEmpty { "₹" },
                                defaultLanguage = language,
                                allowNegativeStock = allowNegativeStock,
                                supportPhonePrimary = supportPhone1.trim(),
                                supportPhoneSecondary = supportPhone2.trim(),
                                supportEmail = supportEmail.trim()
                            )
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = KiranaGreen)
                ) {
                    Text("Save Shop Settings", fontWeight = FontWeight.Bold)
                }
            }

            item {
                KiranaCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Backup, Data Export & Account", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            val file = onExportBackup()
                            if (file != null) {
                                PdfGenerator.shareFile(context, file, "application/json", "Export Smart Kirana Backup")
                            } else {
                                onMessage("Store data is still loading.")
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Export Complete JSON Backup")
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AlertRed)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Sign Out of Shop Account")
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}
