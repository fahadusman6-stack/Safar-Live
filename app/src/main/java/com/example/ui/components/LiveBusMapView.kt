package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.model.BusTrip
import com.example.model.TransportCatalog
import com.example.model.TripStatus
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import java.io.File

private fun ensureOsmdroidConfigured(context: Context) {
    val config = Configuration.getInstance()
    config.userAgentValue = context.packageName
    val cacheBase = File(context.cacheDir, "osmdroid")
    if (!cacheBase.exists()) cacheBase.mkdirs()
    val tileCache = File(cacheBase, "tiles")
    if (!tileCache.exists()) tileCache.mkdirs()
    config.osmdroidBasePath = cacheBase
    config.osmdroidTileCache = tileCache
}

@Composable
fun LiveBusMapView(
    trips: List<BusTrip>,
    selectedTripId: String?,
    onSelectTrip: (BusTrip) -> Unit,
    modifier: Modifier = Modifier,
    focusCompanyId: String? = null,
    userLocation: GeoPoint? = null,
    onRequestMyLocation: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var mapViewRef by remember { mutableStateOf<MapView?>(null) }
    var lastOverlaySignature by remember { mutableStateOf<Any?>(null) }

    val selectedTrip = remember(trips, selectedTripId) {
        trips.firstOrNull { it.id == selectedTripId }
    }

    LaunchedEffect(selectedTrip?.id, selectedTrip?.latitude, selectedTrip?.longitude) {
        val map = mapViewRef ?: return@LaunchedEffect
        if (selectedTrip != null) {
            val pt = GeoPoint(selectedTrip.latitude, selectedTrip.longitude)
            map.controller.animateTo(pt)
            if (map.zoomLevelDouble < 9.5) {
                map.controller.setZoom(11.0)
            }
        }
    }

    DisposableEffect(lifecycleOwner, mapViewRef) {
        val map = mapViewRef
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> map?.onResume()
                Lifecycle.Event.ON_PAUSE -> map?.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Box(modifier = modifier) {
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .testTag("live_bus_map"),
            factory = { ctx ->
                ensureOsmdroidConfigured(ctx)
                MapView(ctx).apply {
                    setTileSource(TileSourceFactory.MAPNIK)
                    setMultiTouchControls(true)
                    isTilesScaledToDpi = true
                    controller.setZoom(7.2)
                    controller.setCenter(GeoPoint(32.15, 73.35))
                    onResume()
                    mapViewRef = this
                }
            },
            update = { map ->
                mapViewRef = map
                val signature = listOf(
                    trips.map { "${it.id}:${it.latitude}:${it.longitude}:${it.status}:${it.speedKmh}" },
                    selectedTripId,
                    focusCompanyId,
                    userLocation?.latitude,
                    userLocation?.longitude
                )
                if (signature == lastOverlaySignature) return@AndroidView
                lastOverlaySignature = signature

                map.overlays.clear()

                val drawnRoutes = mutableSetOf<String>()
                trips.forEach { trip ->
                    val preset = TransportCatalog.findRoute(trip.routeName)
                    if (preset != null && drawnRoutes.add(preset.id)) {
                        val company = TransportCatalog.findCompany(trip.companyId)
                        val line = Polyline(map).apply {
                            setPoints(preset.stops.map { GeoPoint(it.latitude, it.longitude) })
                            outlinePaint.color = company.brandColor.copy(alpha = 0.55f).toArgb()
                            outlinePaint.strokeWidth = 7f
                        }
                        map.overlays.add(line)

                        if (trip.id == selectedTripId || trips.size == 1) {
                            preset.stops.forEach { stop ->
                                val stopMarker = Marker(map).apply {
                                    position = GeoPoint(stop.latitude, stop.longitude)
                                    title = "${stop.nameEn} (${stop.nameUr})"
                                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                                    icon = createStopDotDrawable(context = context, colorArgb = company.brandColor.toArgb())
                                }
                                map.overlays.add(stopMarker)
                            }
                        }
                    }
                }

                if (trips.isEmpty() && focusCompanyId != null) {
                    val company = TransportCatalog.findCompany(focusCompanyId)
                    company.routes.firstOrNull()?.let { primary ->
                        val line = Polyline(map).apply {
                            setPoints(primary.stops.map { GeoPoint(it.latitude, it.longitude) })
                            outlinePaint.color = company.brandColor.copy(alpha = 0.45f).toArgb()
                            outlinePaint.strokeWidth = 6f
                        }
                        map.overlays.add(line)
                    }
                }

                if (userLocation != null) {
                    val meMarker = Marker(map).apply {
                        position = userLocation
                        title = "You"
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                        icon = createUserDotDrawable(context)
                    }
                    map.overlays.add(meMarker)
                }

                trips.forEach { trip ->
                    val company = TransportCatalog.findCompany(trip.companyId)
                    val isSelected = trip.id == selectedTripId
                    val isPaused = trip.parsedStatus == TripStatus.PAUSED
                    val marker = Marker(map).apply {
                        position = GeoPoint(trip.latitude, trip.longitude)
                        title = "${company.shortCode} • ${trip.busNumber}"
                        snippet = "${trip.routeName} • ${trip.speedKmh.toInt()} km/h"
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                        icon = createBusBadgeDrawable(
                            context = context,
                            label = trip.busNumber,
                            colorArgb = company.brandColor.toArgb(),
                            isSelected = isSelected,
                            isPaused = isPaused
                        )
                        setOnMarkerClickListener { _, _ ->
                            onSelectTrip(trip)
                            true
                        }
                    }
                    map.overlays.add(marker)
                }

                map.invalidate()
            },
            onRelease = { map ->
                map.onPause()
                map.onDetach()
                if (mapViewRef === map) {
                    mapViewRef = null
                }
            }
        )

        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp),
            horizontalAlignment = Alignment.End
        ) {
            if (trips.isNotEmpty()) {
                FilledTonalIconButton(
                    onClick = {
                        val map = mapViewRef ?: return@FilledTonalIconButton
                        if (trips.size == 1) {
                            val t = trips.first()
                            map.controller.animateTo(GeoPoint(t.latitude, t.longitude))
                            map.controller.setZoom(12.0)
                        } else {
                            val points = trips.map { GeoPoint(it.latitude, it.longitude) }
                            val box = BoundingBox.fromGeoPoints(points)
                            map.zoomToBoundingBox(box.increaseByScale(1.3f), true)
                        }
                    },
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                    ),
                    modifier = Modifier.testTag("fit_buses_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.CenterFocusStrong,
                        contentDescription = "Center on live buses"
                    )
                }
            }

            if (onRequestMyLocation != null) {
                Spacer(modifier = Modifier.height(8.dp))
                FilledTonalIconButton(
                    onClick = {
                        onRequestMyLocation()
                        userLocation?.let { loc ->
                            mapViewRef?.controller?.animateTo(loc)
                            mapViewRef?.controller?.setZoom(12.5)
                        }
                    },
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                    ),
                    modifier = Modifier.testTag("my_location_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.MyLocation,
                        contentDescription = "Center on my location"
                    )
                }
            }
        }
    }
}

private fun createBusBadgeDrawable(
    context: Context,
    label: String,
    colorArgb: Int,
    isSelected: Boolean,
    isPaused: Boolean
): BitmapDrawable {
    val density = context.resources.displayMetrics.density
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = 11.5f * density
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    val textWidth = textPaint.measureText(label)
    val width = maxOf((textWidth + 24 * density).toInt(), (74 * density).toInt())
    val badgeHeight = (30 * density)
    val pointerHeight = (8 * density)
    val totalHeight = (badgeHeight + pointerHeight + 6 * density).toInt()

    val bitmap = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    if (isSelected) {
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(95, 255, 179, 0)
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(
            RectF(0f, 0f, width.toFloat(), badgeHeight + 4 * density),
            16 * density,
            16 * density,
            glowPaint
        )
    }

    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (isPaused) android.graphics.Color.rgb(217, 119, 6) else colorArgb
        style = Paint.Style.FILL
    }
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (isSelected) android.graphics.Color.rgb(255, 179, 0) else android.graphics.Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = if (isSelected) 3f * density else 2f * density
    }

    val pad = 2 * density
    val rect = RectF(pad, pad, width - pad, badgeHeight)
    canvas.drawRoundRect(rect, 14 * density, 14 * density, bgPaint)
    canvas.drawRoundRect(rect, 14 * density, 14 * density, borderPaint)

    val cx = width / 2f
    val triangle = android.graphics.Path().apply {
        moveTo(cx - 6 * density, badgeHeight - 1f)
        lineTo(cx + 6 * density, badgeHeight - 1f)
        lineTo(cx, badgeHeight + pointerHeight)
        close()
    }
    canvas.drawPath(triangle, bgPaint)

    val textY = rect.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f
    canvas.drawText(label, cx, textY, textPaint)

    return BitmapDrawable(context.resources, bitmap)
}

private fun createStopDotDrawable(context: Context, colorArgb: Int): BitmapDrawable {
    val density = context.resources.displayMetrics.density
    val size = (14 * density).toInt()
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        style = Paint.Style.FILL
    }
    val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = colorArgb
        style = Paint.Style.STROKE
        strokeWidth = 3f * density
    }
    val r = size / 2f - 2f * density
    canvas.drawCircle(size / 2f, size / 2f, r, fill)
    canvas.drawCircle(size / 2f, size / 2f, r, stroke)
    return BitmapDrawable(context.resources, bitmap)
}

private fun createUserDotDrawable(context: Context): BitmapDrawable {
    val density = context.resources.displayMetrics.density
    val size = (22 * density).toInt()
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(65, 16, 185, 129)
    }
    val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.rgb(4, 120, 87)
    }
    val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 2.5f * density
    }
    val c = size / 2f
    canvas.drawCircle(c, c, size / 2f, halo)
    canvas.drawCircle(c, c, 6f * density, dot)
    canvas.drawCircle(c, c, 6f * density, ring)
    return BitmapDrawable(context.resources, bitmap)
}
