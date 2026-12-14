package com.example.ui.pharmacy

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.Pharmacy
import com.example.data.model.Rider
import com.example.data.model.UiState
import com.example.ui.components.ErrorStateView
import com.example.ui.components.IllustratedEmptyStateView
import com.example.ui.components.MedBidCard
import com.example.ui.components.SkeletonLoadingList
import com.example.ui.components.StartupTopBar
import com.example.ui.components.StatusPill
import com.example.ui.components.Tone
import com.example.ui.viewmodel.PharmacyViewModel

@Composable
fun PharmacyRidersScreen(pharmacyVm: PharmacyViewModel) {
    val pharmacyState by pharmacyVm.myPharmacy.collectAsStateWithLifecycle()
    val ridersState by pharmacyVm.myRiders.collectAsStateWithLifecycle()
    val pharmacy = (pharmacyState as? UiState.Success)?.data
    var editingRider by remember { mutableStateOf<Rider?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            StartupTopBar(
                title = "Store Delivery Riders",
                subtitle = "Manage your store courier fleet"
            )
        },
        floatingActionButton = {
            if (pharmacy != null) {
                FloatingActionButton(
                    onClick = { showAddDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("fab_add_rider")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Add rider")
                }
            }
        }
    ) { padding ->
        if (pharmacy == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp),
                verticalArrangement = Arrangement.Center
            ) {
                IllustratedEmptyStateView(
                    illustrationRes = R.drawable.img_rider_dispatch_hero_1797099525541,
                    illustrationDescription = "Register pharmacy first illustration",
                    title = "Register Pharmacy First",
                    subtitle = "Create your pharmacy store profile to invite and manage store delivery riders."
                )
            }
            return@Scaffold
        }

        when (val s = ridersState) {
            is UiState.Loading -> SkeletonLoadingList(modifier = Modifier.padding(padding))
            is UiState.Error -> ErrorStateView(message = s.message, modifier = Modifier.padding(padding))
            is UiState.Success -> {
                if (s.data.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        IllustratedEmptyStateView(
                            illustrationRes = R.drawable.img_rider_dispatch_hero_1797099525541,
                            illustrationDescription = "No riders added yet illustration",
                            title = "No riders added yet",
                            subtitle = "Add your pharmacy's delivery riders with their Google email so they can log in and share live GPS updates.",
                            actionLabel = "Add Rider",
                            onAction = { showAddDialog = true }
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(s.data, key = { it.id }) { rider ->
                            MedBidCard(onClick = { editingRider = rider }) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(rider.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text("${rider.vehicleType} • ${rider.vehicleNumber}", style = MaterialTheme.typography.bodySmall)
                                        Text("${rider.email} • ${rider.phone}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        StatusPill(
                                            label = if (rider.online) "Online" else "Offline",
                                            tone = if (rider.online) Tone.SUCCESS else Tone.NEUTRAL
                                        )
                                        StatusPill(
                                            label = if (rider.riderUid.isNullOrBlank()) "Invite Pending" else "Linked",
                                            tone = if (rider.riderUid.isNullOrBlank()) Tone.WARNING else Tone.PRIMARY
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog && pharmacy != null) {
        RiderEditorDialog(
            pharmacy = pharmacy,
            initial = null,
            onDismiss = { showAddDialog = false },
            onSave = { name, phone, email, vehicleType, vehicleNumber, active ->
                pharmacyVm.saveRider(null, pharmacy, name, phone, email, vehicleType, vehicleNumber, active) {
                    showAddDialog = false
                }
            }
        )
    }

    editingRider?.let { rider ->
        if (pharmacy != null) {
            RiderEditorDialog(
                pharmacy = pharmacy,
                initial = rider,
                onDismiss = { editingRider = null },
                onSave = { name, phone, email, vehicleType, vehicleNumber, active ->
                    pharmacyVm.saveRider(rider.id, pharmacy, name, phone, email, vehicleType, vehicleNumber, active) {
                        editingRider = null
                    }
                }
            )
        }
    }
}

@Composable
private fun RiderEditorDialog(
    pharmacy: Pharmacy,
    initial: Rider?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, Boolean) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var email by remember { mutableStateOf(initial?.email ?: "") }
    var vehicleType by remember { mutableStateOf(initial?.vehicleType ?: "Motorcycle") }
    var vehicleNumber by remember { mutableStateOf(initial?.vehicleNumber ?: "") }
    var active by remember { mutableStateOf(initial?.active ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Store Rider" else "Edit Rider") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Rider Full Name") })
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone (+92...)") })
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Rider Google Email") })
                OutlinedTextField(value = vehicleType, onValueChange = { vehicleType = it }, label = { Text("Vehicle Type (Motorcycle/Car)") })
                OutlinedTextField(value = vehicleNumber, onValueChange = { vehicleNumber = it }, label = { Text("Number Plate") })
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Rider Active")
                    Switch(checked = active, onCheckedChange = { active = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.length >= 2 && phone.length >= 5 && email.contains("@")) {
                        onSave(name, phone, email, vehicleType, vehicleNumber, active)
                    }
                },
                modifier = Modifier.testTag("save_rider_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
