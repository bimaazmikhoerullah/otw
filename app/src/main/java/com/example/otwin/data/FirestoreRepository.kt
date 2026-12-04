package com.example.otwin.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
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
import com.example.otwin.model.RentalPool
import com.example.otwin.model.UserProfile
import com.example.otwin.model.Vehicle
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

data class UploadedDocResult(
    val docType: String,
    val fileName: String,
    val storagePath: String,
    val downloadUrl: String
)

class FirestoreRepository(
    private val context: Context,
    private val qrisGatewayClient: QrisGatewayClient = QrisGatewayClient()
) {
    private fun db(): FirebaseFirestore = FirebaseClient.requireFirestore(context)
    private fun storage() = FirebaseClient.requireStorage(context)

    fun observeUserProfile(userId: String): Flow<UserProfile?> = callbackFlow {
        val firestore = runCatching { db() }.getOrElse { err ->
            close(err)
            return@callbackFlow
        }
        val docRef = firestore.collection(COL_USERS).document(userId)
        val reg = docRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(Exception(FirebaseClient.mapErrorMessage(error, "Gagal memuat profil pengguna.")))
                return@addSnapshotListener
            }
            if (snapshot == null || !snapshot.exists()) {
                trySend(null)
            } else {
                trySend(snapshot.toUserProfile(userId))
            }
        }
        awaitClose { reg.remove() }
    }

    suspend fun createInitialProfile(
        userId: String,
        fullName: String,
        email: String,
        phone: String
    ): Result<Unit> {
        return try {
            val firestore = db()
            val ref = firestore.collection(COL_USERS).document(userId)
            val existing = ref.get().await()
            if (existing.exists()) {
                return Result.success(Unit)
            }
            val payload = hashMapOf(
                "userId" to userId,
                "fullName" to fullName.trim().take(80),
                "email" to email.trim().take(120),
                "phone" to phone.trim().take(30),
                "city" to "",
                "profilePhotoUrl" to "",
                "nik" to "",
                "simNumber" to "",
                "ktpImageUrl" to "",
                "ktpStoragePath" to "",
                "ktpFileName" to "",
                "ktpStatus" to DocumentVerificationStatus.NOT_UPLOADED,
                "simImageUrl" to "",
                "simStoragePath" to "",
                "simFileName" to "",
                "simStatus" to DocumentVerificationStatus.NOT_UPLOADED,
                "adminVerificationNote" to "",
                "notificationsEnabled" to true,
                "favoriteVehicleIds" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(FirebaseClient.mapErrorMessage(e, "Gagal menyimpan profil.")))
        }
    }

    suspend fun ensureUserProfileExists(user: FirebaseUser): Result<Unit> {
        return try {
            val firestore = db()
            val ref = firestore.collection(COL_USERS).document(user.uid)
            val snap = ref.get().await()
            if (!snap.exists()) {
                return createInitialProfile(
                    userId = user.uid,
                    fullName = user.displayName?.trim().orEmpty()
                        .ifBlank { user.email?.substringBefore("@").orEmpty() }
                        .ifBlank { "Pelanggan OTW.in" },
                    email = user.email.orEmpty(),
                    phone = user.phoneNumber.orEmpty()
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(FirebaseClient.mapErrorMessage(e, "Gagal memeriksa profil.")))
        }
    }

    suspend fun updatePersonalProfile(
        userId: String,
        fullName: String,
        phone: String,
        city: String,
        nik: String = "",
        simNumber: String = ""
    ): Result<Unit> {
        return try {
            val cleanName = fullName.trim().take(80)
            val cleanPhone = ValidationUtils.normalizeIndonesianPhone(phone).take(30)
            val cleanCity = city.trim().take(60)
            val cleanNik = nik.trim().take(16)
            val cleanSim = simNumber.trim().take(30)

            val updateMap = mutableMapOf<String, Any>(
                "fullName" to cleanName,
                "phone" to cleanPhone,
                "city" to cleanCity,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanNik.isNotBlank()) updateMap["nik"] = cleanNik
            if (cleanSim.isNotBlank()) updateMap["simNumber"] = cleanSim

            db().collection(COL_USERS).document(userId).update(updateMap).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(FirebaseClient.mapErrorMessage(e, "Gagal memperbarui profil.")))
        }
    }

    suspend fun updateSelectedCity(userId: String, city: String): Result<Unit> {
        return try {
            db().collection(COL_USERS).document(userId).update(
                mapOf(
                    "city" to city.trim().take(60),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(FirebaseClient.mapErrorMessage(e, "Gagal memperbarui kota.")))
        }
    }

    suspend fun updateNotificationsEnabled(userId: String, enabled: Boolean): Result<Unit> {
        return try {
            db().collection(COL_USERS).document(userId).update(
                mapOf(
                    "notificationsEnabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(FirebaseClient.mapErrorMessage(e, "Gagal menyimpan preferensi notifikasi.")))
        }
    }

    suspend fun toggleFavoriteVehicle(
        userId: String,
        currentFavorites: List<String>,
        vehicleId: String
    ): Result<Unit> {
        return try {
            val updated = if (vehicleId in currentFavorites) {
                currentFavorites.filterNot { it == vehicleId }
            } else {
                (currentFavorites + vehicleId).distinct().take(20)
            }
            db().collection(COL_USERS).document(userId).update(
                mapOf(
                    "favoriteVehicleIds" to updated,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(FirebaseClient.mapErrorMessage(e, "Gagal memperbarui favorit.")))
        }
    }

    suspend fun uploadProfilePhoto(userId: String, uri: Uri): Result<String> {
        return try {
            val ref = storage().reference.child("profiles/$userId/avatar_${System.currentTimeMillis()}.jpg")
            ref.putFile(uri).await()
            val downloadUrl = ref.downloadUrl.await().toString()
            db().collection(COL_USERS).document(userId).update(
                mapOf(
                    "profilePhotoUrl" to downloadUrl,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(downloadUrl)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(FirebaseClient.mapErrorMessage(e, "Gagal mengunggah foto profil.")))
        }
    }

    suspend fun uploadGuaranteeDocument(
        userId: String,
        docType: String,
        uri: Uri
    ): Result<UploadedDocResult> {
        return try {
            require(docType == DOC_TYPE_KTP || docType == DOC_TYPE_SIM) {
                "Tipe dokumen tidak dikenali."
            }
            val fileName = resolveFileName(uri, "${docType}_${System.currentTimeMillis()}.jpg")
            val storagePath = "guarantees/$userId/${docType}_${System.currentTimeMillis()}.jpg"
            val storageRef = storage().reference.child(storagePath)
            storageRef.putFile(uri).await()
            val downloadUrl = storageRef.downloadUrl.await().toString()

            val firestore = db()
            val userUpdates = if (docType == DOC_TYPE_KTP) {
                mapOf(
                    "ktpImageUrl" to downloadUrl,
                    "ktpStoragePath" to storagePath,
                    "ktpFileName" to fileName,
                    "ktpStatus" to DocumentVerificationStatus.PENDING,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            } else {
                mapOf(
                    "simImageUrl" to downloadUrl,
                    "simStoragePath" to storagePath,
                    "simFileName" to fileName,
                    "simStatus" to DocumentVerificationStatus.PENDING,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            firestore.collection(COL_USERS).document(userId).update(userUpdates).await()

            val verificationDocUpdate = if (docType == DOC_TYPE_KTP) {
                mapOf(
                    "userId" to userId,
                    "ktpStoragePath" to storagePath,
                    "ktpImageUrl" to downloadUrl,
                    "ktpStatus" to DocumentVerificationStatus.PENDING,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            } else {
                mapOf(
                    "userId" to userId,
                    "simStoragePath" to storagePath,
                    "simImageUrl" to downloadUrl,
                    "simStatus" to DocumentVerificationStatus.PENDING,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            firestore.collection(COL_DOC_VERIFICATIONS).document(userId)
                .set(verificationDocUpdate, com.google.firebase.firestore.SetOptions.merge())
                .await()

            Result.success(
                UploadedDocResult(
                    docType = docType,
                    fileName = fileName,
                    storagePath = storagePath,
                    downloadUrl = downloadUrl
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                Exception(FirebaseClient.mapErrorMessage(e, "Gagal mengunggah dokumen ke Firebase Storage."))
            )
        }
    }

    suspend fun submitGuaranteeVerification(
        userId: String,
        nik: String,
        simNumber: String
    ): Result<Unit> {
        return try {
            val firestore = db()
            val userSnap = firestore.collection(COL_USERS).document(userId).get().await()
            val profile = userSnap.toUserProfile(userId)
            if (!profile.hasKtpUploaded || !profile.hasSimUploaded) {
                return Result.failure(
                    IllegalStateException("Foto KTP dan foto SIM A wajib diunggah terlebih dahulu.")
                )
            }

            // Preserve already-approved status if not replaced; otherwise set pending for admin review.
            val nextKtpStatus = if (profile.ktpStatus == DocumentVerificationStatus.APPROVED) {
                DocumentVerificationStatus.APPROVED
            } else {
                DocumentVerificationStatus.PENDING
            }
            val nextSimStatus = if (profile.simStatus == DocumentVerificationStatus.APPROVED) {
                DocumentVerificationStatus.APPROVED
            } else {
                DocumentVerificationStatus.PENDING
            }

            val batch = firestore.batch()
            val userRef = firestore.collection(COL_USERS).document(userId)
            batch.update(
                userRef,
                mapOf(
                    "nik" to nik.trim(),
                    "simNumber" to simNumber.trim(),
                    "ktpStatus" to nextKtpStatus,
                    "simStatus" to nextSimStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            val verifyRef = firestore.collection(COL_DOC_VERIFICATIONS).document(userId)
            batch.set(
                verifyRef,
                mapOf(
                    "userId" to userId,
                    "nik" to nik.trim(),
                    "simNumber" to simNumber.trim(),
                    "ktpStoragePath" to profile.ktpStoragePath,
                    "ktpImageUrl" to profile.ktpImageUrl,
                    "ktpStatus" to nextKtpStatus,
                    "simStoragePath" to profile.simStoragePath,
                    "simImageUrl" to profile.simImageUrl,
                    "simStatus" to nextSimStatus,
                    "submittedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                com.google.firebase.firestore.SetOptions.merge()
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                Exception(FirebaseClient.mapErrorMessage(e, "Gagal mengirim verifikasi jaminan."))
            )
        }
    }

    fun observeVehicles(): Flow<List<Vehicle>> = callbackFlow {
        val firestore = runCatching { db() }.getOrElse { err ->
            close(err)
            return@callbackFlow
        }
        val reg = firestore.collection(COL_VEHICLES)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(Exception(FirebaseClient.mapErrorMessage(error, "Gagal memuat katalog armada.")))
                    return@addSnapshotListener
                }
                val vehicles = snapshot?.documents.orEmpty().mapNotNull { it.toVehicle() }
                trySend(vehicles)
            }
        awaitClose { reg.remove() }
    }

    suspend fun getVehicleById(vehicleId: String): Result<Vehicle?> {
        return try {
            val snap = db().collection(COL_VEHICLES).document(vehicleId).get().await()
            Result.success(if (snap.exists()) snap.toVehicle() else null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(FirebaseClient.mapErrorMessage(e, "Gagal mengambil detail unit.")))
        }
    }

    suspend fun checkVehicleDateAvailability(
        vehicleId: String,
        startDateIso: String,
        endDateIso: String
    ): Result<Boolean> {
        return try {
            val snapshot = db().collection(COL_BOOKINGS)
                .whereEqualTo("vehicleId", vehicleId)
                .get()
                .await()
            val hasConflict = snapshot.documents.any { doc ->
                val booking = doc.toRentalBooking() ?: return@any false
                val blocksSchedule = booking.orderLifecycleStatus in listOf(
                    OrderLifecycleStatus.PENDING,
                    OrderLifecycleStatus.ACTIVE
                ) && booking.paymentStatus !in listOf(
                    PaymentStatus.REJECTED,
                    PaymentStatus.EXPIRED,
                    PaymentStatus.CANCELLED
                )
                blocksSchedule && FormatUtils.datesOverlap(
                    startDateIso,
                    endDateIso,
                    booking.startDateIso,
                    booking.endDateIso
                )
            }
            Result.success(!hasConflict)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                Exception(FirebaseClient.mapErrorMessage(e, "Gagal memeriksa ketersediaan tanggal unit."))
            )
        }
    }

    fun observePools(): Flow<List<RentalPool>> = callbackFlow {
        val firestore = runCatching { db() }.getOrElse { err ->
            close(err)
            return@callbackFlow
        }
        val reg = firestore.collection(COL_POOLS)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(Exception(FirebaseClient.mapErrorMessage(error, "Gagal memuat data pool.")))
                    return@addSnapshotListener
                }
                val pools = snapshot?.documents.orEmpty()
                    .mapNotNull { it.toRentalPool() }
                    .filter { it.active }
                trySend(pools)
            }
        awaitClose { reg.remove() }
    }

    suspend fun getPoolForBooking(poolId: String, poolLocation: String): Result<RentalPool?> {
        return try {
            val firestore = db()
            if (poolId.isNotBlank()) {
                val doc = firestore.collection(COL_POOLS).document(poolId).get().await()
                if (doc.exists()) {
                    return Result.success(doc.toRentalPool())
                }
            }
            val query = firestore.collection(COL_POOLS).get().await()
            val match = query.documents
                .mapNotNull { it.toRentalPool() }
                .firstOrNull {
                    it.name.equals(poolLocation, ignoreCase = true) ||
                        poolLocation.contains(it.name, ignoreCase = true)
                }
            Result.success(match)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(FirebaseClient.mapErrorMessage(e, "Gagal memuat informasi pool.")))
        }
    }

    fun observePromotions(): Flow<List<Promotion>> = callbackFlow {
        val firestore = runCatching { db() }.getOrElse { err ->
            close(err)
            return@callbackFlow
        }
        val reg = firestore.collection(COL_PROMOTIONS)
            .whereEqualTo("active", true)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    // Do not fail home dashboard if promotions collection is restricted/empty
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snapshot?.documents.orEmpty().mapNotNull { it.toPromotion() }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeUserBookings(userId: String): Flow<List<RentalBooking>> = callbackFlow {
        val firestore = runCatching { db() }.getOrElse { err ->
            close(err)
            return@callbackFlow
        }
        val reg = firestore.collection(COL_BOOKINGS)
            .whereEqualTo("userId", userId)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(Exception(FirebaseClient.mapErrorMessage(error, "Gagal memuat daftar pesanan.")))
                    return@addSnapshotListener
                }
                val list = snapshot?.documents.orEmpty().mapNotNull { it.toRentalBooking() }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeBookingById(bookingId: String): Flow<RentalBooking?> = callbackFlow {
        val firestore = runCatching { db() }.getOrElse { err ->
            close(err)
            return@callbackFlow
        }
        val reg = firestore.collection(COL_BOOKINGS).document(bookingId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(Exception(FirebaseClient.mapErrorMessage(error, "Gagal memuat status pesanan.")))
                    return@addSnapshotListener
                }
                trySend(if (snapshot != null && snapshot.exists()) snapshot.toRentalBooking() else null)
            }
        awaitClose { reg.remove() }
    }

    fun observeNotifications(userId: String): Flow<List<AppNotification>> = callbackFlow {
        val firestore = runCatching { db() }.getOrElse { err ->
            close(err)
            return@callbackFlow
        }
        val reg = firestore.collection(COL_NOTIFICATIONS)
            .whereEqualTo("userId", userId)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(30)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snapshot?.documents.orEmpty().mapNotNull { it.toAppNotification() }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun createBookingWithPayment(
        userId: String,
        vehicleId: String,
        startDateIso: String,
        endDateIso: String,
        paymentMethod: String,
        notes: String,
        additionalFee: Long
    ): Result<RentalBooking> {
        return try {
            val firestore = db()

            if (!FormatUtils.isDateRangeValid(startDateIso, endDateIso)) {
                return Result.failure(IllegalArgumentException("Rentang tanggal sewa tidak valid."))
            }
            val days = FormatUtils.calculateRentalDays(startDateIso, endDateIso)
            if (days !in PricingCalculator.MIN_DAYS..PricingCalculator.MAX_DAYS) {
                return Result.failure(IllegalArgumentException("Durasi sewa harus antara 1 sampai 30 hari."))
            }

            // 1. Re-fetch trusted vehicle pricing and availability from Firestore
            val vehicleSnap = firestore.collection(COL_VEHICLES).document(vehicleId).get().await()
            val vehicle = vehicleSnap.toVehicle()
                ?: return Result.failure(IllegalStateException("Unit kendaraan tidak ditemukan di database."))
            if (!vehicle.available) {
                return Result.failure(IllegalStateException("Maaf, unit ${vehicle.name} sedang tidak tersedia."))
            }
            if (vehicle.dailyRate <= 0L) {
                return Result.failure(IllegalStateException("Tarif sewa kendaraan belum dikonfigurasi."))
            }

            // 2. Verify guarantee documents exist & are not rejected
            val userSnap = firestore.collection(COL_USERS).document(userId).get().await()
            val profile = userSnap.toUserProfile(userId)
            if (!profile.hasUploadedBothDocuments) {
                return Result.failure(
                    IllegalStateException("Lengkapi foto dan nomor KTP serta SIM A terlebih dahulu.")
                )
            }
            if (profile.hasRejectedDocument) {
                return Result.failure(
                    IllegalStateException("Dokumen jaminan Anda ditolak admin. Mohon unggah ulang sebelum memesan.")
                )
            }

            // 3. Check overlapping bookings for this vehicle & duplicate pending submission by this user
            val existingVehicleBookings = firestore.collection(COL_BOOKINGS)
                .whereEqualTo("vehicleId", vehicleId)
                .get()
                .await()
                .documents
                .mapNotNull { it.toRentalBooking() }

            val overlappingBooking = existingVehicleBookings.firstOrNull { existing ->
                val isBlocking = existing.orderLifecycleStatus in listOf(
                    OrderLifecycleStatus.PENDING,
                    OrderLifecycleStatus.ACTIVE
                ) && existing.paymentStatus !in listOf(
                    PaymentStatus.REJECTED,
                    PaymentStatus.EXPIRED,
                    PaymentStatus.CANCELLED
                )
                isBlocking && FormatUtils.datesOverlap(
                    startDateIso,
                    endDateIso,
                    existing.startDateIso,
                    existing.endDateIso
                )
            }

            if (overlappingBooking != null) {
                return if (overlappingBooking.userId == userId) {
                    Result.failure(
                        IllegalStateException(
                            "Anda sudah memiliki pesanan (${overlappingBooking.bookingCode}) untuk unit ini pada tanggal tersebut."
                        )
                    )
                } else {
                    Result.failure(
                        IllegalStateException("Unit sudah dipesan pada tanggal tersebut. Pilih tanggal lain.")
                    )
                }
            }

            // 4. Recalculate pricing from trusted Firestore vehicle dailyRate
            val subtotal = PricingCalculator.calculateSubtotal(vehicle.dailyRate, days)
            val safeAdditionalFee = additionalFee.coerceAtLeast(0L)
            val totalAmount = PricingCalculator.calculateTotal(vehicle.dailyRate, days, safeAdditionalFee)

            val bookingRef = firestore.collection(COL_BOOKINGS).document()
            val paymentRef = firestore.collection(COL_PAYMENTS).document()
            val shortToken = UUID.randomUUID().toString().take(6).uppercase()
            val year = FormatUtils.parseIsoDate(startDateIso)?.year ?: 2026
            val bookingCode = "OTW-$year-$shortToken"

            val normalizedMethod = if (paymentMethod == PaymentMethod.CASH) {
                PaymentMethod.CASH
            } else {
                PaymentMethod.QRIS
            }
            val initialPaymentStatus = if (normalizedMethod == PaymentMethod.CASH) {
                PaymentStatus.WAITING_ADMIN
            } else {
                PaymentStatus.WAITING_PAYMENT
            }

            var qrisTxId = ""
            var qrisMerchantName = ""
            var qrisMerchantNmid = ""
            var qrisImageUrl = ""
            var qrisPayload = ""
            var qrisExpiresAtMillis = 0L

            if (normalizedMethod == PaymentMethod.QRIS && qrisGatewayClient.isConfigured) {
                val gwResult = qrisGatewayClient.createTransaction(
                    CreateQrisRequest(
                        bookingId = bookingRef.id,
                        bookingCode = bookingCode,
                        userId = userId,
                        amount = totalAmount,
                        customerName = profile.fullName,
                        customerEmail = profile.email
                    )
                )
                if (gwResult.isFailure) {
                    return Result.failure(
                        gwResult.exceptionOrNull()
                            ?: IllegalStateException("Gagal membuat transaksi QRIS pada payment gateway.")
                    )
                }
                val gw = gwResult.getOrThrow()
                qrisTxId = gw.transactionId
                qrisMerchantName = gw.merchantName
                qrisMerchantNmid = gw.merchantNmid
                qrisImageUrl = gw.qrisImageUrl.orEmpty()
                qrisPayload = gw.qrisPayload.orEmpty()
                qrisExpiresAtMillis = gw.expiresAtMillis
            }

            val bookingMap = hashMapOf(
                "id" to bookingRef.id,
                "userId" to userId,
                "bookingCode" to bookingCode,
                "vehicleId" to vehicle.id,
                "vehicleName" to vehicle.name,
                "vehicleCategory" to vehicle.displayCategory,
                "vehiclePlate" to vehicle.licensePlate,
                "vehicleYear" to vehicle.year,
                "vehicleImageUrl" to vehicle.imageUrl,
                "poolId" to vehicle.poolId,
                "poolLocation" to vehicle.poolLocation,
                "startDateIso" to startDateIso,
                "endDateIso" to endDateIso,
                "days" to days,
                "dailyRate" to vehicle.dailyRate,
                "subtotal" to subtotal,
                "additionalFee" to safeAdditionalFee,
                "totalAmount" to totalAmount,
                "paymentMethod" to normalizedMethod,
                "paymentStatus" to initialPaymentStatus,
                "ktpVerificationStatus" to profile.ktpStatus,
                "simVerificationStatus" to profile.simStatus,
                "adminDecisionNote" to profile.adminVerificationNote,
                "orderLifecycleStatus" to OrderLifecycleStatus.PENDING,
                "notes" to notes.trim().take(300),
                "qrisTransactionId" to qrisTxId,
                "qrisMerchantName" to qrisMerchantName,
                "qrisMerchantNmid" to qrisMerchantNmid,
                "qrisImageUrl" to qrisImageUrl,
                "qrisPayload" to qrisPayload,
                "qrisExpiresAtMillis" to qrisExpiresAtMillis,
                "paidAtMillis" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val paymentMap = hashMapOf(
                "id" to paymentRef.id,
                "bookingId" to bookingRef.id,
                "bookingCode" to bookingCode,
                "userId" to userId,
                "method" to normalizedMethod,
                "amount" to totalAmount,
                "status" to initialPaymentStatus,
                "qrisTransactionId" to qrisTxId,
                "merchantName" to qrisMerchantName,
                "merchantNmid" to qrisMerchantNmid,
                "qrisImageUrl" to qrisImageUrl,
                "qrisPayload" to qrisPayload,
                "expiresAtMillis" to qrisExpiresAtMillis,
                "verifiedByAdminId" to "",
                "adminNote" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val batch = firestore.batch()
            batch.set(bookingRef, bookingMap)
            batch.set(paymentRef, paymentMap)
            batch.commit().await()

            val createdSnap = bookingRef.get().await()
            val createdBooking = createdSnap.toRentalBooking()
                ?: RentalBooking(
                    id = bookingRef.id,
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
                    additionalFee = safeAdditionalFee,
                    totalAmount = totalAmount,
                    paymentMethod = normalizedMethod,
                    paymentStatus = initialPaymentStatus,
                    ktpVerificationStatus = profile.ktpStatus,
                    simVerificationStatus = profile.simStatus,
                    orderLifecycleStatus = OrderLifecycleStatus.PENDING,
                    notes = notes.trim().take(300),
                    qrisTransactionId = qrisTxId,
                    qrisMerchantName = qrisMerchantName,
                    qrisMerchantNmid = qrisMerchantNmid,
                    qrisImageUrl = qrisImageUrl,
                    qrisPayload = qrisPayload,
                    qrisExpiresAtMillis = qrisExpiresAtMillis
                )
            Result.success(createdBooking)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(FirebaseClient.mapErrorMessage(e, "Gagal membuat pesanan sewa.")))
        }
    }

    suspend fun refreshBookingStatus(bookingId: String): Result<RentalBooking?> {
        return try {
            val firestore = db()
            val snap = firestore.collection(COL_BOOKINGS).document(bookingId).get().await()
            val current = snap.toRentalBooking() ?: return Result.success(null)

            // If QRIS gateway is configured and has a transaction ID, query authoritative status from server
            if (current.paymentMethod == PaymentMethod.QRIS &&
                qrisGatewayClient.isConfigured &&
                current.qrisTransactionId.isNotBlank()
            ) {
                val gwRes = qrisGatewayClient.checkTransactionStatus(
                    transactionId = current.qrisTransactionId,
                    bookingId = current.id
                )
                if (gwRes.isFailure) {
                    return Result.failure(
                        gwRes.exceptionOrNull()
                            ?: IllegalStateException("Gagal memeriksa status ke server payment gateway.")
                    )
                }
                // Re-read booking document updated by server webhook/verification endpoint
                val refreshedSnap = firestore.collection(COL_BOOKINGS).document(bookingId).get().await()
                return Result.success(refreshedSnap.toRentalBooking())
            }

            Result.success(current)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(FirebaseClient.mapErrorMessage(e, "Gagal memperbarui status pembayaran.")))
        }
    }

    suspend fun updateBookingStatusByAdmin(
        bookingId: String,
        paymentStatus: String,
        orderLifecycleStatus: String,
        adminNote: String = ""
    ): Result<Unit> {
        return try {
            val firestore = db()
            val updates = mutableMapOf<String, Any>(
                "paymentStatus" to paymentStatus,
                "orderLifecycleStatus" to orderLifecycleStatus,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (adminNote.isNotBlank()) {
                updates["adminNote"] = adminNote.trim()
            }
            firestore.collection(COL_BOOKINGS).document(bookingId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(FirebaseClient.mapErrorMessage(e, "Gagal memperbarui status pesanan.")))
        }
    }

    private fun resolveFileName(uri: Uri, fallback: String): String {
        val cursor = runCatching {
            context.contentResolver.query(uri, null, null, null, null)
        }.getOrNull()
        cursor?.use {
            val nameIdx = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (nameIdx >= 0 && it.moveToFirst()) {
                val display = it.getString(nameIdx)
                if (!display.isNullOrBlank()) return display.take(120)
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.take(120)?.ifBlank { fallback } ?: fallback
    }

    companion object {
        const val COL_USERS = "users"
        const val COL_VEHICLES = "vehicles"
        const val COL_BOOKINGS = "bookings"
        const val COL_PAYMENTS = "payments"
        const val COL_POOLS = "pools"
        const val COL_PROMOTIONS = "promotions"
        const val COL_NOTIFICATIONS = "notifications"
        const val COL_DOC_VERIFICATIONS = "document_verifications"

        const val DOC_TYPE_KTP = "ktp"
        const val DOC_TYPE_SIM = "sim"
    }
}

private fun DocumentSnapshot.toTimestampMillis(field: String): Long {
    val raw = get(field)
    return when (raw) {
        is Timestamp -> raw.toDate().time
        is Number -> raw.toLong()
        else -> 0L
    }
}

private fun DocumentSnapshot.toUserProfile(fallbackUserId: String): UserProfile {
    val favs = (get("favoriteVehicleIds") as? List<*>)
        ?.mapNotNull { it as? String }
        ?.distinct()
        ?.take(20)
        ?: emptyList()
    return UserProfile(
        userId = getString("userId").orEmpty().ifBlank { fallbackUserId },
        fullName = getString("fullName").orEmpty(),
        email = getString("email").orEmpty(),
        phone = getString("phone").orEmpty(),
        city = getString("city").orEmpty(),
        profilePhotoUrl = getString("profilePhotoUrl").orEmpty(),
        nik = getString("nik").orEmpty(),
        simNumber = getString("simNumber").orEmpty(),
        ktpImageUrl = getString("ktpImageUrl").orEmpty(),
        ktpStoragePath = getString("ktpStoragePath").orEmpty(),
        ktpFileName = getString("ktpFileName").orEmpty(),
        ktpStatus = getString("ktpStatus").orEmpty().ifBlank { DocumentVerificationStatus.NOT_UPLOADED },
        simImageUrl = getString("simImageUrl").orEmpty(),
        simStoragePath = getString("simStoragePath").orEmpty(),
        simFileName = getString("simFileName").orEmpty(),
        simStatus = getString("simStatus").orEmpty().ifBlank { DocumentVerificationStatus.NOT_UPLOADED },
        adminVerificationNote = getString("adminVerificationNote").orEmpty(),
        notificationsEnabled = getBoolean("notificationsEnabled") ?: true,
        favoriteVehicleIds = favs,
        createdAtMillis = toTimestampMillis("createdAt"),
        updatedAtMillis = toTimestampMillis("updatedAt")
    )
}

private fun DocumentSnapshot.toVehicle(): Vehicle? {
    val name = getString("name").orEmpty()
    if (name.isBlank()) return null
    val gallery = (get("galleryUrls") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
    return Vehicle(
        id = id,
        name = name,
        categoryKey = getString("categoryKey").orEmpty(),
        categoryLabel = getString("categoryLabel").orEmpty(),
        transmission = getString("transmission").orEmpty(),
        passengerCapacity = (get("passengerCapacity") as? Number)?.toInt() ?: 0,
        fuelType = getString("fuelType").orEmpty(),
        licensePlate = getString("licensePlate").orEmpty(),
        year = (get("year") as? Number)?.toInt() ?: 0,
        rating = (get("rating") as? Number)?.toDouble() ?: 0.0,
        dailyRate = (get("dailyRate") as? Number)?.toLong() ?: 0L,
        available = getBoolean("available") ?: true,
        poolId = getString("poolId").orEmpty(),
        poolLocation = getString("poolLocation").orEmpty(),
        city = getString("city").orEmpty(),
        imageUrl = getString("imageUrl").orEmpty(),
        galleryUrls = gallery,
        featured = getBoolean("featured") ?: false
    )
}

private fun DocumentSnapshot.toRentalPool(): RentalPool? {
    val name = getString("name").orEmpty()
    if (name.isBlank()) return null
    return RentalPool(
        id = id,
        name = name,
        city = getString("city").orEmpty(),
        address = getString("address").orEmpty(),
        operatingHours = getString("operatingHours").orEmpty(),
        phone = getString("phone").orEmpty(),
        active = getBoolean("active") ?: true
    )
}

private fun DocumentSnapshot.toPromotion(): Promotion? {
    val title = getString("title").orEmpty()
    if (title.isBlank()) return null
    return Promotion(
        id = id,
        badge = getString("badge").orEmpty().ifBlank { "PROMO" },
        title = title,
        description = getString("description").orEmpty(),
        promoCode = getString("promoCode").orEmpty(),
        discountPercent = (get("discountPercent") as? Number)?.toInt() ?: 0,
        active = getBoolean("active") ?: true
    )
}

private fun DocumentSnapshot.toRentalBooking(): RentalBooking? {
    val code = getString("bookingCode").orEmpty()
    if (code.isBlank()) return null
    return RentalBooking(
        id = id,
        userId = getString("userId").orEmpty(),
        bookingCode = code,
        vehicleId = getString("vehicleId").orEmpty(),
        vehicleName = getString("vehicleName").orEmpty(),
        vehicleCategory = getString("vehicleCategory").orEmpty(),
        vehiclePlate = getString("vehiclePlate").orEmpty(),
        vehicleYear = (get("vehicleYear") as? Number)?.toInt() ?: 0,
        vehicleImageUrl = getString("vehicleImageUrl").orEmpty(),
        poolId = getString("poolId").orEmpty(),
        poolLocation = getString("poolLocation").orEmpty(),
        startDateIso = getString("startDateIso").orEmpty(),
        endDateIso = getString("endDateIso").orEmpty(),
        days = (get("days") as? Number)?.toInt() ?: 1,
        dailyRate = (get("dailyRate") as? Number)?.toLong() ?: 0L,
        subtotal = (get("subtotal") as? Number)?.toLong() ?: 0L,
        additionalFee = (get("additionalFee") as? Number)?.toLong() ?: 0L,
        totalAmount = (get("totalAmount") as? Number)?.toLong() ?: 0L,
        paymentMethod = getString("paymentMethod").orEmpty().ifBlank { PaymentMethod.QRIS },
        paymentStatus = getString("paymentStatus").orEmpty().ifBlank { PaymentStatus.WAITING_PAYMENT },
        ktpVerificationStatus = getString("ktpVerificationStatus").orEmpty()
            .ifBlank { DocumentVerificationStatus.PENDING },
        simVerificationStatus = getString("simVerificationStatus").orEmpty()
            .ifBlank { DocumentVerificationStatus.PENDING },
        adminDecisionNote = getString("adminDecisionNote").orEmpty(),
        orderLifecycleStatus = getString("orderLifecycleStatus").orEmpty()
            .ifBlank { OrderLifecycleStatus.PENDING },
        notes = getString("notes").orEmpty(),
        qrisTransactionId = getString("qrisTransactionId").orEmpty(),
        qrisMerchantName = getString("qrisMerchantName").orEmpty(),
        qrisMerchantNmid = getString("qrisMerchantNmid").orEmpty(),
        qrisImageUrl = getString("qrisImageUrl").orEmpty(),
        qrisPayload = getString("qrisPayload").orEmpty(),
        qrisExpiresAtMillis = (get("qrisExpiresAtMillis") as? Number)?.toLong() ?: 0L,
        paidAtMillis = (get("paidAtMillis") as? Number)?.toLong() ?: 0L,
        createdAtMillis = toTimestampMillis("createdAt"),
        updatedAtMillis = toTimestampMillis("updatedAt")
    )
}

private fun DocumentSnapshot.toAppNotification(): AppNotification? {
    val title = getString("title").orEmpty()
    val message = getString("message").orEmpty()
    if (title.isBlank() && message.isBlank()) return null
    return AppNotification(
        id = id,
        userId = getString("userId").orEmpty(),
        bookingId = getString("bookingId").orEmpty(),
        title = title,
        message = message,
        isRead = getBoolean("isRead") ?: false,
        createdAtMillis = toTimestampMillis("createdAt")
    )
}
