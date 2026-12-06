package ke.p_pay.notifications

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.principal
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import java.util.UUID
import ke.p_pay.common.UnauthorizedException

fun Route.notificationRoutes(notificationService: NotificationService) {
    authenticate("auth-jwt") {
        route("/notifications") {
            get {
                val (actorId, _) = call.requireActorIdentity()
                val response = notificationService.listNotifications(actorId)
                call.respond(HttpStatusCode.OK, response)
            }

            post("/send") {
                val (actorId, actorRole) = call.requireActorIdentity()
                val request = call.receive<SendNotificationRequest>()
                val response = notificationService.sendNotification(actorId, actorRole, request)
                call.respond(HttpStatusCode.Created, response)
            }
        }

        get("/reports/arrears") {
            val (actorId, actorRole) = call.requireActorIdentity()
            val response = notificationService.getArrearsReport(actorId, actorRole)
            call.respond(HttpStatusCode.OK, response)
        }
    }
}

private fun ApplicationCall.requireActorIdentity(): Pair<UUID, String> {
    val principal = principal<JWTPrincipal>()
        ?: throw UnauthorizedException("Missing authentication principal")
    val subject = principal.payload.subject
        ?: throw UnauthorizedException("Missing subject claim")
    val role = principal.payload.getClaim("role").asString()
        ?: throw UnauthorizedException("Missing role claim")
    val userId = try {
        UUID.fromString(subject)
    } catch (_: IllegalArgumentException) {
        throw UnauthorizedException("Invalid subject claim")
    }
    return userId to role
}
