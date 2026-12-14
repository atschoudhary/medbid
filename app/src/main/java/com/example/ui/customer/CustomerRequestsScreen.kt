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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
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
import com.example.ui.viewmodel.CustomerViewModel

@Composable
fun CustomerRequestsScreen(
    customerVm: CustomerViewModel,
    onCreateRequest: () -> Unit,
    onOpenRequest: (String) -> Unit
) {
    val state by customerVm.requests.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            StartupTopBar(
                title = "My Medicine Requests",
                subtitle = "Track live bids and expiry timers"
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onCreateRequest,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("fab_new_request")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "New medicine request")
            }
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
                            illustrationRes = R.drawable.img_customer_rx_hero_1797099524641,
                            illustrationDescription = "No requests yet illustration",
                            title = "No requests yet",
                            subtitle = "Send a prescription or medicine list to start receiving competitive pharmacy quotes.",
                            actionLabel = "Create Request",
                            onAction = onCreateRequest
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
                        items(s.data, key = { it.id }) { req ->
                            val reqStatus = RequestStatus.fromRaw(req.status)
                            val tone = when (reqStatus) {
                                RequestStatus.ORDER_CREATED, RequestStatus.COMPLETED -> Tone.SUCCESS
                                RequestStatus.CANCELLED, RequestStatus.EXPIRED -> Tone.ERROR
                                RequestStatus.OPEN_FOR_QUOTES, RequestStatus.QUOTE_SELECTED -> Tone.PRIMARY
                                else -> Tone.NEUTRAL
                            }
                            MedBidCard(
                                onClick = { onOpenRequest(req.id) },
                                modifier = Modifier.testTag("customer_request_card_${req.id}")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${req.requestCode} • ${req.cityName}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    StatusPill(label = reqStatus.label, tone = tone)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "${req.customerArea} • ${req.fulfillmentType} • ${req.quoteCount} quote(s)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (req.items.isNotEmpty()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = req.items.joinToString(", ") { "${it.medicineName} (${it.quantity} ${it.unit})" },
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 2
                                    )
                                }
                                if (reqStatus in setOf(RequestStatus.OPEN_FOR_QUOTES, RequestStatus.SUBMITTED, RequestStatus.MATCHING)) {
                                    Spacer(Modifier.height(8.dp))
                                    CountdownTimerBadge(expiresAtMillis = req.expiresAtMillis)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
