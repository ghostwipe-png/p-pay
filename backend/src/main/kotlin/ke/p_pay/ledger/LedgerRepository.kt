package ke.p_pay.ledger

import java.sql.Connection
import java.time.Instant
import java.util.UUID
import javax.sql.DataSource

data class LedgerEntryRecord(
    val id: UUID,
    val leaseId: UUID,
    val invoiceId: UUID?,
    val paymentId: UUID?,
    val entryType: String,
    val direction: String,
    val amountKes: Long,
    val reference: String,
    val description: String,
    val createdAt: Instant
)

class LedgerRepository(private val dataSource: DataSource) {
    fun listByLease(leaseId: UUID): List<LedgerEntryRecord> {
        val sql = """
            SELECT id, lease_id, invoice_id, payment_id, entry_type, direction,
                   amount_kes, reference, description, created_at
            FROM ledger_entries
            WHERE lease_id = ?
            ORDER BY created_at ASC, id ASC
        """.trimIndent()

        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setObject(1, leaseId)
                stmt.executeQuery().use { rs ->
                    val items = mutableListOf<LedgerEntryRecord>()
                    while (rs.next()) {
                        items.add(rs.toLedgerEntryRecord())
                    }
                    return items
                }
            }
        }
    }

    fun appendEntry(
        conn: Connection,
        leaseId: UUID,
        invoiceId: UUID?,
        paymentId: UUID?,
        entryType: String,
        direction: String,
        amountKes: Long,
        reference: String,
        description: String
    ): LedgerEntryRecord {
        require(amountKes > 0L) { "Ledger entry amountKes must be positive" }
        require(direction == "DEBIT" || direction == "CREDIT") {
            "Ledger entry direction must be DEBIT or CREDIT"
        }

        val entryId = UUID.randomUUID()
        val sql = """
            INSERT INTO ledger_entries (
                id, lease_id, invoice_id, payment_id, entry_type,
                direction, amount_kes, reference, description
            )
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
            RETURNING id, lease_id, invoice_id, payment_id, entry_type,
                      direction, amount_kes, reference, description, created_at
        """.trimIndent()

        conn.prepareStatement(sql).use { stmt ->
            stmt.setObject(1, entryId)
            stmt.setObject(2, leaseId)
            if (invoiceId != null) stmt.setObject(3, invoiceId) else stmt.setNull(3, java.sql.Types.OTHER)
            if (paymentId != null) stmt.setObject(4, paymentId) else stmt.setNull(4, java.sql.Types.OTHER)
            stmt.setString(5, entryType)
            stmt.setString(6, direction)
            stmt.setLong(7, amountKes)
            stmt.setString(8, reference)
            stmt.setString(9, description)
            stmt.executeQuery().use { rs ->
                rs.next()
                return rs.toLedgerEntryRecord()
            }
        }
    }

    private fun java.sql.ResultSet.toLedgerEntryRecord(): LedgerEntryRecord = LedgerEntryRecord(
        id = getObject("id", UUID::class.java),
        leaseId = getObject("lease_id", UUID::class.java),
        invoiceId = getObject("invoice_id", UUID::class.java),
        paymentId = getObject("payment_id", UUID::class.java),
        entryType = getString("entry_type"),
        direction = getString("direction"),
        amountKes = getLong("amount_kes"),
        reference = getString("reference"),
        description = getString("description"),
        createdAt = getTimestamp("created_at").toInstant()
    )
}
