package ke.p_pay.plugins

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.response.respond
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import javax.sql.DataSource
import kotlinx.serialization.Serializable

@Serializable
data class HealthStatusResponse(
    val status: String,
    val database: String
)

fun Application.configureHealthCheck(dataSource: DataSource) {
    routing {
        get("/health") {
            val dbHealthy = try {
                dataSource.connection.use { conn ->
                    conn.isValid(2)
                }
            } catch (_: Exception) {
                false
            }

            if (dbHealthy) {
                call.respond(
                    HttpStatusCode.OK,
                    HealthStatusResponse(status = "ok", database = "up")
                )
            } else {
                call.respond(
                    HttpStatusCode.ServiceUnavailable,
                    HealthStatusResponse(status = "degraded", database = "down")
                )
            }
        }
    }
}
