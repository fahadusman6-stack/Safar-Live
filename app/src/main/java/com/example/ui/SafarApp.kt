package com.example.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.signOutUser
import com.example.model.UiState
import com.example.ui.components.AppCopy
import com.example.ui.screens.CompanyDetailScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DriverScreen
import com.example.ui.screens.LiveMapScreen
import com.example.viewmodel.SafarViewModel

private object Routes {
    const val DASHBOARD = "dashboard"
    const val LIVE_MAP = "live_map"
    const val DRIVER = "driver"
    const val COMPANY_DETAIL = "company_detail/{companyId}"
    fun companyDetail(companyId: String) = "company_detail/$companyId"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SafarApp(
    viewModel: SafarViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val activeTripsState by viewModel.activeTripsState.collectAsStateWithLifecycle()
    val driverTripsState by viewModel.driverTripsState.collectAsStateWithLifecycle()
    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val savedRoutes by viewModel.savedRoutes.collectAsStateWithLifecycle()
    val broadcastState by viewModel.broadcastServiceState.collectAsStateWithLifecycle()
    val selectedTripId by viewModel.selectedTripId.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val isUrdu = userProfile?.isUrdu == true
    val copy = remember(isUrdu) { AppCopy(isUrdu) }
    var preselectedDriverCompanyId by remember { mutableStateOf<String?>(null) }

    val allActiveTrips = remember(activeTripsState) {
        (activeTripsState as? UiState.Success)?.data ?: emptyList()
    }

    LaunchedEffect(statusBanner) {
        statusBanner?.let { message ->
            snackbarHostState.showSnackbar(message)
            viewModel.clearBanner()
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showTopAndBottomBars = currentRoute in setOf(Routes.DASHBOARD, Routes.LIVE_MAP, Routes.DRIVER)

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
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                if (showTopAndBottomBars) {
                    TopAppBar(
                        title = {
                            Text(
                                text = copy.appTitle,
                                style = MaterialTheme.typography.titleLarge
                            )
                        },
                        actions = {
                            IconButton(
                                onClick = { viewModel.setLanguage(!isUrdu) },
                                modifier = Modifier.testTag("language_toggle_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Translate,
                                    contentDescription = if (isUrdu) "Switch to English" else "Switch to Urdu"
                                )
                            }
                            IconButton(
                                onClick = { signOutUser(credentialManager, scope) },
                                modifier = Modifier.testTag("sign_out_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                                    contentDescription = "Sign Out"
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    )
                }
            },
            bottomBar = {
                if (showTopAndBottomBars && !useNavRail) {
                    NavigationBar {
                        NavigationBarItem(
                            selected = currentRoute == Routes.DASHBOARD,
                            onClick = { navigateTopLevel(Routes.DASHBOARD) },
                            icon = { Icon(Icons.Default.DirectionsBus, contentDescription = null) },
                            label = { Text(copy.companiesTab) },
                            modifier = Modifier.testTag("nav_companies")
                        )
                        NavigationBarItem(
                            selected = currentRoute == Routes.LIVE_MAP,
                            onClick = { navigateTopLevel(Routes.LIVE_MAP) },
                            icon = { Icon(Icons.Default.Map, contentDescription = null) },
                            label = { Text(copy.liveMapTab) },
                            modifier = Modifier.testTag("nav_live_map")
                        )
                        NavigationBarItem(
                            selected = currentRoute == Routes.DRIVER,
                            onClick = { navigateTopLevel(Routes.DRIVER) },
                            icon = { Icon(Icons.Default.GpsFixed, contentDescription = null) },
                            label = { Text(copy.driverTab) },
                            modifier = Modifier.testTag("nav_driver")
                        )
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showTopAndBottomBars && useNavRail) {
                    NavigationRail {
                        NavigationRailItem(
                            selected = currentRoute == Routes.DASHBOARD,
                            onClick = { navigateTopLevel(Routes.DASHBOARD) },
                            icon = { Icon(Icons.Default.DirectionsBus, contentDescription = null, modifier = Modifier.size(22.dp)) },
                            label = { Text(copy.companiesTab) }
                        )
                        NavigationRailItem(
                            selected = currentRoute == Routes.LIVE_MAP,
                            onClick = { navigateTopLevel(Routes.LIVE_MAP) },
                            icon = { Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(22.dp)) },
                            label = { Text(copy.liveMapTab) }
                        )
                        NavigationRailItem(
                            selected = currentRoute == Routes.DRIVER,
                            onClick = { navigateTopLevel(Routes.DRIVER) },
                            icon = { Icon(Icons.Default.GpsFixed, contentDescription = null, modifier = Modifier.size(22.dp)) },
                            label = { Text(copy.driverTab) }
                        )
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = Routes.DASHBOARD,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(Routes.DASHBOARD) {
                        DashboardScreen(
                            activeTripsState = activeTripsState,
                            savedRoutes = savedRoutes,
                            copy = copy,
                            onOpenCompany = { companyId ->
                                navController.navigate(Routes.companyDetail(companyId))
                            },
                            onOpenDriverMode = {
                                preselectedDriverCompanyId = null
                                navigateTopLevel(Routes.DRIVER)
                            },
                            onDeleteSavedRoute = { routeId ->
                                viewModel.removeFavoriteRoute(routeId)
                            }
                        )
                    }

                    composable(Routes.LIVE_MAP) {
                        LiveMapScreen(
                            allActiveTrips = allActiveTrips,
                            selectedTripId = selectedTripId,
                            copy = copy,
                            onSelectTrip = { viewModel.selectTrip(it) },
                            onOpenCompany = { companyId ->
                                navController.navigate(Routes.companyDetail(companyId))
                            }
                        )
                    }

                    composable(Routes.DRIVER) {
                        DriverScreen(
                            preselectedCompanyId = preselectedDriverCompanyId,
                            userProfile = userProfile,
                            driverTripsState = driverTripsState,
                            broadcastServiceState = broadcastState,
                            isBusy = isBusy,
                            copy = copy,
                            onStartTrip = { companyId, busNum, routeName, origin, dest, stop, seats, driverName ->
                                viewModel.startDriverTrip(
                                    appContext = context.applicationContext,
                                    companyId = companyId,
                                    busNumber = busNum,
                                    routeName = routeName,
                                    originCity = origin,
                                    destinationCity = dest,
                                    nextStop = stop,
                                    seatStatus = seats,
                                    driverDisplayName = driverName
                                )
                            },
                            onPingGpsNow = { trip ->
                                viewModel.sendManualGpsPing(context.applicationContext, trip)
                            },
                            onUpdateTripDetails = { tripId, status, nextStop, eta, seats ->
                                viewModel.updateDriverTripDetails(
                                    tripId = tripId,
                                    status = status,
                                    nextStop = nextStop,
                                    etaMinutes = eta,
                                    seatStatus = seats,
                                    appContext = context.applicationContext
                                )
                            }
                        )
                    }

                    composable(
                        route = Routes.COMPANY_DETAIL,
                        arguments = listOf(navArgument("companyId") { type = NavType.StringType })
                    ) { entry ->
                        val companyId = entry.arguments?.getString("companyId") ?: "shalimar"
                        CompanyDetailScreen(
                            companyId = companyId,
                            allActiveTrips = allActiveTrips,
                            selectedTripId = selectedTripId,
                            copy = copy,
                            onSelectTrip = { viewModel.selectTrip(it) },
                            onBack = { navController.popBackStack() },
                            onOpenDriverForCompany = { cid ->
                                preselectedDriverCompanyId = cid
                                navigateTopLevel(Routes.DRIVER)
                            },
                            onSaveRoute = { cid, routeName, stop ->
                                viewModel.saveFavoriteRoute(cid, routeName, stop)
                            }
                        )
                    }
                }
            }
        }
    }
}
