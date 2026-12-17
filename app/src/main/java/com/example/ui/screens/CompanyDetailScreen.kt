package com.example.ui.screens

import android.Manifest
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.location.LocationTracker
import com.example.model.BusTrip
import com.example.model.SeatStatus
import com.example.model.TransportCatalog
import com.example.model.TripStatus
import com.example.ui.components.AppCopy
import com.example.ui.components.LiveBusMapView
import com.example.ui.theme.LiveGreen
import com.example.ui.theme.PausedAmber
import kotlinx.coroutines.launch
import org.osmdroid.util.GeoPoint

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompanyDetailScreen(
    companyId: String,
    allActiveTrips: List<BusTrip>,
    selectedTripId: String?,
    copy: AppCopy,
    onSelectTrip: (String) -> Unit,
    onBack: () -> Unit,
    onOpenDriverForCompany: (String) -> Unit,
    onSaveRoute: (companyId: String, routeName: String, boardingStop: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val company = remember(companyId) { TransportCatalog.findCompany(companyId) }
    val companyTrips = remember(allActiveTrips, companyId) {
        allActiveTrips.filter { it.companyId == companyId }
    }

    var userGeoPoint by remember { mutableStateOf<GeoPoint?>(null) }
    var showBookmarkDialog by remember { mutableStateOf(false) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            scope.launch {
                val loc = LocationTracker(context).getCurrentOrLastLocation()
                if (loc != null) {
                    userGeoPoint = GeoPoint(loc.latitude, loc.longitude)
                }
            }
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (copy.isUrdu) company.nameUr else company.nameEn,
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White
                        )
                        Text(
                            text = "${companyTrips.size} ${copy.busesRunningSuffix}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("company_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showBookmarkDialog = true },
                        modifier = Modifier.testTag("bookmark_route_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.BookmarkAdd,
                            contentDescription = copy.bookmarkRoute,
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = company.brandColor
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(270.dp)
                ) {
                    LiveBusMapView(
                        trips = companyTrips,
                        selectedTripId = selectedTripId,
                        onSelectTrip = { trip -> onSelectTrip(trip.id) },
                        focusCompanyId = companyId,
                        userLocation = userGeoPoint,
                        onRequestMyLocation = {
                            val tracker = LocationTracker(context)
                            if (tracker.hasLocationPermission()) {
                                scope.launch {
                                    tracker.getCurrentOrLastLocation()?.let {
                                        userGeoPoint = GeoPoint(it.latitude, it.longitude)
                                    }
                                }
                            } else {
                                locationPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            if (companyTrips.isEmpty()) {
                item {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(company.brandColor.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DirectionsBus,
                                    contentDescription = null,
                                    tint = company.brandColor,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = copy.noCompanyBusesTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = copy.noCompanyBusesBody,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = { onOpenDriverForCompany(companyId) },
                                colors = ButtonDefaults.buttonColors(containerColor = company.brandColor),
                                modifier = Modifier.testTag("empty_state_driver_cta")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.GpsFixed,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(copy.startAsDriverCta)
                            }
                        }
                    }
                }
            } else {
                items(companyTrips, key = { it.id }) { trip ->
                    BusTripCard(
                        trip = trip,
                        brandColor = company.brandColor,
                        isSelected = trip.id == selectedTripId,
                        copy = copy,
                        onTrackClick = { onSelectTrip(trip.id) }
                    )
                }
            }
        }
    }

    if (showBookmarkDialog) {
        var selectedRoute by remember { mutableStateOf(company.routes.firstOrNull()?.routeName ?: "Lahore -> Islamabad") }
        var boardingStop by remember { mutableStateOf("Thokar Niaz Baig") }

        AlertDialog(
            onDismissRequest = { showBookmarkDialog = false },
            title = { Text(copy.bookmarkRoute) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    company.routes.forEach { preset ->
                        FilterChip(
                            selected = selectedRoute == preset.routeName,
                            onClick = {
                                selectedRoute = preset.routeName
                                boardingStop = preset.stops.firstOrNull()?.nameEn ?: "Main Terminal"
                            },
                            label = { Text(preset.routeName) }
                        )
                    }
                    OutlinedTextField(
                        value = boardingStop,
                        onValueChange = { boardingStop = it },
                        label = { Text(if (copy.isUrdu) "آپ کا اسٹاپ" else "Your Boarding Stop") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (boardingStop.isNotBlank()) {
                            onSaveRoute(companyId, selectedRoute, boardingStop)
                            showBookmarkDialog = false
                        }
                    }
                ) {
                    Text(if (copy.isUrdu) "محفوظ کریں" else "Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBookmarkDialog = false }) {
                    Text(if (copy.isUrdu) "منسوخ" else "Cancel")
                }
            }
        )
    }
}

@Composable
fun BusTripCard(
    trip: BusTrip,
    brandColor: Color,
    isSelected: Boolean,
    copy: AppCopy,
    onTrackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLive = trip.parsedStatus == TripStatus.ACTIVE
    val statusColor = if (isLive) LiveGreen else PausedAmber
    val updatedAgo = remember(trip.updatedAt) {
        trip.updatedAt?.toDate()?.time?.let { millis ->
            DateUtils.getRelativeTimeSpanString(
                millis,
                System.currentTimeMillis(),
                DateUtils.SECOND_IN_MILLIS
            ).toString()
        } ?: "Just now"
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("bus_trip_card_${trip.id}"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) brandColor.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 4.dp else 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = brandColor,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = trip.busNumber,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = trip.routeName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${trip.driverName} • ${copy.seatLabel(trip.parsedSeatStatus)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    color = statusColor.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(50.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(statusColor)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = copy.tripStatusLabel(trip.parsedStatus),
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TelemetryMetric(
                    icon = Icons.Default.Place,
                    label = copy.nextStopLabel,
                    value = trip.nextStop,
                    modifier = Modifier.weight(1.3f)
                )
                TelemetryMetric(
                    icon = Icons.Default.Speed,
                    label = copy.speedLabel,
                    value = "${trip.speedKmh.toInt()} km/h",
                    modifier = Modifier.weight(0.9f)
                )
                TelemetryMetric(
                    icon = Icons.Default.Schedule,
                    label = copy.etaLabel,
                    value = "${trip.etaMinutes}m",
                    modifier = Modifier.weight(0.8f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${copy.updatedLabel}: $updatedAgo",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedButton(
                    onClick = onTrackClick,
                    shape = RoundedCornerShape(50.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.GpsFixed,
                        contentDescription = null,
                        tint = brandColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(copy.trackOnMap, color = brandColor)
                }
            }
        }
    }
}

@Composable
private fun TelemetryMetric(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}
