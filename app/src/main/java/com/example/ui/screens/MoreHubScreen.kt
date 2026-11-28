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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.example.ui.components.KiranaCard
import com.example.ui.theme.KiranaAmber
import com.example.ui.theme.KiranaGreen
import com.example.ui.theme.KiranaTeal

@Composable
fun MoreHubScreen(
    onOpenCustomers: () -> Unit,
    onOpenUdhaar: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenScanner: () -> Unit,
    onOpenSettings: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Store Tools & Accounts", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Manage customers, udhaar ledger, monthly statements, reports, and shop settings.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            HubRowCard("Customers", "Normal & Society customer accounts", Icons.Rounded.People, KiranaTeal, onOpenCustomers)
        }
        item {
            HubRowCard("Udhaar & Payment Ledger", "Pending balances, settlements & payment receipts", Icons.Rounded.AccountBalanceWallet, KiranaAmber, onOpenUdhaar)
        }
        item {
            HubRowCard("Reports & Monthly Statements", "Daily/weekly/monthly sales, charts & monthly PDF", Icons.Rounded.Assessment, KiranaGreen, onOpenReports)
        }
        item {
            HubRowCard("Barcode Scanner", "Rear camera scanner & manual barcode lookup", Icons.Rounded.QrCodeScanner, KiranaGreen, onOpenScanner)
        }
        item {
            HubRowCard("Shop Settings & Support", "GST, invoice format, support contacts, backup & sign out", Icons.Rounded.Settings, KiranaTeal, onOpenSettings)
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun HubRowCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    KiranaCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(tint.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
        }
    }
}
