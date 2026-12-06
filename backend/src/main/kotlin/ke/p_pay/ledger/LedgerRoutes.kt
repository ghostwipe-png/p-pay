package ke.p_pay.ledger

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.principal
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.route
import java.util.UUID
import ke.p_pay.common.UnauthorizedException
import ke.p_pay.common.ValidationException

fun Route.ledgerRoutes(ledgerService: LedgerService) {
    authenticate("auth-jwt") {
        route("/leases/{leaseId}/ledger") {
            get {
                val (actorId, actorRole) = call.requireActorIdentity()
                val leaseId = call.requirePathUuid("leaseId")
                val summary = ledgerService.getLeaseLedger(leaseId, actorId, actorRole)
                call.respond(HttpStatusCode.OK, summary)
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
