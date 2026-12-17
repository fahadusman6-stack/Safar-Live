package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.location.BroadcastServiceState
import com.example.location.LocationTracker
import com.example.model.BusTrip
import com.example.model.SeatStatus
import com.example.model.TransportCatalog
import com.example.model.TripStatus
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.ui.components.AppCopy
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.LiveGreen
import com.example.ui.theme.PausedAmber

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DriverScreen(
    preselectedCompanyId: String?,
    userProfile: UserProfile?,
    driverTripsState: UiState<List<BusTrip>>,
    broadcastServiceState: BroadcastServiceState,
    isBusy: Boolean,
    copy: AppCopy,
    onStartTrip: (
        companyId: String,
        busNumber: String,
        routeName: String,
        originCity: String,
        destinationCity: String,
        nextStop: String,
        seatStatus: SeatStatus,
        driverDisplayName: String
    ) -> Unit,
    onPingGpsNow: (BusTrip) -> Unit,
    onUpdateTripDetails: (tripId: String, status: TripStatus, nextStop: String, etaMinutes: Long, seatStatus: SeatStatus) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val activeDriverTrip = remember(driverTripsState) {
        (driverTripsState as? UiState.Success)?.data?.firstOrNull {
            it.parsedStatus == TripStatus.ACTIVE || it.parsedStatus == TripStatus.PAUSED
        }
    }

    var selectedCompanyId by remember(preselectedCompanyId, userProfile?.preferredCompanyId) {
        mutableStateOf(preselectedCompanyId ?: userProfile?.preferredCompanyId ?: "shalimar")
    }
    val selectedCompany = remember(selectedCompanyId) {
        TransportCatalog.findCompany(selectedCompanyId)
    }

    var busNumber by remember(userProfile?.defaultBusNumber, selectedCompany.shortCode) {
        mutableStateOf(
            userProfile?.defaultBusNumber?.takeIf { it.isNotBlank() } ?: "${selectedCompany.shortCode}-402"
        )
    }
    var selectedRoute by remember(selectedCompanyId, userProfile?.defaultRouteName) {
        mutableStateOf(
            selectedCompany.routes.firstOrNull { it.routeName == userProfile?.defaultRouteName }
                ?: selectedCompany.routes.first()
        )
    }
    var nextStop by remember(selectedRoute.id) {
        mutableStateOf(selectedRoute.stops.getOrNull(1)?.nameEn ?: selectedRoute.destinationCity)
    }
    var seatStatus by remember { mutableStateOf(SeatStatus.AVAILABLE) }
    var driverName by remember(userProfile?.displayName) {
        mutableStateOf(userProfile?.displayName?.takeIf { it.isNotBlank() } ?: "Driver")
    }
    var permissionMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(preselectedCompanyId) {
        if (preselectedCompanyId != null) {
            selectedCompanyId = preselectedCompanyId
            val company = TransportCatalog.findCompany(preselectedCompanyId)
            selectedRoute = company.routes.first()
            busNumber = "${company.shortCode}-402"
        }
    }

    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val locationGranted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (locationGranted) {
            permissionMessage = null
            onStartTrip(
                selectedCompanyId,
                busNumber,
                selectedRoute.routeName,
                selectedRoute.originCity,
                selectedRoute.destinationCity,
                nextStop,
                seatStatus,
                driverName
            )
        } else {
            permissionMessage = copy.locationPermNeeded
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("driver_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (activeDriverTrip != null) {
            item {
                ActiveBroadcastConsole(
                    trip = activeDriverTrip,
                    serviceState = broadcastServiceState,
                    isBusy = isBusy,
                    copy = copy,
                    onPingNow = { onPingGpsNow(activeDriverTrip) },
                    onUpdateTripDetails = { status, stop, seats ->
                        onUpdateTripDetails(
                            activeDriverTrip.id,
                            status,
                            stop,
                            activeDriverTrip.etaMinutes,
                            seats
                        )
                    }
                )
            }
        } else {
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(selectedCompany.brandColor.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DirectionsBus,
                                    contentDescription = null,
                                    tint = selectedCompany.brandColor
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = copy.driverTitle,
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Text(
                                    text = copy.driverSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Text(
                            text = copy.selectCompanyLabel,
                            style = MaterialTheme.typography.titleSmall
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TransportCatalog.companies.forEach { company ->
                                FilterChip(
                                    selected = selectedCompanyId == company.id,
                                    onClick = {
                                        selectedCompanyId = company.id
                                        selectedRoute = company.routes.first()
                                        if (busNumber.startsWith("SHL-") || busNumber.startsWith("ALN-") ||
                                            busNumber.startsWith("DW-") || busNumber.startsWith("SKY-") ||
                                            busNumber.startsWith("FM-")
                                        ) {
                                            busNumber = "${company.shortCode}-402"
                                        }
                                    },
                                    label = {
                                        Text(if (copy.isUrdu) company.nameUr else company.nameEn)
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = company.brandColor,
                                        selectedLabelColor = Color.White
                                    ),
                                    modifier = Modifier.testTag("driver_company_${company.id}")
                                )
                            }
                        }

                        OutlinedTextField(
                            value = busNumber,
                            onValueChange = { if (it.length <= 20) busNumber = it.uppercase() },
                            label = { Text(copy.busNumberLabel) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("driver_bus_number_input")
                        )

                        OutlinedTextField(
                            value = driverName,
                            onValueChange = { if (it.length <= 60) driverName = it },
                            label = { Text(if (copy.isUrdu) "ڈرائیور کا نام" else "Driver Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text(
                            text = copy.routeLabel,
                            style = MaterialTheme.typography.titleSmall
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            selectedCompany.routes.forEach { preset ->
                                FilterChip(
                                    selected = selectedRoute.id == preset.id,
                                    onClick = { selectedRoute = preset },
                                    label = { Text(preset.routeName) }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = nextStop,
                            onValueChange = { if (it.length <= 60) nextStop = it },
                            label = { Text(copy.nextStopLabel) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text(
                            text = copy.seatsLabel,
                            style = MaterialTheme.typography.titleSmall
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SeatStatus.entries.forEach { status ->
                                FilterChip(
                                    selected = seatStatus == status,
                                    onClick = { seatStatus = status },
                                    label = { Text(copy.seatLabel(status)) }
                                )
                            }
                        }

                        if (permissionMessage != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = MaterialTheme.shapes.small
                            ) {
                                Text(
                                    text = permissionMessage ?: "",
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        Button(
                            onClick = {
                                val tracker = LocationTracker(context)
                                if (tracker.hasLocationPermission()) {
                                    onStartTrip(
                                        selectedCompanyId,
                                        busNumber,
                                        selectedRoute.routeName,
                                        selectedRoute.originCity,
                                        selectedRoute.destinationCity,
                                        nextStop,
                                        seatStatus,
                                        driverName
                                    )
                                } else {
                                    val perms = buildList {
                                        add(Manifest.permission.ACCESS_FINE_LOCATION)
                                        add(Manifest.permission.ACCESS_COARSE_LOCATION)
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            add(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    }.toTypedArray()
                                    permissionsLauncher.launch(perms)
                                }
                            },
                            enabled = !isBusy && busNumber.trim().length >= 2 && nextStop.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = selectedCompany.brandColor),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("start_broadcast_button")
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    color = Color.White,
                                    strokeWidth = 2.5.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.GpsFixed,
                                    contentDescription = null,
                                    tint = Color.White
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = copy.startBroadcastBtn,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveBroadcastConsole(
    trip: BusTrip,
    serviceState: BroadcastServiceState,
    isBusy: Boolean,
    copy: AppCopy,
    onPingNow: () -> Unit,
    onUpdateTripDetails: (status: TripStatus, nextStop: String, seatStatus: SeatStatus) -> Unit
) {
    val company = remember(trip.companyId) { TransportCatalog.findCompany(trip.companyId) }
    val isLive = trip.parsedStatus == TripStatus.ACTIVE
    var editableStop by remember(trip.id, trip.nextStop) { mutableStateOf(trip.nextStop) }
    var editableSeats by remember(trip.id, trip.seatStatus) { mutableStateOf(trip.parsedSeatStatus) }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(if (isLive) LiveGreen else PausedAmber)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = copy.broadcastingActiveTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isLive) LiveGreen else PausedAmber,
                        fontWeight = FontWeight.Bold
                    )
                }

                Surface(
                    color = company.brandColor,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = trip.busNumber,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = "${if (copy.isUrdu) company.nameUr else company.nameEn} • ${trip.routeName}",
                style = MaterialTheme.typography.titleMedium
            )

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                shape = MaterialTheme.shapes.medium
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(copy.speedLabel, style = MaterialTheme.typography.labelSmall)
                        Text(
                            text = "${trip.speedKmh.toInt()} km/h",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Column {
                        Text("GPS", style = MaterialTheme.typography.labelSmall)
                        Text(
                            text = "${"%.4f".format(trip.latitude)}, ${"%.4f".format(trip.longitude)}",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Pings", style = MaterialTheme.typography.labelSmall)
                        Text(
                            text = "${serviceState.pingCount}",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }

            Button(
                onClick = onPingNow,
                enabled = !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ping_gps_now_button")
            ) {
                Icon(Icons.Default.GpsFixed, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(copy.pingGpsNowBtn)
            }

            OutlinedTextField(
                value = editableStop,
                onValueChange = { if (it.length <= 60) editableStop = it },
                label = { Text(copy.nextStopLabel) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SeatStatus.entries.forEach { seat ->
                    FilterChip(
                        selected = editableSeats == seat,
                        onClick = { editableSeats = seat },
                        label = { Text(copy.seatLabel(seat)) }
                    )
                }
            }

            OutlinedButton(
                onClick = {
                    onUpdateTripDetails(trip.parsedStatus, editableStop, editableSeats)
                },
                enabled = !isBusy && editableStop.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(copy.updateStopBtn)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val nextStatus = if (isLive) TripStatus.PAUSED else TripStatus.ACTIVE
                        onUpdateTripDetails(nextStatus, editableStop, editableSeats)
                    },
                    enabled = !isBusy,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (isLive) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isLive) copy.pauseTripBtn else copy.resumeTripBtn)
                }

                Button(
                    onClick = {
                        onUpdateTripDetails(TripStatus.ENDED, editableStop, editableSeats)
                    },
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("end_trip_button")
                ) {
                    Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(copy.endTripBtn, color = Color.White)
                }
            }
        }
    }
}
