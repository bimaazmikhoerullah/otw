package com.example.otwin.data

object ValidationUtils {
    private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    private val DIGITS_ONLY_REGEX = Regex("^\\d+$")

    fun validateEmail(email: String): String? {
        val clean = email.trim()
        return when {
            clean.isEmpty() -> "Email wajib diisi."
            !EMAIL_REGEX.matches(clean) -> "Format email tidak valid."
            else -> null
        }
    }

    fun validatePassword(password: String, isRegistration: Boolean = false): String? {
        return when {
            password.isEmpty() -> "Kata sandi wajib diisi."
            isRegistration && password.length < 8 -> "Kata sandi minimal 8 karakter."
            !isRegistration && password.length < 6 -> "Kata sandi minimal 6 karakter."
            else -> null
        }
    }

    fun validateFullName(name: String): String? {
        val clean = name.trim()
        return when {
            clean.length < 3 -> "Nama lengkap minimal 3 karakter."
            clean.length > 80 -> "Nama lengkap maksimal 80 karakter."
            else -> null
        }
    }

    fun normalizeIndonesianPhone(phone: String): String {
        val digits = phone.replace(Regex("[^\\d+]"), "")
        return when {
            digits.startsWith("08") -> "+62${digits.drop(1)}"
            digits.startsWith("628") -> "+$digits"
            else -> digits
        }
    }

    fun validatePhone(phone: String): String? {
        val normalized = normalizeIndonesianPhone(phone)
        val digitsCount = normalized.count { it.isDigit() }
        return when {
            phone.isBlank() -> "Nomor HP wajib diisi."
            digitsCount < 10 || digitsCount > 15 -> "Nomor HP tidak valid (10–15 digit)."
            !normalized.startsWith("+62") && !normalized.startsWith("08") ->
                "Gunakan format nomor Indonesia (08xx atau +628xx)."
            else -> null
        }
    }

    fun validateNik(nik: String): String? {
        val clean = nik.trim()
        return when {
            clean.isEmpty() -> "NIK wajib diisi."
            !DIGITS_ONLY_REGEX.matches(clean) || clean.length != 16 ->
                "NIK harus terdiri dari tepat 16 digit angka."
            else -> null
        }
    }

    fun validateSimNumber(simNumber: String): String? {
        val clean = simNumber.trim()
        return when {
            clean.isEmpty() -> "Nomor SIM A wajib diisi."
            !DIGITS_ONLY_REGEX.matches(clean) || clean.length !in 12..16 ->
                "Nomor SIM A harus terdiri dari 12–16 digit angka."
            else -> null
        }
    }
}
