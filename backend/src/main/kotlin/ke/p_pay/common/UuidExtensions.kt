package ke.p_pay.common

import java.util.UUID

fun String.toUuidOrThrow(fieldName: String = "id"): UUID =
    try {
        UUID.fromString(this.trim())
    } catch (_: IllegalArgumentException) {
        throw ValidationException("Invalid UUID for $fieldName", "invalid_$fieldName")
    }