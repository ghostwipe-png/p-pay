package ke.p_pay.auth

import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Instant
import java.util.UUID
import ke.p_pay.common.ConflictException
import ke.p_pay.common.ForbiddenException
import ke.p_pay.common.PhoneNormalizer
import ke.p_pay.common.UnauthorizedException
import ke.p_pay.common.ValidationException
import org.slf4j.LoggerFactory

class AuthService(
    private val authRepository: AuthRepository,
    private val jwtService: JwtService,
    private val mobitechSmsClient: MobitechSmsClient
) {
    private val logger = LoggerFactory.getLogger(AuthService::class.java)
    private val secureRandom = SecureRandom()

    suspend fun requestOtp(request: RequestOtpRequest): RequestOtpResponse {
        val normalizedPhone = PhoneNormalizer.normalizeKenyanPhone(request.phone)
            ?: throw ValidationException("Invalid Kenyan mobile phone number", "invalid_phone")
        val requestedRole = request.role?.trim()?.uppercase()
        if (requestedRole != null && requestedRole !in ALLOWED_ROLES) {
            throw ValidationException("Role must be LANDLORD, AGENT, or TENANT")
        }

        val existingUser = authRepository.findUserByPhone(normalizedPhone)
        if (existingUser != null && !existingUser.isActive) {
            throw ForbiddenException("Account is suspended")
        }
        if (existingUser != null && requestedRole != null && existingUser.role != requestedRole) {
            throw ConflictException("Phone number is already registered with a different role")
        }

        val code = generateSixDigitCode()
        val now = Instant.now()
        val expiresAt = now.plusSeconds(OTP_TTL_SECONDS)
        val codeHash = hashOtpCode(normalizedPhone, code)

        authRepository.createOtpChallenge(
            phoneE164 = normalizedPhone,
            codeHash = codeHash,
            expiresAt = expiresAt
        )

        mobitechSmsClient.sendOtpSms(
            e164Phone = normalizedPhone,
            code = code,
            ttlMinutes = (OTP_TTL_SECONDS / 60L).toInt()
        )

        logger.info("OTP challenge issued and SMS dispatched for phone ending in {}", normalizedPhone.takeLast(4))

        return RequestOtpResponse(
            phone = normalizedPhone,
            expiresInSeconds = OTP_TTL_SECONDS.toInt(),
            deliveryChannel = "SMS"
        )
    }

    fun verifyOtp(request: VerifyOtpRequest): TokenPairResponse {
        val normalizedPhone = PhoneNormalizer.normalizeKenyanPhone(request.phone)
            ?: throw ValidationException("Invalid Kenyan mobile phone number", "invalid_phone")
        val cleanCode = request.code.trim()
        if (!cleanCode.matches(Regex("^\\d{6}$"))) {
            throw ValidationException("OTP code must be a 6-digit number")
        }

        val now = Instant.now()
        val challenge = authRepository.findLatestActiveOtp(normalizedPhone, now)
            ?: throw UnauthorizedException("Invalid or expired OTP code")

        if (challenge.attempts >= MAX_OTP_ATTEMPTS) {
            throw UnauthorizedException("Maximum OTP verification attempts exceeded")
        }

        val expectedHash = hashOtpCode(normalizedPhone, cleanCode)
        val matches = MessageDigest.isEqual(
            expectedHash.toByteArray(Charsets.UTF_8),
            challenge.codeHash.toByteArray(Charsets.UTF_8)
        )

        if (!matches) {
            authRepository.incrementOtpAttempts(challenge.id)
            throw UnauthorizedException("Invalid or expired OTP code")
        }

        authRepository.consumeOtpChallenge(challenge.id, now)

        val user = authRepository.findUserByPhone(normalizedPhone)
            ?: authRepository.createUser(phoneE164 = normalizedPhone, role = "LANDLORD")

        if (!user.isActive) {
            throw ForbiddenException("Account is suspended")
        }

        val tokens = jwtService.issueTokenPair(user.id, user.role)
        authRepository.storeRefreshSession(
            userId = user.id,
            tokenHash = tokens.refreshTokenHash,
            expiresAt = tokens.refreshExpiresAt
        )

        return TokenPairResponse(
            accessToken = tokens.accessToken,
            refreshToken = tokens.refreshToken,
            expiresInSeconds = tokens.expiresInSeconds,
            user = user.toDto()
        )
    }

    fun refreshSession(request: RefreshTokenRequest): TokenPairResponse {
        val rawToken = request.refreshToken.trim()
        if (rawToken.isEmpty()) {
            throw ValidationException("Refresh token must not be blank")
        }

        val decoded = try {
            jwtService.verifyRefreshToken(rawToken)
        } catch (_: Exception) {
            throw UnauthorizedException("Invalid or expired refresh token")
        }

        val subjectId = decoded.subject?.let {
            try {
                UUID.fromString(it)
            } catch (_: IllegalArgumentException) {
                null
            }
        } ?: throw UnauthorizedException("Invalid refresh token subject")

        val tokenHash = jwtService.sha256Hex(rawToken)
        val session = authRepository.findRefreshSessionByHash(tokenHash)
            ?: throw UnauthorizedException("Refresh session not found")

        val now = Instant.now()
        if (session.revokedAt != null) {
            authRepository.revokeAllUserRefreshSessions(subjectId, now)
            throw UnauthorizedException("Refresh token has already been revoked")
        }

        if (!session.expiresAt.isAfter(now)) {
            authRepository.revokeRefreshSession(session.id, now)
            throw UnauthorizedException("Refresh token has expired")
        }

        val user = authRepository.findUserById(subjectId)
            ?: throw UnauthorizedException("User not found")
        if (!user.isActive) {
            throw ForbiddenException("Account is suspended")
        }

        authRepository.revokeRefreshSession(session.id, now)

        val newTokens = jwtService.issueTokenPair(user.id, user.role)
        authRepository.storeRefreshSession(
            userId = user.id,
            tokenHash = newTokens.refreshTokenHash,
            expiresAt = newTokens.refreshExpiresAt
        )

        return TokenPairResponse(
            accessToken = newTokens.accessToken,
            refreshToken = newTokens.refreshToken,
            expiresInSeconds = newTokens.expiresInSeconds,
            user = user.toDto()
        )
    }

    fun logout(request: LogoutRequest) {
        val rawToken = request.refreshToken.trim()
        if (rawToken.isEmpty()) {
            throw ValidationException("Refresh token must not be blank")
        }
        val tokenHash = jwtService.sha256Hex(rawToken)
        val session = authRepository.findRefreshSessionByHash(tokenHash) ?: return
        authRepository.revokeRefreshSession(session.id, Instant.now())
    }

    private fun generateSixDigitCode(): String {
        val value = secureRandom.nextInt(1_000_000)
        return "%06d".format(value)
    }

    private fun hashOtpCode(phoneE164: String, code: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$phoneE164:$code".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun UserRecord.toDto(): AuthUserDto = AuthUserDto(
        id = id.toString(),
        phone = phoneE164,
        fullName = fullName,
        role = role,
        fcmTokenRegistered = fcmTokenRegistered
    )

    companion object {
        private const val OTP_TTL_SECONDS: Long = 300L
        private const val MAX_OTP_ATTEMPTS: Int = 5
        private val ALLOWED_ROLES = setOf("LANDLORD", "AGENT", "TENANT")
    }
}
