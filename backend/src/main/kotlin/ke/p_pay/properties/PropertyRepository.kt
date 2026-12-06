package ke.p_pay.properties

import java.time.Instant
import java.util.UUID
import javax.sql.DataSource

data class PropertyRecord(
    val id: UUID,
    val ownerId: UUID,
    val name: String,
    val county: String,
    val town: String,
    val addressLine: String?,
    val unitCount: Int,
    val createdAt: Instant
)

class PropertyRepository(private val dataSource: DataSource) {
    fun listByOwner(ownerId: UUID): List<PropertyRecord> {
        val sql = """
            SELECT p.id, p.owner_id, p.name, p.county, p.town, p.address_line, p.created_at,
                   COUNT(u.id)::INT AS unit_count
            FROM properties p
            LEFT JOIN units u ON u.property_id = p.id
            WHERE p.owner_id = ?
            GROUP BY p.id, p.owner_id, p.name, p.county, p.town, p.address_line, p.created_at
            ORDER BY p.created_at DESC, p.name ASC
        """.trimIndent()

        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setObject(1, ownerId)
                stmt.executeQuery().use { rs ->
                    val results = mutableListOf<PropertyRecord>()
                    while (rs.next()) {
                        results.add(rs.toPropertyRecord())
                    }
                    return results
                }
            }
        }
    }

    fun findById(propertyId: UUID): PropertyRecord? {
        val sql = """
            SELECT p.id, p.owner_id, p.name, p.county, p.town, p.address_line, p.created_at,
                   COUNT(u.id)::INT AS unit_count
            FROM properties p
            LEFT JOIN units u ON u.property_id = p.id
            WHERE p.id = ?
            GROUP BY p.id, p.owner_id, p.name, p.county, p.town, p.address_line, p.created_at
            LIMIT 1
        """.trimIndent()

        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setObject(1, propertyId)
                stmt.executeQuery().use { rs ->
                    if (!rs.next()) return null
                    return rs.toPropertyRecord()
                }
            }
        }
    }

    fun create(
        ownerId: UUID,
        name: String,
        county: String,
        town: String,
        addressLine: String?
    ): PropertyRecord {
        val id = UUID.randomUUID()
        val sql = """
            INSERT INTO properties (id, owner_id, name, county, town, address_line)
            VALUES (?, ?, ?, ?, ?, ?)
            RETURNING id, owner_id, name, county, town, address_line, created_at, 0::INT AS unit_count
        """.trimIndent()

        dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setObject(1, id)
                stmt.setObject(2, ownerId)
                stmt.setString(3, name)
                stmt.setString(4, county)
                stmt.setString(5, town)
                stmt.setString(6, addressLine)
                stmt.executeQuery().use { rs ->
                    rs.next()
                    return rs.toPropertyRecord()
                }
            }
        }
    }

    fun update(
        propertyId: UUID,
        ownerId: UUID,
        name: String,
        county: String,
        town: String,
        addressLine: String?
    ): PropertyRecord? {
        val sql = """
            UPDATE properties
            SET name = ?, county = ?, town = ?, address_line = ?, updated_at = NOW()
            WHERE id = ? AND owner_id = ?
            RETURNING id, owner_id, name, county, town, address_line, created_at
        """.trimIndent()

        val updated = dataSource.connection.use { conn ->
            conn.prepareStatement(sql).use { stmt ->
                stmt.setString(1, name)
                stmt.setString(2, county)
                stmt.setString(3, town)
                stmt.setString(4, addressLine)
                stmt.setObject(5, propertyId)
                stmt.setObject(6, ownerId)
                stmt.executeQuery().use { rs ->
                    if (!rs.next()) null
                    else Triple(
                        rs.getObject("id", UUID::class.java),
                        rs.getObject("owner_id", UUID::class.java),
                        rs.getTimestamp("created_at").toInstant()
                    )
                }
            }
        } ?: return null

        return findById(updated.first)
    }

    private fun java.sql.ResultSet.toPropertyRecord(): PropertyRecord = PropertyRecord(
        id = getObject("id", UUID::class.java),
        ownerId = getObject("owner_id", UUID::class.java),
        name = getString("name"),
        county = getString("county"),
        town = getString("town"),
        addressLine = getString("address_line"),
        unitCount = getInt("unit_count"),
        createdAt = getTimestamp("created_at").toInstant()
    )
}
