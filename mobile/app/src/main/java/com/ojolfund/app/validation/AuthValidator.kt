package com.ojolfund.app.validation

/**
 * Validasi form autentikasi di sisi klien, selaras dengan aturan backend
 * (nama wajib, email valid, kata sandi minimal 8 karakter).
 * Setiap fungsi mengembalikan pesan galat, atau `null` jika input valid.
 * Berupa Kotlin murni (tanpa Android) agar mudah diuji dengan unit test.
 */
object AuthValidator {

    const val MIN_PASSWORD_LENGTH = 8
    const val MIN_NAME_LENGTH = 2

    /** Batas bcrypt di server: dihitung dalam byte UTF-8, bukan jumlah karakter. */
    const val MAX_PASSWORD_BYTES = 72

    private val PHONE_REGEX = Regex("""^\+?\d{8,15}$""")

    private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    fun validateName(name: String): String? = when {
        name.isBlank() -> "Nama lengkap wajib diisi"
        name.trim().length < MIN_NAME_LENGTH -> "Nama minimal $MIN_NAME_LENGTH karakter"
        else -> null
    }

    /** Nomor boleh kosong; bila diisi harus 8 sampai 15 digit, boleh diawali +, sama dengan aturan server. */
    fun validatePhone(phone: String): String? =
        if (phone.isEmpty() || PHONE_REGEX.matches(phone)) null else "Nomor harus 8 sampai 15 digit, boleh diawali +"

    fun validateEmail(email: String): String? = when {
        email.isBlank() -> "Email wajib diisi"
        !EMAIL_REGEX.matches(email.trim()) -> "Format email tidak valid"
        else -> null
    }

    /** Saat masuk, kata sandi cukup tidak boleh kosong; kebenarannya diperiksa backend. */
    fun validateLoginPassword(password: String): String? = if (password.isEmpty()) "Kata sandi wajib diisi" else null

    fun validateNewPassword(password: String): String? = when {
        password.isEmpty() -> "Kata sandi wajib diisi"
        password.length < MIN_PASSWORD_LENGTH -> "Kata sandi minimal $MIN_PASSWORD_LENGTH karakter"
        password.toByteArray().size > MAX_PASSWORD_BYTES -> "Kata sandi maksimal $MAX_PASSWORD_BYTES byte"
        else -> null
    }

    fun validateConfirmPassword(password: String, confirm: String): String? = when {
        confirm.isEmpty() -> "Konfirmasi kata sandi wajib diisi"
        confirm != password -> "Konfirmasi kata sandi tidak sama"
        else -> null
    }
}

enum class PasswordStrength { WEAK, FAIR, STRONG }

private const val STRONG_LENGTH = 12

/** Perkiraan kasar untuk indikator di layar Ganti Kata Sandi, bukan pengganti aturan server. */
fun passwordStrength(password: String): PasswordStrength {
    val mixed = password.any { it.isLetter() } && password.any { it.isDigit() }
    return when {
        password.length < AuthValidator.MIN_PASSWORD_LENGTH || !mixed -> PasswordStrength.WEAK
        password.length >= STRONG_LENGTH || password.any { !it.isLetterOrDigit() } -> PasswordStrength.STRONG
        else -> PasswordStrength.FAIR
    }
}
