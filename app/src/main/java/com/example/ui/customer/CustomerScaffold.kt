package com.example.ui.customer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.UserProfile
import com.example.ui.components.medBidNavItemColors
import com.example.ui.notifications.NotificationsScreen
import com.example.ui.viewmodel.CustomerViewModel
import com.example.ui.viewmodel.SessionViewModel

enum class CustomerTab(val label: String) {
    HOME("Home"),
    REQUESTS("Requests"),
    ORDERS("Orders"),
    NOTIFICATIONS("Alerts"),
    PROFILE("Profile")
}

sealed interface CustomerSubRoute {
    data class CreateRequest(val initialTab: Int = 0) : CustomerSubRoute
    data class QuoteComparison(val requestId: String) : CustomerSubRoute
    data class OrderTracking(val orderId: String) : CustomerSubRoute
}

@Composable
fun CustomerScaffold(
    profile: UserProfile,
    sessionVm: SessionViewModel,
    customerVm: CustomerViewModel,
    onSignOut: () -> Unit,
    adminReturnBar: (@Composable () -> Unit)? = null
) {
    var selectedTab by remember { mutableStateOf(CustomerTab.HOME) }
    var subRoute by remember { mutableStateOf<CustomerSubRoute?>(null) }

    val unreadCount by sessionVm.unreadCount.collectAsStateWithLifecycle()
    val feedback by customerVm.feedback.collectAsStateWithLifecycle()
    val profileMessage by sessionVm.profileMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(feedback) {
        feedback?.let {
            snackbarHostState.showSnackbar(it)
            customerVm.clearFeedback()
        }
    }
    LaunchedEffect(profileMessage) {
        profileMessage?.let {
            snackbarHostState.showSnackbar(it)
            sessionVm.clearMessage()
        }
    }

    if (subRoute != null) {
        BackHandler { subRoute = null }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = { adminReturnBar?.invoke() },
        bottomBar = {
            if (subRoute == null) {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp
                    ) {
                        CustomerTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            val icon = when (tab) {
                                CustomerTab.HOME -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
                                CustomerTab.REQUESTS -> if (selected) Icons.AutoMirrored.Filled.Assignment else Icons.AutoMirrored.Outlined.Assignment
                                CustomerTab.ORDERS -> if (selected) Icons.Filled.ReceiptLong else Icons.Outlined.ReceiptLong
                                CustomerTab.NOTIFICATIONS -> if (selected) Icons.Filled.Notifications else Icons.Outlined.Notifications
                                CustomerTab.PROFILE -> if (selected) Icons.Filled.Person else Icons.Outlined.Person
                            }
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                modifier = Modifier.testTag("customer_nav_${tab.name.lowercase()}"),
                                colors = medBidNavItemColors(),
                                icon = {
                                    if (tab == CustomerTab.NOTIFICATIONS && unreadCount > 0) {
                                        BadgedBox(badge = { Badge { Text(unreadCount.coerceAtMost(99).toString()) } }) {
                                            Icon(icon, contentDescription = tab.label)
                                        }
                                    } else {
                                        Icon(icon, contentDescription = tab.label)
                                    }
                                },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (val route = subRoute) {
                is CustomerSubRoute.CreateRequest -> {
                    CreateRequestScreen(
                        profile = profile,
                        sessionVm = sessionVm,
                        customerVm = customerVm,
                        initialMethodTab = route.initialTab,
                        onBack = { subRoute = null },
                        onRequestCreated = { reqId ->
                            selectedTab = CustomerTab.REQUESTS
                            subRoute = CustomerSubRoute.QuoteComparison(reqId)
                        }
                    )
                }
                is CustomerSubRoute.QuoteComparison -> {
                    QuoteComparisonScreen(
                        requestId = route.requestId,
                        profile = profile,
                        customerVm = customerVm,
                        onBack = { subRoute = null },
                        onOrderCreated = { orderId ->
                            selectedTab = CustomerTab.ORDERS
                            subRoute = CustomerSubRoute.OrderTracking(orderId)
                        }
                    )
                }
                is CustomerSubRoute.OrderTracking -> {
                    OrderTrackingScreen(
                        orderId = route.orderId,
                        profile = profile,
                        customerVm = customerVm,
                        onBack = { subRoute = null }
                    )
                }
                null -> when (selectedTab) {
                    CustomerTab.HOME -> CustomerHomeScreen(
                        profile = profile,
                        sessionVm = sessionVm,
                        customerVm = customerVm,
                        onUploadPrescription = { subRoute = CustomerSubRoute.CreateRequest(0) },
                        onAddMedicines = { subRoute = CustomerSubRoute.CreateRequest(1) },
                        onOpenRequest = { subRoute = CustomerSubRoute.QuoteComparison(it) },
                        onOpenOrder = { subRoute = CustomerSubRoute.OrderTracking(it) }
                    )
                    CustomerTab.REQUESTS -> CustomerRequestsScreen(
                        customerVm = customerVm,
                        onCreateRequest = { subRoute = CustomerSubRoute.CreateRequest(0) },
                        onOpenRequest = { subRoute = CustomerSubRoute.QuoteComparison(it) }
                    )
                    CustomerTab.ORDERS -> CustomerOrdersScreen(
                        customerVm = customerVm,
                        onOpenOrder = { subRoute = CustomerSubRoute.OrderTracking(it) }
                    )
                    CustomerTab.NOTIFICATIONS -> {
                        val notifState by sessionVm.notifications.collectAsStateWithLifecycle()
                        NotificationsScreen(
                            notificationsState = notifState,
                            onNotificationClick = { notif ->
                                sessionVm.markNotificationRead(notif.id)
                                when {
                                    notif.type.contains("QUOTE") || notif.type.contains("REQUEST") -> {
                                        if (notif.entityId.isNotBlank()) subRoute = CustomerSubRoute.QuoteComparison(notif.entityId)
                                    }
                                    notif.type.contains("ORDER") -> {
                                        if (notif.entityId.isNotBlank()) subRoute = CustomerSubRoute.OrderTracking(notif.entityId)
                                    }
                                }
                            }
                        )
                    }
                    CustomerTab.PROFILE -> CustomerProfileScreen(
                        profile = profile,
                        sessionVm = sessionVm,
                        customerVm = customerVm,
                        onSignOut = onSignOut
                    )
                }
            }
        }
    }
}
