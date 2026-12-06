package ke.p_pay.invoices

import java.sql.Date
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import javax.sql.DataSource

data class InvoiceRecord(
    val id: UUID,
    val leaseId: UUID,
    val unitId: UUID,
    val propertyId: UUID,
    val ownerId: UUID,
    val tenantUserId: UUID,
    val billingPeriodStart: LocalDate,
    val billingPeriodEnd: LocalDate,
    val dueDate: LocalDate,
    val amountKes: Long,
    val amountPaidKes: Long,
    val balanceKes: Long,
    val status: String,
    val description: String?,
    val createdAt: Instant
)

class InvoiceRepository(private val dataSource: DataSource) {
    fun listByOwner(ownerId: UUID): List<InvoiceRecord> {
        val sql = """
            SELECT i.id, i.lease_id, l.unit_id, u.property_id, p.owner_id, l.tenant_user_id,
                   i.billing_period_start, i.billing_period_end, i.due_date,
                   i.amount_kes, i.amount_paid_kes, (i.amount_kes - i.amount_paid_kes) AS balance_kes,
                   i.status, i.description, i.created_at
            FROM invoices i
            JOIN leases l ON l.id = i.lease_id
            JOIN units u ON u.id = l.unit_id
            JOIN properties p ON p.id = u.property_id
            WHERE p.owner_id = ?
            ORDER BY i.due_date DESC, i.created_at DESC
        """.trimIndent()

        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setObject(1, ownerId)
                stmt.executeQuery().use { rs ->
                    val items = mutableListOf<InvoiceRecord>()
                    while (rs.next()) {
                        items.add(rs.toInvoiceRecord())
                    }
                    return items
                }
            }
        }
    }

    fun listByTenant(tenantUserId: UUID): List<InvoiceRecord> {
        val sql = """
            SELECT i.id, i.lease_id, l.unit_id, u.property_id, p.owner_id, l.tenant_user_id,
                   i.billing_period_start, i.billing_period_end, i.due_date,
                   i.amount_kes, i.amount_paid_kes, (i.amount_kes - i.amount_paid_kes) AS balance_kes,
                   i.status, i.description, i.created_at
            FROM invoices i
            JOIN leases l ON l.id = i.lease_id
            JOIN units u ON u.id = l.unit_id
            JOIN properties p ON p.id = u.property_id
            WHERE l.tenant_user_id = ?
            ORDER BY i.due_date DESC, i.created_at DESC
        """.trimIndent()

        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setObject(1, tenantUserId)
                stmt.executeQuery().use { rs ->
                    val items = mutableListOf<InvoiceRecord>()
                    while (rs.next()) {
                        items.add(rs.toInvoiceRecord())
                    }
                    return items
                }
            }
        }
    }

    fun findById(invoiceId: UUID): InvoiceRecord? {
        val sql = """
            SELECT i.id, i.lease_id, l.unit_id, u.property_id, p.owner_id, l.tenant_user_id,
                   i.billing_period_start, i.billing_period_end, i.due_date,
                   i.amount_kes, i.amount_paid_kes, (i.amount_kes - i.amount_paid_kes) AS balance_kes,
                   i.status, i.description, i.created_at
            FROM invoices i
            JOIN leases l ON l.id = i.lease_id
            JOIN units u ON u.id = l.unit_id
            JOIN properties p ON p.id = u.property_id
            WHERE i.id = ?
            LIMIT 1
        """.trimIndent()

        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setObject(1, invoiceId)
                stmt.executeQuery().use { rs ->
                    if (!rs.next()) return null
                    return rs.toInvoiceRecord()
                }
            }
        }
    }

    fun existsForLeaseAndPeriod(leaseId: UUID, periodStart: LocalDate, periodEnd: LocalDate): Boolean {
        val sql = """
            SELECT 1
            FROM invoices
            WHERE lease_id = ?
              AND billing_period_start = ?
              AND billing_period_end = ?
            LIMIT 1
        """.trimIndent()

        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setObject(1, leaseId)
                stmt.setDate(2, Date.valueOf(periodStart))
                stmt.setDate(3, Date.valueOf(periodEnd))
                stmt.executeQuery().use { rs ->
                    return rs.next()
                }
            }
        }
    }

    fun create(
        leaseId: UUID,
        periodStart: LocalDate,
        periodEnd: LocalDate,
        dueDate: LocalDate,
        amountKes: Long,
        description: String?
    ): InvoiceRecord {
        val id = UUID.randomUUID()
        val sql = """
            INSERT INTO invoices (
                id, lease_id, billing_period_start, billing_period_end,
                due_date, amount_kes, amount_paid_kes, status, description
            )
            VALUES (?, ?, ?, ?, ?, ?, 0, 'UNPAID', ?)
            RETURNING id
        """.trimIndent()

        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setObject(1, id)
                stmt.setObject(2, leaseId)
                stmt.setDate(3, Date.valueOf(periodStart))
                stmt.setDate(4, Date.valueOf(periodEnd))
                stmt.setDate(5, Date.valueOf(dueDate))
                stmt.setLong(6, amountKes)
                stmt.setString(7, description)
                stmt.executeUpdate()
            }
        }

        return findById(id) ?: error("Created invoice $id could not be reloaded")
    }

    private fun java.sql.ResultSet.toInvoiceRecord(): InvoiceRecord = InvoiceRecord(
        id = getObject("id", UUID::class.java),
        leaseId = getObject("lease_id", UUID::class.java),
        unitId = getObject("unit_id", UUID::class.java),
        propertyId = getObject("property_id", UUID::class.java),
        ownerId = getObject("owner_id", UUID::class.java),
        tenantUserId = getObject("tenant_user_id", UUID::class.java),
        billingPeriodStart = getDate("billing_period_start").toLocalDate(),
        billingPeriodEnd = getDate("billing_period_end").toLocalDate(),
        dueDate = getDate("due_date").toLocalDate(),
        amountKes = getLong("amount_kes"),
        amountPaidKes = getLong("amount_paid_kes"),
        balanceKes = getLong("balance_kes"),
        status = getString("status"),
        description = getString("description"),
        createdAt = getTimestamp("created_at").toInstant()
    )
}
