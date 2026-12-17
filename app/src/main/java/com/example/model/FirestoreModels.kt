package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

enum class TripStatus(val wireValue: String) {
    ACTIVE("active"),
    PAUSED("paused"),
    ENDED("ended");

    companion object {
        fun fromWire(value: String?): TripStatus =
            entries.firstOrNull { it.wireValue == value } ?: ACTIVE
    }
}

enum class SeatStatus(val wireValue: String) {
    AVAILABLE("available"),
    LIMITED("limited"),
    FULL("full");

    companion object {
        fun fromWire(value: String?): SeatStatus =
            entries.firstOrNull { it.wireValue == value } ?: AVAILABLE
    }
}

enum class UserRole(val wireValue: String) {
    PASSENGER("passenger"),
    DRIVER("driver");

    companion object {
        fun fromWire(value: String?): UserRole =
            entries.firstOrNull { it.wireValue == value } ?: PASSENGER
    }
}

@Keep
@IgnoreExtraProperties
data class BusTrip(
    @DocumentId val id: String = "",
    val driverId: String = "",
    val driverName: String = "",
    val companyId: String = "shalimar",
    val busNumber: String = "",
    val routeName: String = "",
    val originCity: String = "",
    val destinationCity: String = "",
    val nextStop: String = "",
    val status: String = TripStatus.ACTIVE.wireValue,
    val latitude: Double = 31.5204,
    val longitude: Double = 74.3587,
    val speedKmh: Double = 0.0,
    val bearing: Double = 0.0,
    val etaMinutes: Long = 0L,
    val seatStatus: String = SeatStatus.AVAILABLE.wireValue,
    val startedAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val parsedStatus: TripStatus get() = TripStatus.fromWire(status)
    val parsedSeatStatus: SeatStatus get() = SeatStatus.fromWire(seatStatus)

    fun toCreateMap(): Map<String, Any> = mapOf(
        "driverId" to driverId,
        "driverName" to driverName.take(60),
        "companyId" to companyId,
        "busNumber" to busNumber.take(20),
        "routeName" to routeName.take(80),
        "originCity" to originCity.take(40),
        "destinationCity" to destinationCity.take(40),
        "nextStop" to nextStop.take(60),
        "status" to TripStatus.ACTIVE.wireValue,
        "latitude" to latitude.coerceIn(-90.0, 90.0),
        "longitude" to longitude.coerceIn(-180.0, 180.0),
        "speedKmh" to speedKmh.coerceIn(0.0, 200.0),
        "bearing" to ((bearing % 360.0 + 360.0) % 360.0),
        "etaMinutes" to etaMinutes.coerceIn(0L, 2880L),
        "seatStatus" to parsedSeatStatus.wireValue,
        "startedAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val role: String = UserRole.PASSENGER.wireValue,
    val preferredCompanyId: String = "shalimar",
    val defaultBusNumber: String = "",
    val defaultRouteName: String = "",
    val languageCode: String = "en",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val parsedRole: UserRole get() = UserRole.fromWire(role)
    val isUrdu: Boolean get() = languageCode == "ur"
}

@Keep
@IgnoreExtraProperties
data class SavedRoute(
    @DocumentId val id: String = "",
    val companyId: String = "shalimar",
    val routeName: String = "",
    val boardingStop: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
