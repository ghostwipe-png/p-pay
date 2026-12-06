package ke.p_pay.notifications

import java.sql.Timestamp
import java.time.Instant
import java.util.UUID
import javax.sql.DataSource

data class RecipientDeviceRecord(
    val userId: UUID,
    val fcmToken: String?,
    val isActive: Boolean
)

data class NotificationRecord(
    val id: UUID,
    val recipientUserId: UUID,
    val title: String,
    val body: String,
    val deliveryStatus: String,
    val createdAt: Instant
)

data class ArrearsItemRecord(
    val leaseId: UUID,
    val unitId: UUID,
    val unitCode: String,
    val propertyId: UUID,
    val propertyName: String,
    val tenantUserId: UUID,
    val tenantPhone: String,
    val tenantFullName: String?,
    val overdueInvoiceCount: Int,
    val totalArrearsKes: Long
)

class NotificationRepository(private val dataSource: DataSource) {
    fun findRecipientDevice(recipientUserId: UUID): RecipientDeviceRecord? {
        val sql = """
            SELECT id, fcm_token, is_active
            FROM users
            WHERE id = ?
            LIMIT 1
        """.trimIndent()

        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setObject(1, recipientUserId)
                stmt.executeQuery().use { rs ->
                    if (!rs.next()) return null
                    return RecipientDeviceRecord(
                        userId = rs.getObject("id", UUID::class.java),
                        fcmToken = rs.getString("fcm_token"),
                        isActive = rs.getBoolean("is_active")
                    )
                }
            }
        }
    }

    fun recordNotification(
        recipientUserId: UUID,
        title: String,
        body: String,
        deliveryStatus: String
    ): NotificationRecord {
        val id = UUID.randomUUID()
        val now = Instant.now()
        val sql = """
            INSERT INTO notifications (id, recipient_user_id, title, body, delivery_status, created_at)
            VALUES (?, ?, ?, ?, ?, ?)
            RETURNING id, recipient_user_id, title, body, delivery_status, created_at
        """.trimIndent()

        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setObject(1, id)
                stmt.setObject(2, recipientUserId)
                stmt.setString(3, title)
                stmt.setString(4, body)
                stmt.setString(5, deliveryStatus)
                stmt.setTimestamp(6, Timestamp.from(now))
                stmt.executeQuery().use { rs ->
                    rs.next()
                    return NotificationRecord(
                        id = rs.getObject("id", UUID::class.java),
                        recipientUserId = rs.getObject("recipient_user_id", UUID::class.java),
                        title = rs.getString("title"),
                        body = rs.getString("body"),
                        deliveryStatus = rs.getString("delivery_status"),
                        createdAt = rs.getTimestamp("created_at").toInstant()
                    )
                }
            }
        }
    }

    fun listByRecipient(recipientUserId: UUID): List<NotificationRecord> {
        val sql = """
            SELECT id, recipient_user_id, title, body, delivery_status, created_at
            FROM notifications
            WHERE recipient_user_id = ?
            ORDER BY created_at DESC
        """.trimIndent()

        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setObject(1, recipientUserId)
                stmt.executeQuery().use { rs ->
                    val items = mutableListOf<NotificationRecord>()
                    while (rs.next()) {
                        items.add(
                            NotificationRecord(
                                id = rs.getObject("id", UUID::class.java),
                                recipientUserId = rs.getObject("recipient_user_id", UUID::class.java),
                                title = rs.getString("title"),
                                body = rs.getString("body"),
                                deliveryStatus = rs.getString("delivery_status"),
                                createdAt = rs.getTimestamp("created_at").toInstant()
                            )
                        )
                    }
                    return items
                }
            }
        }
    }

    fun listArrearsByOwner(ownerId: UUID): List<ArrearsItemRecord> {
        val sql = """
            SELECT l.id AS lease_id,
                   u.id AS unit_id,
                   u.code AS unit_code,
                   p.id AS property_id,
                   p.name AS property_name,
                   t.id AS tenant_user_id,
                   t.phone_e164 AS tenant_phone,
                   t.full_name AS tenant_full_name,
                   COUNT(i.id)::INT AS overdue_invoice_count,
                   COALESCE(SUM(i.amount_kes - i.amount_paid_kes), 0)::BIGINT AS total_arrears_kes
            FROM leases l
            JOIN units u ON u.id = l.unit_id
            JOIN properties p ON p.id = u.property_id
            JOIN users t ON t.id = l.tenant_user_id
            JOIN invoices i ON i.lease_id = l.id
            WHERE p.owner_id = ?
              AND l.status = 'ACTIVE'
              AND i.due_date < CURRENT_DATE
              AND (i.amount_kes - i.amount_paid_kes) > 0
            GROUP BY l.id, u.id, u.code, p.id, p.name, t.id, t.phone_e164, t.full_name
            ORDER BY total_arrears_kes DESC, p.name ASC, u.code ASC
        """.trimIndent()

        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setObject(1, ownerId)
                stmt.executeQuery().use { rs ->
                    val items = mutableListOf<ArrearsItemRecord>()
                    while (rs.next()) {
                        items.add(
                            ArrearsItemRecord(
                                leaseId = rs.getObject("lease_id", UUID::class.java),
                                unitId = rs.getObject("unit_id", UUID::class.java),
                                unitCode = rs.getString("unit_code"),
                                propertyId = rs.getObject("property_id", UUID::class.java),
                                propertyName = rs.getString("property_name"),
                                tenantUserId = rs.getObject("tenant_user_id", UUID::class.java),
                                tenantPhone = rs.getString("tenant_phone"),
                                tenantFullName = rs.getString("tenant_full_name"),
                                overdueInvoiceCount = rs.getInt("overdue_invoice_count"),
                                totalArrearsKes = rs.getLong("total_arrears_kes")
                            )
                        )
                    }
                    return items
                }
            }
        }
    }

    fun listArrearsByTenant(tenantUserId: UUID): List<ArrearsItemRecord> {
        val sql = """
            SELECT l.id AS lease_id,
                   u.id AS unit_id,
                   u.code AS unit_code,
                   p.id AS property_id,
                   p.name AS property_name,
                   t.id AS tenant_user_id,
                   t.phone_e164 AS tenant_phone,
                   t.full_name AS tenant_full_name,
                   COUNT(i.id)::INT AS overdue_invoice_count,
                   COALESCE(SUM(i.amount_kes - i.amount_paid_kes), 0)::BIGINT AS total_arrears_kes
            FROM leases l
            JOIN units u ON u.id = l.unit_id
            JOIN properties p ON p.id = u.property_id
            JOIN users t ON t.id = l.tenant_user_id
            JOIN invoices i ON i.lease_id = l.id
            WHERE l.tenant_user_id = ?
              AND l.status = 'ACTIVE'
              AND i.due_date < CURRENT_DATE
              AND (i.amount_kes - i.amount_paid_kes) > 0
            GROUP BY l.id, u.id, u.code, p.id, p.name, t.id, t.phone_e164, t.full_name
            ORDER BY total_arrears_kes DESC, p.name ASC, u.code ASC
        """.trimIndent()

        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setObject(1, tenantUserId)
                stmt.executeQuery().use { rs ->
                    val items = mutableListOf<ArrearsItemRecord>()
                    while (rs.next()) {
                        items.add(
                            ArrearsItemRecord(
                                leaseId = rs.getObject("lease_id", UUID::class.java),
                                unitId = rs.getObject("unit_id", UUID::class.java),
                                unitCode = rs.getString("unit_code"),
                                propertyId = rs.getObject("property_id", UUID::class.java),
                                propertyName = rs.getString("property_name"),
                                tenantUserId = rs.getObject("tenant_user_id", UUID::class.java),
                                tenantPhone = rs.getString("tenant_phone"),
                                tenantFullName = rs.getString("tenant_full_name"),
                                overdueInvoiceCount = rs.getInt("overdue_invoice_count"),
                                totalArrearsKes = rs.getLong("total_arrears_kes")
                            )
                        )
                    }
                    return items
                }
            }
        }
    }
}
