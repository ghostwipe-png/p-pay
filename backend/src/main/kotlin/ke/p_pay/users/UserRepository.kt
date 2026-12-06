package ke.p_pay.users

import java.util.UUID
import javax.sql.DataSource

data class UserProfileRecord(
    val id: UUID,
    val phoneE164: String,
    val fullName: String?,
    val role: String,
    val fcmTokenRegistered: Boolean,
    val isActive: Boolean
)

class UserRepository(private val dataSource: DataSource) {
    fun findById(userId: UUID): UserProfileRecord? {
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
                    return UserProfileRecord(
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

    fun updateFullName(userId: UUID, fullName: String): UserProfileRecord? {
        val sql = """
            UPDATE users
            SET full_name = ?, updated_at = NOW()
            WHERE id = ? AND is_active = TRUE
            RETURNING id, phone_e164, full_name, role,
                      (fcm_token IS NOT NULL AND length(trim(fcm_token)) > 0) AS fcm_token_registered,
                      is_active
        """.trimIndent()

        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setString(1, fullName)
                stmt.setObject(2, userId)
                stmt.executeQuery().use { rs ->
                    if (!rs.next()) return null
                    return UserProfileRecord(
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

    fun updateFcmToken(userId: UUID, fcmToken: String): Boolean {
        val sql = """
            UPDATE users
            SET fcm_token = ?, updated_at = NOW()
            WHERE id = ? AND is_active = TRUE
        """.trimIndent()

        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setString(1, fcmToken)
                stmt.setObject(2, userId)
                return stmt.executeUpdate() > 0
            }
        }
    }
}
