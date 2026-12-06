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
            SELECT u.id, u.phone_number, u.full_name, u.role,
                   EXISTS (SELECT 1 FROM device_tokens dt WHERE dt.user_id = u.id) AS fcm_token_registered
            FROM app_users u
            WHERE u.phone_number = ?
            LIMIT 1
        """.trimIndent()

        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setString(1, phoneE164)
                stmt.executeQuery().use { rs ->
                    if (!rs.next()) return null
                    return UserRecord(
                        id = rs.getObject("id", UUID::class.java),
                        phoneE164 = rs.getString("phone_number"),
                        fullName = rs.getString("full_name"),
                        role = rs.getString("role"),
                        fcmTokenRegistered = rs.getBoolean("fcm_token_registered"),
                        isActive = true
                    )
                }
            }
        }
    }

    fun findUserById(userId: UUID): UserRecord? {
        val sql = """
            SELECT u.id, u.phone_number, u.full_name, u.role,
                   EXISTS (SELECT 1 FROM device_tokens dt WHERE dt.user_id = u.id) AS fcm_token_registered
            FROM app_users u
            WHERE u.id = ?
            LIMIT 1
        """.trimIndent()

        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setObject(1, userId)
                stmt.executeQuery().use { rs ->
                    if (!rs.next()) return null
                    return UserRecord(
                        id = rs.getObject("id", UUID::class.java),
                        phoneE164 = rs.getString("phone_number"),
                        fullName = rs.getString("full_name"),
                        role = rs.getString("role"),
                        fcmTokenRegistered = rs.getBoolean("fcm_token_registered"),
                        isActive = true
                    )
                }
            }
        }
    }

    fun createUser(phoneE164: String, role: String, fullName: String? = null): UserRecord {
        val id = UUID.randomUUID()
        val dbRole = if (role in setOf("LANDLORD", "AGENT", "CARETAKER")) role else "LANDLORD"
        val resolvedName = fullName?.trim()?.takeIf { it.isNotEmpty() } ?: "User ${phoneE164.takeLast(4)}"
        val sql = """
            INSERT INTO app_users (id, phone_number, full_name, role)
            VALUES (?, ?, ?, ?)
            RETURNING id, phone_number, full_name, role
        """.trimIndent()

        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setObject(1, id)
                stmt.setString(2, phoneE164)
                stmt.setString(3, resolvedName)
                stmt.setString(4, dbRole)
                stmt.executeQuery().use { rs ->
                    rs.next()
                    return UserRecord(
                        id = rs.getObject("id", UUID::class.java),
                        phoneE164 = rs.getString("phone_number"),
                        fullName = rs.getString("full_name"),
                        role = rs.getString("role"),
                        fcmTokenRegistered = false,
                        isActive = true
                    )
                }
            }
        }
    }

    fun createOtpChallenge(phoneE164: String, codeHash: String, expiresAt: Instant): UUID {
        val id = UUID.randomUUID()
        val sql = """
            INSERT INTO auth_otps (id, phone_number, otp_hash, expires_at)
            VALUES (?, ?, ?, ?)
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
            SELECT id, phone_number, otp_hash, expires_at, consumed_at
            FROM auth_otps
            WHERE phone_number = ?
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
                        phoneE164 = rs.getString("phone_number"),
                        codeHash = rs.getString("otp_hash"),
                        expiresAt = rs.getTimestamp("expires_at").toInstant(),
                        consumedAt = rs.getTimestamp("consumed_at")?.toInstant(),
                        attempts = 0
                    )
                }
            }
        }
    }

    fun incrementOtpAttempts(challengeId: UUID) {
        // auth_otps in V1__init.sql does not track attempts; no-op.
    }

    fun consumeOtpChallenge(challengeId: UUID, consumedAt: Instant) {
        val sql = """
            UPDATE auth_otps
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
            INSERT INTO refresh_tokens (id, user_id, token_hash, expires_at)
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
            SELECT id, user_id, token_hash, expires_at
            FROM refresh_tokens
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
                        revokedAt = null
                    )
                }
            }
        }
    }

    fun revokeRefreshSession(sessionId: UUID, revokedAt: Instant) {
        val sql = "DELETE FROM refresh_tokens WHERE id = ?"
        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setObject(1, sessionId)
                stmt.executeUpdate()
            }
        }
    }

    fun revokeAllUserRefreshSessions(userId: UUID, revokedAt: Instant) {
        val sql = "DELETE FROM refresh_tokens WHERE user_id = ?"
        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setObject(1, userId)
                stmt.executeUpdate()
            }
        }
    }
}
