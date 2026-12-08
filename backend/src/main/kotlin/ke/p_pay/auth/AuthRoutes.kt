package ke.p_pay.auth

import io.ktor.http.HttpStatusCode
import io.ktor.server.plugins.ratelimit.rateLimit
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import ke.p_pay.plugins.OtpRateLimit

fun Route.authRoutes(authService: AuthService) {
    route("/auth") {
        rateLimit(OtpRateLimit) {
            post("/otp/request") {
                val request = call.receive<RequestOtpRequest>()
                val response = authService.requestOtp(request, isResend = false)
                call.respond(HttpStatusCode.Accepted, response)
            }

            post("/otp/resend") {
                val request = call.receive<RequestOtpRequest>()
                val response = authService.requestOtp(request, isResend = true)
                call.respond(HttpStatusCode.Accepted, response)
            }
        }

        post("/otp/verify") {
            val request = call.receive<VerifyOtpRequest>()
            val tokens = authService.verifyOtp(request)
            call.respond(HttpStatusCode.OK, tokens)
        }

        post("/refresh") {
            val request = call.receive<RefreshTokenRequest>()
            val tokens = authService.refreshSession(request)
            call.respond(HttpStatusCode.OK, tokens)
        }

        post("/logout") {
            val request = call.receive<LogoutRequest>()
            authService.logout(request)
            call.respond(HttpStatusCode.NoContent)
        }
    }
}
