package ke.p_pay.leases

import java.sql.Date
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import javax.sql.DataSource

data class LeaseRecord(
    val id: UUID,
    val unitId: UUID,
    val propertyId: UUID,
    val ownerId: UUID,
    val tenantUserId: UUID,
    val tenantPhone: String,
    val tenantFullName: String?,
    val startDate: LocalDate,
    val endDate: LocalDate?,
    val monthlyRentKes: Long,
    val depositKes: Long,
    val billingDayOfMonth: Int,
    val status: String,
    val createdAt: Instant
)

data class LeaseTenantSummary(
    val id: UUID,
    val phoneE164: String,
    val fullName: String?,
    val role: String,
    val isActive: Boolean
)

class LeaseRepository(private val dataSource: DataSource) {
    fun listByOwner(ownerId: UUID): List<LeaseRecord> {
        val sql = """
            SELECT l.id, l.unit_id, u.property_id, p.owner_id, l.tenant_user_id,
                   t.phone_e164 AS tenant_phone, t.full_name AS tenant_full_name,
                   l.start_date, l.end_date, l.monthly_rent_kes, l.deposit_kes,
                   l.billing_day_of_month, l.status, l.created_at
            FROM leases l
            JOIN units u ON u.id = l.unit_id
            JOIN properties p ON p.id = u.property_id
            JOIN users t ON t.id = l.tenant_user_id
            WHERE p.owner_id = ?
            ORDER BY l.created_at DESC
        """.trimIndent()

        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setObject(1, ownerId)
                stmt.executeQuery().use { rs ->
                    val items = mutableListOf<LeaseRecord>()
                    while (rs.next()) {
                        items.add(rs.toLeaseRecord())
                    }
                    return items
                }
            }
        }
    }

    fun listByTenant(tenantUserId: UUID): List<LeaseRecord> {
        val sql = """
            SELECT l.id, l.unit_id, u.property_id, p.owner_id, l.tenant_user_id,
                   t.phone_e164 AS tenant_phone, t.full_name AS tenant_full_name,
                   l.start_date, l.end_date, l.monthly_rent_kes, l.deposit_kes,
                   l.billing_day_of_month, l.status, l.created_at
            FROM leases l
            JOIN units u ON u.id = l.unit_id
            JOIN properties p ON p.id = u.property_id
            JOIN users t ON t.id = l.tenant_user_id
            WHERE l.tenant_user_id = ?
            ORDER BY l.created_at DESC
        """.trimIndent()

        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setObject(1, tenantUserId)
                stmt.executeQuery().use { rs ->
                    val items = mutableListOf<LeaseRecord>()
                    while (rs.next()) {
                        items.add(rs.toLeaseRecord())
                    }
                    return items
                }
            }
        }
    }

    fun findById(leaseId: UUID): LeaseRecord? {
        val sql = """
            SELECT l.id, l.unit_id, u.property_id, p.owner_id, l.tenant_user_id,
                   t.phone_e164 AS tenant_phone, t.full_name AS tenant_full_name,
                   l.start_date, l.end_date, l.monthly_rent_kes, l.deposit_kes,
                   l.billing_day_of_month, l.status, l.created_at
            FROM leases l
            JOIN units u ON u.id = l.unit_id
            JOIN properties p ON p.id = u.property_id
            JOIN users t ON t.id = l.tenant_user_id
            WHERE l.id = ?
            LIMIT 1
        """.trimIndent()

        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setObject(1, leaseId)
                stmt.executeQuery().use { rs ->
                    if (!rs.next()) return null
                    return rs.toLeaseRecord()
                }
            }
        }
    }

    fun hasActiveLeaseForUnit(unitId: UUID): Boolean {
        val sql = """
            SELECT 1
            FROM leases
            WHERE unit_id = ? AND status = 'ACTIVE'
            LIMIT 1
        """.trimIndent()

        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setObject(1, unitId)
                stmt.executeQuery().use { rs ->
                    return rs.next()
                }
            }
        }
    }

    fun findTenantById(tenantUserId: UUID): LeaseTenantSummary? {
        val sql = """
            SELECT id, phone_e164, full_name, role, is_active
            FROM users
            WHERE id = ?
            LIMIT 1
        """.trimIndent()

        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setObject(1, tenantUserId)
                stmt.executeQuery().use { rs ->
                    if (!rs.next()) return null
                    return LeaseTenantSummary(
                        id = rs.getObject("id", UUID::class.java),
                        phoneE164 = rs.getString("phone_e164"),
                        fullName = rs.getString("full_name"),
                        role = rs.getString("role"),
                        isActive = rs.getBoolean("is_active")
                    )
                }
            }
        }
    }

    fun createAndMarkUnitOccupied(
        unitId: UUID,
        propertyId: UUID,
        tenantUserId: UUID,
        startDate: LocalDate,
        endDate: LocalDate?,
        monthlyRentKes: Long,
        depositKes: Long,
        billingDayOfMonth: Int
    ): LeaseRecord {
        val leaseId = UUID.randomUUID()
        val insertSql = """
            INSERT INTO leases (
                id, unit_id, tenant_user_id, start_date, end_date,
                monthly_rent_kes, deposit_kes, billing_day_of_month, status
            )
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'ACTIVE')
        """.trimIndent()

        val updateUnitSql = """
            UPDATE units
            SET status = 'OCCUPIED', updated_at = NOW()
            WHERE id = ? AND property_id = ?
        """.trimIndent()

        dataSource.connection.use { conn ->
            val previousAutoCommit = conn.autoCommit
            conn.autoCommit = false
            try {
                conn.prepareStatement(insertSql).use { stmt ->
                    stmt.setObject(1, leaseId)
                    stmt.setObject(2, unitId)
                    stmt.setObject(3, tenantUserId)
                    stmt.setDate(4, Date.valueOf(startDate))
                    if (endDate != null) {
                        stmt.setDate(5, Date.valueOf(endDate))
                    } else {
                        stmt.setNull(5, java.sql.Types.DATE)
                    }
                    stmt.setLong(6, monthlyRentKes)
                    stmt.setLong(7, depositKes)
                    stmt.setInt(8, billingDayOfMonth)
                    stmt.executeUpdate()
                }

                conn.prepareStatement(updateUnitSql).use { stmt ->
                    stmt.setObject(1, unitId)
                    stmt.setObject(2, propertyId)
                    stmt.executeUpdate()
                }

                conn.commit()
            } catch (ex: Exception) {
                conn.rollback()
                throw ex
            } finally {
                conn.autoCommit = previousAutoCommit
            }
        }

        return findById(leaseId) ?: error("Created lease $leaseId could not be reloaded")
    }

    fun updateStatusAndReleaseUnitIfEnded(
        leaseId: UUID,
        unitId: UUID,
        propertyId: UUID,
        status: String,
        endDate: LocalDate?
    ): LeaseRecord {
        val updateLeaseSql = """
            UPDATE leases
            SET status = ?, end_date = COALESCE(?, end_date), updated_at = NOW()
            WHERE id = ?
        """.trimIndent()

        val releaseUnitSql = """
            UPDATE units
            SET status = 'VACANT', updated_at = NOW()
            WHERE id = ? AND property_id = ?
        """.trimIndent()

        dataSource.connection.use { conn ->
            val previousAutoCommit = conn.autoCommit
            conn.autoCommit = false
            try {
                conn.prepareStatement(updateLeaseSql).use { stmt ->
                    stmt.setString(1, status)
                    if (endDate != null) {
                        stmt.setDate(2, Date.valueOf(endDate))
                    } else {
                        stmt.setNull(2, java.sql.Types.DATE)
                    }
                    stmt.setObject(3, leaseId)
                    stmt.executeUpdate()
                }

                if (status == "TERMINATED" || status == "EXPIRED") {
                    conn.prepareStatement(releaseUnitSql).use { stmt ->
                        stmt.setObject(1, unitId)
                        stmt.setObject(2, propertyId)
                        stmt.executeUpdate()
                    }
                }

                conn.commit()
            } catch (ex: Exception) {
                conn.rollback()
                throw ex
            } finally {
                conn.autoCommit = previousAutoCommit
            }
        }

        return findById(leaseId) ?: error("Updated lease $leaseId could not be reloaded")
    }

    private fun java.sql.ResultSet.toLeaseRecord(): LeaseRecord = LeaseRecord(
        id = getObject("id", UUID::class.java),
        unitId = getObject("unit_id", UUID::class.java),
        propertyId = getObject("property_id", UUID::class.java),
        ownerId = getObject("owner_id", UUID::class.java),
        tenantUserId = getObject("tenant_user_id", UUID::class.java),
        tenantPhone = getString("tenant_phone"),
        tenantFullName = getString("tenant_full_name"),
        startDate = getDate("start_date").toLocalDate(),
        endDate = getDate("end_date")?.toLocalDate(),
        monthlyRentKes = getLong("monthly_rent_kes"),
        depositKes = getLong("deposit_kes"),
        billingDayOfMonth = getInt("billing_day_of_month"),
        status = getString("status"),
        createdAt = getTimestamp("created_at").toInstant()
    )
}
