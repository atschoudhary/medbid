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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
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
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.config.AppConfig
import com.example.data.model.FulfillmentType
import com.example.data.model.ItemAvailability
import com.example.data.model.MarketplaceRules
import com.example.data.model.QuoteItem
import com.example.data.model.UiState
import com.example.ui.components.Base64ImagePreview
import com.example.ui.components.CountdownTimerBadge
import com.example.ui.components.MedBidCard
import com.example.ui.components.PriceBreakdownCard
import com.example.ui.components.SkeletonLoadingList
import com.example.ui.viewmodel.PharmacyViewModel
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuoteBuilderScreen(
    requestId: String,
    pharmacyVm: PharmacyViewModel,
    onBack: () -> Unit
) {
    val request by pharmacyVm.observeRequest(requestId).collectAsStateWithLifecycle(initialValue = null)
    val prescription by pharmacyVm.observePrescription(requestId).collectAsStateWithLifecycle(initialValue = null)
    val pharmacyState by pharmacyVm.myPharmacy.collectAsStateWithLifecycle()
    val isBusy by pharmacyVm.isBusy.collectAsStateWithLifecycle()

    val pharmacy = (pharmacyState as? UiState.Success)?.data
    val quoteItems = remember { mutableStateListOf<QuoteItem>() }
    var initialized by remember(requestId) { mutableStateOf(false) }

    var deliveryFeeText by remember(pharmacy?.deliveryFeePkr) {
        mutableStateOf((pharmacy?.deliveryFeePkr ?: 100L).toString())
    }
    var etaText by remember { mutableStateOf("35") }
    var quoteNotes by remember { mutableStateOf("") }
    var newCustomMedName by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(request) {
        val req = request
        if (req != null && !initialized) {
            quoteItems.clear()
            if (req.items.isNotEmpty()) {
                quoteItems.addAll(
                    req.items.map { item ->
                        QuoteItem(
                            itemId = item.itemId,
                            medicineName = item.medicineName,
                            strength = item.strength,
                            requestedQty = item.quantity,
                            requestedUnit = item.unit,
                            availability = ItemAvailability.AVAILABLE.name,
                            offeredQty = item.quantity,
                            offeredUnit = item.unit,
                            unitPricePkr = 0L,
                            subtotalPkr = 0L,
                            notes = ""
                        )
                    }
                )
            }
            initialized = true
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Build Quote • ${request?.requestCode ?: ""}") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("quote_builder_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        val req = request
        if (req == null || pharmacy == null) {
            SkeletonLoadingList(modifier = Modifier.padding(padding))
            return@Scaffold
        }

        val fulfillment = FulfillmentType.fromRaw(req.fulfillmentType)
        val effectiveDelivery = if (fulfillment == FulfillmentType.PICKUP) 0L else deliveryFeeText.toLongOrNull() ?: 0L
        val totals = MarketplaceRules.calculateQuoteTotals(
            items = quoteItems,
            fulfillmentType = fulfillment,
            deliveryFeePkr = effectiveDelivery
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                MedBidCard {
                    Text(
                        text = "Area: ${req.customerArea}, ${req.cityName} (${fulfillment.label})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (!req.notes.isNullOrBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text("Customer notes: ${req.notes}", style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(Modifier.height(8.dp))
                    CountdownTimerBadge(expiresAtMillis = req.expiresAtMillis)
                    prescription?.let { rx ->
                        Spacer(Modifier.height(10.dp))
                        Base64ImagePreview(base64 = rx.previewBase64, fileName = rx.fileName)
                    }
                }
            }

            if (req.hasPrescription) {
                item {
                    MedBidCard {
                        Text("Transcribe / Add Item from Prescription", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = newCustomMedName,
                                onValueChange = { newCustomMedName = it },
                                label = { Text("Medicine & strength") },
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                            Button(onClick = {
                                if (newCustomMedName.isNotBlank()) {
                                    quoteItems.add(
                                        QuoteItem(
                                            itemId = UUID.randomUUID().toString().take(8),
                                            medicineName = newCustomMedName.trim(),
                                            requestedQty = 1L,
                                            requestedUnit = "pack",
                                            availability = ItemAvailability.AVAILABLE.name,
                                            offeredQty = 1L,
                                            offeredUnit = "pack",
                                            unitPricePkr = 0L,
                                            subtotalPkr = 0L
                                        )
                                    )
                                    newCustomMedName = ""
                                }
                            }) {
                                Icon(Icons.Filled.Add, contentDescription = "Add")
                            }
                        }
                    }
                }
            }

            itemsIndexed(quoteItems, key = { _, item -> item.itemId }) { idx, item ->
                QuoteLineItemEditor(
                    item = item,
                    onUpdate = { updated -> quoteItems[idx] = updated }
                )
            }

            item {
                MedBidCard {
                    Text("Delivery & ETA", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (fulfillment == FulfillmentType.DELIVERY) {
                            OutlinedTextField(
                                value = deliveryFeeText,
                                onValueChange = { deliveryFeeText = it.filter(Char::isDigit) },
                                label = { Text("Delivery Fee (Rs.)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("quote_delivery_fee"),
                                singleLine = true
                            )
                        }
                        OutlinedTextField(
                            value = etaText,
                            onValueChange = { etaText = it.filter(Char::isDigit) },
                            label = { Text("ETA (minutes)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quote_eta_minutes"),
                            singleLine = true
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = quoteNotes,
                        onValueChange = { quoteNotes = it },
                        label = { Text("Substitute or expiry notes for customer") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item {
                PriceBreakdownCard(
                    medicineSubtotalPkr = totals.medicineSubtotalPkr,
                    deliveryFeePkr = totals.deliveryFeePkr,
                    platformFeePkr = totals.platformFeePkr,
                    grandTotalPkr = totals.grandTotalPkr
                )
            }

            if (formError != null) {
                item {
                    Text(formError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }

            item {
                Button(
                    onClick = {
                        if (quoteItems.isEmpty()) {
                            formError = "Add at least one medicine line item to submit a quote."
                        } else if (quoteItems.none { it.availability != ItemAvailability.UNAVAILABLE.name && it.unitPricePkr > 0L }) {
                            formError = "Enter a valid PKR price for at least one available medicine."
                        } else {
                            formError = null
                            pharmacyVm.submitQuote(
                                request = req,
                                pharmacy = pharmacy,
                                quoteItems = quoteItems.toList(),
                                deliveryFeePkr = effectiveDelivery,
                                etaMinutes = (etaText.toLongOrNull() ?: 35L).coerceIn(5L, 1440L),
                                notes = quoteNotes,
                                onSubmitted = onBack
                            )
                        }
                    },
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("submit_quote_button")
                ) {
                    Text(if (isBusy) "Sending Quote..." else "Send Quote (${AppConfig.DEFAULT_CURRENCY_SYMBOL} ${totals.grandTotalPkr})")
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun QuoteLineItemEditor(
    item: QuoteItem,
    onUpdate: (QuoteItem) -> Unit
) {
    var showUnitMenu by remember { mutableStateOf(false) }
    val avail = ItemAvailability.fromRaw(item.availability)

    MedBidCard {
        Text(
            text = "${item.medicineName} ${item.strength}".trim(),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Requested: ${item.requestedQty} ${item.requestedUnit}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ItemAvailability.entries.forEach { option ->
                FilterChip(
                    selected = avail == option,
                    onClick = {
                        val qty = if (option == ItemAvailability.UNAVAILABLE) 0L else item.offeredQty.coerceAtLeast(1L)
                        val sub = MarketplaceRules.calculateItemSubtotalPkr(option, qty, item.unitPricePkr)
                        onUpdate(item.copy(availability = option.name, offeredQty = qty, subtotalPkr = sub))
                    },
                    label = { Text(option.label.substringBefore(" ")) }
                )
            }
        }
        if (avail != ItemAvailability.UNAVAILABLE) {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = item.offeredQty.toString(),
                    onValueChange = { raw ->
                        val q = raw.filter(Char::isDigit).toLongOrNull() ?: 0L
                        onUpdate(
                            item.copy(
                                offeredQty = q,
                                subtotalPkr = MarketplaceRules.calculateItemSubtotalPkr(avail, q, item.unitPricePkr)
                            )
                        )
                    },
                    label = { Text("Qty") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(0.9f),
                    singleLine = true
                )
                androidx.compose.foundation.layout.Box(modifier = Modifier.weight(1.1f)) {
                    OutlinedButton(
                        onClick = { showUnitMenu = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                    ) {
                        Text(item.offeredUnit)
                    }
                    DropdownMenu(expanded = showUnitMenu, onDismissRequest = { showUnitMenu = false }) {
                        AppConfig.SUPPORTED_MEDICINE_UNITS.forEach { unit ->
                            DropdownMenuItem(text = { Text(unit) }, onClick = {
                                onUpdate(item.copy(offeredUnit = unit))
                                showUnitMenu = false
                            })
                        }
                    }
                }
                OutlinedTextField(
                    value = if (item.unitPricePkr == 0L) "" else item.unitPricePkr.toString(),
                    onValueChange = { raw ->
                        val p = raw.filter(Char::isDigit).toLongOrNull() ?: 0L
                        onUpdate(
                            item.copy(
                                unitPricePkr = p,
                                subtotalPkr = MarketplaceRules.calculateItemSubtotalPkr(avail, item.offeredQty, p)
                            )
                        )
                    },
                    label = { Text("Unit Rs.") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quote_item_price_${item.itemId}"),
                    singleLine = true
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Item Subtotal: ${AppConfig.DEFAULT_CURRENCY_SYMBOL} ${item.subtotalPkr}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
