package ke.p_pay.users

import java.util.UUID
import ke.p_pay.common.ForbiddenException
import ke.p_pay.common.NotFoundException
import ke.p_pay.common.ValidationException

class UserService(private val userRepository: UserRepository) {
    fun getProfile(userId: UUID): UserProfileResponse {
        val user = userRepository.findById(userId)
            ?: throw NotFoundException("User account not found")
        if (!user.isActive) {
            throw ForbiddenException("Account is suspended")
        }
        return user.toResponse()
    }

    fun updateProfile(userId: UUID, request: UpdateProfileRequest): UserProfileResponse {
        val trimmedName = request.fullName.trim()
        if (trimmedName.length < 2 || trimmedName.length > 120) {
            throw ValidationException("Full name must be between 2 and 120 characters")
        }
        val updated = userRepository.updateFullName(userId, trimmedName)
            ?: throw NotFoundException("Active user account not found")
        return updated.toResponse()
    }

    fun registerFcmToken(userId: UUID, request: RegisterFcmTokenRequest): UserProfileResponse {
        val token = request.fcmToken.trim()
        if (token.isEmpty() || token.length > 4096) {
            throw ValidationException("Invalid FCM registration token")
        }
        val updated = userRepository.updateFcmToken(userId, token)
        if (!updated) {
            throw NotFoundException("Active user account not found")
        }
        return getProfile(userId)
    }

    private fun UserProfileRecord.toResponse(): UserProfileResponse = UserProfileResponse(
        id = id.toString(),
        phone = phoneE164,
        fullName = fullName,
        role = role,
        fcmTokenRegistered = fcmTokenRegistered
    )
}
