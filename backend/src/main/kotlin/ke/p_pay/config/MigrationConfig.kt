package ke.p_pay.config

import java.net.URI
import org.flywaydb.core.Flyway

object MigrationConfig {
    fun runMigrations(
        directUrl: String,
        directUser: String? = null,
        directPassword: String? = null,
        includeDevSeed: Boolean = false
    ) {
        val normalizedUrl = enforceStrictNeonTls(directUrl)
        val credentials = extractCredentials(normalizedUrl, directUser, directPassword)

        val locations = if (includeDevSeed) {
            arrayOf("classpath:db/migration")
        } else {
            arrayOf("classpath:db/migration")
        }

        val flyway = Flyway.configure()
            .dataSource(normalizedUrl, credentials.username, credentials.password)
            .locations(*locations)
            .cleanDisabled(true)
            .load()

        flyway.migrate()
    }

    internal fun enforceStrictNeonTls(rawUrl: String): String {
        require(rawUrl.isNotBlank()) { "DATABASE_DIRECT_URL must not be blank" }
        require(!rawUrl.contains("sslmode=require", ignoreCase = true)) {
            "sslmode=require is forbidden; use sslmode=verify-full and channel_binding=require"
        }
        require(rawUrl.contains("sslmode=verify-full", ignoreCase = true)) {
            "DATABASE_DIRECT_URL must include sslmode=verify-full"
        }
        require(rawUrl.contains("channel_binding=require", ignoreCase = true)) {
            "DATABASE_DIRECT_URL must include channel_binding=require"
        }
        return rawUrl.replaceFirst(Regex("^postgres://"), "jdbc:postgresql://")
            .let { if (it.startsWith("postgresql://")) "jdbc:$it" else it }
    }

    private data class DbCredentials(val username: String, val password: String)

    private fun extractCredentials(
        jdbcUrl: String,
        explicitUser: String?,
        explicitPassword: String?
    ): DbCredentials {
        if (!explicitUser.isNullOrBlank() && explicitPassword != null) {
            return DbCredentials(explicitUser, explicitPassword)
        }
        val uriPart = jdbcUrl.removePrefix("jdbc:")
        val uri = URI.create(uriPart)
        val userInfo = uri.userInfo ?: ""
        val parts = userInfo.split(":", limit = 2)
        val user = explicitUser?.takeIf { it.isNotBlank() } ?: parts.getOrElse(0) { "" }
        val pass = explicitPassword ?: parts.getOrElse(1) { "" }
        require(user.isNotBlank()) { "Database username is required for migrations" }
        return DbCredentials(user, pass)
    }
}
