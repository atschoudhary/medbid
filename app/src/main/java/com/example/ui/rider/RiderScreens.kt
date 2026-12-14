package com.example.ui.rider

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.example.R
import com.example.config.AppConfig
import com.example.data.model.City
import com.example.data.model.MarketplaceRules
import com.example.data.model.Order
import com.example.data.model.OrderStatus
import com.example.data.model.Rider
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.ui.components.ErrorStateView
import com.example.ui.components.FlexibleCityField
import com.example.ui.components.IllustratedEmptyStateView
import com.example.ui.components.MapLegendStrip
import com.example.ui.components.MapPinKind
import com.example.ui.components.MapPinMarker
import com.example.ui.components.MapboxSourceBadge
import com.example.ui.components.MedBidCard
import com.example.ui.components.MedBidMapboxSurface
import com.example.ui.components.MetricGridTile
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.SkeletonLoadingList
import com.example.ui.components.StartupRoleHeroBanner
import com.example.ui.components.StartupTopBar
import com.example.ui.components.StatusPill
import com.example.ui.components.Tone
import com.example.ui.components.medBidNavItemColors
import com.example.ui.viewmodel.RiderViewModel
import com.example.ui.viewmodel.SessionViewModel
import com.example.util.LocationHelper
import kotlinx.coroutines.launch

enum class RiderTab(val label: String) {
    HOME("Home"),
    ACTIVE("Active"),
    HISTORY("History"),
    PROFILE("Profile")
}

@Composable
fun RiderScaffold(
    profile: UserProfile,
    sessionVm: SessionViewModel,
    riderVm: RiderViewModel,
    onSignOut: () -> Unit,
    adminReturnBar: (@Composable () -> Unit)? = null
) {
    var selectedTab by remember { mutableStateOf(RiderTab.HOME) }
    val riderState by riderVm.riderProfile.collectAsStateWithLifecycle()
    val ordersState by riderVm.assignedOrders.collectAsStateWithLifecycle()
    val feedback by riderVm.feedback.collectAsStateWithLifecycle()
    val isBusy by riderVm.isBusy.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(feedback) {
        feedback?.let {
            snackbarHostState.showSnackbar(it)
            riderVm.clearFeedback()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = { adminReturnBar?.invoke() },
        bottomBar = {
            Column {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp
                ) {
                    RiderTab.entries.forEach { tab ->
                        val selected = selectedTab == tab
                        val icon = when (tab) {
                            RiderTab.HOME -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
                            RiderTab.ACTIVE -> if (selected) Icons.Filled.LocalShipping else Icons.Outlined.LocalShipping
                            RiderTab.HISTORY -> if (selected) Icons.Filled.History else Icons.Outlined.History
                            RiderTab.PROFILE -> if (selected) Icons.Filled.Person else Icons.Outlined.Person
                        }
                        NavigationBarItem(
                            selected = selected,
                            onClick = { selectedTab = tab },
                            modifier = Modifier.testTag("rider_nav_${tab.name.lowercase()}"),
                            colors = medBidNavItemColors(),
                            icon = { Icon(icon, contentDescription = tab.label) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (val rState = riderState) {
                is UiState.Loading -> SkeletonLoadingList()
                is UiState.Error -> ErrorStateView(message = rState.message)
                is UiState.Success -> {
                    val rider = rState.data
                    val allOrders = (ordersState as? UiState.Success)?.data.orEmpty()
                    val activeDeliveries = allOrders.filter { !OrderStatus.fromRaw(it.status).terminal }
                    val completedDeliveries = allOrders.filter { OrderStatus.fromRaw(it.status).terminal }

                    when (selectedTab) {
                        RiderTab.HOME -> RiderHomeContent(
                            rider = rider,
                            profile = profile,
                            activeDeliveries = activeDeliveries,
                            completedDeliveries = completedDeliveries,
                            isBusy = isBusy,
                            riderVm = riderVm,
                            onGoToActive = { selectedTab = RiderTab.ACTIVE }
                        )
                        RiderTab.ACTIVE -> RiderDeliveriesContent(
                            title = "Active Deliveries",
                            subtitle = "Assigned drop-offs in progress",
                            deliveries = activeDeliveries,
                            rider = rider,
                            isBusy = isBusy,
                            riderVm = riderVm,
                            emptyTitle = "No active deliveries",
                            emptySubtitle = "Assigned deliveries from your pharmacy will appear here."
                        )
                        RiderTab.HISTORY -> RiderDeliveriesContent(
                            title = "Delivery History",
                            subtitle = "Completed and collected trips",
                            deliveries = completedDeliveries,
                            rider = rider,
                            isBusy = isBusy,
                            riderVm = riderVm,
                            emptyTitle = "No delivery history yet",
                            emptySubtitle = "Completed deliveries will appear here."
                        )
                        RiderTab.PROFILE -> RiderProfileContent(
                            rider = rider,
                            profile = profile,
                            sessionVm = sessionVm,
                            onSignOut = onSignOut
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RiderHomeContent(
    rider: Rider?,
    profile: UserProfile,
    activeDeliveries: List<Order>,
    completedDeliveries: List<Order>,
    isBusy: Boolean,
    riderVm: RiderViewModel,
    onGoToActive: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val ok = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (ok && rider != null) {
            scope.launch {
                val loc = LocationHelper.getCurrentLocation(context)
                riderVm.toggleOnline(
                    rider = rider,
                    online = true,
                    lat = loc?.latitude ?: rider.currentLat,
                    lng = loc?.longitude ?: rider.currentLng
                )
            }
        }
    }

    val pendingCod = remember(activeDeliveries) {
        activeDeliveries.sumOf { it.grandTotalPkr }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            StartupTopBar(
                title = "Rider Dispatch",
                subtitle = "${profile.cityName.ifBlank { "Lahore" }} • Courier Portal",
                badgeLabel = if (rider?.online == true) "Online" else if (rider != null) "Offline" else "Unlinked",
                badgeTone = if (rider?.online == true) Tone.SUCCESS else Tone.NEUTRAL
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
                StartupRoleHeroBanner(
                    illustrationRes = R.drawable.img_rider_dispatch_hero_1797099525541,
                    illustrationDescription = "MedBid courier scooter dispatch illustration",
                    badgeLabel = if (rider?.online == true) "Ready for Dispatch" else "Rider Portal",
                    badgeTone = if (rider?.online == true) Tone.SUCCESS else Tone.PRIMARY,
                    badgeIcon = Icons.Filled.TwoWheeler,
                    title = rider?.name ?: "Welcome, ${profile.fullName.ifBlank { "Rider" }}",
                    subtitle = if (rider != null) {
                        "${rider.vehicleType} (${rider.vehicleNumber}) • Share live GPS updates and complete medicine drop-offs."
                    } else {
                        "Your rider account activates automatically once your pharmacy owner adds ${profile.email}."
                    },
                    primaryActionLabel = if (rider != null) "Active Deliveries (${activeDeliveries.size})" else "Refresh Invitation",
                    primaryActionIcon = if (rider != null) Icons.Filled.LocalShipping else Icons.Filled.Link,
                    primaryActionTag = if (rider != null) "rider_hero_active_btn" else "claim_rider_invite_button",
                    onPrimaryAction = {
                        if (rider != null) {
                            onGoToActive()
                        } else {
                            riderVm.claimInvitation(profile.email)
                        }
                    }
                )
            }

            if (rider == null) {
                item {
                    MedBidCard {
                        Text("Waiting for Store Link", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Ask your pharmacy owner to add ${profile.email} in their Riders tab. It links automatically—or tap Refresh Invitation above.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                item {
                    SectionHeaderRow(title = "Shift Summary")
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MetricGridTile(
                                label = "Active Trips",
                                value = activeDeliveries.size.toString(),
                                icon = Icons.Filled.LocalShipping,
                                tone = Tone.PRIMARY,
                                modifier = Modifier.weight(1f),
                                onClick = onGoToActive
                            )
                            MetricGridTile(
                                label = "Completed",
                                value = completedDeliveries.size.toString(),
                                icon = Icons.Filled.CheckCircle,
                                tone = Tone.SUCCESS,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MetricGridTile(
                                label = "Duty Status",
                                value = if (rider.online) "Online" else "Offline",
                                icon = Icons.Filled.TwoWheeler,
                                tone = if (rider.online) Tone.SUCCESS else Tone.NEUTRAL,
                                modifier = Modifier.weight(1f)
                            )
                            MetricGridTile(
                                label = "Active COD",
                                value = "${AppConfig.DEFAULT_CURRENCY_SYMBOL} $pendingCod",
                                icon = Icons.Filled.AccountBalanceWallet,
                                tone = Tone.WARNING,
                                modifier = Modifier.weight(1f)
                            )
                        }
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
                                Text("Go Online for Dispatch", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "${rider.vehicleType} • ${rider.vehicleNumber}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = rider.online,
                                onCheckedChange = { goOnline ->
                                    if (goOnline) {
                                        locationLauncher.launch(
                                            arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
                                        )
                                    } else {
                                        riderVm.toggleOnline(rider, false, rider.currentLat, rider.currentLng)
                                    }
                                },
                                modifier = Modifier.testTag("rider_online_switch")
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        StatusPill(
                            label = if (rider.online) "Online & Ready for Dispatch" else "Offline",
                            tone = if (rider.online) Tone.SUCCESS else Tone.NEUTRAL
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RiderDeliveriesContent(
    title: String,
    subtitle: String,
    deliveries: List<Order>,
    rider: Rider?,
    isBusy: Boolean,
    riderVm: RiderViewModel,
    emptyTitle: String,
    emptySubtitle: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var deliverTargetOrder by remember { mutableStateOf<Order?>(null) }

    val gpsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {}

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            StartupTopBar(
                title = title,
                subtitle = subtitle
            )
        }
    ) { padding ->
        if (deliveries.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp),
                verticalArrangement = Arrangement.Center
            ) {
                IllustratedEmptyStateView(
                    illustrationRes = R.drawable.img_rider_dispatch_hero_1797099525541,
                    illustrationDescription = emptyTitle,
                    title = emptyTitle,
                    subtitle = emptySubtitle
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
                items(deliveries, key = { it.id }) { order ->
                    val status = OrderStatus.fromRaw(order.status)
                    MedBidCard(modifier = Modifier.testTag("rider_order_${order.id}")) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(order.orderNumber, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            StatusPill(
                                label = status.label,
                                tone = if (status == OrderStatus.DELIVERED) Tone.SUCCESS else Tone.PRIMARY
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("Pickup: ${order.pharmacyName} (${order.pharmacyAddress})", style = MaterialTheme.typography.bodySmall)
                        Text("Dropoff: ${order.customerName} • ${order.deliveryAddress} (${order.deliveryArea})", style = MaterialTheme.typography.bodySmall)
                        Text("Collect COD: ${AppConfig.DEFAULT_CURRENCY_SYMBOL} ${order.grandTotalPkr}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(10.dp))
                        if (!status.terminal) {
                            val routeMarkers = remember(order, rider) {
                                buildList {
                                    add(MapPinMarker("pharm_${order.id}", order.pharmacyLat, order.pharmacyLng, order.pharmacyName, MapPinKind.PHARMACY))
                                    add(MapPinMarker("cust_${order.id}", order.deliveryLat, order.deliveryLng, order.customerName, MapPinKind.CUSTOMER))
                                    if (rider != null) {
                                        add(MapPinMarker("rider_${rider.id}", rider.currentLat, rider.currentLng, rider.name, MapPinKind.RIDER))
                                    }
                                }
                            }
                            val routeLine = remember(order, rider) {
                                listOfNotNull(
                                    order.pharmacyLat to order.pharmacyLng,
                                    rider?.let { it.currentLat to it.currentLng },
                                    order.deliveryLat to order.deliveryLng
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(155.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            ) {
                                MedBidMapboxSurface(
                                    centerLat = rider?.currentLat ?: ((order.pharmacyLat + order.deliveryLat) / 2.0),
                                    centerLng = rider?.currentLng ?: ((order.pharmacyLng + order.deliveryLng) / 2.0),
                                    zoom = 13.0,
                                    markers = routeMarkers,
                                    routePoints = routeLine,
                                    fitBoundsOnPoints = true,
                                    interactive = true,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    MapboxSourceBadge(
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(8.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            MapLegendStrip(showPharmacy = true, showCustomer = true, showRider = rider != null)
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        AppConfig.openMapsNavigation(context, order.deliveryLat, order.deliveryLng, order.deliveryAddress)
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Navigate")
                                }
                                if (rider != null) {
                                    OutlinedButton(
                                        onClick = {
                                            gpsLauncher.launch(
                                                arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
                                            )
                                            scope.launch {
                                                val loc = LocationHelper.getCurrentLocation(context)
                                                riderVm.pushLiveLocation(
                                                    order = order,
                                                    rider = rider,
                                                    lat = loc?.latitude ?: rider.currentLat,
                                                    lng = loc?.longitude ?: rider.currentLng,
                                                    etaMinutes = 15L
                                                )
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Ping GPS")
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            if (status != OrderStatus.OUT_FOR_DELIVERY) {
                                Button(
                                    onClick = { riderVm.transitionDeliveryStatus(order, OrderStatus.OUT_FOR_DELIVERY) },
                                    enabled = !isBusy,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Start Delivery (Picked Up)")
                                }
                            } else {
                                Button(
                                    onClick = { deliverTargetOrder = order },
                                    enabled = !isBusy,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Mark Delivered")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    deliverTargetOrder?.let { order ->
        var proofNote by remember { mutableStateOf("Handed to customer & COD collected") }
        AlertDialog(
            onDismissRequest = { deliverTargetOrder = null },
            title = { Text("Confirm Delivery ${order.orderNumber}") },
            text = {
                OutlinedTextField(
                    value = proofNote,
                    onValueChange = { proofNote = it },
                    label = { Text("Proof of delivery note") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    riderVm.transitionDeliveryStatus(order, OrderStatus.DELIVERED, proofNote)
                    deliverTargetOrder = null
                }) {
                    Text("Confirm Delivered")
                }
            },
            dismissButton = {
                TextButton(onClick = { deliverTargetOrder = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun RiderProfileContent(
    rider: Rider?,
    profile: UserProfile,
    sessionVm: SessionViewModel,
    onSignOut: () -> Unit
) {
    val cities by sessionVm.cities.collectAsStateWithLifecycle()
    val isSaving by sessionVm.isSavingProfile.collectAsStateWithLifecycle()
    var selectedCity by remember(profile.cityId, profile.cityName) {
        mutableStateOf(
            cities.firstOrNull { it.id == profile.cityId }
                ?: if (profile.cityName.isNotBlank()) MarketplaceRules.buildCustomCity(profile.cityName)
                else cities.firstOrNull() ?: City(id = "lahore", name = "Lahore", province = "Punjab")
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            StartupTopBar(
                title = "Rider Profile",
                subtitle = profile.cityName
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            MedBidCard {
                Text(rider?.name ?: profile.fullName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(profile.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Text("City: ${profile.cityName} • Phone: ${rider?.phone ?: profile.phone}")
                if (rider != null) {
                    Text("Vehicle: ${rider.vehicleType} (${rider.vehicleNumber})")
                }
                Spacer(Modifier.height(10.dp))
                FlexibleCityField(
                    selectedCity = selectedCity,
                    cities = cities,
                    onCitySelected = { chosen ->
                        selectedCity = chosen
                        sessionVm.saveProfile(
                            role = UserRole.fromRaw(profile.role),
                            fullName = profile.fullName,
                            phone = profile.phone,
                            city = chosen,
                            photoUrl = profile.photoUrl
                        )
                    },
                    label = "Operating City",
                    supportingText = if (isSaving) "Updating city..." else "Switch city anytime from shared marketplace cities.",
                    testTag = "rider_city_field"
                )
            }
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rider_sign_out_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Sign Out")
            }
        }
    }
}
