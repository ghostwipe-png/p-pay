package ke.p_pay.auth

import kotlinx.serialization.Serializable

@Serializable
data class RequestOtpRequest(
    val phone: String = "",
    val role: String? = null,
    val email: String? = null
)

@Serializable
data class RequestOtpResponse(
    val phone: String,
    val expiresInSeconds: Int,
    val deliveryChannel: String
)

@Serializable
data class VerifyOtpRequest(
    val phone: String = "",
    val code: String,
    val email: String? = null
)

@Serializable
data class RefreshTokenRequest(
    val refreshToken: String
)

@Serializable
data class LogoutRequest(
    val refreshToken: String
)

@Serializable
data class AuthUserDto(
    val id: String,
    val phone: String,
    val fullName: String?,
    val role: String,
    val fcmTokenRegistered: Boolean,
    val email: String? = null
)

@Serializable
data class TokenPairResponse(
    val accessToken: String,
    val refreshToken: String,
    val tokenType: String = "Bearer",
    val expiresInSeconds: Long,
    val user: AuthUserDto
)
