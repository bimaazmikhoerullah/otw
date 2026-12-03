package com.example.otwin.model

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class BookingDraft(
    val vehicle: Vehicle = Vehicle(),
    val startDateIso: String = FormatUtils.defaultStartDateIso(),
    val endDateIso: String = FormatUtils.addDaysIso(FormatUtils.defaultStartDateIso(), 2),
    val days: Int = 2,
    val additionalFee: Long = 0L,
    val notes: String = "",
    val paymentMethod: String = PaymentMethod.QRIS
) {
    val subtotal: Long
        get() = PricingCalculator.calculateSubtotal(vehicle.dailyRate, days)

    val totalAmount: Long
        get() = PricingCalculator.calculateTotal(vehicle.dailyRate, days, additionalFee)
}

object PricingCalculator {
    const val MIN_DAYS = 1
    const val MAX_DAYS = 30

    fun calculateSubtotal(dailyRate: Long, days: Int): Long {
        if (dailyRate <= 0L) return 0L
        val validDays = days.coerceIn(MIN_DAYS, MAX_DAYS)
        return dailyRate * validDays
    }

    fun calculateTotal(dailyRate: Long, days: Int, additionalFee: Long = 0L): Long {
        val subtotal = calculateSubtotal(dailyRate, days)
        return subtotal + additionalFee.coerceAtLeast(0L)
    }
}
