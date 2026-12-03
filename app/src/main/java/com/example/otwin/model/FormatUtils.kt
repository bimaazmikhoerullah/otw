package com.example.otwin.model

import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

object FormatUtils {
    val INDONESIA_ZONE: ZoneId = ZoneId.of("Asia/Jakarta")
    private val indonesiaLocale = Locale.Builder().setLanguage("id").setRegion("ID").build()
    private val shortMonths = listOf(
        "Jan", "Feb", "Mar", "Apr", "Mei", "Jun",
        "Jul", "Agu", "Sep", "Okt", "Nov", "Des"
    )

    fun formatRupiah(amount: Long): String {
        val formatter = NumberFormat.getIntegerInstance(indonesiaLocale)
        return "Rp ${formatter.format(amount)}"
    }

    fun todayIso(): String = LocalDate.now(INDONESIA_ZONE).format(DateTimeFormatter.ISO_LOCAL_DATE)

    fun defaultStartDateIso(): String = LocalDate.now(INDONESIA_ZONE).plusDays(1)
        .format(DateTimeFormatter.ISO_LOCAL_DATE)

    fun addDaysIso(startDateIso: String, days: Int): String {
        val start = parseIsoDate(startDateIso) ?: LocalDate.now(INDONESIA_ZONE)
        return start.plusDays(days.coerceIn(1, 30).toLong()).format(DateTimeFormatter.ISO_LOCAL_DATE)
    }

    fun parseIsoDate(iso: String?): LocalDate? {
        if (iso.isNullOrBlank()) return null
        return runCatching { LocalDate.parse(iso.trim(), DateTimeFormatter.ISO_LOCAL_DATE) }.getOrNull()
    }

    fun calculateRentalDays(startDateIso: String, endDateIso: String): Int {
        val start = parseIsoDate(startDateIso) ?: return 0
        val end = parseIsoDate(endDateIso) ?: return 0
        val diff = ChronoUnit.DAYS.between(start, end).toInt()
        return if (diff < 1) 0 else diff
    }

    fun isDateRangeValid(startDateIso: String, endDateIso: String): Boolean {
        val start = parseIsoDate(startDateIso) ?: return false
        val end = parseIsoDate(endDateIso) ?: return false
        val today = LocalDate.now(INDONESIA_ZONE)
        val days = ChronoUnit.DAYS.between(start, end)
        return !start.isBefore(today) && days in 1..30
    }

    fun datesOverlap(startA: String, endA: String, startB: String, endB: String): Boolean {
        val a1 = parseIsoDate(startA) ?: return false
        val a2 = parseIsoDate(endA) ?: return false
        val b1 = parseIsoDate(startB) ?: return false
        val b2 = parseIsoDate(endB) ?: return false
        return a1.isBefore(b2) && b1.isBefore(a2)
    }

    fun formatSingleDateIndo(dateIso: String): String {
        val date = parseIsoDate(dateIso) ?: return dateIso
        return "${date.dayOfMonth} ${shortMonths[date.monthValue - 1]} ${date.year}"
    }

    fun formatShortDateRange(startDateIso: String, endDateIso: String): String {
        val start = parseIsoDate(startDateIso) ?: return "$startDateIso - $endDateIso"
        val end = parseIsoDate(endDateIso) ?: return "$startDateIso - $endDateIso"
        val startMonth = shortMonths[start.monthValue - 1]
        val endMonth = shortMonths[end.monthValue - 1]
        return if (start.monthValue == end.monthValue && start.year == end.year) {
            "${start.dayOfMonth}–${end.dayOfMonth} $endMonth ${end.year}"
        } else {
            "${start.dayOfMonth} $startMonth–${end.dayOfMonth} $endMonth ${end.year}"
        }
    }

    fun formatTimestampIndo(millis: Long): String {
        if (millis <= 0L) return "-"
        val zoned = Instant.ofEpochMilli(millis).atZone(INDONESIA_ZONE)
        val month = shortMonths[zoned.monthValue - 1]
        return "%02d %s %d, %02d:%02d WIB".format(
            zoned.dayOfMonth,
            month,
            zoned.year,
            zoned.hour,
            zoned.minute
        )
    }

    fun extractInitials(fullName: String): String {
        val parts = fullName.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        return when {
            parts.isEmpty() -> "OT"
            parts.size == 1 -> parts[0].take(2).uppercase()
            else -> "${parts[0].first()}${parts[1].first()}".uppercase()
        }
    }
}
