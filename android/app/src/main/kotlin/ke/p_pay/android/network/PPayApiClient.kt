package ke.p_pay.android.network

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.HttpResponseValidator
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.ServerResponseException
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import java.io.IOException
import java.util.concurrent.TimeUnit
import ke.p_pay.android.BuildConfig
import ke.p_pay.android.auth.SessionTokens
import ke.p_pay.android.auth.TokenStore
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json

sealed class ApiException(
    message: String,
    val statusCode: Int? = null,
    cause: Throwable? = null
) : Exception(message, cause) {
    class Unauthorized(message: String = "Session expired. Please sign in again.") :
        ApiException(message, HttpStatusCode.Unauthorized.value)

    class Forbidden(message: String = "You are not permitted to perform this action.") :
        ApiException(message, HttpStatusCode.Forbidden.value)

    class Validation(message: String, status: Int = HttpStatusCode.BadRequest.value) :
        ApiException(message, status)

    class Server(message: String, status: Int, cause: Throwable? = null) :
        ApiException(message, status, cause)

    class Network(message: String = "Network connection unavailable.", cause: Throwable? = null) :
        ApiException(message, null, cause)
}

class PPayApiClient(
    private val tokenStore: TokenStore,
    private val baseUrl: String = BuildConfig.API_BASE_URL.ifBlank { "https://p-pay-jmrs.onrender.com/api/v1/" }
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
        coerceInputValues = true
    }

    private val refreshMutex = Mutex()

    private val httpClient = HttpClient(OkHttp) {
        engine {
            config {
                connectTimeout(30, TimeUnit.SECONDS)
                readTimeout(45, TimeUnit.SECONDS)
                writeTimeout(45, TimeUnit.SECONDS)
                retryOnConnectionFailure(true)
            }
        }

        install(HttpTimeout) {
            connectTimeoutMillis = 30_000
            requestTimeoutMillis = 45_000
            socketTimeoutMillis = 45_000
        }

        install(ContentNegotiation) {
            json(json)
        }

        install(Logging) {
            logger = object : Logger {
                override fun log(message: String) {
                    if (BuildConfig.DEBUG) {
                        android.util.Log.d("PPayHttp", message)
                    }
                }
            }
            level = if (BuildConfig.DEBUG) LogLevel.INFO else LogLevel.NONE
        }

        defaultRequest {
            url(baseUrl.trimEnd('/') + "/")
            contentType(ContentType.Application.Json)
        }

        HttpResponseValidator {
            handleResponseExceptionWithRequest { cause, _ ->
                when (cause) {
                    is ApiException -> throw cause
                    is ClientRequestException -> {
                        val code = cause.response.status.value
                        val parsedMessage = runCatching {
                            val raw = cause.response.bodyAsText()
                            val err = json.decodeFromString(ApiErrorResponse.serializer(), raw)
                            err.message ?: err.error
                        }.getOrNull()?.takeIf { it.isNotBlank() }

                        throw when (code) {
                            HttpStatusCode.Unauthorized.value ->
                                ApiException.Unauthorized(parsedMessage ?: "Unauthorized request")
                            HttpStatusCode.Forbidden.value ->
                                ApiException.Forbidden(parsedMessage ?: "Forbidden request")
                            HttpStatusCode.BadRequest.value,
                            HttpStatusCode.Conflict.value,
                            HttpStatusCode.UnprocessableEntity.value ->
                                ApiException.Validation(parsedMessage ?: "Invalid request", code)
                            else ->
                                ApiException.Server(parsedMessage ?: "Request failed ($code)", code, cause)
                        }
                    }
                    is ServerResponseException -> {
                        val code = cause.response.status.value
                        val parsedMessage = runCatching {
                            val raw = cause.response.bodyAsText()
                            val err = json.decodeFromString(ApiErrorResponse.serializer(), raw)
                            err.message ?: err.error
                        }.getOrNull()?.takeIf { it.isNotBlank() }

                        throw ApiException.Server(
                            parsedMessage ?: "Server error ($code). Please try again.",
                            code,
                            cause
                        )
                    }
                    is IOException -> throw ApiException.Network(cause = cause)
                    else -> throw ApiException.Server(cause.message ?: "Unexpected error", 500, cause)
                }
            }
        }
    }

    suspend fun requestOtp(
        phone: String,
        role: String? = null,
        email: String? = null
    ): RequestOtpResponse =
        httpClient.post("auth/otp/request") {
            setBody(RequestOtpRequest(phone = phone, role = role, email = email))
        }.body()

    suspend fun resendOtp(
        phone: String,
        role: String? = null,
        email: String? = null
    ): RequestOtpResponse =
        httpClient.post("auth/otp/resend") {
            setBody(RequestOtpRequest(phone = phone, role = role, email = email))
        }.body()

    suspend fun verifyOtp(
        phone: String,
        code: String,
        email: String? = null
    ): AuthTokenResponse {
        val auth = httpClient.post("auth/otp/verify") {
            setBody(VerifyOtpRequest(phone = phone, code = code, email = email))
        }.body<AuthTokenResponse>()

        tokenStore.saveSession(
            SessionTokens(
                accessToken = auth.accessToken,
                refreshToken = auth.refreshToken,
                userId = auth.user.id,
                role = auth.user.role,
                phoneE164 = auth.user.resolvedPhone
            )
        )
        return auth
    }

    suspend fun refreshSessionIfNeeded(failedAccessToken: String? = null): Boolean = refreshMutex.withLock {
        val current = tokenStore.currentSession() ?: return@withLock false
        if (failedAccessToken != null && current.accessToken != failedAccessToken) {
            return@withLock true
        }
        return@withLock try {
            val refreshed = httpClient.post("auth/refresh") {
                setBody(RefreshTokenRequest(refreshToken = current.refreshToken))
            }.body<AuthTokenResponse>()

            tokenStore.saveSession(
                SessionTokens(
                    accessToken = refreshed.accessToken,
                    refreshToken = refreshed.refreshToken,
                    userId = refreshed.user.id,
                    role = refreshed.user.role,
                    phoneE164 = refreshed.user.resolvedPhone
                )
            )
            true
        } catch (_: Exception) {
            tokenStore.clearSession()
            false
        }
    }

    suspend fun logout() {
        val current = tokenStore.currentSession()
        if (current != null) {
            runCatching {
                httpClient.post("auth/logout") {
                    bearerAuth(current.accessToken)
                    setBody(LogoutRequest(refreshToken = current.refreshToken))
                }
            }
        }
        tokenStore.clearSession()
    }

    suspend fun getMe(): UserDto = authenticatedGet("users/me")

    suspend fun updateProfile(fullName: String?, email: String?): UserDto =
        authenticatedPut("users/me", UpdateProfileRequest(fullName = fullName, email = email))

    suspend fun updateFcmToken(fcmToken: String): UserDto =
        authenticatedPost("users/me/fcm-token", UpdateFcmTokenRequest(fcmToken = fcmToken))

    suspend fun listProperties(): PropertyListResponse = authenticatedGet("properties")

    suspend fun createProperty(request: CreatePropertyRequest): PropertyDto =
        authenticatedPost("properties", request)

    suspend fun listUnits(propertyId: String? = null): UnitListResponse =
        authenticatedGet("units") {
            if (!propertyId.isNullOrBlank()) {
                parameter("propertyId", propertyId)
            }
        }

    suspend fun createUnit(request: CreateUnitRequest): UnitDto =
        authenticatedPost("units", request)

    suspend fun listLeases(): LeaseListResponse = authenticatedGet("leases")

    suspend fun createLease(request: CreateLeaseRequest): LeaseDto =
        authenticatedPost("leases", request)

    suspend fun listInvoices(leaseId: String? = null): InvoiceListResponse =
        authenticatedGet("invoices") {
            if (!leaseId.isNullOrBlank()) {
                parameter("leaseId", leaseId)
            }
        }

    suspend fun createInvoice(request: CreateInvoiceRequest): InvoiceDto =
        authenticatedPost("invoices", request)

    suspend fun getLedgerStatement(leaseId: String): LedgerStatementResponse =
        authenticatedGet("leases/$leaseId/ledger")

    suspend fun listPayments(): PaymentListResponse = authenticatedGet("payments")

    suspend fun getPayment(paymentId: String): PaymentDto =
        authenticatedGet("payments/$paymentId")

    suspend fun initiatePayment(request: InitiatePaymentRequest): PaymentDto =
        authenticatedPost("payments/initiate", request)

    suspend fun listNotifications(): NotificationListResponse = authenticatedGet("notifications")

    suspend fun sendNotification(request: SendNotificationRequest): NotificationDto =
        authenticatedPost("notifications/send", request)

    suspend fun getArrearsReport(): ArrearsReportDto = authenticatedGet("reports/arrears")

    private suspend inline fun <reified T> authenticatedGet(
        path: String,
        crossinline configure: io.ktor.client.request.HttpRequestBuilder.() -> Unit = {}
    ): T = executeWithAutoRefresh { token ->
        httpClient.get(path) {
            bearerAuth(token)
            configure()
        }.body()
    }

    private suspend inline fun <reified Req, reified Res> authenticatedPost(path: String, bodyPayload: Req): Res =
        executeWithAutoRefresh { token ->
            httpClient.post(path) {
                bearerAuth(token)
                setBody(bodyPayload)
            }.body()
        }

    private suspend inline fun <reified Req, reified Res> authenticatedPut(path: String, bodyPayload: Req): Res =
        executeWithAutoRefresh { token ->
            httpClient.put(path) {
                bearerAuth(token)
                setBody(bodyPayload)
            }.body()
        }

    private suspend inline fun <T> executeWithAutoRefresh(block: (accessToken: String) -> T): T {
        val session = tokenStore.currentSession() ?: throw ApiException.Unauthorized()
        return try {
            block(session.accessToken)
        } catch (ex: ApiException.Unauthorized) {
            val refreshed = refreshSessionIfNeeded(failedAccessToken = session.accessToken)
            if (!refreshed) {
                throw ApiException.Unauthorized(ex.message ?: "Session expired. Please sign in again.")
            }
            val nextSession = tokenStore.currentSession() ?: throw ApiException.Unauthorized()
            block(nextSession.accessToken)
        }
    }
}
