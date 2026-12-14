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
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.R
import com.example.config.AppConfig
import com.example.data.model.FulfillmentType
import com.example.data.model.Order
import com.example.data.model.OrderStatus
import com.example.data.model.Rider
import com.example.data.model.UiState
import com.example.ui.components.ErrorStateView
import com.example.ui.components.IllustratedEmptyStateView
import com.example.ui.components.MedBidCard
import com.example.ui.components.SkeletonLoadingList
import com.example.ui.components.StartupTopBar
import com.example.ui.components.StatusPill
import com.example.ui.components.Tone
import com.example.ui.viewmodel.PharmacyViewModel

@Composable
fun PharmacyOrdersScreen(pharmacyVm: PharmacyViewModel) {
    val ordersState by pharmacyVm.myOrders.collectAsStateWithLifecycle()
    val ridersState by pharmacyVm.myRiders.collectAsStateWithLifecycle()
    val isBusy by pharmacyVm.isBusy.collectAsStateWithLifecycle()

    val riders = (ridersState as? UiState.Success)?.data.orEmpty().filter { it.active }
    var riderPickerOrder by remember { mutableStateOf<Order?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            StartupTopBar(
                title = "Pharmacy Orders",
                subtitle = "Confirm, pack, and dispatch orders"
            )
        }
    ) { padding ->
        when (val s = ordersState) {
            is UiState.Loading -> SkeletonLoadingList(modifier = Modifier.padding(padding))
            is UiState.Error -> ErrorStateView(message = s.message, modifier = Modifier.padding(padding))
            is UiState.Success -> {
                if (s.data.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        IllustratedEmptyStateView(
                            illustrationRes = R.drawable.img_pharmacy_dashboard_hero_1797099525336,
                            illustrationDescription = "No pharmacy orders yet illustration",
                            title = "No pharmacy orders yet",
                            subtitle = "Accepted customer quotes appear here for confirmation, packing, and rider dispatch."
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
                        items(s.data, key = { it.id }) { order ->
                            val status = OrderStatus.fromRaw(order.status)
                            val fulfillment = FulfillmentType.fromRaw(order.fulfillmentType)
                            MedBidCard(modifier = Modifier.testTag("pharmacy_order_${order.id}")) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${order.orderNumber} • ${order.customerName}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    StatusPill(
                                        label = status.label,
                                        tone = when (status) {
                                            OrderStatus.DELIVERED, OrderStatus.PICKED_UP -> Tone.SUCCESS
                                            OrderStatus.CANCELLED, OrderStatus.REJECTED -> Tone.ERROR
                                            else -> Tone.PRIMARY
                                        }
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "${fulfillment.label} • ${order.deliveryArea} • ${AppConfig.DEFAULT_CURRENCY_SYMBOL} ${order.grandTotalPkr}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (!order.riderName.isNullOrBlank()) {
                                    Text(
                                        text = "Assigned Rider: ${order.riderName} (${order.riderVehicle ?: ""})",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    when (status) {
                                        OrderStatus.PENDING_PHARMACY_CONFIRMATION -> {
                                            Button(
                                                onClick = { pharmacyVm.transitionOrderStatus(order, OrderStatus.CONFIRMED) },
                                                enabled = !isBusy,
                                                modifier = Modifier.weight(1f)
                                            ) { Text("Confirm") }
                                            OutlinedButton(
                                                onClick = { pharmacyVm.transitionOrderStatus(order, OrderStatus.REJECTED) },
                                                enabled = !isBusy,
                                                modifier = Modifier.weight(1f)
                                            ) { Text("Reject") }
                                        }
                                        OrderStatus.CONFIRMED -> {
                                            Button(
                                                onClick = { pharmacyVm.transitionOrderStatus(order, OrderStatus.PREPARING) },
                                                enabled = !isBusy,
                                                modifier = Modifier.fillMaxWidth()
                                            ) { Text("Mark Preparing") }
                                        }
                                        OrderStatus.PREPARING -> {
                                            if (fulfillment == FulfillmentType.PICKUP) {
                                                Button(
                                                    onClick = {
                                                        pharmacyVm.transitionOrderStatus(
                                                            order,
                                                            OrderStatus.READY_FOR_PICKUP,
                                                            pickupInstructions = "Collect at main counter with Order ${order.orderNumber}"
                                                        )
                                                    },
                                                    enabled = !isBusy,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) { Text("Mark Ready for Pickup") }
                                            } else {
                                                OutlinedButton(
                                                    onClick = { riderPickerOrder = order },
                                                    enabled = !isBusy,
                                                    modifier = Modifier.weight(1f)
                                                ) { Text("Assign Rider") }
                                                Button(
                                                    onClick = { pharmacyVm.transitionOrderStatus(order, OrderStatus.OUT_FOR_DELIVERY) },
                                                    enabled = !isBusy,
                                                    modifier = Modifier.weight(1f)
                                                ) { Text("Out for Delivery") }
                                            }
                                        }
                                        OrderStatus.READY_FOR_PICKUP -> {
                                            if (fulfillment == FulfillmentType.PICKUP) {
                                                Button(
                                                    onClick = { pharmacyVm.transitionOrderStatus(order, OrderStatus.PICKED_UP) },
                                                    enabled = !isBusy,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) { Text("Mark Picked Up") }
                                            } else {
                                                Button(
                                                    onClick = { pharmacyVm.transitionOrderStatus(order, OrderStatus.OUT_FOR_DELIVERY) },
                                                    enabled = !isBusy,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) { Text("Out for Delivery") }
                                            }
                                        }
                                        OrderStatus.OUT_FOR_DELIVERY -> {
                                            Button(
                                                onClick = { pharmacyVm.transitionOrderStatus(order, OrderStatus.DELIVERED) },
                                                enabled = !isBusy,
                                                modifier = Modifier.fillMaxWidth()
                                            ) { Text("Mark Delivered") }
                                        }
                                        else -> {}
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    riderPickerOrder?.let { order ->
        AssignRiderDialog(
            riders = riders,
            onDismiss = { riderPickerOrder = null },
            onSelect = { rider ->
                pharmacyVm.assignRider(order, rider)
                riderPickerOrder = null
            }
        )
    }
}

@Composable
private fun AssignRiderDialog(
    riders: List<Rider>,
    onDismiss: () -> Unit,
    onSelect: (Rider) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Assign Delivery Rider") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (riders.isEmpty()) {
                    Text("No active riders found. Add a rider in the Riders tab and have them sign in once to link their account.")
                } else {
                    riders.forEach { rider ->
                        OutlinedButton(
                            onClick = { onSelect(rider) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("${rider.name} • ${rider.vehicleType} (${rider.vehicleNumber})" + if (rider.riderUid.isNullOrBlank()) " [Pending Sign-In]" else "")
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
