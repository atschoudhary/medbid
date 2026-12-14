package com.example.ui.customer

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import com.example.config.AppConfig
import com.example.data.model.ItemAvailability
import com.example.data.model.MarketplaceRules
import com.example.data.model.Quote
import com.example.data.model.QuoteSortOption
import com.example.data.model.QuoteStatus
import com.example.data.model.RequestStatus
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.Base64ImagePreview
import com.example.ui.components.CountdownTimerBadge
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MedBidCard
import com.example.ui.components.PriceBreakdownCard
import com.example.ui.components.StatusPill
import com.example.ui.components.Tone
import com.example.ui.components.VerifiedPharmacyBadge
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.CustomerViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuoteComparisonScreen(
    requestId: String,
    profile: UserProfile,
    customerVm: CustomerViewModel,
    onBack: () -> Unit,
    onOrderCreated: (String) -> Unit
) {
    val request by customerVm.observeRequest(requestId).collectAsStateWithLifecycle(initialValue = null)
    val quotes by customerVm.observeQuotesForRequest(requestId).collectAsStateWithLifecycle(initialValue = emptyList())
    val prescription by customerVm.observePrescription(requestId).collectAsStateWithLifecycle(initialValue = null)
    val addressesState by customerVm.addresses.collectAsStateWithLifecycle()
    val isBusy by customerVm.isBusy.collectAsStateWithLifecycle()

    var sortOption by remember { mutableStateOf(QuoteSortOption.LOWEST_TOTAL) }
    var inspectedQuote by remember { mutableStateOf<Quote?>(null) }

    val sortedQuotes = remember(quotes, sortOption) {
        when (sortOption) {
            QuoteSortOption.LOWEST_TOTAL -> quotes.sortedBy { it.grandTotalPkr }
            QuoteSortOption.FASTEST_DELIVERY -> quotes.sortedBy { it.etaMinutes }
            QuoteSortOption.HIGHEST_RATING -> quotes.sortedByDescending { it.pharmacyRating }
            QuoteSortOption.NEAREST_PHARMACY -> quotes.sortedBy { it.pharmacyDistanceKm }
        }
    }

    val addresses = (addressesState as? UiState.Success)?.data.orEmpty()
    val preferredAddress = addresses.firstOrNull { it.defaultAddress } ?: addresses.firstOrNull()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(request?.requestCode ?: "Compare Quotes") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("quotes_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    val req = request
                    if (req != null && RequestStatus.fromRaw(req.status) in setOf(
                            RequestStatus.SUBMITTED,
                            RequestStatus.MATCHING,
                            RequestStatus.OPEN_FOR_QUOTES
                        )
                    ) {
                        IconButton(
                            onClick = { customerVm.cancelRequest(req.id) },
                            modifier = Modifier.testTag("cancel_request_button")
                        ) {
                            Icon(Icons.Filled.Cancel, contentDescription = "Cancel Request")
                        }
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            request?.let { req ->
                item {
                    MedBidCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${req.cityName} • ${req.customerArea}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            StatusPill(
                                label = RequestStatus.fromRaw(req.status).label,
                                tone = Tone.PRIMARY
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Fulfillment: ${req.fulfillmentType} • Matched pharmacies: ${req.eligiblePharmacyIds.size}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (req.items.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            req.items.forEach { item ->
                                Text(
                                    text = "• ${item.medicineName} ${item.strength} — ${item.quantity} ${item.unit}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                        prescription?.let { rx ->
                            Spacer(Modifier.height(10.dp))
                            Base64ImagePreview(base64 = rx.previewBase64, fileName = rx.fileName)
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Competing Pharmacy Quotes (${sortedQuotes.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(QuoteSortOption.entries) { option ->
                        FilterChip(
                            selected = sortOption == option,
                            onClick = { sortOption = option },
                            label = { Text(option.label) },
                            modifier = Modifier.testTag("sort_${option.name.lowercase()}")
                        )
                    }
                }
            }

            if (sortedQuotes.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Filled.LocalOffer,
                        title = "Waiting for pharmacy bids",
                        subtitle = "Verified pharmacies in your city are reviewing your request. Quotes typically arrive within minutes."
                    )
                }
            } else {
                items(sortedQuotes, key = { it.id }) { quote ->
                    val status = QuoteStatus.fromRaw(quote.status)
                    val acceptable = MarketplaceRules.isQuoteAcceptable(quote)
                    MedBidCard(
                        onClick = { inspectedQuote = quote },
                        modifier = Modifier.testTag("quote_card_${quote.id}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = quote.pharmacyName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(4.dp))
                                if (quote.pharmacyVerified) {
                                    VerifiedPharmacyBadge()
                                }
                            }
                            Text(
                                text = "${AppConfig.DEFAULT_CURRENCY_SYMBOL} ${quote.grandTotalPkr}",
                                style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Star, contentDescription = null, tint = AmberWarning, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(2.dp))
                                Text("${quote.pharmacyRating} (${quote.pharmacyCompletedOrders})", style = MaterialTheme.typography.bodySmall)
                            }
                            Text("${quote.pharmacyDistanceKm} km", style = MaterialTheme.typography.bodySmall)
                            Text("ETA ${quote.etaMinutes} min", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Availability: ${quote.availabilitySummary} • Delivery Rs. ${quote.deliveryFeePkr}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (status == QuoteStatus.ACTIVE) {
                                CountdownTimerBadge(expiresAtMillis = quote.expiresAtMillis)
                            } else {
                                StatusPill(
                                    label = status.label,
                                    tone = if (status == QuoteStatus.ACCEPTED) Tone.SUCCESS else Tone.NEUTRAL
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { inspectedQuote = quote }) {
                                    Text("Details")
                                }
                                if (acceptable && request?.status != RequestStatus.ORDER_CREATED.name) {
                                    Button(
                                        onClick = {
                                            request?.let { req ->
                                                customerVm.acceptQuote(
                                                    request = req,
                                                    quote = quote,
                                                    allQuotes = quotes,
                                                    profile = profile,
                                                    deliveryAddress = preferredAddress?.address ?: req.customerArea,
                                                    deliveryArea = preferredAddress?.area ?: req.customerArea,
                                                    onOrderCreated = onOrderCreated
                                                )
                                            }
                                        },
                                        enabled = !isBusy,
                                        modifier = Modifier.testTag("accept_quote_${quote.id}")
                                    ) {
                                        Text("Accept")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    inspectedQuote?.let { quote ->
        ModalBottomSheet(onDismissRequest = { inspectedQuote = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = quote.pharmacyName,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                if (quote.pharmacyVerified) VerifiedPharmacyBadge()
                Text(
                    text = "ETA ${quote.etaMinutes} min • ${quote.pharmacyDistanceKm} km away",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                HorizontalDivider()
                Text("Itemized Medicines", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                quote.items.forEach { item ->
                    val avail = ItemAvailability.fromRaw(item.availability)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${item.medicineName} ${item.strength}".trim(), fontWeight = FontWeight.Medium)
                            Text(
                                text = "${avail.label} • ${item.offeredQty} ${item.offeredUnit} × Rs. ${item.unitPricePkr}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "${AppConfig.DEFAULT_CURRENCY_SYMBOL} ${item.subtotalPkr}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                PriceBreakdownCard(
                    medicineSubtotalPkr = quote.medicineSubtotalPkr,
                    deliveryFeePkr = quote.deliveryFeePkr,
                    platformFeePkr = quote.platformFeePkr,
                    grandTotalPkr = quote.grandTotalPkr
                )
                if (!quote.notes.isNullOrBlank()) {
                    Text(
                        text = "Pharmacy Note: ${quote.notes}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (MarketplaceRules.isQuoteAcceptable(quote) && request?.status != RequestStatus.ORDER_CREATED.name) {
                    Button(
                        onClick = {
                            val req = request ?: return@Button
                            inspectedQuote = null
                            customerVm.acceptQuote(
                                request = req,
                                quote = quote,
                                allQuotes = quotes,
                                profile = profile,
                                deliveryAddress = preferredAddress?.address ?: req.customerArea,
                                deliveryArea = preferredAddress?.area ?: req.customerArea,
                                onOrderCreated = onOrderCreated
                            )
                        },
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("modal_accept_quote_button")
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Accept Quote (${AppConfig.DEFAULT_CURRENCY_SYMBOL} ${quote.grandTotalPkr})")
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}
