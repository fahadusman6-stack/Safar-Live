package com.example.data

import android.content.Context
import com.example.R
import com.example.model.BusTrip
import com.example.model.SavedRoute
import com.example.model.SeatStatus
import com.example.model.TripStatus
import com.example.model.UserProfile
import com.example.model.UserRole
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class TransitRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeAllActiveTrips(): Flow<List<BusTrip>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("bus_trips")
                .whereIn("status", listOf(TripStatus.ACTIVE.wireValue, TripStatus.PAUSED.wireValue))
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(BusTrip::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, uid, OperationType.LIST, "bus_trips")
                    throw error
                }
        )
    }

    fun observeDriverTrips(driverId: String): Flow<List<BusTrip>> = flow {
        val uid = requireUserId()
        check(uid == driverId) { "Signed-in user mismatch" }
        emitAll(
            db.collection("bus_trips")
                .whereEqualTo("driverId", driverId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(BusTrip::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, uid, OperationType.LIST, "bus_trips")
                    throw error
                }
        )
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$userId"
        emitAll(
            db.document(path)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, uid, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observeSavedRoutes(userId: String): Flow<List<SavedRoute>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$userId/saved_routes"
        emitAll(
            db.collection("users").document(userId).collection("saved_routes")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(SavedRoute::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(
        userId: String,
        displayName: String,
        defaultCompanyId: String = "shalimar"
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user profile write" }
            val docRef = db.document(path)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val safeName = displayName.trim().ifBlank { "Safar User" }.take(60)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "role" to UserRole.PASSENGER.wireValue,
                    "preferredCompanyId" to defaultCompanyId,
                    "languageCode" to "en",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserPreferences(
        userId: String,
        role: UserRole? = null,
        preferredCompanyId: String? = null,
        defaultBusNumber: String? = null,
        defaultRouteName: String? = null,
        languageCode: String? = null
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user preference update" }
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            role?.let { updates["role"] = it.wireValue }
            preferredCompanyId?.let { updates["preferredCompanyId"] = it }
            defaultBusNumber?.let { updates["defaultBusNumber"] = it.trim().take(20) }
            defaultRouteName?.let { updates["defaultRouteName"] = it.trim().take(80) }
            languageCode?.let { if (it in listOf("en", "ur")) updates["languageCode"] = it }
            db.document(path).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun startBusTrip(trip: BusTrip): Result<String> {
        var docPath = "bus_trips"
        return try {
            val uid = requireUserId()
            require(trip.busNumber.trim().length in 2..20) { "Bus number must be 2-20 characters" }
            require(trip.routeName.trim().length in 3..80) { "Route name must be 3-80 characters" }
            require(trip.originCity.trim().length in 2..40) { "Origin city must be 2-40 characters" }
            require(trip.destinationCity.trim().length in 2..40) { "Destination city must be 2-40 characters" }
            require(trip.nextStop.trim().length in 1..60) { "Next stop must be 1-60 characters" }

            val docRef = db.collection("bus_trips").document()
            docPath = docRef.path
            val payload = trip.copy(
                driverId = uid,
                driverName = trip.driverName.trim().ifBlank { "Driver" }.take(60),
                busNumber = trip.busNumber.trim().uppercase(),
                routeName = trip.routeName.trim(),
                originCity = trip.originCity.trim(),
                destinationCity = trip.destinationCity.trim(),
                nextStop = trip.nextStop.trim(),
                status = TripStatus.ACTIVE.wireValue
            ).toCreateMap()
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTripLocation(
        tripId: String,
        latitude: Double,
        longitude: Double,
        speedKmh: Double,
        bearing: Double,
        etaMinutes: Long,
        nextStop: String
    ): Result<Unit> {
        val docPath = "bus_trips/$tripId"
        return try {
            requireUserId()
            require(tripId.isNotBlank()) { "Trip ID must not be blank" }
            val updates = mapOf(
                "latitude" to latitude.coerceIn(-90.0, 90.0),
                "longitude" to longitude.coerceIn(-180.0, 180.0),
                "speedKmh" to speedKmh.coerceIn(0.0, 200.0),
                "bearing" to ((bearing % 360.0 + 360.0) % 360.0),
                "etaMinutes" to etaMinutes.coerceIn(0L, 2880L),
                "nextStop" to nextStop.trim().ifBlank { "En Route" }.take(60),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.document(docPath).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTripStatus(
        tripId: String,
        status: TripStatus,
        nextStop: String,
        etaMinutes: Long,
        seatStatus: SeatStatus
    ): Result<Unit> {
        val docPath = "bus_trips/$tripId"
        return try {
            requireUserId()
            require(tripId.isNotBlank()) { "Trip ID must not be blank" }
            val updates = mapOf(
                "status" to status.wireValue,
                "nextStop" to nextStop.trim().ifBlank { "Terminal" }.take(60),
                "etaMinutes" to etaMinutes.coerceIn(0L, 2880L),
                "seatStatus" to seatStatus.wireValue,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.document(docPath).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveRoute(
        userId: String,
        companyId: String,
        routeName: String,
        boardingStop: String
    ): Result<Unit> {
        var docPath = "users/$userId/saved_routes"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user route save" }
            require(routeName.trim().length in 3..80) { "Route name invalid" }
            require(boardingStop.trim().length in 1..60) { "Boarding stop required" }
            val docRef = db.collection("users").document(uid).collection("saved_routes").document()
            docPath = docRef.path
            val payload = mapOf(
                "companyId" to companyId,
                "routeName" to routeName.trim().take(80),
                "boardingStop" to boardingStop.trim().take(60),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSavedRoute(userId: String, routeId: String): Result<Unit> {
        val docPath = "users/$userId/saved_routes/$routeId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user route delete" }
            require(routeId.isNotBlank()) { "Route ID must not be blank" }
            db.document(docPath).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun logStreamErrorIfAuthenticated(
        error: Throwable,
        expectedUid: String,
        operationType: OperationType,
        path: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }
}
