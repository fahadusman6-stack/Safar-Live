package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.location.LocationTracker
import com.example.model.BusTrip
import com.example.model.TransportCatalog
import com.example.ui.components.AppCopy
import com.example.ui.components.LiveBusMapView
import kotlinx.coroutines.launch
import org.osmdroid.util.GeoPoint

@Composable
fun LiveMapScreen(
    allActiveTrips: List<BusTrip>,
    selectedTripId: String?,
    copy: AppCopy,
    onSelectTrip: (String) -> Unit,
    onOpenCompany: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var filterCompanyId by remember { mutableStateOf<String?>(null) }
    var userGeoPoint by remember { mutableStateOf<GeoPoint?>(null) }

    val visibleTrips = remember(allActiveTrips, filterCompanyId) {
        if (filterCompanyId == null) allActiveTrips
        else allActiveTrips.filter { it.companyId == filterCompanyId }
    }

    val selectedTrip = remember(visibleTrips, selectedTripId) {
        visibleTrips.firstOrNull { it.id == selectedTripId } ?: visibleTrips.firstOrNull()
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            scope.launch {
                LocationTracker(context).getCurrentOrLastLocation()?.let {
                    userGeoPoint = GeoPoint(it.latitude, it.longitude)
                }
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LiveBusMapView(
            trips = visibleTrips,
            selectedTripId = selectedTrip?.id,
            onSelectTrip = { trip -> onSelectTrip(trip.id) },
            focusCompanyId = filterCompanyId,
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

        // Company Filter Chips overlay at top
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(top = 8.dp),
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(
                    selected = filterCompanyId == null,
                    onClick = { filterCompanyId = null },
                    label = { Text(if (copy.isUrdu) "تمام (${allActiveTrips.size})" else "All (${allActiveTrips.size})") },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                    ),
                    modifier = Modifier.testTag("map_filter_all")
                )
            }
            items(TransportCatalog.companies, key = { it.id }) { company ->
                val count = allActiveTrips.count { it.companyId == company.id }
                FilterChip(
                    selected = filterCompanyId == company.id,
                    onClick = {
                        filterCompanyId = if (filterCompanyId == company.id) null else company.id
                    },
                    label = {
                        Text(
                            text = if (copy.isUrdu) "${company.nameUr} ($count)" else "${company.shortCode} ($count)"
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = company.brandColor,
                        selectedLabelColor = Color.White,
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                    ),
                    modifier = Modifier.testTag("map_filter_${company.id}")
                )
            }
        }

        // Bottom Telemetry Sheet
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            if (selectedTrip != null) {
                val company = TransportCatalog.findCompany(selectedTrip.companyId)
                BusTripCard(
                    trip = selectedTrip,
                    brandColor = company.brandColor,
                    isSelected = true,
                    copy = copy,
                    onTrackClick = { onOpenCompany(company.id) }
                )
            } else {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = copy.noCompanyBusesTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = copy.noCompanyBusesBody,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
