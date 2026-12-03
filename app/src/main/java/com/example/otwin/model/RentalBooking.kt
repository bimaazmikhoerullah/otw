package com.example.otwin.model

object PaymentMethod {
    const val QRIS = "qris"
    const val CASH = "cash"

    fun displayName(method: String): String = when (method) {
        CASH -> "Cash (Bayar di Pool)"
        else -> "QRIS"
    }
}

object PaymentStatus {
    const val WAITING_PAYMENT = "MENUNGGU_PEMBAYARAN"
    const val WAITING_ADMIN = "MENUNGGU_VERIFIKASI_ADMIN"
    const val PAID = "PEMBAYARAN_BERHASIL"
    const val REJECTED = "DITOLAK"
    const val EXPIRED = "KEDALUWARSA"
    const val CANCELLED = "DIBATALKAN"

    fun toIndonesianLabel(status: String): String = when (status) {
        WAITING_ADMIN -> "Menunggu Verifikasi Admin"
        PAID -> "Pembayaran Berhasil"
        REJECTED -> "Ditolak"
        EXPIRED -> "Kedaluwarsa"
        CANCELLED -> "Dibatalkan"
        else -> "Menunggu Pembayaran"
    }
}

object OrderLifecycleStatus {
    const val PENDING = "pending"
    const val ACTIVE = "active"
    const val DONE = "done"
    const val CANCELLED = "cancelled"
}

data class RentalBooking(
    val id: String = "",
    val userId: String = "",
    val bookingCode: String = "",
    val vehicleId: String = "",
    val vehicleName: String = "",
    val vehicleCategory: String = "",
    val vehiclePlate: String = "",
    val vehicleYear: Int = 0,
    val vehicleImageUrl: String = "",
    val poolId: String = "",
    val poolLocation: String = "",
    val startDateIso: String = "",
    val endDateIso: String = "",
    val days: Int = 1,
    val dailyRate: Long = 0L,
    val subtotal: Long = 0L,
    val additionalFee: Long = 0L,
    val totalAmount: Long = 0L,
    val paymentMethod: String = PaymentMethod.QRIS,
    val paymentStatus: String = PaymentStatus.WAITING_PAYMENT,
    val ktpVerificationStatus: String = DocumentVerificationStatus.PENDING,
    val simVerificationStatus: String = DocumentVerificationStatus.PENDING,
    val adminDecisionNote: String = "",
    val orderLifecycleStatus: String = OrderLifecycleStatus.PENDING,
    val notes: String = "",
    val qrisTransactionId: String = "",
    val qrisMerchantName: String = "",
    val qrisMerchantNmid: String = "",
    val qrisImageUrl: String = "",
    val qrisPayload: String = "",
    val qrisExpiresAtMillis: Long = 0L,
    val paidAtMillis: Long = 0L,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
) {
    val isTerminal: Boolean
        get() = orderLifecycleStatus == OrderLifecycleStatus.DONE ||
            orderLifecycleStatus == OrderLifecycleStatus.CANCELLED ||
            paymentStatus == PaymentStatus.EXPIRED ||
            paymentStatus == PaymentStatus.CANCELLED

    val isActiveFilterMatch: Boolean
        get() = paymentStatus == PaymentStatus.PAID &&
            orderLifecycleStatus == OrderLifecycleStatus.ACTIVE

    val isPendingFilterMatch: Boolean
        get() = orderLifecycleStatus == OrderLifecycleStatus.PENDING &&
            paymentStatus != PaymentStatus.EXPIRED &&
            paymentStatus != PaymentStatus.CANCELLED &&
            paymentStatus != PaymentStatus.REJECTED

    val isDoneFilterMatch: Boolean
        get() = orderLifecycleStatus == OrderLifecycleStatus.DONE ||
            paymentStatus == PaymentStatus.EXPIRED ||
            paymentStatus == PaymentStatus.CANCELLED ||
            paymentStatus == PaymentStatus.REJECTED

    val cashVerificationLabel: String
        get() = when (paymentStatus) {
            PaymentStatus.PAID -> "Di-ACC"
            PaymentStatus.REJECTED -> "Ditolak"
            else -> "Menunggu"
        }
}
