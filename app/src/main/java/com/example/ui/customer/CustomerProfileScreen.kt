package com.example.ui.customer

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.City
import com.example.data.model.MarketplaceRules
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.ui.components.FlexibleCityField
import com.example.ui.components.MapPinKind
import com.example.ui.components.MapPinMarker
import com.example.ui.components.MapboxSourceBadge
import com.example.ui.components.MedBidCard
import com.example.ui.components.MedBidMapboxSurface
import com.example.ui.components.StartupTopBar
import com.example.ui.components.StatusPill
import com.example.ui.components.Tone
import com.example.ui.viewmodel.CustomerViewModel
import com.example.ui.viewmodel.SessionViewModel
import com.example.util.LocationHelper
import kotlinx.coroutines.launch

@Composable
fun CustomerProfileScreen(
    profile: UserProfile,
    sessionVm: SessionViewModel,
    customerVm: CustomerViewModel,
    onSignOut: () -> Unit
) {
    val cities by sessionVm.cities.collectAsStateWithLifecycle()
    val addressesState by customerVm.addresses.collectAsStateWithLifecycle()
    val isSaving by sessionVm.isSavingProfile.collectAsStateWithLifecycle()

    var fullName by remember(profile.fullName) { mutableStateOf(profile.fullName) }
    var phone by remember(profile.phone) { mutableStateOf(profile.phone) }
    var selectedCity by remember(profile.cityId, profile.cityName) {
        mutableStateOf(
            cities.firstOrNull { it.id == profile.cityId }
                ?: if (profile.cityName.isNotBlank()) {
                    MarketplaceRules.buildCustomCity(profile.cityName)
                } else {
                    cities.firstOrNull() ?: City(id = "lahore", name = "Lahore", province = "Punjab")
                }
        )
    }
    var showAddAddress by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            StartupTopBar(
                title = "Profile & Addresses",
                subtitle = profile.cityName,
                trailingContent = {
                    IconButton(onClick = onSignOut, modifier = Modifier.testTag("sign_out_button")) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                MedBidCard {
                    Text("Account Details", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text(profile.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text("Full Name") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Mobile Number") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Spacer(Modifier.height(10.dp))
                    FlexibleCityField(
                        selectedCity = selectedCity,
                        cities = cities,
                        onCitySelected = { selectedCity = it },
                        label = "Active City",
                        supportingText = "Change your city anytime to receive quotes from pharmacies there.",
                        testTag = "profile_city_field"
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            sessionVm.saveProfile(
                                role = UserRole.fromRaw(profile.role),
                                fullName = fullName,
                                phone = phone,
                                city = selectedCity,
                                photoUrl = profile.photoUrl
                            )
                        },
                        enabled = !isSaving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_profile_button")
                    ) {
                        Text(if (isSaving) "Saving..." else "Save Profile")
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Saved Delivery Addresses",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedButton(
                        onClick = { showAddAddress = true },
                        modifier = Modifier.testTag("add_address_button")
                    ) {
                        Icon(Icons.Filled.AddLocationAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add")
                    }
                }
            }

            val addresses = (addressesState as? UiState.Success)?.data.orEmpty()
            items(addresses, key = { it.id }) { addr ->
                MedBidCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(addr.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                if (addr.defaultAddress) {
                                    StatusPill("Default", Tone.SUCCESS)
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(addr.address, style = MaterialTheme.typography.bodyMedium)
                            Text("${addr.area}, ${addr.cityName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { customerVm.deleteAddress(addr.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete address")
                        }
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("customer_sign_out_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Sign Out")
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showAddAddress) {
        AddAddressDialog(
            initialCity = selectedCity,
            cities = cities,
            onDismiss = { showAddAddress = false },
            onSave = { label, chosenCity, area, fullAddress, lat, lng, isDefault ->
                customerVm.saveAddress(
                    label = label,
                    address = fullAddress,
                    city = chosenCity,
                    area = area,
                    latitude = lat,
                    longitude = lng,
                    notes = null,
                    defaultAddress = isDefault,
                    onDone = { showAddAddress = false }
                )
            }
        )
    }
}

@Composable
private fun AddAddressDialog(
    initialCity: City,
    cities: List<City>,
    onDismiss: () -> Unit,
    onSave: (String, City, String, String, Double, Double, Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var label by remember { mutableStateOf("Home") }
    var chosenCity by remember { mutableStateOf(initialCity) }
    var area by remember { mutableStateOf("") }
    var fullAddress by remember { mutableStateOf("") }
    var lat by remember { mutableDoubleStateOf(initialCity.latitude) }
    var lng by remember { mutableDoubleStateOf(initialCity.longitude) }
    var isDefault by remember { mutableStateOf(true) }
    var gpsStatus by remember { mutableStateOf<String?>(null) }

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            scope.launch {
                val loc = LocationHelper.getCurrentLocation(context)
                if (loc != null) {
                    lat = loc.latitude
                    lng = loc.longitude
                    gpsStatus = "GPS pinned (${"%.4f".format(lat)}, ${"%.4f".format(lng)})"
                } else {
                    gpsStatus = "GPS unavailable; using city coordinates."
                }
            }
        } else {
            gpsStatus = "Location permission denied; enter address manually."
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Delivery Address") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Label (Home / Work)") })
                FlexibleCityField(
                    selectedCity = chosenCity,
                    cities = cities,
                    onCitySelected = {
                        chosenCity = it
                        lat = it.latitude
                        lng = it.longitude
                    },
                    label = "Delivery City",
                    supportingText = null,
                    testTag = "add_address_city_field"
                )
                OutlinedTextField(value = area, onValueChange = { area = it }, label = { Text("Area / Sector (${chosenCity.name})") })
                OutlinedTextField(value = fullAddress, onValueChange = { fullAddress = it }, label = { Text("House / Street / Landmark") })
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(12.dp))
                ) {
                    MedBidMapboxSurface(
                        centerLat = lat,
                        centerLng = lng,
                        zoom = 14.0,
                        markers = listOf(
                            MapPinMarker(
                                id = "address_pin",
                                latitude = lat,
                                longitude = lng,
                                title = label.ifBlank { "Delivery Address" },
                                kind = MapPinKind.CUSTOMER
                            )
                        ),
                        interactive = true,
                        onMapTapped = { newLat, newLng ->
                            lat = newLat
                            lng = newLng
                            gpsStatus = "Pinned (${"%.4f".format(lat)}, ${"%.4f".format(lng)})"
                        },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        MapboxSourceBadge(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp)
                        )
                    }
                }
                OutlinedButton(
                    onClick = {
                        locationLauncher.launch(
                            arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Use Current Location")
                }
                gpsStatus?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isDefault, onCheckedChange = { isDefault = it })
                    Text("Set as default address")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (label.isNotBlank() && area.isNotBlank() && fullAddress.length >= 3) {
                        onSave(label, chosenCity, area, fullAddress, lat, lng, isDefault)
                    }
                },
                modifier = Modifier.testTag("save_address_dialog_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
