package com.example.otwin.model

object DocumentVerificationStatus {
    const val NOT_UPLOADED = "not_uploaded"
    const val PENDING = "pending"
    const val APPROVED = "approved"
    const val REJECTED = "rejected"

    fun toIndonesianLabel(status: String): String = when (status) {
        PENDING -> "Menunggu verifikasi"
        APPROVED -> "Di-ACC"
        REJECTED -> "Ditolak"
        else -> "Belum diunggah"
    }
}

data class UserProfile(
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val city: String = "",
    val profilePhotoUrl: String = "",
    val nik: String = "",
    val simNumber: String = "",
    val ktpImageUrl: String = "",
    val ktpStoragePath: String = "",
    val ktpFileName: String = "",
    val ktpStatus: String = DocumentVerificationStatus.NOT_UPLOADED,
    val simImageUrl: String = "",
    val simStoragePath: String = "",
    val simFileName: String = "",
    val simStatus: String = DocumentVerificationStatus.NOT_UPLOADED,
    val adminVerificationNote: String = "",
    val notificationsEnabled: Boolean = true,
    val favoriteVehicleIds: List<String> = emptyList(),
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
) {
    val firstName: String
        get() = fullName.trim().substringBefore(" ").ifBlank { "Pelanggan" }

    val hasKtpUploaded: Boolean
        get() = ktpStatus != DocumentVerificationStatus.NOT_UPLOADED && ktpStoragePath.isNotBlank()

    val hasSimUploaded: Boolean
        get() = simStatus != DocumentVerificationStatus.NOT_UPLOADED && simStoragePath.isNotBlank()

    val hasUploadedBothDocuments: Boolean
        get() = hasKtpUploaded && hasSimUploaded && nik.isNotBlank() && simNumber.isNotBlank()

    val isFullyVerified: Boolean
        get() = ktpStatus == DocumentVerificationStatus.APPROVED &&
            simStatus == DocumentVerificationStatus.APPROVED

    val hasRejectedDocument: Boolean
        get() = ktpStatus == DocumentVerificationStatus.REJECTED ||
            simStatus == DocumentVerificationStatus.REJECTED

    val overallVerificationLabel: String
        get() = when {
            isFullyVerified -> "Terverifikasi KTP & SIM A"
            hasRejectedDocument -> "Dokumen Ditolak — Unggah Ulang"
            ktpStatus == DocumentVerificationStatus.PENDING ||
                simStatus == DocumentVerificationStatus.PENDING -> "Menunggu Verifikasi Admin"
            else -> "Belum Terverifikasi"
        }
}
