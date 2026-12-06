package ke.p_pay.units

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
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import java.util.UUID
import ke.p_pay.common.UnauthorizedException
import ke.p_pay.common.ValidationException

fun Route.unitRoutes(unitService: UnitService) {
    authenticate("auth-jwt") {
        route("/properties/{propertyId}/units") {
            get {
                val (actorId, actorRole) = call.requireActorIdentity()
                val propertyId = call.requirePathUuid("propertyId")
                val response = unitService.listUnits(propertyId, actorId, actorRole)
                call.respond(HttpStatusCode.OK, response)
            }

            post {
                val (actorId, actorRole) = call.requireActorIdentity()
                val propertyId = call.requirePathUuid("propertyId")
                val request = call.receive<CreateUnitRequest>()
                val response = unitService.createUnit(propertyId, actorId, actorRole, request)
                call.respond(HttpStatusCode.Created, response)
            }

            get("/{unitId}") {
                val (actorId, actorRole) = call.requireActorIdentity()
                val propertyId = call.requirePathUuid("propertyId")
                val unitId = call.requirePathUuid("unitId")
                val response = unitService.getUnit(propertyId, unitId, actorId, actorRole)
                call.respond(HttpStatusCode.OK, response)
            }

            put("/{unitId}") {
                val (actorId, actorRole) = call.requireActorIdentity()
                val propertyId = call.requirePathUuid("propertyId")
                val unitId = call.requirePathUuid("unitId")
                val request = call.receive<UpdateUnitRequest>()
                val response = unitService.updateUnit(propertyId, unitId, actorId, actorRole, request)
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
