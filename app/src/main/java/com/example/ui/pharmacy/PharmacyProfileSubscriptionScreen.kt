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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.config.AppConfig
import com.example.data.model.City
import com.example.data.model.MarketplaceRules
import com.example.data.model.SubscriptionPlan
import com.example.data.model.SubscriptionStatus
import com.example.data.model.UiState
import com.example.ui.components.FlexibleCityField
import com.example.ui.components.InteractiveLocationPinMapCard
import com.example.ui.components.MapPinKind
import com.example.ui.components.MedBidCard
import com.example.ui.components.StartupTopBar
import com.example.ui.components.StatusPill
import com.example.ui.components.Tone
import com.example.ui.viewmodel.PharmacyViewModel
import com.example.ui.viewmodel.SessionViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PharmacyProfileSubscriptionScreen(
    sessionVm: SessionViewModel,
    pharmacyVm: PharmacyViewModel,
    onOpenKyc: () -> Unit,
    onSignOut: () -> Unit
) {
    val cities by sessionVm.cities.collectAsStateWithLifecycle()
    val pharmacyState by pharmacyVm.myPharmacy.collectAsStateWithLifecycle()
    val subscriptions by pharmacyVm.mySubscriptions.collectAsStateWithLifecycle()
    val isBusy by pharmacyVm.isBusy.collectAsStateWithLifecycle()
    val pharmacy = (pharmacyState as? UiState.Success)?.data

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            StartupTopBar(
                title = "Store & Subscription",
                subtitle = pharmacy?.storeName ?: "Delivery & Plan Settings",
                trailingContent = {
                    IconButton(onClick = onSignOut, modifier = Modifier.testTag("pharmacy_sign_out_icon")) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out")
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (pharmacy != null) {
                item {
                    var selectedCity by remember(pharmacy.cityId, pharmacy.cityName) {
                        mutableStateOf(
                            cities.firstOrNull { it.id == pharmacy.cityId }
                                ?: if (pharmacy.cityName.isNotBlank()) {
                                    MarketplaceRules.buildCustomCity(pharmacy.cityName)
                                } else {
                                    cities.firstOrNull() ?: City(id = "lahore", name = "Lahore", province = "Punjab")
                                }
                        )
                    }
                    var storeLat by remember(pharmacy.latitude) { mutableDoubleStateOf(pharmacy.latitude) }
                    var storeLng by remember(pharmacy.longitude) { mutableDoubleStateOf(pharmacy.longitude) }
                    var areaText by remember(pharmacy.area) { mutableStateOf(pharmacy.area) }
                    var deliveryAvailable by remember(pharmacy.deliveryAvailable) { mutableStateOf(pharmacy.deliveryAvailable) }
                    var radiusText by remember(pharmacy.deliveryRadiusKm) { mutableStateOf(pharmacy.deliveryRadiusKm.toInt().toString()) }
                    var feeText by remember(pharmacy.deliveryFeePkr) { mutableStateOf(pharmacy.deliveryFeePkr.toString()) }
                    var minOrderText by remember(pharmacy.minimumOrderPkr) { mutableStateOf(pharmacy.minimumOrderPkr.toString()) }
                    var hoursText by remember(pharmacy.operatingHours) { mutableStateOf(pharmacy.operatingHours) }

                    InteractiveLocationPinMapCard(
                        title = "Store Location on Map",
                        subtitle = "Customers see your store distance in ${selectedCity.name}. Tap or use GPS to update.",
                        latitude = storeLat,
                        longitude = storeLng,
                        pinKind = MapPinKind.PHARMACY,
                        pinLabel = pharmacy.storeName,
                        mapHeight = 180.dp,
                        testTag = "pharmacy_store_settings_mapbox",
                        onLocationSelected = { lat, lng ->
                            storeLat = lat
                            storeLng = lng
                        }
                    )
                    Spacer(Modifier.height(14.dp))

                    MedBidCard {
                        Text("Service Area & Delivery Settings", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(10.dp))
                        FlexibleCityField(
                            selectedCity = selectedCity,
                            cities = cities,
                            onCitySelected = {
                                selectedCity = it
                                storeLat = it.latitude
                                storeLng = it.longitude
                            },
                            label = "Store Operating City",
                            supportingText = "Change your city anytime to receive customer requests there.",
                            testTag = "pharmacy_store_city_field"
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = areaText,
                            onValueChange = { areaText = it },
                            label = { Text("Area / Locality (${selectedCity.name})") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Offer Home Delivery")
                            Switch(checked = deliveryAvailable, onCheckedChange = { deliveryAvailable = it })
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = radiusText,
                                onValueChange = { radiusText = it.filter(Char::isDigit) },
                                label = { Text("Radius (km)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = feeText,
                                onValueChange = { feeText = it.filter(Char::isDigit) },
                                label = { Text("Default Fee Rs.") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = minOrderText,
                            onValueChange = { minOrderText = it.filter(Char::isDigit) },
                            label = { Text("Minimum Order (Rs.)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = hoursText,
                            onValueChange = { hoursText = it },
                            label = { Text("Operating Hours") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = {
                                pharmacyVm.updateServiceArea(
                                    pharmacyId = pharmacy.id,
                                    city = selectedCity,
                                    area = areaText,
                                    latitude = storeLat,
                                    longitude = storeLng,
                                    deliveryAvailable = deliveryAvailable,
                                    deliveryRadiusKm = radiusText.toDoubleOrNull() ?: 10.0,
                                    deliveryFeePkr = feeText.toLongOrNull() ?: 100L,
                                    minimumOrderPkr = minOrderText.toLongOrNull() ?: 0L,
                                    operatingHours = hoursText
                                )
                            },
                            enabled = !isBusy,
                            modifier = Modifier.fillMaxWidth().testTag("save_store_settings_button")
                        ) {
                            Text("Save Store Settings")
                        }
                    }
                }

                item {
                    val subStatus = SubscriptionStatus.fromRaw(pharmacy.subscriptionStatus)
                    val dateStr = remember(pharmacy.subscriptionExpiresAtMillis) {
                        if (pharmacy.subscriptionExpiresAtMillis > 0L) {
                            SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(pharmacy.subscriptionExpiresAtMillis))
                        } else "Pending"
                    }
                    MedBidCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Marketplace Subscription", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            StatusPill(
                                label = subStatus.label,
                                tone = if (subStatus in setOf(SubscriptionStatus.TRIAL, SubscriptionStatus.ACTIVE)) Tone.SUCCESS else Tone.ERROR
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Current Plan: ${SubscriptionPlan.fromRaw(pharmacy.subscriptionPlan).label} (${AppConfig.DEFAULT_CURRENCY_SYMBOL} ${pharmacy.subscriptionPricePkr}/month)",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Valid through: $dateStr • Commission: ${AppConfig.INITIAL_PLATFORM_COMMISSION_PERCENT}%",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        SubscriptionPlan.entries.forEach { plan ->
                            Text(
                                text = "• ${plan.label}: ${AppConfig.DEFAULT_CURRENCY_SYMBOL} ${plan.monthlyPkr}/mo",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "All new verified pharmacies start with a 30-day free trial, followed by Rs. 500/month Basic Marketplace Access. Contact Admin support for manual JazzCash/Easypaisa/Bank renewal.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (subscriptions.isNotEmpty()) {
                item {
                    Text("Billing & Trial History", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                items(subscriptions, key = { it.id }) { sub ->
                    MedBidCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(sub.planName, fontWeight = FontWeight.SemiBold)
                            StatusPill(sub.status, Tone.PRIMARY)
                        }
                        Text(
                            text = "${AppConfig.DEFAULT_CURRENCY_SYMBOL} ${sub.amountPkr} • ${sub.paymentMethod}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = onOpenKyc,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("View / Edit KYC Registration")
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pharmacy_sign_out_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Sign Out")
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
