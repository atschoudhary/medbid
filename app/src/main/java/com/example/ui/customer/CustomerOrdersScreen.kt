package com.example.ui.customer

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.Column
import com.example.R
import com.example.config.AppConfig
import com.example.data.model.OrderStatus
import com.example.data.model.UiState
import com.example.ui.components.ErrorStateView
import com.example.ui.components.IllustratedEmptyStateView
import com.example.ui.components.MedBidCard
import com.example.ui.components.SkeletonLoadingList
import com.example.ui.components.StartupTopBar
import com.example.ui.components.StatusPill
import com.example.ui.components.Tone
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.CustomerViewModel

@Composable
fun CustomerOrdersScreen(
    customerVm: CustomerViewModel,
    onOpenOrder: (String) -> Unit
) {
    val state by customerVm.orders.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            StartupTopBar(
                title = "My Orders",
                subtitle = "Live fulfillment and pickup status"
            )
        }
    ) { padding ->
        when (val s = state) {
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
                            illustrationRes = R.drawable.img_rider_dispatch_hero_1797099525541,
                            illustrationDescription = "No orders placed yet illustration",
                            title = "No orders placed yet",
                            subtitle = "Accept a pharmacy quote on any medicine request to place your order and track delivery."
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
                            val tone = when (status) {
                                OrderStatus.DELIVERED, OrderStatus.PICKED_UP -> Tone.SUCCESS
                                OrderStatus.CANCELLED, OrderStatus.REJECTED, OrderStatus.EXPIRED -> Tone.ERROR
                                OrderStatus.OUT_FOR_DELIVERY, OrderStatus.READY_FOR_PICKUP -> Tone.PRIMARY
                                else -> Tone.WARNING
                            }
                            MedBidCard(
                                onClick = { onOpenOrder(order.id) },
                                modifier = Modifier.testTag("customer_order_card_${order.id}")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = order.orderNumber,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    StatusPill(label = status.label, tone = tone)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "${order.pharmacyName} • ${order.fulfillmentType}",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${order.items.size} item(s)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${AppConfig.DEFAULT_CURRENCY_SYMBOL} ${order.grandTotalPkr}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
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
