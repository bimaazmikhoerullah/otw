package com.example.otwin.data

import android.content.Context
import com.example.otwin.backend.OtwBackendService
import com.example.otwin.model.AppNotification
import com.example.otwin.model.PaymentRecord
import com.example.otwin.model.Promotion
import com.example.otwin.model.RentalBooking
import com.example.otwin.model.UserProfile
import com.example.otwin.model.Vehicle
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.Flow

/**
 * Repository Aplikasi Android
 * Menghubungkan lapisan UI / ViewModel dengan Backend Service Kotlin (OtwBackendService).
 */
class OtwRepository(context: Context) {

    private val backendService = OtwBackendService(context)

    fun getCurrentUser(): FirebaseUser? = backendService.getCurrentUser()

    suspend fun registerUser(
        fullName: String,
        email: String,
        phone: String,
        password: String
    ): Result<FirebaseUser> = backendService.registerUser(fullName, email, phone, password)

    suspend fun loginUser(
        email: String,
        password: String
    ): Result<FirebaseUser> = backendService.loginUser(email, password)

    fun logoutUser() = backendService.logoutUser()

    fun observeUserProfile(userId: String): Flow<UserProfile?> =
        backendService.observeUserProfile(userId)

    suspend fun updateUserProfile(profile: UserProfile): Result<Unit> =
        backendService.updateUserProfile(profile)

    suspend fun updateDocumentVerification(
        userId: String,
        nik: String,
        simNumber: String
    ): Result<Unit> = backendService.updateDocumentVerification(userId, nik, simNumber)

    fun observePromotions(): Flow<List<Promotion>> =
        backendService.observePromotions()

    fun observeVehicles(): Flow<List<Vehicle>> =
        backendService.observeVehicles()

    suspend fun getVehicleById(vehicleId: String): Result<Vehicle?> =
        backendService.getVehicleById(vehicleId)

    suspend fun createBooking(
        userId: String,
        vehicle: Vehicle,
        startDateIso: String,
        endDateIso: String,
        notes: String,
        paymentMethod: String
    ): Result<RentalBooking> = backendService.createBooking(
        userId, vehicle, startDateIso, endDateIso, notes, paymentMethod
    )

    fun observeUserBookings(userId: String): Flow<List<RentalBooking>> =
        backendService.observeUserBookings(userId)

    suspend fun cancelBooking(bookingId: String): Result<Unit> =
        backendService.cancelBooking(bookingId)

    suspend fun processPayment(
        bookingId: String,
        paymentMethod: String,
        amount: Long
    ): Result<PaymentRecord> = backendService.processPayment(bookingId, paymentMethod, amount)

    fun observeUserNotifications(userId: String): Flow<List<AppNotification>> =
        backendService.observeUserNotifications(userId)
}
