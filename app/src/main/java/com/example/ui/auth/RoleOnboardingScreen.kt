package com.example.ui.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.LocalPharmacy
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.City
import com.example.data.model.MarketplaceRules
import com.example.data.model.UserRole
import com.example.ui.components.FlexibleCityField
import com.example.ui.components.MedBidCard
import com.example.ui.components.StartupRoleHeroBanner
import com.example.ui.components.StartupTopBar
import com.example.ui.components.Tone
import com.example.ui.theme.NavyContainer
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.SurfaceTintSoft
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TealContainer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoleOnboardingScreen(
    defaultName: String,
    email: String,
    cities: List<City>,
    isBootstrappedAdmin: Boolean,
    isSaving: Boolean,
    errorMessage: String?,
    onSaveProfile: (role: UserRole, fullName: String, phone: String, city: City, areaOrAddress: String) -> Unit,
    onSignOut: () -> Unit
) {
    var selectedRole by remember { mutableStateOf<UserRole?>(null) }
    var fullName by remember { mutableStateOf(defaultName) }
    var phone by remember { mutableStateOf("+92300") }
    var selectedCity by remember {
        mutableStateOf(
            cities.firstOrNull { it.id == "lahore" }
                ?: cities.firstOrNull()
                ?: City(id = "lahore", name = "Lahore", province = "Punjab")
        )
    }
    var areaOrAddress by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            StartupTopBar(
                title = "Choose Your Role",
                subtitle = email,
                trailingContent = {
                    OutlinedButton(onClick = onSignOut) {
                        Text("Sign Out")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 560.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                StartupRoleHeroBanner(
                    illustrationRes = R.drawable.img_auth_hero_1797099524301,
                    illustrationDescription = "MedBid onboarding role selection",
                    badgeLabel = "Welcome to MedBid",
                    badgeTone = Tone.PRIMARY,
                    badgeIcon = Icons.Filled.VerifiedUser,
                    title = "How will you use MedBid?",
                    subtitle = "Pick your role below. Medical stores upload their license & store photos right after choosing their city."
                )

                RoleCardOption(
                    title = "Customer",
                    subtitle = "Upload prescriptions or request medicines and compare quotes from verified pharmacies.",
                    icon = Icons.Filled.Person,
                    selected = selectedRole == UserRole.CUSTOMER,
                    testTag = "role_customer_card",
                    onClick = { selectedRole = UserRole.CUSTOMER }
                )

                RoleCardOption(
                    title = "Pharmacy / Medical Store",
                    subtitle = "Receive nearby medicine requests, send competitive quotes, and manage store deliveries.",
                    icon = Icons.Filled.LocalPharmacy,
                    selected = selectedRole == UserRole.PHARMACY,
                    testTag = "role_pharmacy_card",
                    onClick = { selectedRole = UserRole.PHARMACY }
                )

                RoleCardOption(
                    title = "Delivery Rider",
                    subtitle = "Deliver orders for your pharmacy using live GPS tracking and proof of delivery.",
                    icon = Icons.Filled.TwoWheeler,
                    selected = selectedRole == UserRole.RIDER,
                    testTag = "role_rider_card",
                    onClick = { selectedRole = UserRole.RIDER }
                )

                if (isBootstrappedAdmin) {
                    RoleCardOption(
                        title = "Platform Admin",
                        subtitle = "Verify pharmacy KYC licenses, manage cities/medicines, subscriptions, and disputes.",
                        icon = Icons.Filled.AdminPanelSettings,
                        selected = selectedRole == UserRole.ADMIN,
                        testTag = "role_admin_card",
                        onClick = { selectedRole = UserRole.ADMIN }
                    )
                }

                if (selectedRole != null) {
                    MedBidCard {
                        Text(
                            text = "Complete Basic Details",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(10.dp))

                        OutlinedTextField(
                            value = fullName,
                            onValueChange = { fullName = it },
                            label = { Text("Full Name") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_name_input")
                        )
                        Spacer(Modifier.height(8.dp))

                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            label = { Text("Mobile Number (e.g. +923001234567)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_phone_input")
                        )
                        Spacer(Modifier.height(8.dp))

                        FlexibleCityField(
                            selectedCity = selectedCity,
                            cities = cities,
                            onCitySelected = { selectedCity = it },
                            label = "City (Changeable Anytime)",
                            supportingText = "Shared city list for customers & pharmacies. Search or add any city as needed.",
                            testTag = "onboarding_city_field"
                        )

                        if (selectedRole == UserRole.CUSTOMER) {
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = areaOrAddress,
                                onValueChange = { areaOrAddress = it },
                                label = { Text("Default Area / Address (e.g. Johar Town Block G)") },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        val shownError = validationError ?: errorMessage
                        if (shownError != null) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = shownError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = {
                                validationError = null
                                if (fullName.trim().length < 2) {
                                    validationError = "Please enter your full name."
                                    return@Button
                                }
                                if (!MarketplaceRules.validatePakistaniPhone(phone)) {
                                    validationError = "Enter a valid Pakistani phone number (e.g. +923001234567 or 03001234567)."
                                    return@Button
                                }
                                onSaveProfile(selectedRole!!, fullName.trim(), phone.trim(), selectedCity, areaOrAddress.trim())
                            },
                            enabled = !isSaving,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("complete_onboarding_button")
                        ) {
                            Text(if (isSaving) "Creating Profile..." else "Continue as ${selectedRole!!.name.lowercase().replaceFirstChar { it.uppercase() }}")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoleCardOption(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (selected) SurfaceTintSoft else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) TealAccent else MaterialTheme.colorScheme.outline
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(42.dp),
                shape = RoundedCornerShape(12.dp),
                color = if (selected) TealContainer else NavyContainer
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (selected) TealAccent else NavyPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
