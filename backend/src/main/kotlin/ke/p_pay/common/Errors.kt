package ke.p_pay.common

import kotlinx.serialization.Serializable

@Serializable
data class ApiErrorResponse(
    val error: String,
    val message: String
)

open class AppException(
    val statusCode: Int,
    val errorCode: String,
    override val message: String,
    cause: Throwable? = null
) : RuntimeException(message, cause) {
    constructor(message: String, cause: Throwable? = null) : this(
        statusCode = 500,
        errorCode = "internal_error",
        message = message,
        cause = cause
    )
}

class ValidationException(
    message: String,
    errorCode: String = "validation_error"
) : AppException(400, errorCode, message)

class UnauthorizedException(
    message: String = "Authentication required",
    errorCode: String = "unauthorized"
) : AppException(401, errorCode, message)

class ForbiddenException(
    message: String = "Insufficient permissions",
    errorCode: String = "forbidden"
) : AppException(403, errorCode, message)

class NotFoundException(
    message: String = "Resource not found",
    errorCode: String = "not_found"
) : AppException(404, errorCode, message)

class ConflictException(
    message: String = "Resource conflict",
    errorCode: String = "conflict"
) : AppException(409, errorCode, message)