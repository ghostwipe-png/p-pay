package ke.p_pay.plugins

import io.ktor.server.application.Application
import io.ktor.server.routing.Route
import io.ktor.server.routing.route
import io.ktor.server.routing.routing

fun Application.configureRouting(
    registerRoutes: Route.() -> Unit
) {
    routing {
        route("/api/v1") {
            registerRoutes()
        }
    }
}
