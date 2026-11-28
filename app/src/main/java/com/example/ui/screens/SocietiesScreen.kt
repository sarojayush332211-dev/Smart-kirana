package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoorFront
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.example.ui.theme.KiranaAmber
import com.example.ui.theme.KiranaGreen
import com.example.ui.theme.KiranaGreenLight
import com.example.ui.theme.KiranaTeal
import com.example.ui.theme.KiranaTealLight
import com.example.ui.theme.PureWhite
import com.example.ui.viewmodel.KiranaShopData
import com.example.util.formatInr

@Composable
fun SocietiesScreen(
    data: KiranaShopData,
    onSaveSociety: (Society) -> Unit,
    onDeleteSociety: (String) -> Unit,
    onSaveCustomer: (Customer) -> Unit,
    onOpenCustomerDetail: (String) -> Unit
) {
    val currency = data.settings.currencySymbol.ifBlank { "₹" }
    var selectedSocietyId by remember { mutableStateOf<String?>(null) }
    var societySearch by remember { mutableStateOf("") }
    var roomSearch by remember { mutableStateOf("") }

    var showSocietyDialog by remember { mutableStateOf(false) }
    var editingSociety by remember { mutableStateOf<Society?>(null) }
    var deleteSocietyTarget by remember { mutableStateOf<Society?>(null) }
    var showAddResidentDialog by remember { mutableStateOf(false) }

    val selectedSociety = remember(data.societies, selectedSocietyId) {
        data.societies.firstOrNull { it.id == selectedSocietyId }
    }

    if (selectedSociety != null) {
        BackHandler { selectedSocietyId = null }
    }

    val filteredSocieties = remember(data.societies, societySearch) {
        data.societies.filter {
            societySearch.isBlank() ||
                it.name.contains(societySearch, true) ||
                it.area.contains(societySearch, true)
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (selectedSociety == null) {
                        editingSociety = null
                        showSocietyDialog = true
                    } else {
                        showAddResidentDialog = true
                    }
                },
                containerColor = KiranaGreen,
                contentColor = PureWhite,
                modifier = Modifier.testTag(if (selectedSociety == null) "add_society_fab" else "add_resident_fab")
            ) {
                Icon(
                    if (selectedSociety == null) Icons.Rounded.Add else Icons.Rounded.PersonAdd,
                    contentDescription = if (selectedSociety == null) "Add society" else "Add resident"
                )
            }
        }
    ) { innerPadding ->
        if (selectedSociety == null) {
            // Society List View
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
                        Text("Societies & Flats", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            "Tap a society to view all room/flat accounts separately.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                item {
                    OutlinedTextField(
                        value = societySearch,
                        onValueChange = { societySearch = it },
                        label = { Text("Search society name or area") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("society_search_input")
                    )
                }

                if (filteredSocieties.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.Apartment,
                            title = "No Societies Added",
                            subtitle = "Add nearby housing societies (e.g., Shreeji Residency) to manage flat-wise udhaar and statements.",
                            actionLabel = "Add Society",
                            onAction = {
                                editingSociety = null
                                showSocietyDialog = true
                            }
                        )
                    }
                } else {
                    items(filteredSocieties, key = { it.id }) { soc ->
                        val residents = data.customers.filter {
                            it.customerType == CustomerType.SOCIETY.name && it.societyId == soc.id
                        }
                        val socUdhaar = residents.sumOf { it.pendingUdhaar }
                        KiranaCard(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                roomSearch = ""
                                selectedSocietyId = soc.id
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(KiranaGreenLight),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Apartment, contentDescription = null, tint = KiranaGreen)
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(soc.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${residents.size} rooms • Udhaar: ${formatInr(socUdhaar, currency)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (socUdhaar > 0) KiranaAmber else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (soc.area.isNotBlank()) {
                                        Text(
                                            soc.area,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(onClick = {
                                    editingSociety = soc
                                    showSocietyDialog = true
                                }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit society", tint = KiranaGreen)
                                }
                                IconButton(onClick = { deleteSocietyTarget = soc }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete society", tint = AlertRed)
                                }
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(72.dp)) }
            }
        } else {
            // Strictly scoped Room / Flat List for selectedSociety ONLY
            val societyCustomers = remember(data.customers, selectedSociety.id, roomSearch) {
                data.customers.filter { cust ->
                    cust.customerType == CustomerType.SOCIETY.name &&
                        cust.societyId == selectedSociety.id &&
                        (roomSearch.isBlank() ||
                            cust.roomNumber.contains(roomSearch, true) ||
                            cust.buildingName.contains(roomSearch, true) ||
                            cust.name.contains(roomSearch, true) ||
                            cust.phone.contains(roomSearch, true))
                }.sortedWith(compareBy({ it.buildingName }, { it.roomNumber }))
            }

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
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(onClick = { selectedSocietyId = null }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "All societies")
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(selectedSociety.name, style = MaterialTheme.typography.headlineSmall)
                            Text(
                                "${societyCustomers.size} Rooms • Tap any room for full account & WhatsApp hisab",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = roomSearch,
                        onValueChange = { roomSearch = it },
                        label = { Text("Search by room number or customer name") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("room_search_input")
                    )
                }

                if (societyCustomers.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.DoorFront,
                            title = "No Rooms in ${selectedSociety.name}",
                            subtitle = "Add residents with their room number and WhatsApp mobile number.",
                            actionLabel = "Add Room / Customer",
                            onAction = { showAddResidentDialog = true }
                        )
                    }
                } else {
                    items(societyCustomers, key = { it.id }) { cust ->
                        val roomLabel = listOf(cust.buildingName, cust.roomNumber)
                            .filter { it.isNotBlank() }
                            .joinToString("-")
                        KiranaCard(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onOpenCustomerDetail(cust.id) }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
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
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(KiranaTealLight)
                                            .padding(horizontal = 12.dp, vertical = 10.dp)
                                    ) {
                                        Text(
                                            "Room $roomLabel",
                                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                            color = KiranaTeal,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Column {
                                        Text(cust.name, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            cust.phone.ifBlank { "No WhatsApp number" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        formatInr(cust.pendingUdhaar, currency),
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = if (cust.pendingUdhaar > 0) AlertRed else KiranaGreen,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        if (cust.pendingUdhaar > 0) "Udhaar" else "Settled",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(72.dp)) }
            }
        }
    }

    if (showSocietyDialog) {
        SocietyFormDialog(
            initial = editingSociety,
            onDismiss = { showSocietyDialog = false },
            onSave = { soc ->
                onSaveSociety(soc)
                showSocietyDialog = false
            }
        )
    }

    deleteSocietyTarget?.let { soc ->
        ConfirmDeleteDialog(
            title = "Delete Society?",
            message = "Delete '${soc.name}'? Existing customer records stay safe, though you should reassign them if needed.",
            onConfirm = {
                onDeleteSociety(soc.id)
                deleteSocietyTarget = null
            },
            onDismiss = { deleteSocietyTarget = null }
        )
    }

    if (showAddResidentDialog && selectedSociety != null) {
        SocietyResidentFormDialog(
            society = selectedSociety,
            onDismiss = { showAddResidentDialog = false },
            onSave = { cust ->
                onSaveCustomer(cust)
                showAddResidentDialog = false
            }
        )
    }
}

@Composable
private fun SocietyFormDialog(
    initial: Society?,
    onDismiss: () -> Unit,
    onSave: (Society) -> Unit
) {
    var name by remember(initial) { mutableStateOf(initial?.name ?: "") }
    var area by remember(initial) { mutableStateOf(initial?.area ?: "") }
    var wings by remember(initial) { mutableStateOf(initial?.wings ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add New Society" else "Edit Society") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Society Name *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("society_name_input")
                )
                OutlinedTextField(
                    value = area,
                    onValueChange = { area = it },
                    label = { Text("Area / Locality") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = wings,
                    onValueChange = { wings = it },
                    label = { Text("Wings / Buildings (e.g. A, B, C)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) Text(error!!, color = AlertRed, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.trim().isEmpty()) {
                        error = "Society name is required."
                    } else {
                        onSave((initial ?: Society()).copy(name = name.trim(), area = area.trim(), wings = wings.trim()))
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = KiranaGreen),
                modifier = Modifier.testTag("save_society_button")
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun SocietyResidentFormDialog(
    society: Society,
    onDismiss: () -> Unit,
    onSave: (Customer) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var building by remember { mutableStateOf("") }
    var room by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Room to ${society.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Customer Name *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("resident_name_input")
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Mobile / WhatsApp Number *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("resident_phone_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = building,
                        onValueChange = { building = it },
                        label = { Text("Building / Wing") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = room,
                        onValueChange = { room = it },
                        label = { Text("Room / Flat No *") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("resident_room_input")
                    )
                }
                if (error != null) Text(error!!, color = AlertRed, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.trim().isEmpty()) {
                        error = "Customer name is required."
                        return@Button
                    }
                    if (room.trim().isEmpty()) {
                        error = "Room / flat number is required."
                        return@Button
                    }
                    onSave(
                        Customer(
                            customerType = CustomerType.SOCIETY.name,
                            name = name.trim(),
                            phone = phone.trim(),
                            societyId = society.id,
                            societyName = society.name,
                            buildingName = building.trim(),
                            roomNumber = room.trim()
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = KiranaGreen),
                modifier = Modifier.testTag("save_resident_button")
            ) { Text("Save Customer") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
