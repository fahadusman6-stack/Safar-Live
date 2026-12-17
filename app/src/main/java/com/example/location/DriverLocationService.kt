package com.example.location

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.TransitRepository
import com.example.model.CityCoordinate
import com.example.model.TransportCatalog
import com.example.model.TripStatus
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

data class BroadcastServiceState(
    val isBroadcasting: Boolean = false,
    val activeTripId: String? = null,
    val busNumber: String = "",
    val routeName: String = "",
    val lastSpeedKmh: Double = 0.0,
    val pingCount: Int = 0,
    val lastError: String? = null
)

class DriverLocationService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var locationJob: Job? = null
    private lateinit var tracker: LocationTracker
    private lateinit var repository: TransitRepository

    private var currentTripId: String? = null
    private var currentBusNumber: String = ""
    private var currentRouteName: String = ""
    private var currentNextStop: String = "En Route"
    private var destinationCoord: CityCoordinate? = null

    override fun onCreate() {
        super.onCreate()
        tracker = LocationTracker(applicationContext)
        val db = FirebaseFirestore.getInstance(getString(R.string.firestore_database_id))
        repository = TransitRepository(db)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopBroadcastAndSelf()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                val tripId = intent.getStringExtra(EXTRA_TRIP_ID)
                val busNumber = intent.getStringExtra(EXTRA_BUS_NUMBER).orEmpty()
                val routeName = intent.getStringExtra(EXTRA_ROUTE_NAME).orEmpty()
                val nextStop = intent.getStringExtra(EXTRA_NEXT_STOP).orEmpty().ifBlank { "En Route" }

                if (tripId.isNullOrBlank() || Firebase.auth.currentUser == null) {
                    stopSelf()
                    return START_NOT_STICKY
                }

                currentTripId = tripId
                currentBusNumber = busNumber
                currentRouteName = routeName
                currentNextStop = nextStop
                destinationCoord = TransportCatalog.findRoute(routeName)?.stops?.lastOrNull()

                val notification = buildNotification(busNumber, routeName, 0.0)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(
                        NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
                    )
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }

                startLocationStreaming(tripId)
            }
        }
        return START_STICKY
    }

    private fun startLocationStreaming(tripId: String) {
        locationJob?.cancel()
        _serviceState.value = BroadcastServiceState(
            isBroadcasting = true,
            activeTripId = tripId,
            busNumber = currentBusNumber,
            routeName = currentRouteName
        )

        locationJob = serviceScope.launch {
            tracker.locationUpdatesFlow(intervalMs = 4000L)
                .catch { error ->
                    if (error is CancellationException) throw error
                    Log.e(TAG, "Location stream failed", error)
                    _serviceState.value = _serviceState.value.copy(
                        isBroadcasting = false,
                        lastError = error.localizedMessage ?: "GPS stream unavailable"
                    )
                    stopSelf()
                }
                .collect { location ->
                    if (Firebase.auth.currentUser == null) {
                        stopBroadcastAndSelf()
                        return@collect
                    }
                    val speedKmh = (location.speed * 3.6).coerceIn(0.0, 200.0)
                    val bearing = if (location.hasBearing()) location.bearing.toDouble() else 0.0
                    val eta = LocationTracker.estimateEtaMinutes(
                        currentLat = location.latitude,
                        currentLon = location.longitude,
                        destination = destinationCoord,
                        speedKmh = speedKmh
                    )

                    val result = repository.updateTripLocation(
                        tripId = tripId,
                        latitude = location.latitude,
                        longitude = location.longitude,
                        speedKmh = speedKmh,
                        bearing = bearing,
                        etaMinutes = eta,
                        nextStop = currentNextStop
                    )

                    val currentCount = _serviceState.value.pingCount
                    if (result.isSuccess) {
                        _serviceState.value = _serviceState.value.copy(
                            lastSpeedKmh = speedKmh,
                            pingCount = currentCount + 1,
                            lastError = null
                        )
                        updateNotification(currentBusNumber, currentRouteName, speedKmh)
                    } else {
                        _serviceState.value = _serviceState.value.copy(
                            lastError = result.exceptionOrNull()?.localizedMessage
                        )
                    }
                }
        }
    }

    private fun stopBroadcastAndSelf() {
        locationJob?.cancel()
        locationJob = null
        _serviceState.value = BroadcastServiceState()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        locationJob?.cancel()
        serviceScope.cancel()
        _serviceState.value = BroadcastServiceState()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_desc)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    private fun updateNotification(busNumber: String, routeName: String, speedKmh: Double) {
        val manager = getSystemService(NotificationManager::class.java)
        manager?.notify(NOTIFICATION_ID, buildNotification(busNumber, routeName, speedKmh))
    }

    private fun buildNotification(busNumber: String, routeName: String, speedKmh: Double): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, DriverLocationService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val speedText = if (speedKmh > 1.0) " • ${speedKmh.toInt()} km/h" else ""
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("Safar Live: $busNumber")
            .setContentText("Sharing GPS on $routeName$speedText")
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopIntent)
            .build()
    }

    companion object {
        private const val TAG = "DriverLocationService"
        private const val CHANNEL_ID = "safar_driver_location"
        private const val NOTIFICATION_ID = 4102

        const val ACTION_START = "com.example.action.START_BROADCAST"
        const val ACTION_STOP = "com.example.action.STOP_BROADCAST"
        const val EXTRA_TRIP_ID = "extra_trip_id"
        const val EXTRA_BUS_NUMBER = "extra_bus_number"
        const val EXTRA_ROUTE_NAME = "extra_route_name"
        const val EXTRA_NEXT_STOP = "extra_next_stop"

        private val _serviceState = MutableStateFlow(BroadcastServiceState())
        val serviceState: StateFlow<BroadcastServiceState> = _serviceState.asStateFlow()

        fun start(
            context: Context,
            tripId: String,
            busNumber: String,
            routeName: String,
            nextStop: String
        ) {
            val intent = Intent(context, DriverLocationService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_TRIP_ID, tripId)
                putExtra(EXTRA_BUS_NUMBER, busNumber)
                putExtra(EXTRA_ROUTE_NAME, routeName)
                putExtra(EXTRA_NEXT_STOP, nextStop)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, DriverLocationService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
