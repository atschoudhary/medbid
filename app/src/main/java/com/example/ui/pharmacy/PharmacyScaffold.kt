package com.example.ui.pharmacy

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Store
import androidx.compose.material.icons.outlined.TwoWheeler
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
import com.example.ui.viewmodel.PharmacyViewModel
import com.example.ui.viewmodel.SessionViewModel

enum class PharmacyTab(val label: String) {
    DASHBOARD("Home"),
    REQUESTS("Requests"),
    ORDERS("Orders"),
    RIDERS("Riders"),
    PROFILE("Store")
}

sealed interface PharmacySubRoute {
    data object KycRegistration : PharmacySubRoute
    data class QuoteBuilder(val requestId: String) : PharmacySubRoute
}

@Composable
fun PharmacyScaffold(
    profile: UserProfile,
    sessionVm: SessionViewModel,
    pharmacyVm: PharmacyViewModel,
    onSignOut: () -> Unit,
    adminReturnBar: (@Composable () -> Unit)? = null
) {
    var selectedTab by remember { mutableStateOf(PharmacyTab.DASHBOARD) }
    var subRoute by remember { mutableStateOf<PharmacySubRoute?>(null) }

    val pharmacyState by pharmacyVm.myPharmacy.collectAsStateWithLifecycle()
    val feedback by pharmacyVm.feedback.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var hasAutoPromptedOnboarding by remember { mutableStateOf(false) }

    LaunchedEffect(pharmacyState) {
        val success = pharmacyState as? com.example.data.model.UiState.Success
        if (success != null && success.data == null && !hasAutoPromptedOnboarding) {
            hasAutoPromptedOnboarding = true
            subRoute = PharmacySubRoute.KycRegistration
        }
    }

    LaunchedEffect(feedback) {
        feedback?.let {
            snackbarHostState.showSnackbar(it)
            pharmacyVm.clearFeedback()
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
                        PharmacyTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            val icon = when (tab) {
                                PharmacyTab.DASHBOARD -> if (selected) Icons.Filled.Dashboard else Icons.Outlined.Dashboard
                                PharmacyTab.REQUESTS -> if (selected) Icons.AutoMirrored.Filled.Assignment else Icons.AutoMirrored.Outlined.Assignment
                                PharmacyTab.ORDERS -> if (selected) Icons.Filled.ReceiptLong else Icons.Outlined.ReceiptLong
                                PharmacyTab.RIDERS -> if (selected) Icons.Filled.TwoWheeler else Icons.Outlined.TwoWheeler
                                PharmacyTab.PROFILE -> if (selected) Icons.Filled.Store else Icons.Outlined.Store
                            }
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                modifier = Modifier.testTag("pharmacy_nav_${tab.name.lowercase()}"),
                                colors = medBidNavItemColors(),
                                icon = { Icon(icon, contentDescription = tab.label) },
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
                PharmacySubRoute.KycRegistration -> PharmacyKycScreen(
                    profile = profile,
                    sessionVm = sessionVm,
                    pharmacyVm = pharmacyVm,
                    onBack = { subRoute = null }
                )
                is PharmacySubRoute.QuoteBuilder -> QuoteBuilderScreen(
                    requestId = route.requestId,
                    pharmacyVm = pharmacyVm,
                    onBack = { subRoute = null }
                )
                null -> when (selectedTab) {
                    PharmacyTab.DASHBOARD -> PharmacyDashboardScreen(
                        pharmacyVm = pharmacyVm,
                        onOpenKyc = { subRoute = PharmacySubRoute.KycRegistration },
                        onOpenRequests = { selectedTab = PharmacyTab.REQUESTS },
                        onOpenOrders = { selectedTab = PharmacyTab.ORDERS }
                    )
                    PharmacyTab.REQUESTS -> PharmacyRequestsScreen(
                        pharmacyVm = pharmacyVm,
                        onOpenKyc = { subRoute = PharmacySubRoute.KycRegistration },
                        onOpenQuoteBuilder = { reqId -> subRoute = PharmacySubRoute.QuoteBuilder(reqId) }
                    )
                    PharmacyTab.ORDERS -> PharmacyOrdersScreen(pharmacyVm = pharmacyVm)
                    PharmacyTab.RIDERS -> PharmacyRidersScreen(pharmacyVm = pharmacyVm)
                    PharmacyTab.PROFILE -> PharmacyProfileSubscriptionScreen(
                        sessionVm = sessionVm,
                        pharmacyVm = pharmacyVm,
                        onOpenKyc = { subRoute = PharmacySubRoute.KycRegistration },
                        onSignOut = onSignOut
                    )
                }
            }
        }
    }
}
