package ke.p_pay.common

object PhoneNormalizer {
    private val kenyanE164Regex = Regex("^\\+254[17]\\d{8}$")

    fun normalizeKenyanPhone(raw: String): String? {
        val digitsOnly = raw.trim()
            .filterIndexed { index, ch -> ch.isDigit() || (index == 0 && ch == '+') }

        val candidate = when {
            digitsOnly.startsWith("+254") -> digitsOnly
            digitsOnly.startsWith("254") -> "+$digitsOnly"
            digitsOnly.startsWith("07") || digitsOnly.startsWith("01") -> "+254${digitsOnly.drop(1)}"
            digitsOnly.startsWith("7") || digitsOnly.startsWith("1") -> "+254$digitsOnly"
            else -> return null
        }

        return if (kenyanE164Regex.matches(candidate)) candidate else null
    }

    fun requireKenyanPhone(raw: String): String =
        normalizeKenyanPhone(raw)
            ?: throw ValidationException("Invalid Kenyan mobile phone number", "invalid_phone")

    fun maskPhone(phone: String): String {
        val normalized = normalizeKenyanPhone(phone) ?: phone.trim()
        if (normalized.length <= 6) return "***"
        return "${normalized.take(6)}***${normalized.takeLast(2)}"
    }
}