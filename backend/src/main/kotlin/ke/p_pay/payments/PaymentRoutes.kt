package ke.p_pay.payments

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.principal
import io.ktor.server.plugins.ratelimit.rateLimit
import io.ktor.server.request.header
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import java.util.UUID
import ke.p_pay.common.UnauthorizedException
import ke.p_pay.common.ValidationException
import ke.p_pay.plugins.PaymentInitRateLimit

fun Route.paymentRoutes(paymentService: PaymentService) {
    authenticate("auth-jwt") {
        route("/payments") {
            get {
                val (actorId, actorRole) = call.requireActorIdentity()
                val response = paymentService.listPayments(actorId, actorRole)
                call.respond(HttpStatusCode.OK, response)
            }

            rateLimit(PaymentInitRateLimit) {
                post("/initiate") {
                    val (actorId, actorRole) = call.requireActorIdentity()
                    val request = call.receive<InitiatePaymentRequest>()
                    val response = paymentService.initiatePayment(actorId, actorRole, request)
                    call.respond(HttpStatusCode.Created, response)
                }
            }

            get("/{paymentId}") {
                val (actorId, actorRole) = call.requireActorIdentity()
                val paymentId = call.requirePathUuid("paymentId")
                val response = paymentService.getPayment(paymentId, actorId, actorRole)
                call.respond(HttpStatusCode.OK, response)
            }
        }
    }

    route("/webhooks/paystack") {
        post {
            val rawBytes = call.receive<ByteArray>()
            val signature = call.request.header("x-paystack-signature")
            val ack = paymentService.handlePaystackWebhook(rawBytes, signature)
            call.respond(HttpStatusCode.OK, ack)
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