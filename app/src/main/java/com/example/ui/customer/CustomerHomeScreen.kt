package com.example.ui.customer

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.config.AppConfig
import com.example.data.model.City
import com.example.data.model.Order
import com.example.data.model.OrderStatus
import com.example.data.model.RequestStatus
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.ui.components.CityPickerDialog
import com.example.ui.components.CountdownTimerBadge
import com.example.ui.components.IllustratedEmptyStateView
import com.example.ui.components.MapBackdropOverlayGradient
import com.example.ui.components.MapLegendStrip
import com.example.ui.components.MapPinKind
import com.example.ui.components.MapPinMarker
import com.example.ui.components.MapboxSourceBadge
import com.example.ui.components.MedBidCard
import com.example.ui.components.MedBidMapboxSurface
import com.example.ui.components.MetricGridTile
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StartupTopBar
import com.example.ui.components.StatusPill
import com.example.ui.components.Tone
import com.example.ui.theme.SurfaceTintSoft
import com.example.ui.theme.TealAccent
import com.example.ui.viewmodel.CustomerViewModel
import com.example.ui.viewmodel.SessionViewModel

@Composable
fun CustomerHomeScreen(
    profile: UserProfile,
    sessionVm: SessionViewModel,
    customerVm: CustomerViewModel,
    onUploadPrescription: () -> Unit,
    onAddMedicines: () -> Unit,
    onOpenRequest: (String) -> Unit,
    onOpenOrder: (String) -> Unit
) {
    val cities by sessionVm.cities.collectAsStateWithLifecycle()
    val requestsState by customerVm.requests.collectAsStateWithLifecycle()
    val ordersState by customerVm.orders.collectAsStateWithLifecycle()
    val activeCityId = profile.cityId.ifBlank { "lahore" }
    val activeCityName = profile.cityName.ifBlank { "Lahore" }
    val activeCity = remember(cities, activeCityId, activeCityName) {
        cities.firstOrNull { it.id == activeCityId }
            ?: City(id = activeCityId, name = activeCityName, province = "Punjab")
    }
    val verifiedPharmacies by customerVm.observeVerifiedPharmaciesInCity(activeCityId)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    var showCityMenu by remember { mutableStateOf(false) }

    val pharmacyMarkers = remember(verifiedPharmacies, activeCity) {
        if (verifiedPharmacies.isNotEmpty()) {
            verifiedPharmacies.take(20).map { pharm ->
                MapPinMarker(
                    id = pharm.id,
                    latitude = pharm.latitude,
                    longitude = pharm.longitude,
                    title = pharm.storeName,
                    kind = MapPinKind.PHARMACY
                )
            }
        } else {
            listOf(
                MapPinMarker(
                    id = activeCity.id,
                    latitude = activeCity.latitude,
                    longitude = activeCity.longitude,
                    title = activeCity.name,
                    kind = MapPinKind.CITY_HUB
                )
            )
        }
    }

    val activeRequests = remember(requestsState) {
        (requestsState as? UiState.Success)?.data?.filter {
            RequestStatus.fromRaw(it.status) in setOf(
                RequestStatus.SUBMITTED,
                RequestStatus.MATCHING,
                RequestStatus.OPEN_FOR_QUOTES,
                RequestStatus.QUOTE_SELECTED
            )
        }.orEmpty()
    }
    val activeOrders = remember(ordersState) {
        (ordersState as? UiState.Success)?.data?.filter {
            !OrderStatus.fromRaw(it.status).terminal
        }.orEmpty()
    }
    val totalQuotesReceived = remember(activeRequests) {
        activeRequests.sumOf { it.quoteCount }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            StartupTopBar(
                title = "Assalam-o-Alaikum, ${profile.fullName.substringBefore(" ").ifBlank { "Friend" }}",
                subtitle = "Verified pharmacies in $activeCityName",
                trailingContent = {
                    OutlinedButton(
                        onClick = { showCityMenu = true },
                        modifier = Modifier.testTag("city_selector_button")
                    ) {
                        Icon(Icons.Filled.LocationCity, contentDescription = "City", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(activeCityName)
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Box(modifier = Modifier.fillMaxWidth()) {
                    // Live Mapbox street map behind the request card (inDrive-style)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(235.dp)
                            .clip(RoundedCornerShape(22.dp))
                    ) {
                        MedBidMapboxSurface(
                            centerLat = activeCity.latitude,
                            centerLng = activeCity.longitude,
                            zoom = 12.2,
                            markers = pharmacyMarkers,
                            fitBoundsOnPoints = verifiedPharmacies.size >= 2,
                            interactive = true,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("customer_home_mapbox")
                        ) {
                            MapBackdropOverlayGradient(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(100.dp)
                                    .align(Alignment.BottomCenter)
                            )
                            MapboxSourceBadge(
                                label = "Mapbox • $activeCityName",
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(12.dp)
                            )
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(12.dp),
                                color = Color.White.copy(alpha = 0.94f),
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Verified,
                                        contentDescription = null,
                                        tint = TealAccent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "${verifiedPharmacies.size} Verified Store(s)",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }

                    // Floating action sheet overlapping bottom of Mapbox backdrop
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 185.dp, start = 10.dp, end = 10.dp),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        shadowElevation = 4.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "What medicine do you need?",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Upload your prescription or list items. Nearby stores in $activeCityName send competing prices & ETAs.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            MapLegendStrip(showPharmacy = true, showCustomer = false, showRider = false)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = onUploadPrescription,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("home_upload_prescription_button")
                                ) {
                                    Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Prescription")
                                }
                                OutlinedButton(
                                    onClick = onAddMedicines,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("home_add_medicines_button")
                                ) {
                                    Icon(Icons.Filled.AddCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Add Items")
                                }
                            }
                        }
                    }
                }
            }

            // Unified 2x1 Dashboard KPI Row (consistent across all 4 roles)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricGridTile(
                        label = "Open Requests",
                        value = activeRequests.size.toString(),
                        icon = Icons.AutoMirrored.Filled.Assignment,
                        tone = Tone.PRIMARY,
                        modifier = Modifier.weight(1f)
                    )
                    MetricGridTile(
                        label = "Live Quotes",
                        value = totalQuotesReceived.toString(),
                        icon = Icons.Filled.Storefront,
                        tone = Tone.SUCCESS,
                        modifier = Modifier.weight(1f)
                    )
                    MetricGridTile(
                        label = "Active Orders",
                        value = activeOrders.size.toString(),
                        icon = Icons.Filled.ReceiptLong,
                        tone = Tone.WARNING,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Marketplace Highlights Strip
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InfoFeaturePill(
                        icon = Icons.Filled.Verified,
                        label = "KYC Verified Stores",
                        modifier = Modifier.weight(1f)
                    )
                    InfoFeaturePill(
                        icon = Icons.Filled.LocalShipping,
                        label = "Live Delivery / Pickup",
                        modifier = Modifier.weight(1f)
                    )
                    InfoFeaturePill(
                        icon = Icons.Filled.Storefront,
                        label = "Cash on Delivery",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (activeOrders.isNotEmpty()) {
                item {
                    SectionHeaderRow(
                        title = "Active Orders",
                        countBadge = activeOrders.size.toString()
                    )
                }
                items(activeOrders.take(3), key = { it.id }) { order ->
                    ActiveOrderSummaryCard(order = order, onClick = { onOpenOrder(order.id) })
                }
            }

            item {
                SectionHeaderRow(
                    title = "Open Quote Requests",
                    countBadge = activeRequests.size.toString()
                )
            }

            if (activeRequests.isEmpty()) {
                item {
                    IllustratedEmptyStateView(
                        illustrationRes = R.drawable.img_customer_rx_hero_1797099524641,
                        illustrationDescription = "No open medicine requests illustration",
                        title = "No open medicine requests",
                        subtitle = "Tap Prescription or Add Items above to receive competing bids from verified pharmacies.",
                        actionLabel = "Request Medicines",
                        onAction = onAddMedicines
                    )
                }
            } else {
                items(activeRequests.take(5), key = { it.id }) { req ->
                    MedBidCard(
                        onClick = { onOpenRequest(req.id) },
                        modifier = Modifier.testTag("home_request_card_${req.id}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${req.requestCode} • ${req.cityName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = buildString {
                                        if (req.items.isNotEmpty()) append("${req.items.size} medicine(s)")
                                        if (req.hasPrescription) {
                                            if (req.items.isNotEmpty()) append(" + ")
                                            append("Prescription")
                                        }
                                        append(" • ${req.fulfillmentType}")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(
                                label = if (req.quoteCount > 0) "${req.quoteCount} Quote(s)" else "Waiting",
                                tone = if (req.quoteCount > 0) Tone.SUCCESS else Tone.PRIMARY
                            )
                        }
                        if (req.expiresAtMillis > System.currentTimeMillis()) {
                            Spacer(Modifier.height(8.dp))
                            CountdownTimerBadge(expiresAtMillis = req.expiresAtMillis)
                        }
                    }
                }
            }
        }
        if (showCityMenu) {
            val currentCity = cities.firstOrNull { it.id == activeCityId }
                ?: City(id = activeCityId, name = activeCityName, province = "Punjab")
            CityPickerDialog(
                selectedCity = currentCity,
                cities = cities,
                title = "Switch Marketplace City",
                onDismiss = { showCityMenu = false },
                onSelectCity = { city ->
                    showCityMenu = false
                    sessionVm.saveProfile(
                        role = UserRole.fromRaw(profile.role),
                        fullName = profile.fullName,
                        phone = profile.phone,
                        city = city,
                        photoUrl = profile.photoUrl
                    )
                }
            )
        }
    }
}

@Composable
private fun InfoFeaturePill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = SurfaceTintSoft,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = null, tint = TealAccent, modifier = Modifier.size(18.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun ActiveOrderSummaryCard(order: Order, onClick: () -> Unit) {
    val status = OrderStatus.fromRaw(order.status)
    MedBidCard(
        onClick = onClick,
        modifier = Modifier.testTag("home_order_card_${order.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${order.orderNumber} • ${order.pharmacyName}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${order.fulfillmentType} • ${AppConfig.DEFAULT_CURRENCY_SYMBOL} ${order.grandTotalPkr}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusPill(
                label = status.label,
                tone = when (status) {
                    OrderStatus.OUT_FOR_DELIVERY, OrderStatus.READY_FOR_PICKUP -> Tone.SUCCESS
                    OrderStatus.PENDING_PHARMACY_CONFIRMATION -> Tone.WARNING
                    else -> Tone.PRIMARY
                }
            )
        }
    }
}
