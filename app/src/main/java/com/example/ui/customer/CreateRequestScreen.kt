package com.example.ui.customer

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.config.AppConfig
import com.example.data.model.City
import com.example.data.model.FulfillmentType
import com.example.data.model.MarketplaceRules
import com.example.data.model.RequestedMedicineItem
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.Base64ImagePreview
import com.example.ui.components.FlexibleCityField
import com.example.ui.components.InteractiveLocationPinMapCard
import com.example.ui.components.MapPinKind
import com.example.ui.components.MapPinMarker
import com.example.ui.components.MedBidCard
import com.example.ui.components.StatusPill
import com.example.ui.components.Tone
import com.example.ui.viewmodel.CustomerViewModel
import com.example.ui.viewmodel.SessionViewModel
import com.example.util.AttachmentHelper
import com.example.util.ValidatedAttachment
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateRequestScreen(
    profile: UserProfile,
    sessionVm: SessionViewModel,
    customerVm: CustomerViewModel,
    initialMethodTab: Int,
    onBack: () -> Unit,
    onRequestCreated: (String) -> Unit
) {
    val context = LocalContext.current
    val cities by sessionVm.cities.collectAsStateWithLifecycle()
    val catalogMedicines by sessionVm.medicines.collectAsStateWithLifecycle()
    val addressesState by customerVm.addresses.collectAsStateWithLifecycle()
    val settings by sessionVm.platformSettings.collectAsStateWithLifecycle()
    val isBusy by customerVm.isBusy.collectAsStateWithLifecycle()

    val savedAddresses = (addressesState as? UiState.Success)?.data.orEmpty()
    val defaultAddress = savedAddresses.firstOrNull { it.defaultAddress } ?: savedAddresses.firstOrNull()

    var selectedTab by remember { mutableIntStateOf(initialMethodTab.coerceIn(0, 1)) }
    var attachment by remember { mutableStateOf<ValidatedAttachment?>(null) }
    var attachmentError by remember { mutableStateOf<String?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val items = remember { mutableStateListOf<RequestedMedicineItem>() }
    var medNameInput by remember { mutableStateOf("") }
    var strengthInput by remember { mutableStateOf("") }
    var dosageForm by remember { mutableStateOf(AppConfig.SUPPORTED_DOSAGE_FORMS.first()) }
    var qtyInput by remember { mutableStateOf("1") }
    var unitInput by remember { mutableStateOf(AppConfig.SUPPORTED_MEDICINE_UNITS.first()) }
    var itemNotesInput by remember { mutableStateOf("") }
    var showFormMenu by remember { mutableStateOf(false) }
    var showUnitMenu by remember { mutableStateOf(false) }

    var fulfillment by remember { mutableStateOf(FulfillmentType.DELIVERY) }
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
    val verifiedInSelectedCity by customerVm.observeVerifiedPharmaciesInCity(selectedCity.id)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    var areaInput by remember(defaultAddress) {
        mutableStateOf(defaultAddress?.area ?: "Model Town / Gulberg")
    }
    var reqLat by remember(defaultAddress?.latitude, selectedCity.latitude) {
        mutableDoubleStateOf(defaultAddress?.latitude ?: selectedCity.latitude)
    }
    var reqLng by remember(defaultAddress?.longitude, selectedCity.longitude) {
        mutableDoubleStateOf(defaultAddress?.longitude ?: selectedCity.longitude)
    }
    var preferredTime by remember { mutableStateOf("ASAP (within 1 hour)") }
    var generalNotes by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }

    val handleSelectedUri: (Uri?) -> Unit = { uri ->
        if (uri != null) {
            AttachmentHelper.readAndValidate(context, uri, settings.maxPrescriptionSizeMb)
                .onSuccess {
                    attachment = it
                    attachmentError = null
                }
                .onFailure {
                    attachmentError = it.message ?: "Could not attach file."
                }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = handleSelectedUri
    )

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = handleSelectedUri
    )

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) handleSelectedUri(pendingCameraUri)
    }

    val catalogSuggestions = remember(medNameInput, catalogMedicines) {
        if (medNameInput.isBlank()) catalogMedicines.take(5)
        else catalogMedicines.filter {
            it.name.contains(medNameInput, ignoreCase = true) ||
                it.genericName.contains(medNameInput, ignoreCase = true) ||
                it.brand.contains(medNameInput, ignoreCase = true)
        }.take(6)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("New Medicine Request") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("create_request_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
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
                TabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        modifier = Modifier.testTag("request_tab_prescription"),
                        text = { Text("Upload Prescription") }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        modifier = Modifier.testTag("request_tab_manual"),
                        text = { Text("Add Medicines") }
                    )
                }
            }

            if (selectedTab == 0) {
                item {
                    MedBidCard {
                        Text(
                            text = "Attach Prescription (JPG, PNG, or PDF)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Only verified pharmacies matched in your city can view this prescription to quote your medicines.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val uri = AttachmentHelper.createPrescriptionCameraUri(context)
                                    pendingCameraUri = uri
                                    cameraLauncher.launch(uri)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("btn_camera_prescription")
                            ) {
                                Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Camera")
                            }
                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("btn_gallery_prescription")
                            ) {
                                Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Photo")
                            }
                            OutlinedButton(
                                onClick = {
                                    pdfPickerLauncher.launch(arrayOf("application/pdf", "image/jpeg", "image/png"))
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("btn_pdf_prescription")
                            ) {
                                Icon(Icons.Filled.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("PDF")
                            }
                        }

                        if (attachmentError != null) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = attachmentError!!,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }

                        attachment?.let { att ->
                            Spacer(Modifier.height(12.dp))
                            Base64ImagePreview(base64 = att.previewBase64, fileName = att.fileName)
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusPill(
                                    label = "${att.fileName} (${att.sizeBytes / 1024} KB)",
                                    tone = Tone.SUCCESS
                                )
                                IconButton(onClick = { attachment = null }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Remove prescription")
                                }
                            }
                        }
                    }
                }
            } else {
                item {
                    MedBidCard {
                        Text(
                            text = "Add Medicine Item",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = medNameInput,
                            onValueChange = { medNameInput = it },
                            label = { Text("Medicine Name (Brand or Generic)") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_medicine_name"),
                            singleLine = true
                        )
                        if (catalogSuggestions.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                catalogSuggestions.take(3).forEach { sug ->
                                    SuggestionChip(
                                        onClick = {
                                            medNameInput = sug.name
                                            strengthInput = sug.strength
                                            if (sug.dosageForm.isNotBlank()) dosageForm = sug.dosageForm
                                            if (sug.commonUnits.isNotEmpty()) unitInput = sug.commonUnits.first()
                                        },
                                        label = { Text("${sug.name} ${sug.strength}") }
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = strengthInput,
                                onValueChange = { strengthInput = it },
                                label = { Text("Strength (e.g. 500mg)") },
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                            androidx.compose.foundation.layout.Box(modifier = Modifier.weight(1f)) {
                                OutlinedButton(
                                    onClick = { showFormMenu = true },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(56.dp)
                                ) {
                                    Text(dosageForm)
                                }
                                DropdownMenu(expanded = showFormMenu, onDismissRequest = { showFormMenu = false }) {
                                    AppConfig.SUPPORTED_DOSAGE_FORMS.forEach { form ->
                                        DropdownMenuItem(
                                            text = { Text(form) },
                                            onClick = {
                                                dosageForm = form
                                                showFormMenu = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = qtyInput,
                                onValueChange = { qtyInput = it.filter(Char::isDigit) },
                                label = { Text("Quantity") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("input_medicine_qty"),
                                singleLine = true
                            )
                            androidx.compose.foundation.layout.Box(modifier = Modifier.weight(1f)) {
                                OutlinedButton(
                                    onClick = { showUnitMenu = true },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(56.dp)
                                ) {
                                    Text("Unit: $unitInput")
                                }
                                DropdownMenu(expanded = showUnitMenu, onDismissRequest = { showUnitMenu = false }) {
                                    AppConfig.SUPPORTED_MEDICINE_UNITS.forEach { unit ->
                                        DropdownMenuItem(
                                            text = { Text(unit) },
                                            onClick = {
                                                unitInput = unit
                                                showUnitMenu = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = itemNotesInput,
                            onValueChange = { itemNotesInput = it },
                            label = { Text("Item notes (optional)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = {
                                if (medNameInput.isBlank()) {
                                    formError = "Enter a medicine name to add."
                                } else {
                                    items.add(
                                        RequestedMedicineItem(
                                            itemId = UUID.randomUUID().toString().take(8),
                                            medicineName = medNameInput.trim(),
                                            strength = strengthInput.trim(),
                                            dosageForm = dosageForm,
                                            quantity = qtyInput.toLongOrNull()?.coerceAtLeast(1L) ?: 1L,
                                            unit = unitInput,
                                            notes = itemNotesInput.trim()
                                        )
                                    )
                                    medNameInput = ""
                                    strengthInput = ""
                                    qtyInput = "1"
                                    itemNotesInput = ""
                                    formError = null
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("btn_add_medicine_item")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add to Medicine List")
                        }
                    }
                }
            }

            if (items.isNotEmpty()) {
                item {
                    Text(
                        text = "Medicines in Request (${items.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                itemsIndexed(items, key = { _, item -> item.itemId }) { index, item ->
                    MedBidCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${item.medicineName} ${item.strength}".trim(),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${item.quantity} ${item.unit} • ${item.dosageForm}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row {
                                if (index > 0) {
                                    IconButton(onClick = {
                                        val moved = items.removeAt(index)
                                        items.add(index - 1, moved)
                                    }) {
                                        Icon(Icons.Filled.ArrowUpward, contentDescription = "Move up")
                                    }
                                }
                                if (index < items.lastIndex) {
                                    IconButton(onClick = {
                                        val moved = items.removeAt(index)
                                        items.add(index + 1, moved)
                                    }) {
                                        Icon(Icons.Filled.ArrowDownward, contentDescription = "Move down")
                                    }
                                }
                                IconButton(onClick = { items.removeAt(index) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete item")
                                }
                            }
                        }
                    }
                }
            }

            // Fulfillment & Location Details
            item {
                MedBidCard {
                    Text(
                        text = "Fulfillment & Area",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilterChip(
                            selected = fulfillment == FulfillmentType.DELIVERY,
                            onClick = { fulfillment = FulfillmentType.DELIVERY },
                            label = { Text("Home Delivery") },
                            leadingIcon = { Icon(Icons.Filled.LocalShipping, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("chip_fulfillment_delivery")
                        )
                        FilterChip(
                            selected = fulfillment == FulfillmentType.PICKUP,
                            onClick = { fulfillment = FulfillmentType.PICKUP },
                            label = { Text("Store Pickup") },
                            leadingIcon = { Icon(Icons.Filled.Storefront, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("chip_fulfillment_pickup")
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    if (savedAddresses.isNotEmpty()) {
                        Text("Saved Addresses", style = MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            savedAddresses.take(3).forEach { addr ->
                                SuggestionChip(
                                    onClick = {
                                        areaInput = addr.area
                                        selectedCity = cities.firstOrNull { it.id == addr.cityId }
                                            ?: MarketplaceRules.buildCustomCity(addr.cityName.ifBlank { "Lahore" })
                                        reqLat = addr.latitude
                                        reqLng = addr.longitude
                                    },
                                    label = { Text("${addr.label}: ${addr.area} (${addr.cityName})") }
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    FlexibleCityField(
                        selectedCity = selectedCity,
                        cities = cities,
                        onCitySelected = {
                            selectedCity = it
                            reqLat = it.latitude
                            reqLng = it.longitude
                        },
                        label = "Request City",
                        supportingText = null,
                        testTag = "create_request_city_field"
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = areaInput,
                        onValueChange = { areaInput = it },
                        label = { Text("Area / Sector / Neighbourhood (${selectedCity.name})") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_request_area"),
                        singleLine = true
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = preferredTime,
                        onValueChange = { preferredTime = it },
                        label = { Text("Preferred Time") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = generalNotes,
                        onValueChange = { generalNotes = it },
                        label = { Text("Additional instructions for pharmacies") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2
                    )
                }
            }

            item {
                val pharmacyMarkers = remember(verifiedInSelectedCity) {
                    verifiedInSelectedCity.take(15).map { pharm ->
                        MapPinMarker(
                            id = pharm.id,
                            latitude = pharm.latitude,
                            longitude = pharm.longitude,
                            title = pharm.storeName,
                            kind = MapPinKind.PHARMACY
                        )
                    }
                }
                InteractiveLocationPinMapCard(
                    title = if (fulfillment == FulfillmentType.DELIVERY) "Pin Delivery Location" else "Choose Preferred Area on Map",
                    subtitle = "Nearby verified pharmacies in ${selectedCity.name} see your distance.",
                    latitude = reqLat,
                    longitude = reqLng,
                    pinKind = MapPinKind.CUSTOMER,
                    pinLabel = "Your Pin",
                    extraMarkers = pharmacyMarkers,
                    mapHeight = 190.dp,
                    testTag = "create_request_mapbox",
                    onLocationSelected = { lat, lng ->
                        reqLat = lat
                        reqLng = lng
                    }
                )
            }

            // Summary & Notice
            item {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.medium
                ) {
                    Text(
                        text = if (verifiedInSelectedCity.isNotEmpty()) {
                            "${verifiedInSelectedCity.size} verified pharmacy(s) in ${selectedCity.name} can quote this request. Exact phone and house details stay private until you accept a quote."
                        } else {
                            "Your request will be shared with eligible verified pharmacies in ${selectedCity.name}. Exact phone and house details stay private until you accept a quote."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            if (formError != null) {
                item {
                    Text(
                        text = formError!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            item {
                Button(
                    onClick = {
                        when {
                            items.isEmpty() && attachment == null -> {
                                formError = "Add at least one medicine or upload a prescription first."
                            }
                            areaInput.isBlank() -> {
                                formError = "Enter your area or neighbourhood so nearby pharmacies can quote."
                            }
                            else -> {
                                formError = null
                                customerVm.submitMedicineRequest(
                                    customerArea = areaInput,
                                    city = selectedCity,
                                    fulfillmentType = fulfillment,
                                    deliveryLat = reqLat,
                                    deliveryLng = reqLng,
                                    preferredTime = preferredTime,
                                    notes = generalNotes,
                                    items = items.toList(),
                                    prescription = attachment,
                                    onCreated = onRequestCreated
                                )
                            }
                        }
                    },
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("send_request_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (isBusy) "Sending..." else "Send Request to Pharmacies")
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
