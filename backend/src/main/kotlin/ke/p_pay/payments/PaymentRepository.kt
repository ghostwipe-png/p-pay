package ke.p_pay.payments

import java.sql.Connection
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID
import javax.sql.DataSource

data class PaymentRecord(
    val id: UUID,
    val leaseId: UUID,
    val invoiceId: UUID?,
    val ownerId: UUID,
    val tenantUserId: UUID,
    val reference: String,
    val amountKes: Long,
    val phoneE164: String,
    val channel: String,
    val status: String,
    val authorizationUrl: String?,
    val displayText: String?,
    val createdAt: Instant,
    val updatedAt: Instant
)

class PaymentRepository(private val dataSource: DataSource) {
    fun listByOwner(ownerId: UUID): List<PaymentRecord> {
        val sql = """
            SELECT py.id, py.lease_id, py.invoice_id, p.owner_id, l.tenant_user_id,
                   py.reference, py.amount_kes, py.phone_e164, py.channel, py.status,
                   py.authorization_url, py.display_text, py.created_at, py.updated_at
            FROM payments py
            JOIN leases l ON l.id = py.lease_id
            JOIN units u ON u.id = l.unit_id
            JOIN properties p ON p.id = u.property_id
            WHERE p.owner_id = ?
            ORDER BY py.created_at DESC
        """.trimIndent()

        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setObject(1, ownerId)
                stmt.executeQuery().use { rs ->
                    val items = mutableListOf<PaymentRecord>()
                    while (rs.next()) {
                        items.add(rs.toPaymentRecord())
                    }
                    return items
                }
            }
        }
    }

    fun listByTenant(tenantUserId: UUID): List<PaymentRecord> {
        val sql = """
            SELECT py.id, py.lease_id, py.invoice_id, p.owner_id, l.tenant_user_id,
                   py.reference, py.amount_kes, py.phone_e164, py.channel, py.status,
                   py.authorization_url, py.display_text, py.created_at, py.updated_at
            FROM payments py
            JOIN leases l ON l.id = py.lease_id
            JOIN units u ON u.id = l.unit_id
            JOIN properties p ON p.id = u.property_id
            WHERE l.tenant_user_id = ?
            ORDER BY py.created_at DESC
        """.trimIndent()

        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setObject(1, tenantUserId)
                stmt.executeQuery().use { rs ->
                    val items = mutableListOf<PaymentRecord>()
                    while (rs.next()) {
                        items.add(rs.toPaymentRecord())
                    }
                    return items
                }
            }
        }
    }

    fun findById(paymentId: UUID): PaymentRecord? {
        val sql = """
            SELECT py.id, py.lease_id, py.invoice_id, p.owner_id, l.tenant_user_id,
                   py.reference, py.amount_kes, py.phone_e164, py.channel, py.status,
                   py.authorization_url, py.display_text, py.created_at, py.updated_at
            FROM payments py
            JOIN leases l ON l.id = py.lease_id
            JOIN units u ON u.id = l.unit_id
            JOIN properties p ON p.id = u.property_id
            WHERE py.id = ?
            LIMIT 1
        """.trimIndent()

        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setObject(1, paymentId)
                stmt.executeQuery().use { rs ->
                    if (!rs.next()) return null
                    return rs.toPaymentRecord()
                }
            }
        }
    }

    fun findByReferenceForUpdate(conn: Connection, reference: String): PaymentRecord? {
        val sql = """
            SELECT py.id, py.lease_id, py.invoice_id, p.owner_id, l.tenant_user_id,
                   py.reference, py.amount_kes, py.phone_e164, py.channel, py.status,
                   py.authorization_url, py.display_text, py.created_at, py.updated_at
            FROM payments py
            JOIN leases l ON l.id = py.lease_id
            JOIN units u ON u.id = l.unit_id
            JOIN properties p ON p.id = u.property_id
            WHERE py.reference = ?
            FOR UPDATE OF py
            LIMIT 1
        """.trimIndent()

        conn.prepareStatement(sql).use { stmt ->
            stmt.setString(1, reference)
            stmt.executeQuery().use { rs ->
                if (!rs.next()) return null
                return rs.toPaymentRecord()
            }
        }
    }

    fun createInitiated(
        leaseId: UUID,
        invoiceId: UUID?,
        reference: String,
        amountKes: Long,
        phoneE164: String,
        channel: String,
        authorizationUrl: String?,
        displayText: String?
    ): PaymentRecord {
        val id = UUID.randomUUID()
        val sql = """
            INSERT INTO payments (
                id, lease_id, invoice_id, reference, amount_kes,
                phone_e164, channel, status, authorization_url, display_text
            )
            VALUES (?, ?, ?, ?, ?, ?, ?, 'PENDING', ?, ?)
            RETURNING id
        """.trimIndent()

        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setObject(1, id)
                stmt.setObject(2, leaseId)
                if (invoiceId != null) stmt.setObject(3, invoiceId) else stmt.setNull(3, java.sql.Types.OTHER)
                stmt.setString(4, reference)
                stmt.setLong(5, amountKes)
                stmt.setString(6, phoneE164)
                stmt.setString(7, channel)
                stmt.setString(8, authorizationUrl)
                stmt.setString(9, displayText)
                stmt.executeUpdate()
            }
        }

        return findById(id) ?: error("Created payment $id could not be reloaded")
    }

    fun tryMarkWebhookProcessed(conn: Connection, eventKey: String, eventType: String): Boolean {
        val sql = """
            INSERT INTO processed_webhooks (event_key, event_type, processed_at)
            VALUES (?, ?, ?)
            ON CONFLICT (event_key) DO NOTHING
        """.trimIndent()

        conn.prepareStatement(sql).use { stmt ->
            stmt.setString(1, eventKey)
            stmt.setString(2, eventType)
            stmt.setTimestamp(3, Timestamp.from(Instant.now()))
            return stmt.executeUpdate() > 0
        }
    }

    fun updateStatus(conn: Connection, paymentId: UUID, status: String) {
        val sql = """
            UPDATE payments
            SET status = ?, updated_at = NOW()
            WHERE id = ?
        """.trimIndent()

        conn.prepareStatement(sql).use { stmt ->
            stmt.setString(1, status)
            stmt.setObject(2, paymentId)
            stmt.executeUpdate()
        }
    }

    fun applyPaymentToInvoice(conn: Connection, invoiceId: UUID, amountKes: Long) {
        val sql = """
            UPDATE invoices
            SET amount_paid_kes = amount_paid_kes + ?,
                status = CASE
                    WHEN amount_paid_kes + ? >= amount_kes THEN 'PAID'
                    WHEN amount_paid_kes + ? > 0 THEN 'PARTIALLY_PAID'
                    ELSE status
                END,
                updated_at = NOW()
            WHERE id = ?
        """.trimIndent()

        conn.prepareStatement(sql).use { stmt ->
            stmt.setLong(1, amountKes)
            stmt.setLong(2, amountKes)
            stmt.setLong(3, amountKes)
            stmt.setObject(4, invoiceId)
            stmt.executeUpdate()
        }
    }

    private fun java.sql.ResultSet.toPaymentRecord(): PaymentRecord = PaymentRecord(
        id = getObject("id", UUID::class.java),
        leaseId = getObject("lease_id", UUID::class.java),
        invoiceId = getObject("invoice_id", UUID::class.java),
        ownerId = getObject("owner_id", UUID::class.java),
        tenantUserId = getObject("tenant_user_id", UUID::class.java),
        reference = getString("reference"),
        amountKes = getLong("amount_kes"),
        phoneE164 = getString("phone_e164"),
        channel = getString("channel"),
        status = getString("status"),
        authorizationUrl = getString("authorization_url"),
        displayText = getString("display_text"),
        createdAt = getTimestamp("created_at").toInstant(),
        updatedAt = getTimestamp("updated_at").toInstant()
    )
}
