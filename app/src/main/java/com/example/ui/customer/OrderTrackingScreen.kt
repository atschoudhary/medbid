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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.model.FulfillmentType
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.UserProfile
import com.example.ui.components.LiveDeliveryMapCard
import com.example.ui.components.MedBidCard
import com.example.ui.components.PriceBreakdownCard
import com.example.ui.components.SkeletonLoadingList
import com.example.ui.components.StatusPill
import com.example.ui.components.Tone
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.ClinicalEmerald
import com.example.ui.viewmodel.CustomerViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderTrackingScreen(
    orderId: String,
    profile: UserProfile,
    customerVm: CustomerViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val order by customerVm.observeOrder(orderId).collectAsStateWithLifecycle(initialValue = null)
    val tracking by customerVm.observeTracking(orderId).collectAsStateWithLifecycle(initialValue = null)
    val isBusy by customerVm.isBusy.collectAsStateWithLifecycle()

    var showReviewDialog by remember { mutableStateOf(false) }
    var showDisputeDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(order?.orderNumber ?: "Order Tracking") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("order_tracking_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        val currentOrder = order
        if (currentOrder == null) {
            SkeletonLoadingList(modifier = Modifier.padding(padding))
        } else {
            val status = OrderStatus.fromRaw(currentOrder.status)
            val fulfillment = FulfillmentType.fromRaw(currentOrder.fulfillmentType)
            val steps = if (fulfillment == FulfillmentType.PICKUP) {
                listOf(
                    OrderStatus.PENDING_PHARMACY_CONFIRMATION,
                    OrderStatus.CONFIRMED,
                    OrderStatus.PREPARING,
                    OrderStatus.READY_FOR_PICKUP,
                    OrderStatus.PICKED_UP
                )
            } else {
                listOf(
                    OrderStatus.PENDING_PHARMACY_CONFIRMATION,
                    OrderStatus.CONFIRMED,
                    OrderStatus.PREPARING,
                    OrderStatus.OUT_FOR_DELIVERY,
                    OrderStatus.DELIVERED
                )
            }
            val activeIdx = steps.indexOf(status).coerceAtLeast(0)

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    MedBidCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = currentOrder.pharmacyName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${PaymentMethod.fromRaw(currentOrder.paymentMethod).label} • ${currentOrder.paymentStatus}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(
                                label = status.label,
                                tone = when (status) {
                                    OrderStatus.DELIVERED, OrderStatus.PICKED_UP -> Tone.SUCCESS
                                    OrderStatus.CANCELLED, OrderStatus.REJECTED -> Tone.ERROR
                                    else -> Tone.PRIMARY
                                }
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        steps.forEachIndexed { idx, step ->
                            val reached = idx <= activeIdx && status !in setOf(OrderStatus.CANCELLED, OrderStatus.REJECTED)
                            Row(
                                modifier = Modifier.padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (reached) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = if (reached) ClinicalEmerald else MaterialTheme.colorScheme.outlineVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = step.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (idx == activeIdx) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }

                if (fulfillment == FulfillmentType.DELIVERY) {
                    item {
                        LiveDeliveryMapCard(
                            pharmacyName = currentOrder.pharmacyName,
                            pharmacyLat = currentOrder.pharmacyLat,
                            pharmacyLng = currentOrder.pharmacyLng,
                            destinationLabel = currentOrder.deliveryArea,
                            destinationLat = currentOrder.deliveryLat,
                            destinationLng = currentOrder.deliveryLng,
                            riderLat = tracking?.riderLat,
                            riderLng = tracking?.riderLng,
                            etaMinutes = tracking?.etaMinutes,
                            riderName = currentOrder.riderName
                        )
                    }
                } else {
                    item {
                        MedBidCard {
                            Text(
                                text = "Store Pickup Directions",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(currentOrder.pharmacyAddress, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = "Hours: ${currentOrder.pharmacyHours} • Phone: ${currentOrder.pharmacyPhone}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (!currentOrder.pickupInstructions.isNullOrBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "Pickup Note: ${currentOrder.pickupInstructions}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = {
                                    AppConfig.openMapsNavigation(
                                        context,
                                        currentOrder.pharmacyLat,
                                        currentOrder.pharmacyLng,
                                        currentOrder.pharmacyName
                                    )
                                },
                                modifier = Modifier.testTag("pickup_google_maps_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Open Pharmacy in Google Maps")
                            }
                        }
                    }
                }

                item {
                    MedBidCard {
                        Text("Ordered Medicines", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        currentOrder.items.forEach { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${item.medicineName} (${item.offeredQty} ${item.offeredUnit})")
                                Text("${AppConfig.DEFAULT_CURRENCY_SYMBOL} ${item.subtotalPkr}", fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }

                item {
                    PriceBreakdownCard(
                        medicineSubtotalPkr = currentOrder.medicineSubtotalPkr,
                        deliveryFeePkr = currentOrder.deliveryFeePkr,
                        platformFeePkr = currentOrder.platformFeePkr,
                        grandTotalPkr = currentOrder.grandTotalPkr
                    )
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (status == OrderStatus.PENDING_PHARMACY_CONFIRMATION) {
                            OutlinedButton(
                                onClick = { customerVm.cancelPendingOrder(currentOrder) },
                                enabled = !isBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("cancel_order_button")
                            ) {
                                Icon(Icons.Filled.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Cancel Order")
                            }
                        }

                        if (status in setOf(OrderStatus.DELIVERED, OrderStatus.PICKED_UP) && !currentOrder.reviewed) {
                            Button(
                                onClick = { showReviewDialog = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("rate_order_button")
                            ) {
                                Icon(Icons.Filled.Star, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Rate Pharmacy & Delivery")
                            }
                        }

                        OutlinedButton(
                            onClick = { showDisputeDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("report_order_issue_button")
                        ) {
                            Icon(Icons.Filled.ReportProblem, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Report Issue / Dispute")
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }

            if (showReviewDialog) {
                ReviewOrderDialog(
                    pharmacyName = currentOrder.pharmacyName,
                    onDismiss = { showReviewDialog = false },
                    onSubmit = { pharmRating, delRating, comment ->
                        customerVm.submitReview(
                            order = currentOrder,
                            customerName = profile.fullName,
                            pharmacyRating = pharmRating,
                            deliveryRating = delRating,
                            comment = comment,
                            onDone = { showReviewDialog = false }
                        )
                    }
                )
            }

            if (showDisputeDialog) {
                DisputeOrderDialog(
                    onDismiss = { showDisputeDialog = false },
                    onSubmit = { type, desc ->
                        customerVm.submitDispute(
                            order = currentOrder,
                            type = type,
                            description = desc,
                            onDone = { showDisputeDialog = false }
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun ReviewOrderDialog(
    pharmacyName: String,
    onDismiss: () -> Unit,
    onSubmit: (Int, Int, String) -> Unit
) {
    var pharmRating by remember { mutableIntStateOf(5) }
    var deliveryRating by remember { mutableIntStateOf(5) }
    var comment by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rate $pharmacyName") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Pharmacy Experience", style = MaterialTheme.typography.labelLarge)
                Row {
                    (1..5).forEach { star ->
                        IconButton(onClick = { pharmRating = star }) {
                            Icon(
                                imageVector = if (star <= pharmRating) Icons.Filled.Star else Icons.Filled.StarOutline,
                                contentDescription = "$star stars",
                                tint = AmberWarning
                            )
                        }
                    }
                }
                Text("Delivery / Pickup Speed", style = MaterialTheme.typography.labelLarge)
                Row {
                    (1..5).forEach { star ->
                        IconButton(onClick = { deliveryRating = star }) {
                            Icon(
                                imageVector = if (star <= deliveryRating) Icons.Filled.Star else Icons.Filled.StarOutline,
                                contentDescription = "$star stars",
                                tint = AmberWarning
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it },
                    label = { Text("Feedback (optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(pharmRating, deliveryRating, comment) },
                modifier = Modifier.testTag("submit_review_button")
            ) {
                Text("Submit")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun DisputeOrderDialog(
    onDismiss: () -> Unit,
    onSubmit: (String, String) -> Unit
) {
    var issueType by remember { mutableStateOf("MISSING_ITEM") }
    var description by remember { mutableStateOf("") }
    val types = listOf("MISSING_ITEM", "WRONG_MEDICINE", "DELAYED_DELIVERY", "OVERCHARGE", "OTHER")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Report an Issue") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                types.forEach { t ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.RadioButton(
                            selected = issueType == t,
                            onClick = { issueType = t }
                        )
                        Text(t.replace("_", " "))
                    }
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Describe the issue") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (description.trim().length >= 5) onSubmit(issueType, description) },
                modifier = Modifier.testTag("submit_dispute_button")
            ) {
                Text("Submit Report")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
