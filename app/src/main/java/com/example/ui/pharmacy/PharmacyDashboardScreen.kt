package com.example.ui.pharmacy

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.config.AppConfig
import com.example.data.model.KycStatus
import com.example.data.model.MarketplaceRules
import com.example.data.model.OrderStatus
import com.example.data.model.SubscriptionStatus
import com.example.data.model.UiState
import com.example.ui.components.ErrorStateView
import com.example.ui.components.IllustratedEmptyStateView
import com.example.ui.components.MedBidCard
import com.example.ui.components.MetricGridTile
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.SkeletonLoadingList
import com.example.ui.components.StartupRoleHeroBanner
import com.example.ui.components.StartupTopBar
import com.example.ui.components.StatusPill
import com.example.ui.components.Tone
import com.example.ui.components.VerifiedPharmacyBadge
import com.example.ui.theme.AmberWarningContainer
import com.example.ui.theme.CrimsonErrorContainer
import com.example.ui.theme.OnAmberWarningContainer
import com.example.ui.theme.OnCrimsonErrorContainer
import com.example.ui.viewmodel.PharmacyViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PharmacyDashboardScreen(
    pharmacyVm: PharmacyViewModel,
    onOpenKyc: () -> Unit,
    onOpenRequests: () -> Unit,
    onOpenOrders: () -> Unit
) {
    val pharmacyState by pharmacyVm.myPharmacy.collectAsStateWithLifecycle()
    val requestsState by pharmacyVm.incomingRequests.collectAsStateWithLifecycle()
    val quotesState by pharmacyVm.myQuotes.collectAsStateWithLifecycle()
    val ordersState by pharmacyVm.myOrders.collectAsStateWithLifecycle()

    val loadedPharmacy = (pharmacyState as? UiState.Success)?.data

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            StartupTopBar(
                title = loadedPharmacy?.storeName ?: "Pharmacy Dashboard",
                subtitle = if (loadedPharmacy != null) "${loadedPharmacy.area}, ${loadedPharmacy.cityName}" else "Verified Store Portal",
                badgeLabel = if (loadedPharmacy?.verified == true) "Verified" else null,
                badgeTone = Tone.SUCCESS
            )
        }
    ) { padding ->
        when (val state = pharmacyState) {
            is UiState.Loading -> SkeletonLoadingList(modifier = Modifier.padding(padding))
            is UiState.Error -> ErrorStateView(message = state.message, modifier = Modifier.padding(padding))
            is UiState.Success -> {
                val pharmacy = state.data
                if (pharmacy == null) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        IllustratedEmptyStateView(
                            illustrationRes = R.drawable.img_pharmacy_dashboard_hero_1797099525336,
                            illustrationDescription = "Register medical store illustration",
                            title = "Finish Your Pharmacy Setup",
                            subtitle = "Add your drug sale license, owner CNIC, pharmacist details, and store photos to start quoting. Includes a 30-day free trial.",
                            actionLabel = "Complete Store Setup",
                            onAction = onOpenKyc
                        )
                    }
                } else {
                    val kycStatus = KycStatus.fromRaw(pharmacy.kycStatus)
                    val subStatus = SubscriptionStatus.fromRaw(pharmacy.subscriptionStatus)
                    val requests = (requestsState as? UiState.Success)?.data.orEmpty()
                    val quotes = (quotesState as? UiState.Success)?.data.orEmpty()
                    val orders = (ordersState as? UiState.Success)?.data.orEmpty()

                    val activeOrders = orders.count { !OrderStatus.fromRaw(it.status).terminal }
                    val completedOrders = orders.filter {
                        OrderStatus.fromRaw(it.status) in setOf(OrderStatus.DELIVERED, OrderStatus.PICKED_UP)
                    }
                    val monthlySalesPkr = completedOrders.sumOf { it.grandTotalPkr }
                    val responseRate = if (requests.isEmpty()) 100 else ((quotes.size * 100) / requests.size).coerceAtMost(100)
                    val licenseExpiringSoon = MarketplaceRules.isLicenseExpiringSoon(pharmacy)

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        item {
                            StartupRoleHeroBanner(
                                illustrationRes = R.drawable.img_pharmacy_dashboard_hero_1797099525336,
                                illustrationDescription = "Pharmacy store operations and bidding illustration",
                                badgeLabel = "${kycStatus.label} • ${subStatus.label}",
                                badgeTone = when {
                                    kycStatus == KycStatus.APPROVED && subStatus in setOf(SubscriptionStatus.TRIAL, SubscriptionStatus.ACTIVE) -> Tone.SUCCESS
                                    kycStatus in setOf(KycStatus.REJECTED, KycStatus.SUSPENDED) -> Tone.ERROR
                                    else -> Tone.WARNING
                                },
                                badgeIcon = Icons.Filled.Verified,
                                title = pharmacy.storeName,
                                subtitle = "Respond quickly to customer requests in ${pharmacy.cityName}, send itemized quotes, and dispatch riders.",
                                primaryActionLabel = "View Requests",
                                primaryActionIcon = Icons.AutoMirrored.Filled.Assignment,
                                primaryActionTag = "dashboard_view_requests_button",
                                onPrimaryAction = onOpenRequests,
                                secondaryActionLabel = "Manage Orders",
                                secondaryActionIcon = Icons.Filled.ReceiptLong,
                                secondaryActionTag = "dashboard_view_orders_button",
                                onSecondaryAction = onOpenOrders
                            )
                        }

                        if (pharmacy.verified) {
                            item {
                                MedBidCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Store Status",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "License ${pharmacy.licenseNumber} • ${pharmacy.operatingHours}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        VerifiedPharmacyBadge()
                                    }
                                }
                            }
                        }

                        if (kycStatus != KycStatus.APPROVED) {
                            item {
                                Surface(
                                    color = if (kycStatus in setOf(KycStatus.REJECTED, KycStatus.SUSPENDED)) CrimsonErrorContainer else AmberWarningContainer,
                                    shape = MaterialTheme.shapes.medium,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                ) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Text(
                                            text = when (kycStatus) {
                                                KycStatus.DRAFT -> "Finish your store setup and document uploads to start receiving customer requests."
                                                KycStatus.SUBMITTED, KycStatus.UNDER_REVIEW -> "Your store documents are being verified by our team."
                                                KycStatus.NEEDS_CORRECTION -> "Action Required: ${pharmacy.kycNotes ?: "Please update the flagged details."}"
                                                KycStatus.REJECTED -> "Verification Declined: ${pharmacy.kycNotes ?: "Contact support."}"
                                                KycStatus.SUSPENDED -> "Store Paused: ${pharmacy.kycNotes ?: "Contact support."}"
                                                else -> ""
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (kycStatus in setOf(KycStatus.REJECTED, KycStatus.SUSPENDED)) OnCrimsonErrorContainer else OnAmberWarningContainer
                                        )
                                        Spacer(Modifier.height(10.dp))
                                        OutlinedButton(
                                            onClick = onOpenKyc,
                                            modifier = Modifier.testTag("dashboard_open_kyc_button")
                                        ) {
                                            Text("Store Details & Docs")
                                        }
                                    }
                                }
                            }
                        }

                        if (licenseExpiringSoon) {
                            val fmt = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
                            item {
                                Surface(
                                    color = AmberWarningContainer,
                                    shape = MaterialTheme.shapes.medium,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                ) {
                                    Text(
                                        text = "Drug Sale License expires on ${fmt.format(Date(pharmacy.licenseExpiryMillis))}. Renew and upload updated documents to avoid disruption.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = OnAmberWarningContainer,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            }
                        }

                        item {
                            SectionHeaderRow(title = "Store Performance")
                        }

                        // Unified 2-Column MetricGridTile Layout
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    MetricGridTile(
                                        label = "New Requests",
                                        value = requests.size.toString(),
                                        icon = Icons.AutoMirrored.Filled.Assignment,
                                        tone = Tone.PRIMARY,
                                        modifier = Modifier.weight(1f),
                                        onClick = onOpenRequests
                                    )
                                    MetricGridTile(
                                        label = "Quotes Sent",
                                        value = quotes.size.toString(),
                                        icon = Icons.Filled.Payments,
                                        tone = Tone.SUCCESS,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    MetricGridTile(
                                        label = "Active Orders",
                                        value = activeOrders.toString(),
                                        icon = Icons.Filled.LocalShipping,
                                        tone = Tone.WARNING,
                                        modifier = Modifier.weight(1f),
                                        onClick = onOpenOrders
                                    )
                                    MetricGridTile(
                                        label = "Completed",
                                        value = completedOrders.size.toString(),
                                        icon = Icons.Filled.CheckCircle,
                                        tone = Tone.SUCCESS,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    MetricGridTile(
                                        label = "Store Sales",
                                        value = "${AppConfig.DEFAULT_CURRENCY_SYMBOL} $monthlySalesPkr",
                                        icon = Icons.Filled.AccountBalanceWallet,
                                        tone = Tone.PRIMARY,
                                        modifier = Modifier.weight(1f)
                                    )
                                    MetricGridTile(
                                        label = "Response Rate",
                                        value = "$responseRate%",
                                        icon = Icons.Filled.Speed,
                                        tone = Tone.SUCCESS,
                                        modifier = Modifier.weight(1f)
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
