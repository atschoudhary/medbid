package com.example.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.config.AppConfig
import com.example.data.model.City
import com.example.data.model.Dispute
import com.example.data.model.DisputeStatus
import com.example.data.model.KycStatus
import com.example.data.model.Pharmacy
import com.example.data.model.PlatformSettings
import com.example.data.model.SubscriptionPlan
import com.example.data.model.SubscriptionStatus
import com.example.data.model.UserRole
import com.example.ui.components.Base64ImagePreview
import com.example.ui.components.IllustratedEmptyStateView
import com.example.ui.components.MedBidCard
import com.example.ui.components.MetricGridTile
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StartupRoleHeroBanner
import com.example.ui.components.StartupTopBar
import com.example.ui.components.StatusPill
import com.example.ui.components.Tone
import com.example.ui.components.medBidNavItemColors
import com.example.ui.viewmodel.AdminViewModel
import com.example.ui.viewmodel.SessionViewModel

enum class AdminTab(val label: String) {
    OVERVIEW("Overview"),
    KYC("KYC"),
    PHARMACIES("Stores"),
    CATALOG("Catalog"),
    DISPUTES("Disputes"),
    SETTINGS("Settings")
}

@Composable
fun AdminScaffold(
    sessionVm: SessionViewModel,
    adminVm: AdminViewModel,
    onSwitchRolePreview: (UserRole) -> Unit,
    onSignOut: () -> Unit
) {
    var selectedTab by remember { mutableStateOf(AdminTab.OVERVIEW) }
    val feedback by adminVm.feedback.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(feedback) {
        feedback?.let {
            snackbarHostState.showSnackbar(it)
            adminVm.clearFeedback()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                StartupTopBar(
                    title = "MedBid Operations",
                    subtitle = "${selectedTab.label} Console",
                    badgeLabel = "Admin",
                    badgeTone = Tone.PRIMARY,
                    trailingContent = {
                        IconButton(onClick = onSignOut, modifier = Modifier.testTag("admin_sign_out")) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out")
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    Column {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp
                        ) {
                            AdminTab.entries.forEach { tab ->
                                NavigationBarItem(
                                    selected = selectedTab == tab,
                                    onClick = { selectedTab = tab },
                                    modifier = Modifier.testTag("admin_nav_${tab.name.lowercase()}"),
                                    colors = medBidNavItemColors(),
                                    icon = { Icon(tabIcon(tab), contentDescription = tab.label) },
                                    label = { Text(tab.label) }
                                )
                            }
                        }
                    }
                }
            }
        ) { padding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                if (useRail) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        AdminTab.entries.forEach { tab ->
                            NavigationRailItem(
                                selected = selectedTab == tab,
                                onClick = { selectedTab = tab },
                                icon = { Icon(tabIcon(tab), contentDescription = tab.label) },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    when (selectedTab) {
                        AdminTab.OVERVIEW -> AdminOverviewTab(
                            adminVm = adminVm,
                            onGoToKyc = { selectedTab = AdminTab.KYC },
                            onGoToDisputes = { selectedTab = AdminTab.DISPUTES },
                            onSwitchRolePreview = onSwitchRolePreview
                        )
                        AdminTab.KYC -> AdminKycQueueTab(adminVm = adminVm)
                        AdminTab.PHARMACIES -> AdminPharmaciesTab(adminVm = adminVm)
                        AdminTab.CATALOG -> AdminCatalogTab(sessionVm = sessionVm, adminVm = adminVm)
                        AdminTab.DISPUTES -> AdminDisputesTab(adminVm = adminVm)
                        AdminTab.SETTINGS -> AdminSettingsTab(sessionVm = sessionVm, adminVm = adminVm)
                    }
                }
            }
        }
    }
}

private fun tabIcon(tab: AdminTab) = when (tab) {
    AdminTab.OVERVIEW -> Icons.Filled.Dashboard
    AdminTab.KYC -> Icons.Filled.VerifiedUser
    AdminTab.PHARMACIES -> Icons.Filled.Store
    AdminTab.CATALOG -> Icons.Filled.LocationCity
    AdminTab.DISPUTES -> Icons.Filled.Gavel
    AdminTab.SETTINGS -> Icons.Filled.Settings
}

@Composable
private fun AdminOverviewTab(
    adminVm: AdminViewModel,
    onGoToKyc: () -> Unit,
    onGoToDisputes: () -> Unit,
    onSwitchRolePreview: (UserRole) -> Unit
) {
    val pharmacies by adminVm.pharmacies.collectAsStateWithLifecycle()
    val requests by adminVm.requests.collectAsStateWithLifecycle()
    val orders by adminVm.orders.collectAsStateWithLifecycle()
    val disputes by adminVm.disputes.collectAsStateWithLifecycle()
    val users by adminVm.users.collectAsStateWithLifecycle()
    val isBusy by adminVm.isBusy.collectAsStateWithLifecycle()

    val pendingKycCount = pharmacies.count {
        KycStatus.fromRaw(it.kycStatus) in setOf(KycStatus.SUBMITTED, KycStatus.UNDER_REVIEW, KycStatus.NEEDS_CORRECTION)
    }
    val openDisputes = disputes.count { DisputeStatus.fromRaw(it.status) in setOf(DisputeStatus.OPEN, DisputeStatus.UNDER_REVIEW) }
    val gmvPkr = orders.sumOf { it.grandTotalPkr }
    val conversionPct = if (requests.isEmpty()) 0 else ((orders.size * 100) / requests.size).coerceAtMost(100)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            StartupRoleHeroBanner(
                illustrationRes = R.drawable.img_admin_ops_hero_1797099524316,
                illustrationDescription = "MedBid operations quality control hub illustration",
                badgeLabel = if (pendingKycCount > 0) "$pendingKycCount KYC Pending" else "Network Healthy",
                badgeTone = if (pendingKycCount > 0) Tone.WARNING else Tone.SUCCESS,
                badgeIcon = Icons.Filled.AdminPanelSettings,
                title = "Pakistan Marketplace Operations",
                subtitle = "Verify pharmacy drug-sale licenses, manage supported cities and medicines, and keep marketplace fulfillment smooth.",
                primaryActionLabel = "Review KYC ($pendingKycCount)",
                primaryActionIcon = Icons.Filled.VerifiedUser,
                primaryActionTag = "admin_hero_kyc_btn",
                onPrimaryAction = onGoToKyc,
                secondaryActionLabel = "Disputes ($openDisputes)",
                secondaryActionIcon = Icons.Filled.Gavel,
                secondaryActionTag = "admin_hero_disputes_btn",
                onSecondaryAction = onGoToDisputes
            )
        }

        item {
            SectionHeaderRow(title = "Marketplace Metrics")
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricGridTile(
                        label = "Total Users",
                        value = users.size.toString(),
                        icon = Icons.Filled.Group,
                        tone = Tone.PRIMARY,
                        modifier = Modifier.weight(1f)
                    )
                    MetricGridTile(
                        label = "Pharmacies",
                        value = pharmacies.size.toString(),
                        icon = Icons.Filled.Store,
                        tone = Tone.SUCCESS,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricGridTile(
                        label = "Pending KYC",
                        value = pendingKycCount.toString(),
                        icon = Icons.Filled.PendingActions,
                        tone = if (pendingKycCount > 0) Tone.WARNING else Tone.SUCCESS,
                        modifier = Modifier.weight(1f),
                        onClick = onGoToKyc
                    )
                    MetricGridTile(
                        label = "Open Disputes",
                        value = openDisputes.toString(),
                        icon = Icons.Filled.Gavel,
                        tone = if (openDisputes > 0) Tone.ERROR else Tone.SUCCESS,
                        modifier = Modifier.weight(1f),
                        onClick = onGoToDisputes
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricGridTile(
                        label = "Requests",
                        value = requests.size.toString(),
                        icon = Icons.AutoMirrored.Filled.Assignment,
                        tone = Tone.PRIMARY,
                        modifier = Modifier.weight(1f)
                    )
                    MetricGridTile(
                        label = "Orders ($conversionPct%)",
                        value = orders.size.toString(),
                        icon = Icons.Filled.ReceiptLong,
                        tone = Tone.SUCCESS,
                        modifier = Modifier.weight(1f)
                    )
                }
                MetricGridTile(
                    label = "Total Order Volume",
                    value = "${AppConfig.DEFAULT_CURRENCY_SYMBOL} $gmvPkr",
                    icon = Icons.Filled.AccountBalanceWallet,
                    tone = Tone.PRIMARY,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item {
            MedBidCard {
                Text("Preview Role Modes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Inspect Customer, Pharmacy, or Rider experiences directly from your Admin session.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onSwitchRolePreview(UserRole.CUSTOMER) }, modifier = Modifier.weight(1f).testTag("admin_preview_customer")) {
                        Text("Customer")
                    }
                    OutlinedButton(onClick = { onSwitchRolePreview(UserRole.PHARMACY) }, modifier = Modifier.weight(1f).testTag("admin_preview_pharmacy")) {
                        Text("Pharmacy")
                    }
                    OutlinedButton(onClick = { onSwitchRolePreview(UserRole.RIDER) }, modifier = Modifier.weight(1f).testTag("admin_preview_rider")) {
                        Text("Rider")
                    }
                }
            }
        }

        item {
            MedBidCard {
                Text("Pakistan Development Seed Data", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Seeds ${com.example.data.firebase.SeedDataManager.DEFAULT_PAKISTAN_CITIES.size} Pakistani cities, 10 common medicines, global platform settings, and 2 clearly labeled [SEED] sample pharmacies in Lahore.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { adminVm.seedDevelopmentData() },
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth().testTag("seed_pakistan_data_button")
                ) {
                    Text(if (isBusy) "Seeding..." else "Seed Pakistan Marketplace Data")
                }
            }
        }
    }
}

@Composable
private fun AdminKycQueueTab(adminVm: AdminViewModel) {
    val pharmacies by adminVm.pharmacies.collectAsStateWithLifecycle()
    val kycList by adminVm.kycRecords.collectAsStateWithLifecycle()
    var inspectedPharmacy by remember { mutableStateOf<Pharmacy?>(null) }

    if (pharmacies.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.Center
        ) {
            IllustratedEmptyStateView(
                illustrationRes = R.drawable.img_admin_ops_hero_1797099524316,
                illustrationDescription = "No pharmacy applications illustration",
                title = "No pharmacy applications",
                subtitle = "Submitted pharmacy KYC applications will appear here for regulatory review."
            )
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(pharmacies, key = { it.id }) { pharm ->
                val status = KycStatus.fromRaw(pharm.kycStatus)
                val kyc = kycList.firstOrNull { it.pharmacyId == pharm.id }
                MedBidCard(onClick = { inspectedPharmacy = pharm }, modifier = Modifier.testTag("admin_kyc_${pharm.id}")) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(pharm.storeName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("${pharm.cityName} • License: ${pharm.licenseNumber}", style = MaterialTheme.typography.bodySmall)
                            if (kyc != null) {
                                Text("CNIC: ${kyc.ownerCnic} • Pharmacist: ${kyc.qualifiedPersonName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        StatusPill(
                            label = status.label,
                            tone = when (status) {
                                KycStatus.APPROVED -> Tone.SUCCESS
                                KycStatus.NEEDS_CORRECTION -> Tone.WARNING
                                KycStatus.REJECTED, KycStatus.SUSPENDED -> Tone.ERROR
                                else -> Tone.PRIMARY
                            }
                        )
                    }
                }
            }
        }
    }

    inspectedPharmacy?.let { pharm ->
        val docs by adminVm.observeDocuments(pharm.id).collectAsStateWithLifecycle(initialValue = emptyList())
        val kyc = kycList.firstOrNull { it.pharmacyId == pharm.id }
        var reason by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { inspectedPharmacy = null },
            title = { Text("KYC Review: ${pharm.storeName}") },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        Text("Address: ${pharm.storeAddress}, ${pharm.cityName}", style = MaterialTheme.typography.bodySmall)
                        Text("License: ${pharm.licenseNumber}", style = MaterialTheme.typography.bodySmall)
                        if (kyc != null) {
                            Text("Province: ${kyc.province}", style = MaterialTheme.typography.bodySmall)
                            Text("Owner: ${kyc.ownerName} (${kyc.ownerCnic})", style = MaterialTheme.typography.bodySmall)
                            Text("Qualified Person: ${kyc.qualifiedPersonName} • Reg: ${kyc.qualifiedPersonReg}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    items(docs, key = { it.id }) { doc ->
                        Column {
                            Text("${doc.docType}: ${doc.fileName}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            doc.previewBase64?.let { b64 ->
                                Base64ImagePreview(base64 = b64, fileName = doc.fileName)
                            }
                        }
                    }
                    item {
                        OutlinedTextField(
                            value = reason,
                            onValueChange = { reason = it },
                            label = { Text("Decision Reason / Correction Notes") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = {
                        if (reason.isNotBlank()) {
                            adminVm.reviewKyc(pharm, KycStatus.NEEDS_CORRECTION, reason, listOf("Documents", "License"))
                            inspectedPharmacy = null
                        }
                    }) { Text("Fix Needed") }
                    TextButton(onClick = {
                        if (reason.isNotBlank()) {
                            adminVm.reviewKyc(pharm, KycStatus.REJECTED, reason)
                            inspectedPharmacy = null
                        }
                    }) { Text("Reject") }
                    Button(onClick = {
                        adminVm.reviewKyc(pharm, KycStatus.APPROVED, reason.ifBlank { "Verified by Admin" })
                        inspectedPharmacy = null
                    }, modifier = Modifier.testTag("admin_approve_kyc_button")) {
                        Text("Approve")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { inspectedPharmacy = null }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun AdminPharmaciesTab(adminVm: AdminViewModel) {
    val pharmacies by adminVm.pharmacies.collectAsStateWithLifecycle()
    var subTarget by remember { mutableStateOf<Pharmacy?>(null) }

    if (pharmacies.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.Center
        ) {
            IllustratedEmptyStateView(
                illustrationRes = R.drawable.img_pharmacy_dashboard_hero_1797099525336,
                illustrationDescription = "No pharmacies registered illustration",
                title = "No pharmacies onboarded yet",
                subtitle = "Registered medical stores and their subscription plans will appear here."
            )
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(pharmacies, key = { it.id }) { pharm ->
                MedBidCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(pharm.storeName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = "${pharm.subscriptionPlan} • ${pharm.subscriptionStatus} (Rs. ${pharm.subscriptionPricePkr}/mo)",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = "Selling: ${if (pharm.sellingEnabled) "Enabled" else "Blocked"} • Hidden: ${pharm.hidden}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(pharm.subscriptionStatus, if (pharm.sellingEnabled) Tone.SUCCESS else Tone.WARNING)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { subTarget = pharm }, modifier = Modifier.weight(1f)) {
                            Text("Manage Plan")
                        }
                        OutlinedButton(
                            onClick = { adminVm.togglePharmacyHidden(pharm, !pharm.hidden, "Admin visibility toggle") },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (pharm.hidden) "Restore" else "Hide")
                        }
                    }
                }
            }
        }
    }

    subTarget?.let { pharm ->
        var selectedStatus by remember { mutableStateOf(SubscriptionStatus.ACTIVE) }
        var selectedPlan by remember { mutableStateOf(SubscriptionPlan.fromRaw(pharm.subscriptionPlan)) }
        var extendDays by remember { mutableStateOf("30") }
        var reason by remember { mutableStateOf("Subscription verified by Admin") }

        AlertDialog(
            onDismissRequest = { subTarget = null },
            title = { Text("Manage ${pharm.storeName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Plan Tier", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SubscriptionPlan.entries.forEach { p ->
                            FilterChip(selected = selectedPlan == p, onClick = { selectedPlan = p }, label = { Text("Rs.${p.monthlyPkr}") })
                        }
                    }
                    Text("Status", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(SubscriptionStatus.TRIAL, SubscriptionStatus.ACTIVE, SubscriptionStatus.SUSPENDED).forEach { st ->
                            FilterChip(selected = selectedStatus == st, onClick = { selectedStatus = st }, label = { Text(st.name) })
                        }
                    }
                    OutlinedTextField(
                        value = extendDays,
                        onValueChange = { extendDays = it.filter(Char::isDigit) },
                        label = { Text("Extend by Days") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Audit Reason") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    adminVm.manageSubscription(
                        pharmacy = pharm,
                        status = selectedStatus,
                        plan = selectedPlan,
                        extendDays = extendDays.toIntOrNull() ?: 30,
                        reason = reason
                    )
                    subTarget = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { subTarget = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun AdminCatalogTab(sessionVm: SessionViewModel, adminVm: AdminViewModel) {
    val cities by sessionVm.allCities.collectAsStateWithLifecycle()
    val medicines by sessionVm.medicines.collectAsStateWithLifecycle()
    var showAddCity by remember { mutableStateOf(false) }
    var showAddMed by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Shared Cities (${cities.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                OutlinedButton(onClick = { showAddCity = true }) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("City")
                }
            }
        }
        items(cities, key = { it.id }) { city ->
            MedBidCard(onClick = { adminVm.saveCity(city.copy(active = !city.active, supported = !city.active)) }) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${city.name} (${city.province})", fontWeight = FontWeight.SemiBold)
                        Text("Tap to ${if (city.active) "deactivate" else "activate"} for customers & pharmacies", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    StatusPill(if (city.active) "Active" else "Inactive", if (city.active) Tone.SUCCESS else Tone.NEUTRAL)
                }
            }
        }
        item {
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Medicine Catalog (${medicines.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                OutlinedButton(onClick = { showAddMed = true }) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Medicine")
                }
            }
        }
        items(medicines, key = { it.id }) { med ->
            MedBidCard {
                Text("${med.name} ${med.strength}", fontWeight = FontWeight.SemiBold)
                Text("${med.genericName} • ${med.brand} • ${med.dosageForm}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    if (showAddCity) {
        var name by remember { mutableStateOf("") }
        var province by remember { mutableStateOf("Punjab") }
        AlertDialog(
            onDismissRequest = { showAddCity = false },
            title = { Text("Add / Update City") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("City Name") })
                    OutlinedTextField(value = province, onValueChange = { province = it }, label = { Text("Province") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.length >= 2) {
                        adminVm.saveCity(City(name = name, province = province, active = true))
                        showAddCity = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddCity = false }) { Text("Cancel") } }
        )
    }

    if (showAddMed) {
        var name by remember { mutableStateOf("") }
        var generic by remember { mutableStateOf("") }
        var brand by remember { mutableStateOf("") }
        var strength by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddMed = false },
            title = { Text("Add Medicine to Master Catalog") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Medicine Name") })
                    OutlinedTextField(value = generic, onValueChange = { generic = it }, label = { Text("Generic Name") })
                    OutlinedTextField(value = brand, onValueChange = { brand = it }, label = { Text("Brand") })
                    OutlinedTextField(value = strength, onValueChange = { strength = it }, label = { Text("Strength (e.g. 500mg)") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        adminVm.saveMedicine(name, generic, brand, strength, "Tablet", "General", listOf("tablet", "strip", "box"))
                        showAddMed = false
                    }
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showAddMed = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun AdminDisputesTab(adminVm: AdminViewModel) {
    val disputes by adminVm.disputes.collectAsStateWithLifecycle()
    val auditLogs by adminVm.auditLogs.collectAsStateWithLifecycle()
    var targetDispute by remember { mutableStateOf<Dispute?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeaderRow(title = "Order Disputes", countBadge = disputes.size.toString())
        }
        if (disputes.isEmpty()) {
            item {
                IllustratedEmptyStateView(
                    illustrationRes = R.drawable.img_admin_ops_hero_1797099524316,
                    illustrationDescription = "No active disputes illustration",
                    title = "All clear — no open disputes",
                    subtitle = "Customer or pharmacy order issues will show here for resolution."
                )
            }
        } else {
            items(disputes, key = { it.id }) { d ->
                MedBidCard(onClick = { targetDispute = d }) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(d.type.replace("_", " "), fontWeight = FontWeight.Bold)
                        StatusPill(d.status, if (d.status == "RESOLVED") Tone.SUCCESS else Tone.WARNING)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(d.description, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("Immutable Audit Logs (${auditLogs.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }
        items(auditLogs.take(15), key = { it.id }) { log ->
            MedBidCard {
                Text("${log.action} • ${log.targetType}:${log.targetId}", style = MaterialTheme.typography.labelLarge)
                Text("By ${log.adminEmail}: ${log.reason}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    targetDispute?.let { dispute ->
        var resolution by remember { mutableStateOf(dispute.resolution ?: "") }
        AlertDialog(
            onDismissRequest = { targetDispute = null },
            title = { Text("Resolve Dispute") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(dispute.description, style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(value = resolution, onValueChange = { resolution = it }, label = { Text("Resolution Notes") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    adminVm.resolveDispute(dispute, DisputeStatus.RESOLVED, resolution, resolution)
                    targetDispute = null
                }) { Text("Mark Resolved") }
            },
            dismissButton = { TextButton(onClick = { targetDispute = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun AdminSettingsTab(sessionVm: SessionViewModel, adminVm: AdminViewModel) {
    val current by sessionVm.platformSettings.collectAsStateWithLifecycle()
    var appName by remember(current.appName) { mutableStateOf(current.appName) }
    var supportEmail by remember(current.supportEmail) { mutableStateOf(current.supportEmail) }
    var supportPhone by remember(current.supportPhone) { mutableStateOf(current.supportPhone) }
    var quoteExpiry by remember(current.defaultQuoteExpiryMinutes) { mutableStateOf(current.defaultQuoteExpiryMinutes.toString()) }
    var trialDays by remember(current.defaultTrialDays) { mutableStateOf(current.defaultTrialDays.toString()) }
    var subPrice by remember(current.monthlySubscriptionPricePkr) { mutableStateOf(current.monthlySubscriptionPricePkr.toString()) }
    var commission by remember(current.commissionPercent) { mutableStateOf(current.commissionPercent.toString()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            MedBidCard {
                Text("Platform Configuration", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = appName, onValueChange = { appName = it }, label = { Text("Product Display Name") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = supportEmail, onValueChange = { supportEmail = it }, label = { Text("Support Email") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = supportPhone, onValueChange = { supportPhone = it }, label = { Text("Support Phone") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = quoteExpiry, onValueChange = { quoteExpiry = it.filter(Char::isDigit) }, label = { Text("Default Quote Expiry (min)") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = trialDays, onValueChange = { trialDays = it.filter(Char::isDigit) }, label = { Text("Pharmacy Free Trial (days)") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = subPrice, onValueChange = { subPrice = it.filter(Char::isDigit) }, label = { Text("Monthly Subscription (Rs.)") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = commission, onValueChange = { commission = it }, label = { Text("Commission (%)") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        adminVm.savePlatformSettings(
                            PlatformSettings(
                                id = "global",
                                appName = appName,
                                supportEmail = supportEmail,
                                supportPhone = supportPhone,
                                defaultQuoteExpiryMinutes = quoteExpiry.toLongOrNull() ?: 30L,
                                defaultTrialDays = trialDays.toLongOrNull() ?: 30L,
                                monthlySubscriptionPricePkr = subPrice.toLongOrNull() ?: 500L,
                                commissionPercent = commission.toDoubleOrNull() ?: 0.0,
                                maxPrescriptionSizeMb = current.maxPrescriptionSizeMb
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth().testTag("save_platform_settings_button")
                ) {
                    Text("Save Global Settings")
                }
            }
        }
    }
}
