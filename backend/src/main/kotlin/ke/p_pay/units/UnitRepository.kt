package ke.p_pay.units

import java.time.Instant
import java.util.UUID
import javax.sql.DataSource

data class UnitRecord(
    val id: UUID,
    val propertyId: UUID,
    val code: String,
    val label: String,
    val monthlyRentKes: Long,
    val depositKes: Long,
    val status: String,
    val createdAt: Instant
)

class UnitRepository(private val dataSource: DataSource) {
    fun listByProperty(propertyId: UUID): List<UnitRecord> {
        val sql = """
            SELECT id, property_id, code, label, monthly_rent_kes, deposit_kes, status, created_at
            FROM units
            WHERE property_id = ?
            ORDER BY code ASC
        """.trimIndent()

        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setObject(1, propertyId)
                stmt.executeQuery().use { rs ->
                    val items = mutableListOf<UnitRecord>()
                    while (rs.next()) {
                        items.add(rs.toUnitRecord())
                    }
                    return items
                }
            }
        }
    }

    fun findById(unitId: UUID): UnitRecord? {
        val sql = """
            SELECT id, property_id, code, label, monthly_rent_kes, deposit_kes, status, created_at
            FROM units
            WHERE id = ?
            LIMIT 1
        """.trimIndent()

        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setObject(1, unitId)
                stmt.executeQuery().use { rs ->
                    if (!rs.next()) return null
                    return rs.toUnitRecord()
                }
            }
        }
    }

    fun findByPropertyAndCode(propertyId: UUID, code: String): UnitRecord? {
        val sql = """
            SELECT id, property_id, code, label, monthly_rent_kes, deposit_kes, status, created_at
            FROM units
            WHERE property_id = ? AND lower(code) = lower(?)
            LIMIT 1
        """.trimIndent()

        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setObject(1, propertyId)
                stmt.setString(2, code)
                stmt.executeQuery().use { rs ->
                    if (!rs.next()) return null
                    return rs.toUnitRecord()
                }
            }
        }
    }

    fun create(
        propertyId: UUID,
        code: String,
        label: String,
        monthlyRentKes: Long,
        depositKes: Long
    ): UnitRecord {
        val id = UUID.randomUUID()
        val sql = """
            INSERT INTO units (id, property_id, code, label, monthly_rent_kes, deposit_kes, status)
            VALUES (?, ?, ?, ?, ?, ?, 'VACANT')
            RETURNING id, property_id, code, label, monthly_rent_kes, deposit_kes, status, created_at
        """.trimIndent()

        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setObject(1, id)
                stmt.setObject(2, propertyId)
                stmt.setString(3, code)
                stmt.setString(4, label)
                stmt.setLong(5, monthlyRentKes)
                stmt.setLong(6, depositKes)
                stmt.executeQuery().use { rs ->
                    rs.next()
                    return rs.toUnitRecord()
                }
            }
        }
    }

    fun update(
        unitId: UUID,
        propertyId: UUID,
        code: String,
        label: String,
        monthlyRentKes: Long,
        depositKes: Long,
        status: String
    ): UnitRecord? {
        val sql = """
            UPDATE units
            SET code = ?, label = ?, monthly_rent_kes = ?, deposit_kes = ?, status = ?, updated_at = NOW()
            WHERE id = ? AND property_id = ?
            RETURNING id, property_id, code, label, monthly_rent_kes, deposit_kes, status, created_at
        """.trimIndent()

        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setString(1, code)
                stmt.setString(2, label)
                stmt.setLong(3, monthlyRentKes)
                stmt.setLong(4, depositKes)
                stmt.setString(5, status)
                stmt.setObject(6, unitId)
                stmt.setObject(7, propertyId)
                stmt.executeQuery().use { rs ->
                    if (!rs.next()) return null
                    return rs.toUnitRecord()
                }
            }
        }
    }

    private fun java.sql.ResultSet.toUnitRecord(): UnitRecord = UnitRecord(
        id = getObject("id", UUID::class.java),
        propertyId = getObject("property_id", UUID::class.java),
        code = getString("code"),
        label = getString("label"),
        monthlyRentKes = getLong("monthly_rent_kes"),
        depositKes = getLong("deposit_kes"),
        status = getString("status"),
        createdAt = getTimestamp("created_at").toInstant()
    )
}
