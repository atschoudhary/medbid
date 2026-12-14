package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.repository.OrderAndTrackingRepository
import com.example.data.repository.PharmacyAndAdminRepository
import com.example.data.repository.RequestAndQuoteRepository
import com.example.data.repository.UserAndCatalogRepository
import com.example.ui.admin.AdminScaffold
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.RoleOnboardingScreen
import com.example.ui.auth.signOut
import com.example.ui.components.ErrorStateView
import com.example.ui.components.OfflineStatusBanner
import com.example.ui.components.SkeletonLoadingList
import com.example.ui.customer.CustomerScaffold
import com.example.ui.pharmacy.PharmacyScaffold
import com.example.ui.rider.RiderScaffold
import com.example.ui.theme.MedBidTheme
import com.example.ui.viewmodel.AdminViewModel
import com.example.ui.viewmodel.CustomerViewModel
import com.example.ui.viewmodel.PharmacyViewModel
import com.example.ui.viewmodel.RiderViewModel
import com.example.ui.viewmodel.SessionViewModel
import com.example.util.NetworkMonitor
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT
            )
        )
        setContent {
            MedBidTheme(darkTheme = false) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MedBidApp()
                }
            }
        }
    }
}

private fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

@Composable
fun MedBidApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val authUserFlow = remember { Firebase.auth.authStateFlow() }
    val currentUser by authUserFlow.collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)
    val isOnline by remember(context) { NetworkMonitor.observeIsOnline(context) }
        .collectAsStateWithLifecycle(initialValue = true)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        OfflineStatusBanner(isOnline = isOnline)

        val user = currentUser
        if (user == null) {
            AuthScreen(onAuthSuccess = {})
        } else {
            key(user.uid) {
                AuthenticatedMedBidShell(
                    firebaseUser = user,
                    onSignOut = {
                        signOut(
                            credentialManager = credentialManager,
                            scope = scope
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedMedBidShell(
    firebaseUser: FirebaseUser,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val db = remember(context) {
        FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
    }
    val userRepo = remember(db) { UserAndCatalogRepository(db) }
    val requestRepo = remember(db) { RequestAndQuoteRepository(db) }
    val orderRepo = remember(db) { OrderAndTrackingRepository(db) }
    val pharmRepo = remember(db) { PharmacyAndAdminRepository(db) }

    val uid = firebaseUser.uid
    val email = firebaseUser.email.orEmpty()

    val sessionVm: SessionViewModel = viewModel(
        key = "session_$uid",
        factory = viewModelFactory {
            initializer { SessionViewModel(userRepo, uid, email) }
        }
    )

    val profileState by sessionVm.userProfile.collectAsStateWithLifecycle()
    val cities by sessionVm.cities.collectAsStateWithLifecycle()
    val isSavingProfile by sessionVm.isSavingProfile.collectAsStateWithLifecycle()
    val profileMessage by sessionVm.profileMessage.collectAsStateWithLifecycle()
    val rolePreview by sessionVm.rolePreviewOverride.collectAsStateWithLifecycle()

    when (val pState = profileState) {
        is UiState.Loading -> SkeletonLoadingList()
        is UiState.Error -> ErrorStateView(message = pState.message)
        is UiState.Success -> {
            val profile = pState.data
            if (profile == null) {
                RoleOnboardingScreen(
                    defaultName = firebaseUser.displayName ?: "",
                    email = email,
                    cities = cities,
                    isBootstrappedAdmin = sessionVm.isBootstrappedAdmin,
                    isSaving = isSavingProfile,
                    errorMessage = profileMessage,
                    onSaveProfile = { role, fullName, phone, city, area ->
                        sessionVm.saveProfile(
                            role = role,
                            fullName = fullName,
                            phone = phone,
                            city = city,
                            photoUrl = firebaseUser.photoUrl?.toString(),
                            initialAddressArea = area
                        )
                    },
                    onSignOut = onSignOut
                )
            } else {
                val baseRole = UserRole.fromRaw(profile.role)
                val effectiveRole = if (sessionVm.isBootstrappedAdmin && rolePreview != null) {
                    rolePreview!!
                } else {
                    baseRole
                }

                val adminReturnBar: (@Composable () -> Unit)? =
                    if (sessionVm.isBootstrappedAdmin && rolePreview != null && rolePreview != UserRole.ADMIN) {
                        {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Admin Preview: ${effectiveRole.name}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                    TextButton(
                                        onClick = { sessionVm.setRolePreview(null) },
                                        modifier = Modifier.testTag("exit_admin_preview")
                                    ) {
                                        Text("Back to Admin")
                                    }
                                }
                            }
                        }
                    } else null

                RoleDestinationHost(
                    effectiveRole = effectiveRole,
                    profile = profile,
                    uid = uid,
                    email = email,
                    db = db,
                    userRepo = userRepo,
                    requestRepo = requestRepo,
                    orderRepo = orderRepo,
                    pharmRepo = pharmRepo,
                    sessionVm = sessionVm,
                    onSignOut = onSignOut,
                    adminReturnBar = adminReturnBar
                )
            }
        }
    }
}

@Composable
private fun RoleDestinationHost(
    effectiveRole: UserRole,
    profile: UserProfile,
    uid: String,
    email: String,
    db: FirebaseFirestore,
    userRepo: UserAndCatalogRepository,
    requestRepo: RequestAndQuoteRepository,
    orderRepo: OrderAndTrackingRepository,
    pharmRepo: PharmacyAndAdminRepository,
    sessionVm: SessionViewModel,
    onSignOut: () -> Unit,
    adminReturnBar: (@Composable () -> Unit)?
) {
    when (effectiveRole) {
        UserRole.CUSTOMER -> {
            val customerVm: CustomerViewModel = viewModel(
                key = "customer_$uid",
                factory = viewModelFactory {
                    initializer { CustomerViewModel(userRepo, requestRepo, orderRepo, uid) }
                }
            )
            CustomerScaffold(
                profile = profile,
                sessionVm = sessionVm,
                customerVm = customerVm,
                onSignOut = onSignOut,
                adminReturnBar = adminReturnBar
            )
        }
        UserRole.PHARMACY -> {
            val pharmacyVm: PharmacyViewModel = viewModel(
                key = "pharmacy_$uid",
                factory = viewModelFactory {
                    initializer { PharmacyViewModel(pharmRepo, requestRepo, orderRepo, uid) }
                }
            )
            PharmacyScaffold(
                profile = profile,
                sessionVm = sessionVm,
                pharmacyVm = pharmacyVm,
                onSignOut = onSignOut,
                adminReturnBar = adminReturnBar
            )
        }
        UserRole.RIDER -> {
            val riderVm: RiderViewModel = viewModel(
                key = "rider_$uid",
                factory = viewModelFactory {
                    initializer { RiderViewModel(pharmRepo, orderRepo, uid, email) }
                }
            )
            RiderScaffold(
                profile = profile,
                sessionVm = sessionVm,
                riderVm = riderVm,
                onSignOut = onSignOut,
                adminReturnBar = adminReturnBar
            )
        }
        UserRole.ADMIN -> {
            val adminVm: AdminViewModel = viewModel(
                key = "admin_$uid",
                factory = viewModelFactory {
                    initializer { AdminViewModel(pharmRepo, db, uid, email) }
                }
            )
            AdminScaffold(
                sessionVm = sessionVm,
                adminVm = adminVm,
                onSwitchRolePreview = { preview -> sessionVm.setRolePreview(preview) },
                onSignOut = onSignOut
            )
        }
    }
}
