package ke.p_pay.users

import io.ktor.http.HttpStatusCode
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

fun Route.userRoutes(userService: UserService) {
    authenticate("auth-jwt") {
        route("/users") {
            get("/me") {
                val userId = call.requireSubjectUserId()
                val profile = userService.getProfile(userId)
                call.respond(HttpStatusCode.OK, profile)
            }

            put("/me") {
                val userId = call.requireSubjectUserId()
                val request = call.receive<UpdateProfileRequest>()
                val profile = userService.updateProfile(userId, request)
                call.respond(HttpStatusCode.OK, profile)
            }

            post("/me/fcm-token") {
                val userId = call.requireSubjectUserId()
                val request = call.receive<RegisterFcmTokenRequest>()
                val profile = userService.registerFcmToken(userId, request)
                call.respond(HttpStatusCode.OK, profile)
            }
        }
    }
}

private fun io.ktor.server.application.ApplicationCall.requireSubjectUserId(): UUID {
    val principal = principal<JWTPrincipal>()
        ?: throw UnauthorizedException("Missing authentication principal")
    val subject = principal.payload.subject
        ?: throw UnauthorizedException("Missing subject claim")
    return try {
        UUID.fromString(subject)
    } catch (_: IllegalArgumentException) {
        throw UnauthorizedException("Invalid subject claim")
    }
}
