package com.example.otwin.backend

import android.content.Context
import com.example.otwin.data.AuthRepository
import com.example.otwin.data.FirebaseClient
import com.example.otwin.data.FirestoreRepository
import com.example.otwin.model.AppNotification
import com.example.otwin.model.DocumentVerificationStatus
import com.example.otwin.model.FormatUtils
import com.example.otwin.model.OrderLifecycleStatus
import com.example.otwin.model.PaymentMethod
import com.example.otwin.model.PaymentRecord
import com.example.otwin.model.PaymentStatus
import com.example.otwin.model.PricingCalculator
import com.example.otwin.model.Promotion
import com.example.otwin.model.RentalBooking
import com.example.otwin.model.UserProfile
import com.example.otwin.model.Vehicle
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Service Backend Kotlin (Server Layer)
 * Memproses seluruh logika bisnis untuk SEMUA menu aplikasi (Beranda, Armada, Pesanan, dan Akun),
 * di mana Firebase Cloud Firestore murni difungsikan sebagai penyimpanan Database.
 */
class OtwBackendService(private val context: Context) {

    private val authRepository: AuthRepository by lazy { AuthRepository(context) }
    private val firestoreRepository: FirestoreRepository by lazy { FirestoreRepository(context) }

    private fun db(): FirebaseFirestore = FirebaseClient.requireFirestore(context)

    // =========================================================================
    // 1. MENU AUTHENTICATION & PROFIL USER (MENU AKUN)
    // =========================================================================

    fun getCurrentUser(): FirebaseUser? = authRepository.currentUser()

    suspend fun registerUser(
        fullName: String,
        email: String,
        phone: String,
        password: String
    ): Result<FirebaseUser> {
        return authRepository.registerWithEmail(
            fullName = fullName,
            email = email,
            phone = phone,
            password = password,
            firestoreRepository = firestoreRepository
        )
    }

    suspend fun loginUser(
        email: String,
        password: String
    ): Result<FirebaseUser> {
        return authRepository.loginWithEmail(email = email, password = password)
    }

    fun logoutUser() {
        authRepository.currentUser()?.let {
            FirebaseClient.requireAuth(context).signOut()
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = callbackFlow {
        if (userId.isBlank()) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val listener = db().collection("users")
            .document(userId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val profile = snapshot?.toObject(UserProfile::class.java)
                trySend(profile)
            }
        awaitClose { listener.remove() }
    }

    suspend fun updateUserProfile(profile: UserProfile): Result<Unit> = runCatching {
        val updated = profile.copy(updatedAtMillis = System.currentTimeMillis())
        db().collection("users")
            .document(profile.userId)
            .set(updated)
            .await()
    }

    suspend fun updateDocumentVerification(
        userId: String,
        nik: String,
        simNumber: String
    ): Result<Unit> = runCatching {
        db().collection("users")
            .document(userId)
            .update(
                mapOf(
                    "nik" to nik,
                    "simNumber" to simNumber,
                    "ktpStatus" to DocumentVerificationStatus.PENDING,
                    "simStatus" to DocumentVerificationStatus.PENDING,
                    "updatedAtMillis" to System.currentTimeMillis()
                )
            )
            .await()
    }

    // =========================================================================
    // 2. MENU BERANDA & KATALOG ARMADA (MENU BERANDA & MENU ARMADA)
    // =========================================================================

    fun observePromotions(): Flow<List<Promotion>> = callbackFlow {
        val listener = db().collection("promotions")
            .whereEqualTo("active", true)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(Promotion::class.java)?.copy(id = doc.id)
                }.orEmpty()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    fun observeVehicles(): Flow<List<Vehicle>> = callbackFlow {
        val listener = db().collection("vehicles")
            .whereEqualTo("available", true)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(Vehicle::class.java)?.copy(id = doc.id)
                }.orEmpty()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    suspend fun getVehicleById(vehicleId: String): Result<Vehicle?> = runCatching {
        val doc = db().collection("vehicles").document(vehicleId).get().await()
        doc.toObject(Vehicle::class.java)?.copy(id = doc.id)
    }

    // =========================================================================
    // 3. MENU PESANAN & TRANSAKSI (MENU PESANAN)
    // =========================================================================

    suspend fun createBooking(
        userId: String,
        vehicle: Vehicle,
        startDateIso: String,
        endDateIso: String,
        notes: String,
        paymentMethod: String
    ): Result<RentalBooking> = runCatching {
        val days = FormatUtils.calculateRentalDays(startDateIso, endDateIso).coerceAtLeast(1)
        val subtotal = PricingCalculator.calculateSubtotal(vehicle.dailyRate, days)
        val totalAmount = PricingCalculator.calculateTotal(vehicle.dailyRate, days)
        val bookingCode = "OTW-${UUID.randomUUID().toString().take(6).uppercase()}"

        val booking = RentalBooking(
            id = UUID.randomUUID().toString(),
            userId = userId,
            bookingCode = bookingCode,
            vehicleId = vehicle.id,
            vehicleName = vehicle.name,
            vehicleCategory = vehicle.displayCategory,
            vehiclePlate = vehicle.licensePlate,
            vehicleYear = vehicle.year,
            vehicleImageUrl = vehicle.imageUrl,
            poolId = vehicle.poolId,
            poolLocation = vehicle.poolLocation,
            startDateIso = startDateIso,
            endDateIso = endDateIso,
            days = days,
            dailyRate = vehicle.dailyRate,
            subtotal = subtotal,
            totalAmount = totalAmount,
            paymentMethod = paymentMethod,
            paymentStatus = if (paymentMethod == PaymentMethod.CASH) PaymentStatus.WAITING_ADMIN else PaymentStatus.WAITING_PAYMENT,
            orderLifecycleStatus = OrderLifecycleStatus.PENDING,
            notes = notes,
            createdAtMillis = System.currentTimeMillis(),
            updatedAtMillis = System.currentTimeMillis()
        )

        // Simpan transaksi booking baru ke Firestore Database
        db().collection("bookings")
            .document(booking.id)
            .set(booking)
            .await()

        booking
    }

    fun observeUserBookings(userId: String): Flow<List<RentalBooking>> = callbackFlow {
        if (userId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val listener = db().collection("bookings")
            .whereEqualTo("userId", userId)
            .orderBy("createdAtMillis", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(RentalBooking::class.java)?.copy(id = doc.id)
                }.orEmpty()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    suspend fun cancelBooking(bookingId: String): Result<Unit> = runCatching {
        updateBookingStatus(
            bookingId = bookingId,
            orderLifecycleStatus = OrderLifecycleStatus.CANCELLED,
            paymentStatus = PaymentStatus.CANCELLED
        ).getOrThrow()
    }

    suspend fun updateBookingStatus(
        bookingId: String,
        orderLifecycleStatus: String,
        paymentStatus: String
    ): Result<Unit> = runCatching {
        db().collection("bookings")
            .document(bookingId)
            .update(
                mapOf(
                    "orderLifecycleStatus" to orderLifecycleStatus,
                    "paymentStatus" to paymentStatus,
                    "updatedAtMillis" to System.currentTimeMillis()
                )
            )
            .await()
    }

    // =========================================================================
    // 4. PEMBAYARAN & NOTIFIKASI
    // =========================================================================

    suspend fun processPayment(
        bookingId: String,
        paymentMethod: String,
        amount: Long
    ): Result<PaymentRecord> = runCatching {
        val paymentRecord = PaymentRecord(
            id = UUID.randomUUID().toString(),
            bookingId = bookingId,
            method = paymentMethod,
            amount = amount,
            status = PaymentStatus.PAID,
            createdAtMillis = System.currentTimeMillis(),
            updatedAtMillis = System.currentTimeMillis()
        )

        // Simpan data pembayaran ke Firestore Database
        db().collection("payments")
            .document(paymentRecord.id)
            .set(paymentRecord)
            .await()

        // Update status booking menjadi aktif dan lunas
        updateBookingStatus(
            bookingId = bookingId,
            orderLifecycleStatus = OrderLifecycleStatus.ACTIVE,
            paymentStatus = PaymentStatus.PAID
        ).getOrThrow()

        paymentRecord
    }

    fun observeUserNotifications(userId: String): Flow<List<AppNotification>> = callbackFlow {
        if (userId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val listener = db().collection("notifications")
            .whereEqualTo("userId", userId)
            .orderBy("createdAtMillis", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(AppNotification::class.java)?.copy(id = doc.id)
                }.orEmpty()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }
}
