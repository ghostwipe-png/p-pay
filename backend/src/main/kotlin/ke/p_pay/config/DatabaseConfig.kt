package ke.p_pay.config

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import java.net.URI
import javax.sql.DataSource
import org.jetbrains.exposed.sql.Database

object DatabaseConfig {
    fun createPooledDataSource(config: AppConfig): HikariDataSource {
        require(config.databasePooledUrl.contains("-pooler")) {
            "Runtime database connection must use Neon pooled endpoint (-pooler)"
        }
        val jdbcUrl = normalizeAndValidateNeonUrl(config.databasePooledUrl)
        val (user, pass) = extractCredentials(jdbcUrl)

        val hikariConfig = HikariConfig().apply {
            this.jdbcUrl = stripUserInfoFromJdbcUrl(jdbcUrl)
            username = user
            password = pass
            driverClassName = "org.postgresql.Driver"
            maximumPoolSize = config.dbPoolMaxSize.coerceIn(1, 10)
            minimumIdle = 1
            connectionTimeout = 10_000
            idleTimeout = 300_000
            maxLifetime = 1_800_000
            poolName = "p-pay-neon-pool"
            addDataSourceProperty("sslmode", "verify-full")
            addDataSourceProperty("channelBinding", "require")
            addDataSourceProperty("sslfactory", "org.postgresql.ssl.DefaultJavaSSLFactory")
        }

        return HikariDataSource(hikariConfig)
    }

    fun connectExposed(dataSource: DataSource): Database =
        Database.connect(dataSource)

    internal fun normalizeAndValidateNeonUrl(rawUrl: String): String {
        require(rawUrl.isNotBlank()) { "Database URL must not be blank" }
        require(!rawUrl.contains("sslmode=require", ignoreCase = true)) {
            "sslmode=require is forbidden; sslmode=verify-full is required"
        }
        require(rawUrl.contains("sslmode=verify-full", ignoreCase = true)) {
            "Database URL must specify sslmode=verify-full"
        }
        require(rawUrl.contains("channel_binding=require", ignoreCase = true)) {
            "Database URL must specify channel_binding=require"
        }

        return when {
            rawUrl.startsWith("jdbc:postgresql://") -> rawUrl
            rawUrl.startsWith("postgresql://") -> "jdbc:$rawUrl"
            rawUrl.startsWith("postgres://") -> "jdbc:postgresql://${rawUrl.removePrefix("postgres://")}"
            else -> throw IllegalArgumentException("Unsupported database URL scheme")
        }
    }

    private fun extractCredentials(jdbcUrl: String): Pair<String, String> {
        val uri = URI.create(jdbcUrl.removePrefix("jdbc:"))
        val rawUserInfo = uri.userInfo ?: return "" to ""
        val parts = rawUserInfo.split(":", limit = 2)
        return parts.getOrElse(0) { "" } to parts.getOrElse(1) { "" }
    }

    private fun stripUserInfoFromJdbcUrl(jdbcUrl: String): String {
        val uriPart = jdbcUrl.removePrefix("jdbc:")
        val uri = URI.create(uriPart)
        val cleanUri = URI(
            uri.scheme,
            null,
            uri.host,
            uri.port,
            uri.rawPath,
            uri.rawQuery,
            uri.rawFragment
        )
        return "jdbc:$cleanUri"
    }
}
