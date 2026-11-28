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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.unit.dp
import com.example.data.model.Customer
import com.example.data.model.CustomerType
import com.example.data.model.Society
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.KiranaCard
import com.example.ui.theme.AlertRed
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.KiranaGreen
import com.example.ui.theme.KiranaGreenLight
import com.example.ui.theme.PureWhite
import com.example.ui.viewmodel.KiranaShopData
import com.example.util.formatInr

@Composable
fun CustomersScreen(
    data: KiranaShopData,
    onSaveCustomer: (Customer) -> Unit,
    onDeleteCustomer: (String) -> Unit,
    onOpenCustomerDetail: (String) -> Unit
) {
    val currency = data.settings.currencySymbol.ifBlank { "₹" }
    var search by remember { mutableStateOf("") }
    var filterType by remember { mutableStateOf<CustomerType?>(null) }
    var onlyPending by remember { mutableStateOf(false) }

    var showCustomerDialog by remember { mutableStateOf(false) }
    var editingCustomer by remember { mutableStateOf<Customer?>(null) }
    var deleteTarget by remember { mutableStateOf<Customer?>(null) }

    val filtered = remember(data.customers, search, filterType, onlyPending) {
        data.customers.filter { c ->
            val matchType = filterType == null || c.customerType == filterType!!.name
            val matchPending = !onlyPending || c.pendingUdhaar > 0.0
            val matchSearch = search.isBlank() ||
                c.name.contains(search, true) ||
                c.phone.contains(search, true) ||
                c.societyName.contains(search, true) ||
                c.roomNumber.contains(search, true)
            matchType && matchPending && matchSearch
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingCustomer = null
                    showCustomerDialog = true
                },
                containerColor = KiranaGreen,
                contentColor = PureWhite,
                modifier = Modifier.testTag("add_customer_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add customer")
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
                Column {
                    Text("Customers", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "${data.customers.size} saved accounts • Tap to view full hisab & statements",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    label = { Text("Search name, mobile, society, or room") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = filterType == null,
                        onClick = { filterType = null },
                        label = { Text("All") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = KiranaGreenLight,
                            selectedLabelColor = KiranaGreen
                        )
                    )
                    FilterChip(
                        selected = filterType == CustomerType.SOCIETY,
                        onClick = { filterType = CustomerType.SOCIETY },
                        label = { Text("Society") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = KiranaGreenLight,
                            selectedLabelColor = KiranaGreen
                        )
                    )
                    FilterChip(
                        selected = filterType == CustomerType.NORMAL,
                        onClick = { filterType = CustomerType.NORMAL },
                        label = { Text("Normal") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = KiranaGreenLight,
                            selectedLabelColor = KiranaGreen
                        )
                    )
                    FilterChip(
                        selected = onlyPending,
                        onClick = { onlyPending = !onlyPending },
                        label = { Text("Udhaar") }
                    )
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Rounded.People,
                        title = "No Customers Found",
                        subtitle = "Add normal or society customers to track purchases, payments, and WhatsApp hisab.",
                        actionLabel = "Add Customer",
                        onAction = {
                            editingCustomer = null
                            showCustomerDialog = true
                        }
                    )
                }
            } else {
                items(filtered, key = { it.id }) { cust ->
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
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(cust.name, style = MaterialTheme.typography.titleMedium)
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(KiranaGreenLight)
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            if (cust.customerType == CustomerType.SOCIETY.name) "Society" else "Normal",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = KiranaGreen
                                        )
                                    }
                                }
                                val subtitle = if (cust.customerType == CustomerType.SOCIETY.name) {
                                    "${cust.societyName} • Room ${cust.buildingName} ${cust.roomNumber}".trim()
                                } else {
                                    cust.phone.ifBlank { "No mobile saved" }
                                }
                                Text(
                                    subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "${cust.billCount} bills • Total: ${formatInr(cust.totalPurchases, currency)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    formatInr(cust.pendingUdhaar, currency),
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = if (cust.pendingUdhaar > 0) AlertRed else KiranaGreen,
                                    fontWeight = FontWeight.Bold
                                )
                                Row {
                                    IconButton(
                                        onClick = {
                                            editingCustomer = cust
                                            showCustomerDialog = true
                                        },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit", modifier = Modifier.size(18.dp), tint = KiranaGreen)
                                    }
                                    IconButton(
                                        onClick = { deleteTarget = cust },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", modifier = Modifier.size(18.dp), tint = AlertRed)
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

    if (showCustomerDialog) {
        CustomerFormDialog(
            initial = editingCustomer,
            societies = data.societies,
            onDismiss = { showCustomerDialog = false },
            onSave = { cust ->
                onSaveCustomer(cust)
                showCustomerDialog = false
            }
        )
    }

    deleteTarget?.let { cust ->
        ConfirmDeleteDialog(
            title = "Delete Customer?",
            message = "Delete customer '${cust.name}'? Saved bills remain in history.",
            onConfirm = {
                onDeleteCustomer(cust.id)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerFormDialog(
    initial: Customer?,
    societies: List<Society>,
    onDismiss: () -> Unit,
    onSave: (Customer) -> Unit
) {
    var type by remember(initial) { mutableStateOf(CustomerType.fromRaw(initial?.customerType)) }
    var name by remember(initial) { mutableStateOf(initial?.name ?: "") }
    var phone by remember(initial) { mutableStateOf(initial?.phone ?: "") }
    var selectedSociety by remember(initial) {
        mutableStateOf(societies.firstOrNull { it.id == initial?.societyId } ?: societies.firstOrNull())
    }
    var building by remember(initial) { mutableStateOf(initial?.buildingName ?: "") }
    var room by remember(initial) { mutableStateOf(initial?.roomNumber ?: "") }
    var socExpanded by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Customer" else "Edit Customer") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CustomerType.entries.forEach { t ->
                        FilterChip(
                            selected = type == t,
                            onClick = { type = t },
                            label = { Text(if (t == CustomerType.SOCIETY) "Society" else "Normal") }
                        )
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(if (type == CustomerType.SOCIETY) "Customer Name *" else "Customer Name (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text(if (type == CustomerType.SOCIETY) "Mobile / WhatsApp Number *" else "Mobile (Optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (type == CustomerType.SOCIETY) {
                    ExposedDropdownMenuBox(
                        expanded = socExpanded,
                        onExpandedChange = { socExpanded = !socExpanded }
                    ) {
                        OutlinedTextField(
                            value = selectedSociety?.name ?: "No society created yet",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Society *") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = socExpanded) },
                            modifier = Modifier
                                .menuAnchor()
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = socExpanded,
                            onDismissRequest = { socExpanded = false }
                        ) {
                            societies.forEach { s ->
                                DropdownMenuItem(
                                    text = { Text(s.name) },
                                    onClick = { selectedSociety = s; socExpanded = false }
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = building,
                            onValueChange = { building = it },
                            label = { Text("Building") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = room,
                            onValueChange = { room = it },
                            label = { Text("Room No *") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                if (error != null) Text(error!!, color = AlertRed, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (type == CustomerType.SOCIETY) {
                        if (name.trim().isEmpty()) { error = "Name is required."; return@Button }
                        if (selectedSociety == null) { error = "Create a society first in Societies tab."; return@Button }
                        if (room.trim().isEmpty()) { error = "Room number is required."; return@Button }
                    }
                    onSave(
                        (initial ?: Customer()).copy(
                            customerType = type.name,
                            name = name.trim().ifEmpty { "Walk-in Customer" },
                            phone = phone.trim(),
                            societyId = if (type == CustomerType.SOCIETY) selectedSociety?.id ?: "" else "",
                            societyName = if (type == CustomerType.SOCIETY) selectedSociety?.name ?: "" else "",
                            buildingName = if (type == CustomerType.SOCIETY) building.trim() else "",
                            roomNumber = if (type == CustomerType.SOCIETY) room.trim() else ""
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = KiranaGreen)
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
