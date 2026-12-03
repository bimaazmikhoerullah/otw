package com.example.otwin.data.admin

data class FleetVehicleEntity(
    val id: Int = 0,
    val name: String = "",
    val plateNumber: String = "",
    val category: String = "City Car",
    val transmission: String = "Matik",
    val seats: Int = 5,
    val year: Int = 2024,
    val dailyRate: Int = 500000,
    val status: String = "Tersedia",
    val fuelType: String = "Bensin (Pertamax)",
    val stnkExpiry: String = "31 Des 2029",
    val imageUri: String = "",
    val activeOrderCount: Int = 0,
    val updatedAt: Long = System.currentTimeMillis(),
)
