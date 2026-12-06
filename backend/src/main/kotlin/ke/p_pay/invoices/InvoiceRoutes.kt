package ke.p_pay.invoices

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
import ke.p_pay.common.ValidationException

fun Route.invoiceRoutes(invoiceService: InvoiceService) {
    authenticate("auth-jwt") {
        route("/invoices") {
            get {
                val (actorId, actorRole) = call.requireActorIdentity()
                val response = invoiceService.listInvoices(actorId, actorRole)
                call.respond(HttpStatusCode.OK, response)
            }

            post {
                val (actorId, actorRole) = call.requireActorIdentity()
                val request = call.receive<CreateInvoiceRequest>()
                val response = invoiceService.createInvoice(actorId, actorRole, request)
                call.respond(HttpStatusCode.Created, response)
            }

            get("/{invoiceId}") {
                val (actorId, actorRole) = call.requireActorIdentity()
                val invoiceId = call.requirePathUuid("invoiceId")
                val response = invoiceService.getInvoice(invoiceId, actorId, actorRole)
                call.respond(HttpStatusCode.OK, response)
            }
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

private fun ApplicationCall.requirePathUuid(name: String): UUID {
    val raw = parameters[name]?.trim()
        ?: throw ValidationException("Missing path parameter: $name")
    return try {
        UUID.fromString(raw)
    } catch (_: IllegalArgumentException) {
        throw ValidationException("Invalid UUID format for parameter: $name")
    }
}
