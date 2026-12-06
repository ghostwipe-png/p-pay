package ke.p_pay.plugins

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCallPipeline
import io.ktor.server.application.call
import io.ktor.server.application.install
import io.ktor.server.plugins.ratelimit.RateLimit
import io.ktor.server.plugins.ratelimit.RateLimitName
import io.ktor.server.request.header
import io.ktor.server.response.respond
import ke.p_pay.common.ApiErrorResponse
import ke.p_pay.config.AppConfig
import kotlin.time.Duration.Companion.minutes

val OtpRateLimit = RateLimitName("otp-rate-limit")
val PaymentInitRateLimit = RateLimitName("payment-init-rate-limit")

fun Application.configureRateLimit(config: AppConfig) {
    install(RateLimit) {
        register(OtpRateLimit) {
            rateLimiter(limit = config.otpRateLimitPerWindow, refillPeriod = 1.minutes)
            requestKey { call ->
                call.request.header("X-Forwarded-For")?.split(",")?.firstOrNull()?.trim()
                    ?: call.request.local.remoteHost
            }
        }

        register(PaymentInitRateLimit) {
            rateLimiter(limit = config.paymentInitRateLimitPerWindow, refillPeriod = 1.minutes)
            requestKey { call ->
                call.request.header("X-Forwarded-For")?.split(",")?.firstOrNull()?.trim()
                    ?: call.request.local.remoteHost
            }
        }
    }

    intercept(ApplicationCallPipeline.Plugins) {
        if (call.response.status() == HttpStatusCode.TooManyRequests) {
            call.respond(
                HttpStatusCode.TooManyRequests,
                ApiErrorResponse(
                    error = "rate_limit_exceeded",
                    message = "Too many requests. Please wait before retrying."
                )
            )
            finish()
        }
    }
}
