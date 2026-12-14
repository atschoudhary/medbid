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
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.MarketplaceRules
import com.example.data.model.RequestStatus
import com.example.data.model.UiState
import com.example.ui.components.CountdownTimerBadge
import com.example.ui.components.ErrorStateView
import com.example.ui.components.IllustratedEmptyStateView
import com.example.ui.components.MedBidCard
import com.example.ui.components.SkeletonLoadingList
import com.example.ui.components.StartupTopBar
import com.example.ui.components.StatusPill
import com.example.ui.components.Tone
import com.example.ui.viewmodel.PharmacyViewModel

@Composable
fun PharmacyRequestsScreen(
    pharmacyVm: PharmacyViewModel,
    onOpenKyc: () -> Unit,
    onOpenQuoteBuilder: (String) -> Unit
) {
    val pharmacyState by pharmacyVm.myPharmacy.collectAsStateWithLifecycle()
    val requestsState by pharmacyVm.incomingRequests.collectAsStateWithLifecycle()
    val myQuotesState by pharmacyVm.myQuotes.collectAsStateWithLifecycle()

    val pharmacy = (pharmacyState as? UiState.Success)?.data
    val myQuotes = (myQuotesState as? UiState.Success)?.data.orEmpty()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            StartupTopBar(
                title = "Incoming Requests",
                subtitle = if (pharmacy != null) "Live medicine bids in ${pharmacy.cityName}" else "City medicine requests"
            )
        }
    ) { padding ->
        if (pharmacy == null || !pharmacy.verified || !pharmacy.sellingEnabled) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp),
                verticalArrangement = Arrangement.Center
            ) {
                IllustratedEmptyStateView(
                    illustrationRes = R.drawable.img_pharmacy_dashboard_hero_1797099525336,
                    illustrationDescription = "Verification required illustration",
                    title = "Verification & Active Access Required",
                    subtitle = "Once your pharmacy KYC is approved and subscription is active, customer requests in your city appear here.",
                    actionLabel = "Check KYC & Store",
                    onAction = onOpenKyc
                )
            }
            return@Scaffold
        }

        when (val s = requestsState) {
            is UiState.Loading -> SkeletonLoadingList(modifier = Modifier.padding(padding))
            is UiState.Error -> ErrorStateView(message = s.message, modifier = Modifier.padding(padding))
            is UiState.Success -> {
                val activeRequests = s.data.filter {
                    RequestStatus.fromRaw(it.status) in setOf(
                        RequestStatus.SUBMITTED,
                        RequestStatus.MATCHING,
                        RequestStatus.OPEN_FOR_QUOTES
                    )
                }
                if (activeRequests.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        IllustratedEmptyStateView(
                            illustrationRes = R.drawable.img_pharmacy_dashboard_hero_1797099525336,
                            illustrationDescription = "No open requests illustration",
                            title = "No open requests in ${pharmacy.cityName}",
                            subtitle = "New customer prescription and medicine requests in your service city will appear here automatically."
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
                        items(activeRequests, key = { it.id }) { req ->
                            val alreadyQuoted = myQuotes.any { it.requestId == req.id }
                            val dist = MarketplaceRules.haversineDistanceKm(
                                pharmacy.latitude, pharmacy.longitude,
                                req.deliveryLat, req.deliveryLng
                            )
                            MedBidCard(modifier = Modifier.testTag("pharmacy_request_card_${req.id}")) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${req.requestCode} • ${req.customerArea}",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${req.fulfillmentType} • ~$dist km away • ${req.items.size} listed item(s)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    StatusPill(
                                        label = if (alreadyQuoted) "Quoted" else "Open",
                                        tone = if (alreadyQuoted) Tone.SUCCESS else Tone.PRIMARY
                                    )
                                }
                                if (req.hasPrescription) {
                                    Spacer(Modifier.height(6.dp))
                                    StatusPill("Prescription Attached", Tone.WARNING)
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CountdownTimerBadge(expiresAtMillis = req.expiresAtMillis)
                                    Button(
                                        onClick = { onOpenQuoteBuilder(req.id) },
                                        enabled = !alreadyQuoted,
                                        modifier = Modifier.testTag("build_quote_${req.id}")
                                    ) {
                                        Text(if (alreadyQuoted) "Quote Sent" else "Create Quote")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
