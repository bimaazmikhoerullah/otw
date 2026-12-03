package com.example.otwin.model

data class RentalPool(
    val id: String = "",
    val name: String = "",
    val city: String = "",
    val address: String = "",
    val operatingHours: String = "",
    val phone: String = "",
    val active: Boolean = true
)

data class Promotion(
    val id: String = "",
    val badge: String = "",
    val title: String = "",
    val description: String = "",
    val promoCode: String = "",
    val discountPercent: Int = 0,
    val active: Boolean = true
)

data class AppNotification(
    val id: String = "",
    val userId: String = "",
    val bookingId: String = "",
    val title: String = "",
    val message: String = "",
    val isRead: Boolean = false,
    val createdAtMillis: Long = 0L
)

data class PaymentRecord(
    val id: String = "",
    val bookingId: String = "",
    val bookingCode: String = "",
    val userId: String = "",
    val method: String = PaymentMethod.QRIS,
    val amount: Long = 0L,
    val status: String = PaymentStatus.WAITING_PAYMENT,
    val qrisTransactionId: String = "",
    val merchantName: String = "",
    val merchantNmid: String = "",
    val qrisImageUrl: String = "",
    val qrisPayload: String = "",
    val expiresAtMillis: Long = 0L,
    val verifiedByAdminId: String = "",
    val adminNote: String = "",
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
)

data class DocumentVerificationRecord(
    val id: String = "",
    val userId: String = "",
    val nik: String = "",
    val simNumber: String = "",
    val ktpStoragePath: String = "",
    val ktpImageUrl: String = "",
    val ktpStatus: String = DocumentVerificationStatus.NOT_UPLOADED,
    val simStoragePath: String = "",
    val simImageUrl: String = "",
    val simStatus: String = DocumentVerificationStatus.NOT_UPLOADED,
    val adminNote: String = "",
    val submittedAtMillis: Long = 0L,
    val reviewedAtMillis: Long = 0L
)
