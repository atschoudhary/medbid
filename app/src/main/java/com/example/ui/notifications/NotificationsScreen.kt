package com.example.ui.notifications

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
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.NotificationItem
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorStateView
import com.example.ui.components.MedBidCard
import com.example.ui.components.SkeletonLoadingList
import com.example.ui.components.StatusPill
import com.example.ui.components.Tone
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun NotificationsScreen(
    notificationsState: UiState<List<NotificationItem>>,
    onNotificationClick: (NotificationItem) -> Unit,
    modifier: Modifier = Modifier
) {
    when (notificationsState) {
        is UiState.Loading -> SkeletonLoadingList(modifier = modifier)
        is UiState.Error -> ErrorStateView(message = notificationsState.message, modifier = modifier)
        is UiState.Success -> {
            val list = notificationsState.data
            if (list.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Filled.NotificationsNone,
                    title = "No notifications yet",
                    subtitle = "Updates on medicine requests, pharmacy quotes, orders, and KYC status appear here.",
                    modifier = modifier.fillMaxSize()
                )
            } else {
                LazyColumn(
                    modifier = modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(list, key = { it.id }) { notif ->
                        MedBidCard(onClick = { onNotificationClick(notif) }) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = notif.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = if (notif.read) FontWeight.Medium else FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                if (!notif.read) {
                                    StatusPill(label = "New", tone = Tone.PRIMARY)
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = notif.body,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            notif.createdAt?.toDate()?.let { date ->
                                Spacer(Modifier.height(6.dp))
                                val fmt = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
                                Text(
                                    text = fmt.format(date),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
