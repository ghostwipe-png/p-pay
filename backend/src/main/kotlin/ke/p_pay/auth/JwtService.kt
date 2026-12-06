package ke.p_pay.auth

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.auth0.jwt.interfaces.DecodedJWT
import java.security.MessageDigest
import java.time.Instant
import java.util.Date
import java.util.UUID
import ke.p_pay.common.UnauthorizedException
import ke.p_pay.config.AppConfig
import ke.p_pay.config.RsaKeyPair

data class IssuedTokenPair(
    val accessToken: String,
    val refreshToken: String,
    val refreshTokenHash: String,
    val expiresInSeconds: Long,
    val refreshExpiresAt: Instant
)

class JwtService(
    private val config: AppConfig,
    private val keyPair: RsaKeyPair
) {
    private val algorithm: Algorithm = Algorithm.RSA256(keyPair.publicKey, keyPair.privateKey)
    private val verifier = JWT.require(algorithm)
        .withIssuer(config.jwtIssuer)
        .withAudience(config.jwtAudience)
        .build()

    fun issueTokenPair(userId: UUID, role: String): IssuedTokenPair {
        val now = Instant.now()
        val accessExpiresAt = now.plusSeconds(config.jwtAccessTtlSeconds)
        val refreshExpiresAt = now.plusSeconds(config.jwtRefreshTtlSeconds)

        val accessToken = JWT.create()
            .withJWTId(UUID.randomUUID().toString())
            .withIssuer(config.jwtIssuer)
            .withAudience(config.jwtAudience)
            .withSubject(userId.toString())
            .withClaim("role", role)
            .withClaim("type", "access")
            .withIssuedAt(Date.from(now))
            .withExpiresAt(Date.from(accessExpiresAt))
            .sign(algorithm)

        val refreshToken = JWT.create()
            .withJWTId(UUID.randomUUID().toString())
            .withIssuer(config.jwtIssuer)
            .withAudience(config.jwtAudience)
            .withSubject(userId.toString())
            .withClaim("role", role)
            .withClaim("type", "refresh")
            .withIssuedAt(Date.from(now))
            .withExpiresAt(Date.from(refreshExpiresAt))
            .sign(algorithm)

        return IssuedTokenPair(
            accessToken = accessToken,
            refreshToken = refreshToken,
            refreshTokenHash = sha256Hex(refreshToken),
            expiresInSeconds = config.jwtAccessTtlSeconds,
            refreshExpiresAt = refreshExpiresAt
        )
    }

    fun verifyRefreshToken(token: String): DecodedJWT {
        val decoded = verifier.verify(token)
        val tokenType = decoded.getClaim("type").asString()
        if (tokenType != "refresh") {
            throw UnauthorizedException("Invalid token type")
        }
        return decoded
    }

    fun sha256Hex(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}