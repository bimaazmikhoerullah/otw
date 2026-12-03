package com.example.otwin.model

enum class VehicleCategory(val key: String, val label: String) {
    ALL("all", "Semua"),
    CITY_CAR("city_car", "City Car"),
    MPV("mpv", "MPV"),
    SUV("suv", "SUV"),
    EV("ev", "EV");

    companion object {
        fun fromKey(raw: String?): VehicleCategory {
            val normalized = raw?.trim()?.lowercase().orEmpty()
            return when (normalized) {
                "city", "city_car", "city car" -> CITY_CAR
                "mpv" -> MPV
                "suv" -> SUV
                "ev", "electric", "listrik" -> EV
                else -> ALL
            }
        }
    }
}

data class Vehicle(
    val id: String = "",
    val name: String = "",
    val categoryKey: String = "",
    val categoryLabel: String = "",
    val transmission: String = "",
    val passengerCapacity: Int = 5,
    val fuelType: String = "",
    val licensePlate: String = "",
    val year: Int = 0,
    val rating: Double = 0.0,
    val dailyRate: Long = 0L,
    val available: Boolean = true,
    val poolId: String = "",
    val poolLocation: String = "",
    val city: String = "",
    val imageUrl: String = "",
    val galleryUrls: List<String> = emptyList(),
    val featured: Boolean = false
) {
    val category: VehicleCategory
        get() = VehicleCategory.fromKey(categoryKey.ifBlank { categoryLabel })

    val displayCategory: String
        get() = categoryLabel.ifBlank { category.label }

    val yearAndPlate: String
        get() = buildString {
            if (year > 0) append(year)
            if (licensePlate.isNotBlank()) {
                if (isNotEmpty()) append(" • ")
                append(licensePlate)
            }
        }

    val seatsLabel: String
        get() = if (passengerCapacity > 0) "$passengerCapacity Kursi" else "-"

    val allImages: List<String>
        get() = buildList {
            if (imageUrl.isNotBlank()) add(imageUrl)
            galleryUrls.filter { it.isNotBlank() && it != imageUrl }.forEach { add(it) }
        }
}
