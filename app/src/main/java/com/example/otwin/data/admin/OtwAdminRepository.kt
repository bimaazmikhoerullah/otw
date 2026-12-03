package com.example.otwin.data.admin

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import java.text.NumberFormat
import java.util.Locale

data class AdminSettings(
    val verificationNotificationsEnabled: Boolean = true,
    val isSignedIn: Boolean = true,
    val adminName: String = "Andi Wijaya",
    val adminInitials: String = "AW",
    val adminEmail: String = "admin.jaksel@otw.in",
    val adminRole: String = "Kepala Operasional Pool",
    val poolName: String = "Pool Jakarta Selatan",
)

data class AdminMetrics(
    val pendingCount: Int = 0,
    val activeRentalsCount: Int = 0,
    val availableUnitsCount: Int = 0,
    val todayRevenueIdr: Int = 0,
)

object IdrFormatter {
    private val indonesianLocale = Locale("id", "ID")

    fun formatRupiah(amount: Int): String {
        val formatter = NumberFormat.getNumberInstance(indonesianLocale)
        return "Rp ${formatter.format(amount)}"
    }

    fun formatMillionsCompact(amount: Int): String {
        val millions = amount / 1_000_000.0
        return String.format(indonesianLocale, "Rp %.2f jt", millions)
    }

    fun formatRevenueCompact(amount: Int): String {
        return if (amount >= 1_000_000) {
            formatMillionsCompact(amount)
        } else {
            formatRupiah(amount)
        }
    }

    fun formatInputRate(amount: Int): String {
        val formatter = NumberFormat.getNumberInstance(indonesianLocale)
        return formatter.format(amount)
    }

    fun parseRate(raw: String): Int? {
        val digits = raw.filter { it.isDigit() }
        return digits.toIntOrNull()
    }
}

class OtwAdminRepository private constructor() {

    private val _vehicles = MutableStateFlow(
        listOf(
            FleetVehicleEntity(
                id = 1,
                name = "Toyota Innova Zenix",
                plateNumber = "B 1029 OTW",
                category = "MPV",
                transmission = "Matik",
                seats = 7,
                year = 2024,
                dailyRate = 650000,
                status = "Tersedia",
                fuelType = "Bensin (Pertamax)",
                stnkExpiry = "18 Des 2029",
                imageUri = "",
                activeOrderCount = 0,
            ),
            FleetVehicleEntity(
                id = 2,
                name = "Honda HR-V SE",
                plateNumber = "B 2841 SKN",
                category = "SUV",
                transmission = "Matik",
                seats = 5,
                year = 2023,
                dailyRate = 550000,
                status = "Disewa",
                fuelType = "Bensin (Pertamax)",
                stnkExpiry = "12 Mar 2028",
                imageUri = "",
                activeOrderCount = 1,
            ),
            FleetVehicleEntity(
                id = 3,
                name = "Hyundai Ioniq 5",
                plateNumber = "B 8899 EV",
                category = "EV",
                transmission = "Matik",
                seats = 5,
                year = 2024,
                dailyRate = 850000,
                status = "Tersedia",
                fuelType = "Listrik (EV)",
                stnkExpiry = "05 Jun 2029",
                imageUri = "",
                activeOrderCount = 0,
            ),
            FleetVehicleEntity(
                id = 4,
                name = "Toyota Brio RS",
                plateNumber = "B 1402 KMG",
                category = "City Car",
                transmission = "Matik",
                seats = 5,
                year = 2023,
                dailyRate = 350000,
                status = "Perawatan",
                fuelType = "Bensin (Pertamax)",
                stnkExpiry = "20 Nov 2027",
                imageUri = "",
                activeOrderCount = 0,
            ),
            FleetVehicleEntity(
                id = 5,
                name = "Mitsubishi Xpander Cross",
                plateNumber = "B 3310 PJD",
                category = "MPV",
                transmission = "Matik",
                seats = 7,
                year = 2023,
                dailyRate = 600000,
                status = "Disewa",
                fuelType = "Bensin (Pertamax)",
                stnkExpiry = "15 Jan 2028",
                imageUri = "",
                activeOrderCount = 1,
            ),
        ),
    )

    private val _orders = MutableStateFlow(
        listOf(
            VerificationOrderEntity(
                id = 1,
                bookingCode = "OTW-2026-0891",
                customerName = "Rizky Ramadhan",
                customerInitials = "RR",
                customerEmail = "rizky.ramadhan@email.com",
                customerPhone = "0812-3456-7890",
                vehicleName = "Honda HR-V SE",
                vehicleShortName = "HR-V SE",
                vehicleImageUrl = "",
                durationDays = 3,
                scheduleSummary = "20 - 23 Des 2026",
                paymentMethod = "QRIS Instant",
                totalAmount = 1650000,
                status = "pending",
                nikKtp = "3174091802950003",
                simNumber = "951012345678",
                simExpiry = "18 Feb 2028",
                uploadedAt = "18 Des 2026, 14:32 WIB",
                ktpFileName = "KTP_Rizky_Ramadhan.jpg",
                ktpFileSize = "2.4 MB",
                ktpQualityLabel = "Teks & Foto Jelas",
                simFileName = "SIM_A_Rizky.jpg",
                simFileSize = "1.8 MB",
                simQualityLabel = "Buram / Perlu Cek",
                simQualityWarning = true,
                docSummaryBadge = "SIM Buram",
                adminNote = "",
                decisionDateLabel = "18 Des 2026",
            ),
            VerificationOrderEntity(
                id = 2,
                bookingCode = "OTW-2026-0888",
                customerName = "Siti Nurhaliza",
                customerInitials = "SN",
                customerEmail = "siti.nurhaliza@email.com",
                customerPhone = "0857-1122-3344",
                vehicleName = "Toyota Innova Zenix",
                vehicleShortName = "Innova Zenix",
                vehicleImageUrl = "",
                durationDays = 2,
                scheduleSummary = "21 - 23 Des 2026",
                paymentMethod = "Tunai Pool",
                totalAmount = 1300000,
                status = "approved",
                nikKtp = "3175025406980001",
                simNumber = "980611223344",
                simExpiry = "14 Jun 2029",
                uploadedAt = "18 Des 2026, 11:15 WIB",
                ktpFileName = "KTP_Siti_Nurhaliza.jpg",
                ktpFileSize = "3.1 MB",
                ktpQualityLabel = "Valid",
                simFileName = "SIM_A_Siti.jpg",
                simFileSize = "2.2 MB",
                simQualityLabel = "Valid",
                simQualityWarning = false,
                docSummaryBadge = "Disetujui",
                adminNote = "Dokumen lengkap dan valid",
                decisionDateLabel = "18 Des 2026",
            ),
            VerificationOrderEntity(
                id = 3,
                bookingCode = "OTW-2026-0875",
                customerName = "Budi Santoso",
                customerInitials = "BS",
                customerEmail = "budi.santoso@email.com",
                customerPhone = "0813-9988-7766",
                vehicleName = "Mitsubishi Xpander Cross",
                vehicleShortName = "Xpander Cross",
                vehicleImageUrl = "",
                durationDays = 4,
                scheduleSummary = "22 - 26 Des 2026",
                paymentMethod = "QRIS Instant",
                totalAmount = 2400000,
                status = "rejected",
                nikKtp = "3171041203920005",
                simNumber = "920355667788",
                simExpiry = "05 Nov 2025",
                uploadedAt = "17 Des 2026, 16:45 WIB",
                ktpFileName = "KTP_Budi.jpg",
                ktpFileSize = "1.9 MB",
                ktpQualityLabel = "Buram",
                simFileName = "SIM_A_Budi.jpg",
                simFileSize = "1.5 MB",
                simQualityLabel = "Expired",
                simQualityWarning = true,
                docSummaryBadge = "Ditolak",
                adminNote = "Masa berlaku SIM A sudah kedaluwarsa.",
                decisionDateLabel = "17 Des 2026",
            ),
        ),
    )

    private val _adminSettings = MutableStateFlow(AdminSettings())
    private var nextVehicleId = 6

    val allVehicles: Flow<List<FleetVehicleEntity>> = _vehicles.asStateFlow()
    val allOrders: Flow<List<VerificationOrderEntity>> = _orders.asStateFlow()
    val adminSettings: Flow<AdminSettings> = _adminSettings.asStateFlow()

    fun observeVehicle(id: Int): Flow<FleetVehicleEntity?> =
        _vehicles.map { list -> list.find { it.id == id } }

    fun observeOrder(id: Int): Flow<VerificationOrderEntity?> =
        _orders.map { list -> list.find { it.id == id } }

    fun getVehicleById(id: Int): FleetVehicleEntity? =
        _vehicles.value.find { it.id == id }

    fun getOrderById(id: Int): VerificationOrderEntity? =
        _orders.value.find { it.id == id }

    fun approveOrder(orderId: Int, note: String = "") {
        _orders.value = _orders.value.map { order ->
            if (order.id == orderId) {
                order.copy(
                    status = "approved",
                    docSummaryBadge = "Disetujui",
                    ktpQualityLabel = "Valid",
                    simQualityLabel = "Valid",
                    simQualityWarning = false,
                    adminNote = note.ifBlank { order.adminNote },
                )
            } else order
        }
    }

    fun rejectOrder(orderId: Int, note: String = "") {
        _orders.value = _orders.value.map { order ->
            if (order.id == orderId) {
                order.copy(
                    status = "rejected",
                    docSummaryBadge = "Ditolak",
                    adminNote = note.ifBlank { order.adminNote },
                )
            } else order
        }
    }

    fun addVehicle(
        name: String,
        plateNumber: String,
        year: Int,
        category: String,
        transmission: String,
        dailyRate: Int,
        status: String,
        seats: Int,
        fuelType: String,
        stnkExpiry: String,
        imageUri: String,
    ) {
        val newVehicle = FleetVehicleEntity(
            id = nextVehicleId++,
            name = name.trim(),
            plateNumber = plateNumber.trim().uppercase(),
            category = category,
            transmission = transmission,
            seats = seats,
            year = year,
            dailyRate = dailyRate,
            status = status,
            fuelType = fuelType,
            stnkExpiry = stnkExpiry,
            imageUri = imageUri,
            activeOrderCount = if (status == "Disewa") 1 else 0,
        )
        _vehicles.value = _vehicles.value + newVehicle
    }

    fun updateVehicle(vehicle: FleetVehicleEntity) {
        val updated = vehicle.copy(updatedAt = System.currentTimeMillis())
        _vehicles.value = _vehicles.value.map { if (it.id == vehicle.id) updated else it }
    }

    fun deleteVehicle(vehicleId: Int) {
        _vehicles.value = _vehicles.value.filter { it.id != vehicleId }
    }

    fun setVerificationNotifications(enabled: Boolean) {
        _adminSettings.value = _adminSettings.value.copy(verificationNotificationsEnabled = enabled)
    }

    fun setSignedIn(signedIn: Boolean) {
        _adminSettings.value = _adminSettings.value.copy(isSignedIn = signedIn)
    }

    fun updatePasswordTimestamp(timestamp: String) {
        // Updated timestamp
    }

    fun calculateMetrics(): AdminMetrics {
        val orders = _orders.value
        val vehicles = _vehicles.value
        val pendingCount = orders.count { it.status == "pending" }
        val activeRentals = vehicles.count { it.status == "Disewa" }
        val availableUnits = vehicles.count { it.status == "Tersedia" }
        val revenue = orders.filter { it.status == "approved" }.sumOf { it.totalAmount }
        return AdminMetrics(
            pendingCount = pendingCount,
            activeRentalsCount = activeRentals,
            availableUnitsCount = availableUnits,
            todayRevenueIdr = revenue,
        )
    }

    companion object {
        @Volatile
        private var INSTANCE: OtwAdminRepository? = null

        fun getInstance(context: Context? = null): OtwAdminRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: OtwAdminRepository().also { INSTANCE = it }
            }
        }
    }
}
