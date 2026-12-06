package ke.p_pay.plugins

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.response.respond
import ke.p_pay.common.ApiErrorResponse
import ke.p_pay.common.AppException
import ke.p_pay.common.ConflictException
import ke.p_pay.common.ForbiddenException
import ke.p_pay.common.NotFoundException
import ke.p_pay.common.UnauthorizedException
import ke.p_pay.common.ValidationException
import org.slf4j.LoggerFactory

fun Application.configureStatusPages() {
    val logger = LoggerFactory.getLogger("StatusPages")

    install(StatusPages) {
        exception<ValidationException> { call, cause ->
            call.respond(
                HttpStatusCode.BadRequest,
                ApiErrorResponse(
                    error = "validation_error",
                    message = cause.message ?: "Invalid request payload"
                )
            )
        }

        exception<BadRequestException> { call, cause ->
            call.respond(
                HttpStatusCode.BadRequest,
                ApiErrorResponse(
                    error = "bad_request",
                    message = cause.message ?: "Malformed request"
                )
            )
        }

        exception<UnauthorizedException> { call, cause ->
            call.respond(
                HttpStatusCode.Unauthorized,
                ApiErrorResponse(
                    error = "unauthorized",
                    message = cause.message ?: "Authentication required"
                )
            )
        }

        exception<ForbiddenException> { call, cause ->
            call.respond(
                HttpStatusCode.Forbidden,
                ApiErrorResponse(
                    error = "forbidden",
                    message = cause.message ?: "Access denied"
                )
            )
        }

        exception<NotFoundException> { call, cause ->
            call.respond(
                HttpStatusCode.NotFound,
                ApiErrorResponse(
                    error = "not_found",
                    message = cause.message ?: "Requested resource was not found"
                )
            )
        }

        exception<ConflictException> { call, cause ->
            call.respond(
                HttpStatusCode.Conflict,
                ApiErrorResponse(
                    error = "conflict",
                    message = cause.message ?: "Resource state conflict"
                )
            )
        }

        exception<AppException> { call, cause ->
            logger.warn("Unhandled domain exception: ${cause.message}", cause)
            call.respond(
                HttpStatusCode.InternalServerError,
                ApiErrorResponse(
                    error = "internal_error",
                    message = "An unexpected error occurred"
                )
            )
        }

        exception<Throwable> { call, cause ->
            logger.error("Unhandled server error: ${cause.message}", cause)
            call.respond(
                HttpStatusCode.InternalServerError,
                ApiErrorResponse(
                    error = "internal_error",
                    message = "An unexpected error occurred"
                )
            )
        }
    }
}
