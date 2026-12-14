package com.example.ui.pharmacy

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.config.AppConfig
import com.example.data.model.City
import com.example.data.model.KycStatus
import com.example.data.model.MarketplaceRules
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.Base64ImagePreview
import com.example.ui.components.FlexibleCityField
import com.example.ui.components.InteractiveLocationPinMapCard
import com.example.ui.components.MapPinKind
import com.example.ui.components.MedBidCard
import com.example.ui.components.StatusPill
import com.example.ui.components.Tone
import com.example.ui.theme.AmberWarningContainer
import com.example.ui.theme.OnAmberWarningContainer
import com.example.ui.theme.SurfaceTintSoft
import com.example.ui.viewmodel.PharmacyViewModel
import com.example.ui.viewmodel.SessionViewModel
import com.example.util.AttachmentHelper
import com.example.util.ValidatedAttachment

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PharmacyKycScreen(
    profile: UserProfile,
    sessionVm: SessionViewModel,
    pharmacyVm: PharmacyViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val cities by sessionVm.cities.collectAsStateWithLifecycle()
    val pharmacyState by pharmacyVm.myPharmacy.collectAsStateWithLifecycle()
    val kyc by pharmacyVm.myKyc.collectAsStateWithLifecycle()
    val docs by pharmacyVm.myDocuments.collectAsStateWithLifecycle()
    val isBusy by pharmacyVm.isBusy.collectAsStateWithLifecycle()

    val existingPharmacy = (pharmacyState as? UiState.Success)?.data
    val existingKyc = kyc

    var storeName by remember(existingPharmacy?.storeName) { mutableStateOf(existingPharmacy?.storeName ?: "") }
    var storeAddress by remember(existingPharmacy?.storeAddress) { mutableStateOf(existingPharmacy?.storeAddress ?: "") }
    var area by remember(existingPharmacy?.area) { mutableStateOf(existingPharmacy?.area ?: "") }
    var phone by remember(existingPharmacy?.phone, profile.phone) { mutableStateOf(existingPharmacy?.phone ?: profile.phone) }
    val email by remember(existingPharmacy?.email, profile.email) { mutableStateOf(existingPharmacy?.email ?: profile.email) }

    var selectedCity by remember(existingPharmacy?.cityId, existingPharmacy?.cityName, profile.cityId, profile.cityName) {
        val targetId = existingPharmacy?.cityId?.ifBlank { null } ?: profile.cityId
        val targetName = existingPharmacy?.cityName?.ifBlank { null } ?: profile.cityName
        mutableStateOf(
            cities.firstOrNull { it.id == targetId }
                ?: if (targetName.isNotBlank()) MarketplaceRules.buildCustomCity(targetName)
                else cities.firstOrNull() ?: City(id = "lahore", name = "Lahore", province = "Punjab")
        )
    }
    var storeLat by remember(existingPharmacy?.latitude, selectedCity.latitude) {
        mutableDoubleStateOf(existingPharmacy?.latitude ?: selectedCity.latitude)
    }
    var storeLng by remember(existingPharmacy?.longitude, selectedCity.longitude) {
        mutableDoubleStateOf(existingPharmacy?.longitude ?: selectedCity.longitude)
    }
    var province by remember(existingKyc?.province, selectedCity.province) {
        mutableStateOf(existingKyc?.province ?: selectedCity.province)
    }
    var ownerName by remember(existingKyc?.ownerName, profile.fullName) { mutableStateOf(existingKyc?.ownerName ?: profile.fullName) }
    var ownerCnic by remember(existingKyc?.ownerCnic) { mutableStateOf(existingKyc?.ownerCnic ?: "") }
    var ownerAddress by remember(existingKyc?.ownerAddress) { mutableStateOf(existingKyc?.ownerAddress ?: "") }
    var licenseNumber by remember(existingKyc?.licenseNumber, existingPharmacy?.licenseNumber) {
        mutableStateOf(existingKyc?.licenseNumber ?: existingPharmacy?.licenseNumber ?: "")
    }
    var licenseType by remember(existingKyc?.licenseType) { mutableStateOf(existingKyc?.licenseType ?: "Retail Pharmacy (Form-6)") }
    var licenseAuthority by remember(existingKyc?.licenseAuthority) { mutableStateOf(existingKyc?.licenseAuthority ?: "Provincial Drug Control Authority") }
    var licenseIssueDate by remember(existingKyc?.licenseIssueDate) { mutableStateOf(existingKyc?.licenseIssueDate ?: "2024-01-01") }
    var licenseExpiryDate by remember(existingKyc?.licenseExpiryDate) { mutableStateOf(existingKyc?.licenseExpiryDate ?: "2027-12-31") }
    var qualifiedPersonName by remember(existingKyc?.qualifiedPersonName) { mutableStateOf(existingKyc?.qualifiedPersonName ?: "") }
    var qualifiedPersonReg by remember(existingKyc?.qualifiedPersonReg) { mutableStateOf(existingKyc?.qualifiedPersonReg ?: "") }

    var showProvinceMenu by remember { mutableStateOf(false) }
    var activeDocType by remember { mutableStateOf<String?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var validationError by remember { mutableStateOf<String?>(null) }
    val pendingDocs = remember { mutableStateMapOf<String, ValidatedAttachment>() }

    val handlePickedUri: (Uri?) -> Unit = { uri ->
        val docType = activeDocType
        if (uri != null && docType != null) {
            AttachmentHelper.readAndValidate(context, uri, 10L)
                .onSuccess { att ->
                    validationError = null
                    if (existingPharmacy != null) {
                        pharmacyVm.uploadDocument(existingPharmacy.id, docType, att)
                    } else {
                        pendingDocs[docType] = att
                    }
                }
                .onFailure { validationError = it.message }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) handlePickedUri(pendingCameraUri)
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        handlePickedUri(uri)
    }

    val docPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        handlePickedUri(uri)
    }

    val requiredDocs = remember(province) { AppConfig.requiredKycDocumentsForProvince(province) }
    val mandatoryDocs = remember(requiredDocs) { requiredDocs.filter { it.mandatory } }
    val attachedMandatoryCount = mandatoryDocs.count { req ->
        docs.any { it.docType == req.docType } || pendingDocs.containsKey(req.docType)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Medical Store Onboarding") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("kyc_back_button")) {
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
            if (existingPharmacy != null) {
                item {
                    val status = KycStatus.fromRaw(existingPharmacy.kycStatus)
                    Surface(
                        color = AmberWarningContainer,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = when (status) {
                                    KycStatus.APPROVED -> "Verified Store"
                                    KycStatus.SUBMITTED, KycStatus.UNDER_REVIEW -> "Verification In Progress"
                                    KycStatus.NEEDS_CORRECTION -> "Action Needed on Verification"
                                    KycStatus.REJECTED -> "Verification Declined"
                                    KycStatus.SUSPENDED -> "Store Paused"
                                    KycStatus.DRAFT -> "Finish Store Setup"
                                },
                                fontWeight = FontWeight.Bold,
                                color = OnAmberWarningContainer
                            )
                            if (!existingPharmacy.kycNotes.isNullOrBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(existingPharmacy.kycNotes, style = MaterialTheme.typography.bodySmall, color = OnAmberWarningContainer)
                            }
                            if (existingPharmacy.correctionFields.isNotEmpty()) {
                                Text(
                                    "Please review: ${existingPharmacy.correctionFields.joinToString(", ")}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = OnAmberWarningContainer
                                )
                            }
                        }
                    }
                }
            }

            item {
                InteractiveLocationPinMapCard(
                    title = "Pin Store Location",
                    subtitle = "Customers see your store distance in ${selectedCity.name}. Tap the map or GPS to pin your shop.",
                    latitude = storeLat,
                    longitude = storeLng,
                    pinKind = MapPinKind.PHARMACY,
                    pinLabel = storeName.ifBlank { "Your Pharmacy" },
                    mapHeight = 200.dp,
                    testTag = "kyc_store_mapbox",
                    onLocationSelected = { lat, lng ->
                        storeLat = lat
                        storeLng = lng
                    }
                )
            }

            item {
                MedBidCard {
                    Text("1. Medical Store Information", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = storeName, onValueChange = { storeName = it }, label = { Text("Store Name") }, modifier = Modifier.fillMaxWidth().testTag("kyc_store_name"))
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = storeAddress, onValueChange = { storeAddress = it }, label = { Text("Full Store Address") }, modifier = Modifier.fillMaxWidth().testTag("kyc_store_address"))
                    Spacer(Modifier.height(8.dp))
                    FlexibleCityField(
                        selectedCity = selectedCity,
                        cities = cities,
                        onCitySelected = { chosen ->
                            selectedCity = chosen
                            province = chosen.province
                            storeLat = chosen.latitude
                            storeLng = chosen.longitude
                        },
                        label = "Store City (Shared Marketplace Cities)",
                        supportingText = "Pick from cities or add yours so local customers can match your store.",
                        testTag = "kyc_city_field"
                    )
                    Spacer(Modifier.height(8.dp))
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = { showProvinceMenu = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("Province: $province")
                        }
                        DropdownMenu(expanded = showProvinceMenu, onDismissRequest = { showProvinceMenu = false }) {
                            AppConfig.PAKISTAN_PROVINCES.forEach { prov ->
                                DropdownMenuItem(text = { Text(prov) }, onClick = {
                                    province = prov
                                    showProvinceMenu = false
                                })
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = area, onValueChange = { area = it }, label = { Text("Area / Locality") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Store Phone") }, modifier = Modifier.fillMaxWidth())
                }
            }

            item {
                MedBidCard {
                    Text("2. Owner & CNIC Information", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = ownerName, onValueChange = { ownerName = it }, label = { Text("Owner Full Name") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = ownerCnic, onValueChange = { ownerCnic = it }, label = { Text("Owner CNIC (e.g. 35202-1234567-1)") }, modifier = Modifier.fillMaxWidth().testTag("kyc_owner_cnic"))
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = ownerAddress, onValueChange = { ownerAddress = it }, label = { Text("Owner Residential Address") }, modifier = Modifier.fillMaxWidth())
                }
            }

            item {
                MedBidCard {
                    Text("3. Drug License & Qualified Person", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = licenseNumber, onValueChange = { licenseNumber = it }, label = { Text("Drug Sale License Number") }, modifier = Modifier.fillMaxWidth().testTag("kyc_license_number"))
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = licenseType, onValueChange = { licenseType = it }, label = { Text("License Type (Form-6 / Form-7)") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = licenseAuthority, onValueChange = { licenseAuthority = it }, label = { Text("Issuing Authority") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = licenseIssueDate, onValueChange = { licenseIssueDate = it }, label = { Text("Issue Date") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = licenseExpiryDate, onValueChange = { licenseExpiryDate = it }, label = { Text("Expiry Date") }, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = qualifiedPersonName, onValueChange = { qualifiedPersonName = it }, label = { Text("Qualified Person / Pharmacist Name") }, modifier = Modifier.fillMaxWidth().testTag("kyc_qualified_name"))
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = qualifiedPersonReg, onValueChange = { qualifiedPersonReg = it }, label = { Text("Pharmacist Registration / Category A-B") }, modifier = Modifier.fillMaxWidth().testTag("kyc_qualified_reg"))
                }
            }

            item {
                MedBidCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("4. Store & License Documents ($province)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = "Capture or upload clear photos/PDFs of your CNIC, license, pharmacist card, and storefront.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(
                            label = "$attachedMandatoryCount / ${mandatoryDocs.size}",
                            tone = if (attachedMandatoryCount == mandatoryDocs.size) Tone.SUCCESS else Tone.WARNING
                        )
                    }
                    Spacer(Modifier.height(10.dp))

                    requiredDocs.forEach { req ->
                        val uploaded = docs.firstOrNull { it.docType == req.docType }
                        val staged = pendingDocs[req.docType]
                        val activeFileName = staged?.fileName ?: uploaded?.fileName
                        val activePreview = staged?.previewBase64 ?: uploaded?.previewBase64
                        val activeSizeKb = (staged?.sizeBytes ?: uploaded?.sizeBytes ?: 0L) / 1024L

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp)
                                .testTag("kyc_doc_card_${req.docType.lowercase()}"),
                            shape = MaterialTheme.shapes.small,
                            color = SurfaceTintSoft,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = req.label + if (req.mandatory) " *" else " (Optional)",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        if (activeFileName != null) {
                                            Spacer(Modifier.height(4.dp))
                                            StatusPill(
                                                label = if (staged != null) "Ready: $activeFileName (${activeSizeKb} KB)"
                                                else "$activeFileName • ${uploaded?.status ?: "UPLOADED"}",
                                                tone = Tone.SUCCESS
                                            )
                                        }
                                    }
                                    if (staged != null) {
                                        IconButton(onClick = { pendingDocs.remove(req.docType) }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Remove ${req.label}")
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            activeDocType = req.docType
                                            val uri = AttachmentHelper.createPrescriptionCameraUri(context)
                                            pendingCameraUri = uri
                                            cameraLauncher.launch(uri)
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("kyc_doc_camera_${req.docType.lowercase()}")
                                    ) {
                                        Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Camera")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            activeDocType = req.docType
                                            imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("kyc_doc_photo_${req.docType.lowercase()}")
                                    ) {
                                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Photo")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            activeDocType = req.docType
                                            docPicker.launch(arrayOf("application/pdf", "image/jpeg", "image/png"))
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("kyc_doc_pdf_${req.docType.lowercase()}")
                                    ) {
                                        Icon(Icons.Filled.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("PDF")
                                    }
                                }

                                if (activePreview != null && activeFileName != null) {
                                    Base64ImagePreview(base64 = activePreview, fileName = activeFileName)
                                }
                            }
                        }
                    }
                }
            }

            if (validationError != null) {
                item {
                    Text(validationError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }

            item {
                val saveAction: (Boolean) -> Unit = { submit ->
                    val missingMandatory = mandatoryDocs.filter { req ->
                        docs.none { it.docType == req.docType } && !pendingDocs.containsKey(req.docType)
                    }
                    when {
                        storeName.length < 2 || storeAddress.length < 3 || !MarketplaceRules.validateCnic(ownerCnic) ||
                            licenseNumber.length < 2 || qualifiedPersonName.length < 2 || qualifiedPersonReg.length < 2 -> {
                            validationError = "Please complete store details, valid 13-digit CNIC, drug license number, and qualified person registration."
                        }
                        submit && missingMandatory.isNotEmpty() -> {
                            validationError = "Please attach required document photo/PDF: ${missingMandatory.first().label}."
                        }
                        else -> {
                            validationError = null
                            val oneYearAhead = System.currentTimeMillis() + 365L * 24L * 60L * 60L * 1000L
                            val stagedCopy = pendingDocs.toMap()
                            pharmacyVm.saveKyc(
                                existingPharmacyId = existingPharmacy?.id,
                                storeName = storeName,
                                storeAddress = storeAddress,
                                city = selectedCity,
                                area = area.ifBlank { selectedCity.name },
                                latitude = storeLat,
                                longitude = storeLng,
                                phone = phone,
                                email = email,
                                province = province,
                                ownerName = ownerName,
                                ownerCnic = ownerCnic,
                                ownerAddress = ownerAddress.ifBlank { storeAddress },
                                licenseNumber = licenseNumber,
                                licenseType = licenseType,
                                licenseAuthority = licenseAuthority,
                                licenseIssueDate = licenseIssueDate,
                                licenseExpiryDate = licenseExpiryDate,
                                licenseExpiryMillis = oneYearAhead,
                                qualifiedPersonName = qualifiedPersonName,
                                qualifiedPersonReg = qualifiedPersonReg,
                                submitForReview = submit,
                                pendingDocuments = stagedCopy,
                                onDone = {
                                    pendingDocs.clear()
                                    if (submit) onBack()
                                }
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { saveAction(false) },
                        enabled = !isBusy,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("kyc_save_draft_button")
                    ) {
                        Text("Save for Later")
                    }
                    Button(
                        onClick = { saveAction(true) },
                        enabled = !isBusy,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("kyc_submit_button")
                    ) {
                        Text(if (isBusy) "Uploading..." else "Submit Store")
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
