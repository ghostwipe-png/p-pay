package ke.p_pay.users

import kotlinx.serialization.Serializable

@Serializable
data class UpdateProfileRequest(
    val fullName: String
)

@Serializable
data class RegisterFcmTokenRequest(
    val fcmToken: String
)

@Serializable
data class UserProfileResponse(
    val id: String,
    val phone: String,
    val fullName: String?,
    val role: String,
    val fcmTokenRegistered: Boolean
)
