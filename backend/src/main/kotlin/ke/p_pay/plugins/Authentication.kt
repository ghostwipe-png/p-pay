package ke.p_pay.plugins

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.jwt.jwt
import io.ktor.server.response.respond
import ke.p_pay.common.ApiErrorResponse
import ke.p_pay.config.AppConfig
import ke.p_pay.config.RsaKeyPair

fun Application.configureAuthentication(config: AppConfig, keyPair: RsaKeyPair) {
    val algorithm = Algorithm.RSA256(keyPair.publicKey, keyPair.privateKey)
    val verifier = JWT.require(algorithm)
        .withIssuer(config.jwtIssuer)
        .withAudience(config.jwtAudience)
        .build()

    install(Authentication) {
        jwt("auth-jwt") {
            verifier(verifier)
            validate { credential ->
                val userId = credential.payload.getClaim("sub").asString()
                val role = credential.payload.getClaim("role").asString()
                val tokenType = credential.payload.getClaim("type").asString()
                if (!userId.isNullOrBlank() && !role.isNullOrBlank() && tokenType == "access") {
                    JWTPrincipal(credential.payload)
                } else {
                    null
                }
            }
            challenge { _, _ ->
                call.respond(
                    HttpStatusCode.Unauthorized,
                    ApiErrorResponse(
                        error = "unauthorized",
                        message = "Missing, invalid, or expired access token"
                    )
                )
            }
        }
    }
}
