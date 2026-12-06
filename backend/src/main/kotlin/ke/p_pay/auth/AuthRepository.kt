package ke.p_pay.auth

import java.sql.Timestamp
import java.time.Instant
import java.util.UUID
import javax.sql.DataSource

data class UserRecord(
    val id: UUID,
    val phoneE164: String,
    val fullName: String?,
    val role: String,
    val fcmTokenRegistered: Boolean,
    val isActive: Boolean
)

data class OtpChallengeRecord(
    val id: UUID,
    val phoneE164: String,
    val codeHash: String,
    val expiresAt: Instant,
    val consumedAt: Instant?,
    val attempts: Int
)

data class RefreshSessionRecord(
    val id: UUID,
    val userId: UUID,
    val tokenHash: String,
    val expiresAt: Instant,
    val revokedAt: Instant?
)

class AuthRepository(private val dataSource: DataSource) {
    fun findUserByPhone(phoneE164: String): UserRecord? {
        val sql = """
            SELECT id, phone_e164, full_name, role,
                   (fcm_token IS NOT NULL AND length(trim(fcm_token)) > 0) AS fcm_token_registered,
                   is_active
            FROM users
            WHERE phone_e164 = ?
            LIMIT 1
        """.trimIndent()

        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setString(1, phoneE164)
                stmt.executeQuery().use { rs ->
                    if (!rs.next()) return null
                    return UserRecord(
                        id = rs.getObject("id", UUID::class.java),
                        phoneE164 = rs.getString("phone_e164"),
                        fullName = rs.getString("full_name"),
                        role = rs.getString("role"),
                        fcmTokenRegistered = rs.getBoolean("fcm_token_registered"),
                        isActive = rs.getBoolean("is_active")
                    )
                }
            }
        }
    }

    fun findUserById(userId: UUID): UserRecord? {
        val sql = """
            SELECT id, phone_e164, full_name, role,
                   (fcm_token IS NOT NULL AND length(trim(fcm_token)) > 0) AS fcm_token_registered,
                   is_active
            FROM users
            WHERE id = ?
            LIMIT 1
        """.trimIndent()

        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setObject(1, userId)
                stmt.executeQuery().use { rs ->
                    if (!rs.next()) return null
                    return UserRecord(
                        id = rs.getObject("id", UUID::class.java),
                        phoneE164 = rs.getString("phone_e164"),
                        fullName = rs.getString("full_name"),
                        role = rs.getString("role"),
                        fcmTokenRegistered = rs.getBoolean("fcm_token_registered"),
                        isActive = rs.getBoolean("is_active")
                    )
                }
            }
        }
    }

    fun createUser(phoneE164: String, role: String, fullName: String? = null): UserRecord {
        val id = UUID.randomUUID()
        val sql = """
            INSERT INTO users (id, phone_e164, full_name, role, is_active)
            VALUES (?, ?, ?, ?, TRUE)
            RETURNING id, phone_e164, full_name, role,
                      (fcm_token IS NOT NULL AND length(trim(fcm_token)) > 0) AS fcm_token_registered,
                      is_active
        """.trimIndent()

        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setObject(1, id)
                stmt.setString(2, phoneE164)
                stmt.setString(3, fullName)
                stmt.setString(4, role)
                stmt.executeQuery().use { rs ->
                    rs.next()
                    return UserRecord(
                        id = rs.getObject("id", UUID::class.java),
                        phoneE164 = rs.getString("phone_e164"),
                        fullName = rs.getString("full_name"),
                        role = rs.getString("role"),
                        fcmTokenRegistered = rs.getBoolean("fcm_token_registered"),
                        isActive = rs.getBoolean("is_active")
                    )
                }
            }
        }
    }

    fun createOtpChallenge(phoneE164: String, codeHash: String, expiresAt: Instant): UUID {
        val id = UUID.randomUUID()
        val sql = """
            INSERT INTO otp_challenges (id, phone_e164, code_hash, expires_at, attempts)
            VALUES (?, ?, ?, ?, 0)
        """.trimIndent()

        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setObject(1, id)
                stmt.setString(2, phoneE164)
                stmt.setString(3, codeHash)
                stmt.setTimestamp(4, Timestamp.from(expiresAt))
                stmt.executeUpdate()
            }
        }
        return id
    }

    fun findLatestActiveOtp(phoneE164: String, now: Instant): OtpChallengeRecord? {
        val sql = """
            SELECT id, phone_e164, code_hash, expires_at, consumed_at, attempts
            FROM otp_challenges
            WHERE phone_e164 = ?
              AND consumed_at IS NULL
              AND expires_at > ?
            ORDER BY created_at DESC
            LIMIT 1
        """.trimIndent()

        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setString(1, phoneE164)
                stmt.setTimestamp(2, Timestamp.from(now))
                stmt.executeQuery().use { rs ->
                    if (!rs.next()) return null
                    return OtpChallengeRecord(
                        id = rs.getObject("id", UUID::class.java),
                        phoneE164 = rs.getString("phone_e164"),
                        codeHash = rs.getString("code_hash"),
                        expiresAt = rs.getTimestamp("expires_at").toInstant(),
                        consumedAt = rs.getTimestamp("consumed_at")?.toInstant(),
                        attempts = rs.getInt("attempts")
                    )
                }
            }
        }
    }

    fun incrementOtpAttempts(challengeId: UUID) {
        val sql = """
            UPDATE otp_challenges
            SET attempts = attempts + 1
            WHERE id = ?
        """.trimIndent()

        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setObject(1, challengeId)
                stmt.executeUpdate()
            }
        }
    }

    fun consumeOtpChallenge(challengeId: UUID, consumedAt: Instant) {
        val sql = """
            UPDATE otp_challenges
            SET consumed_at = ?
            WHERE id = ? AND consumed_at IS NULL
        """.trimIndent()

        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setTimestamp(1, Timestamp.from(consumedAt))
                stmt.setObject(2, challengeId)
                stmt.executeUpdate()
            }
        }
    }

    fun storeRefreshSession(userId: UUID, tokenHash: String, expiresAt: Instant): UUID {
        val id = UUID.randomUUID()
        val sql = """
            INSERT INTO refresh_sessions (id, user_id, token_hash, expires_at)
            VALUES (?, ?, ?, ?)
        """.trimIndent()

        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setObject(1, id)
                stmt.setObject(2, userId)
                stmt.setString(3, tokenHash)
                stmt.setTimestamp(4, Timestamp.from(expiresAt))
                stmt.executeUpdate()
            }
        }
        return id
    }

    fun findRefreshSessionByHash(tokenHash: String): RefreshSessionRecord? {
        val sql = """
            SELECT id, user_id, token_hash, expires_at, revoked_at
            FROM refresh_sessions
            WHERE token_hash = ?
            LIMIT 1
        """.trimIndent()

        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setString(1, tokenHash)
                stmt.executeQuery().use { rs ->
                    if (!rs.next()) return null
                    return RefreshSessionRecord(
                        id = rs.getObject("id", UUID::class.java),
                        userId = rs.getObject("user_id", UUID::class.java),
                        tokenHash = rs.getString("token_hash"),
                        expiresAt = rs.getTimestamp("expires_at").toInstant(),
                        revokedAt = rs.getTimestamp("revoked_at")?.toInstant()
                    )
                }
            }
        }
    }

    fun revokeRefreshSession(sessionId: UUID, revokedAt: Instant): Boolean {
        val sql = """
            UPDATE refresh_sessions
            SET revoked_at = COALESCE(revoked_at, ?)
            WHERE id = ?
        """.trimIndent()

        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setTimestamp(1, Timestamp.from(revokedAt))
                stmt.setObject(2, sessionId)
                return stmt.executeUpdate() > 0
            }
        }
    }

    fun revokeAllUserRefreshSessions(userId: UUID, revokedAt: Instant) {
        val sql = """
            UPDATE refresh_sessions
            SET revoked_at = COALESCE(revoked_at, ?)
            WHERE user_id = ? AND revoked_at IS NULL
        """.trimIndent()

        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setTimestamp(1, Timestamp.from(revokedAt))
                stmt.setObject(2, userId)
                stmt.executeUpdate()
            }
        }
    }
}
