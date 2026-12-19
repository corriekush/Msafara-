package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.auth.signOutWithCleanup
import com.example.data.HostVerificationStatus
import com.example.data.MsafaraRepository
import com.example.data.StoriesRepository
import com.example.data.TrustRepository
import com.example.data.UiState
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BookingsScreen
import com.example.ui.screens.CreateTripScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.HostProfileScreen
import com.example.ui.screens.HostVerificationScreen
import com.example.ui.screens.MemberProfileScreen
import com.example.ui.screens.MomentsScreen
import com.example.ui.screens.TripDetailScreen
import com.example.ui.viewmodel.MomentsViewModel
import com.example.ui.viewmodel.MsafaraViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private object Routes {
    const val EXPLORE = "explore"
    const val MOMENTS = "moments"
    const val POST = "post"
    const val MY_TRIPS = "my_trips"
    const val TRIP_DETAIL = "trip_detail/{tripId}"
    const val HOST_PROFILE = "host_profile/{hostId}"
    const val MEMBER_PROFILE = "member_profile"
    const val HOST_VERIFICATION = "host_verification"

    fun tripDetail(tripId: String) = "trip_detail/$tripId"
    fun hostProfile(hostId: String) = "host_profile/$hostId"
}

private data class TopDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val topDestinations = listOf(
    TopDestination(
        route = Routes.EXPLORE,
        labelRes = R.string.nav_explore,
        selectedIcon = Icons.Rounded.Explore,
        unselectedIcon = Icons.Outlined.Explore,
        testTag = "nav_explore"
    ),
    TopDestination(
        route = Routes.MOMENTS,
        labelRes = R.string.nav_moments,
        selectedIcon = Icons.Rounded.PlayCircle,
        unselectedIcon = Icons.Outlined.PlayCircleOutline,
        testTag = "nav_moments"
    ),
    TopDestination(
        route = Routes.POST,
        labelRes = R.string.nav_post,
        selectedIcon = Icons.Rounded.AddCircle,
        unselectedIcon = Icons.Outlined.AddCircleOutline,
        testTag = "nav_post"
    ),
    TopDestination(
        route = Routes.MY_TRIPS,
        labelRes = R.string.nav_my_trips,
        selectedIcon = Icons.Rounded.ConfirmationNumber,
        unselectedIcon = Icons.Outlined.ConfirmationNumber,
        testTag = "nav_my_trips"
    )
)

@Composable
fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var isViewerMode by remember { mutableStateOf(false) }
    var showSignInOverlay by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) {
                isViewerMode = false
                showSignInOverlay = false
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null && (!isViewerMode || showSignInOverlay)) {
        AuthScreen(
            onAuthSuccess = {
                currentUser = Firebase.auth.currentUser
                isViewerMode = false
                showSignInOverlay = false
            },
            onBrowseAsViewer = {
                isViewerMode = true
                showSignInOverlay = false
            },
            onBack = if (isViewerMode && showSignInOverlay) {
                { showSignInOverlay = false }
            } else null
        )
    } else {
        val uid = user?.uid.orEmpty()
        val scopeKey = uid.ifBlank { "viewer" }
        val displayName = user?.displayName ?: user?.email?.substringBefore("@") ?: "Viewer"
        val email = user?.email.orEmpty()
        key(scopeKey) {
            val viewModel: MsafaraViewModel = viewModel(
                key = scopeKey,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        MsafaraViewModel(
                            repository = MsafaraRepository(db),
                            trustRepository = TrustRepository(db),
                            currentUserId = uid,
                            currentUserName = displayName,
                            currentUserEmail = email
                        )
                    }
                }
            )
            val momentsViewModel: MomentsViewModel = viewModel(
                key = "moments_$scopeKey",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        MomentsViewModel(
                            storiesRepository = StoriesRepository(db),
                            currentUserId = uid
                        )
                    }
                }
            )
            MsafaraAppShell(
                viewModel = viewModel,
                momentsViewModel = momentsViewModel,
                onRequestSignIn = { showSignInOverlay = true }
            )
        }
    }
}

@Composable
private fun MsafaraAppShell(
    viewModel: MsafaraViewModel,
    momentsViewModel: MomentsViewModel,
    onRequestSignIn: () -> Unit
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showTopChrome = currentRoute in topDestinations.map { it.route }

    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val message by viewModel.message.collectAsStateWithLifecycle()
    val exploreTripsRaw by viewModel.exploreTripsState.collectAsStateWithLifecycle()
    val filteredTrips by viewModel.filteredExploreTrips.collectAsStateWithLifecycle()
    val filters by viewModel.filters.collectAsStateWithLifecycle()
    val myBookingsState by viewModel.myBookingsState.collectAsStateWithLifecycle()
    val hostedTripsState by viewModel.hostedTripsState.collectAsStateWithLifecycle()
    val myProfileState by viewModel.myProfileState.collectAsStateWithLifecycle()
    val myVerificationState by viewModel.myHostVerificationState.collectAsStateWithLifecycle()
    val formContext by viewModel.formContext.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()

    val memberProfile = (myProfileState as? UiState.Success)?.data
    val hostVerification = (myVerificationState as? UiState.Success)?.data
    val isProfileComplete = memberProfile?.isComplete == true
    val isHostVerified = hostVerification != null
    val hostVerificationStatus = hostVerification?.verificationStatus ?: HostVerificationStatus.NONE

    val bookedTripIds = remember(myBookingsState) {
        (myBookingsState as? UiState.Success)?.data?.map { it.tripId }?.toSet() ?: emptySet()
    }
    val bookingsByTripId = remember(myBookingsState) {
        (myBookingsState as? UiState.Success)?.data?.associateBy { it.tripId } ?: emptyMap()
    }
    val rawTripsCount = (exploreTripsRaw as? UiState.Success)?.data?.size ?: 0

    val momentsMessage by momentsViewModel.message.collectAsStateWithLifecycle()

    LaunchedEffect(message) {
        message?.let { text ->
            snackbarHostState.showSnackbar(text)
            viewModel.consumeMessage()
        }
    }

    LaunchedEffect(momentsMessage) {
        momentsMessage?.let { text ->
            snackbarHostState.showSnackbar(text)
            momentsViewModel.consumeMessage()
        }
    }

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (showTopChrome && !useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        topDestinations.forEach { dest ->
                            val selected = backStackEntry?.destination?.hierarchy?.any {
                                it.route == dest.route
                            } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (dest.route == Routes.POST && !viewModel.isSignedIn) {
                                        viewModel.showMessage("Sign in to host a roadtrip group.")
                                        onRequestSignIn()
                                        return@NavigationBarItem
                                    }
                                    if (dest.route == Routes.POST && currentRoute != Routes.POST) {
                                        viewModel.clearFormContext()
                                    }
                                    navigateTopLevel(dest.route)
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                colors = NavigationBarItemDefaults.colors(
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showTopChrome && useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)
                    ) {
                        topDestinations.forEach { dest ->
                            val selected = backStackEntry?.destination?.hierarchy?.any {
                                it.route == dest.route
                            } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    if (dest.route == Routes.POST && !viewModel.isSignedIn) {
                                        viewModel.showMessage("Sign in to host a roadtrip group.")
                                        onRequestSignIn()
                                        return@NavigationRailItem
                                    }
                                    if (dest.route == Routes.POST && currentRoute != Routes.POST) {
                                        viewModel.clearFormContext()
                                    }
                                    navigateTopLevel(dest.route)
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = Routes.EXPLORE
                    ) {
                        composable(Routes.EXPLORE) {
                            ExploreScreen(
                                tripsState = filteredTrips,
                                rawTripsCount = rawTripsCount,
                                filters = filters,
                                currentUserId = viewModel.currentUserId,
                                isSignedIn = viewModel.isSignedIn,
                                bookedTripIds = bookedTripIds,
                                onSearchChange = viewModel::updateSearchQuery,
                                onRegionSelect = viewModel::selectRegion,
                                onStyleSelect = viewModel::selectStyle,
                                onClearFilters = viewModel::clearFilters,
                                onTripClick = { tripId ->
                                    navController.navigate(Routes.tripDetail(tripId))
                                },
                                onPostTripClick = {
                                    if (!viewModel.isSignedIn) {
                                        viewModel.showMessage("Sign in and verify your ID to host a trip.")
                                        onRequestSignIn()
                                    } else {
                                        viewModel.startCreateTrip(null)
                                        navigateTopLevel(Routes.POST)
                                    }
                                },
                                onSignInClick = onRequestSignIn,
                                onTemplateClick = { template ->
                                    if (!viewModel.isSignedIn) {
                                        viewModel.showMessage("Sign in and verify your ID to host a trip.")
                                        onRequestSignIn()
                                    } else {
                                        viewModel.startCreateTrip(template)
                                        navigateTopLevel(Routes.POST)
                                    }
                                },
                                modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)
                            )
                        }

                        composable(Routes.MOMENTS) {
                            val availableTrips = (exploreTripsRaw as? UiState.Success)?.data ?: emptyList()
                            MomentsScreen(
                                momentsViewModel = momentsViewModel,
                                availableTrips = availableTrips,
                                isSignedIn = viewModel.isSignedIn,
                                currentUserId = viewModel.currentUserId,
                                currentUserName = memberProfile?.fullName?.ifBlank { viewModel.currentUserName }
                                    ?: viewModel.currentUserName,
                                currentUserAvatarBase64 = memberProfile?.profilePhotoBase64.orEmpty(),
                                isVerifiedHost = isHostVerified,
                                onHostClick = { hostId ->
                                    if (hostId.isNotBlank()) {
                                        navController.navigate(Routes.hostProfile(hostId))
                                    }
                                },
                                onTripClick = { tripId ->
                                    if (tripId.isNotBlank()) {
                                        navController.navigate(Routes.tripDetail(tripId))
                                    }
                                },
                                onRequireSignIn = onRequestSignIn,
                                modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)
                            )
                        }

                        composable(Routes.POST) {
                            val editing = formContext.editingTrip
                            CreateTripScreen(
                                editingTrip = editing,
                                template = formContext.template,
                                isHostVerified = isHostVerified,
                                isSubmitting = isSubmitting,
                                onOpenHostVerification = {
                                    navController.navigate(Routes.HOST_VERIFICATION)
                                },
                                onPublish = { title, region, style, origin, destination, pickupPoint,
                                              departureDate, durationDays, vehicleType, totalSeats,
                                              priceKes, coverKey, description, included,
                                              paymentMethod, paymentNumber, paymentAccount ->
                                    if (editing != null) {
                                        viewModel.updateTrip(
                                            trip = editing,
                                            title = title,
                                            region = region,
                                            style = style,
                                            origin = origin,
                                            destination = destination,
                                            pickupPoint = pickupPoint,
                                            departureDate = departureDate,
                                            durationDays = durationDays,
                                            vehicleType = vehicleType,
                                            totalSeats = totalSeats,
                                            priceKes = priceKes,
                                            coverKey = coverKey,
                                            description = description,
                                            included = included,
                                            paymentMethod = paymentMethod,
                                            paymentNumber = paymentNumber,
                                            paymentAccount = paymentAccount
                                        ) {
                                            navController.navigate(Routes.tripDetail(editing.id)) {
                                                popUpTo(Routes.EXPLORE)
                                            }
                                        }
                                    } else {
                                        viewModel.createTrip(
                                            title = title,
                                            region = region,
                                            style = style,
                                            origin = origin,
                                            destination = destination,
                                            pickupPoint = pickupPoint,
                                            departureDate = departureDate,
                                            durationDays = durationDays,
                                            vehicleType = vehicleType,
                                            totalSeats = totalSeats,
                                            priceKes = priceKes,
                                            coverKey = coverKey,
                                            description = description,
                                            included = included,
                                            paymentMethod = paymentMethod,
                                            paymentNumber = paymentNumber,
                                            paymentAccount = paymentAccount
                                        ) { newTripId ->
                                            navController.navigate(Routes.tripDetail(newTripId)) {
                                                popUpTo(Routes.EXPLORE)
                                            }
                                        }
                                    }
                                },
                                onCancelEdit = if (editing != null) {
                                    {
                                        viewModel.clearFormContext()
                                        navController.popBackStack()
                                    }
                                } else null,
                                modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)
                            )
                        }

                        composable(Routes.MY_TRIPS) {
                            BookingsScreen(
                                isSignedIn = viewModel.isSignedIn,
                                userName = viewModel.currentUserName,
                                userEmail = viewModel.currentUserEmail,
                                memberProfile = memberProfile,
                                hostVerificationStatus = hostVerificationStatus,
                                bookingsState = myBookingsState,
                                hostedTripsState = hostedTripsState,
                                onTripClick = { tripId ->
                                    navController.navigate(Routes.tripDetail(tripId))
                                },
                                onExploreClick = { navigateTopLevel(Routes.EXPLORE) },
                                onPostTripClick = {
                                    if (!viewModel.isSignedIn) {
                                        onRequestSignIn()
                                    } else {
                                        viewModel.startCreateTrip(null)
                                        navigateTopLevel(Routes.POST)
                                    }
                                },
                                onOpenProfile = {
                                    navController.navigate(Routes.MEMBER_PROFILE)
                                },
                                onOpenHostVerification = {
                                    navController.navigate(Routes.HOST_VERIFICATION)
                                },
                                onSignInClick = onRequestSignIn,
                                onSignOutClick = {
                                    signOutWithCleanup(credentialManager, scope)
                                },
                                modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)
                            )
                        }

                        composable(
                            route = Routes.TRIP_DETAIL,
                            arguments = listOf(navArgument("tripId") { type = NavType.StringType })
                        ) { entry ->
                            val tripId = entry.arguments?.getString("tripId").orEmpty()
                            TripDetailScreen(
                                tripId = tripId,
                                viewModel = viewModel,
                                myBooking = bookingsByTripId[tripId],
                                isProfileComplete = isProfileComplete,
                                defaultBookingName = memberProfile?.fullName?.ifBlank { viewModel.currentUserName }
                                    ?: viewModel.currentUserName,
                                onRequireSignIn = {
                                    viewModel.showMessage("Sign in to create an account before booking seats.")
                                    onRequestSignIn()
                                },
                                onRequireProfile = {
                                    viewModel.showMessage("Add your phone number and photo to book seats.")
                                    navController.navigate(Routes.MEMBER_PROFILE)
                                },
                                onBack = { navController.popBackStack() },
                                onEditTrip = { trip ->
                                    viewModel.startEditTrip(trip)
                                    navigateTopLevel(Routes.POST)
                                },
                                onHostClick = { hostId ->
                                    if (hostId.isNotBlank()) {
                                        navController.navigate(Routes.hostProfile(hostId))
                                    }
                                }
                            )
                        }

                        composable(
                            route = Routes.HOST_PROFILE,
                            arguments = listOf(navArgument("hostId") { type = NavType.StringType })
                        ) { entry ->
                            val hostId = entry.arguments?.getString("hostId").orEmpty()
                            HostProfileScreen(
                                hostId = hostId,
                                msafaraViewModel = viewModel,
                                momentsViewModel = momentsViewModel,
                                bookedTripIds = bookedTripIds,
                                onBack = { navController.popBackStack() },
                                onTripClick = { tripId ->
                                    navController.navigate(Routes.tripDetail(tripId))
                                },
                                onRequireSignIn = onRequestSignIn
                            )
                        }

                        composable(Routes.MEMBER_PROFILE) {
                            MemberProfileScreen(
                                defaultName = viewModel.currentUserName,
                                existingProfile = memberProfile,
                                hostVerificationStatus = hostVerificationStatus,
                                isSubmitting = isSubmitting,
                                onBack = { navController.popBackStack() },
                                onSave = { fullName, phone, photoType, photoBase64 ->
                                    viewModel.saveMemberProfile(
                                        fullName = fullName,
                                        phone = phone,
                                        photoType = photoType,
                                        profilePhotoBase64 = photoBase64
                                    ) {
                                        navController.popBackStack()
                                    }
                                },
                                onOpenHostVerification = {
                                    navController.navigate(Routes.HOST_VERIFICATION)
                                }
                            )
                        }

                        composable(Routes.HOST_VERIFICATION) {
                            HostVerificationScreen(
                                defaultName = memberProfile?.fullName?.ifBlank { viewModel.currentUserName }
                                    ?: viewModel.currentUserName,
                                defaultPhone = memberProfile?.phone.orEmpty(),
                                existingVerification = hostVerification,
                                isSubmitting = isSubmitting,
                                onBack = { navController.popBackStack() },
                                onSubmit = { legalName, idType, idNumber, phone, emergencyName,
                                             emergencyPhone, plate, idFront, idBack, passport, consent ->
                                    viewModel.submitHostVerification(
                                        legalName = legalName,
                                        idType = idType,
                                        idNumber = idNumber,
                                        phone = phone,
                                        emergencyContactName = emergencyName,
                                        emergencyContactPhone = emergencyPhone,
                                        vehiclePlate = plate,
                                        idFrontBase64 = idFront,
                                        idBackBase64 = idBack,
                                        passportPhotoBase64 = passport,
                                        consentAccepted = consent
                                    ) {
                                        navController.popBackStack()
                                    }
                                },
                                onDeleteVerification = {
                                    viewModel.deleteHostVerification {
                                        navController.popBackStack()
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
