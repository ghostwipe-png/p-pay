package ke.p_pay.android.network

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.HttpResponseValidator
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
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
    private val baseUrl: String = BuildConfig.API_BASE_URL
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    private val refreshMutex = Mutex()

    private val httpClient = HttpClient(OkHttp) {
        engine {
            config {
                connectTimeout(15, TimeUnit.SECONDS)
                readTimeout(30, TimeUnit.SECONDS)
                writeTimeout(30, TimeUnit.SECONDS)
            }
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
                            json.decodeFromString(ApiErrorResponse.serializer(), raw).message
                                ?: json.decodeFromString(ApiErrorResponse.serializer(), raw).error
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
                    is IOException -> throw ApiException.Network(cause = cause)
                    else -> throw ApiException.Server(cause.message ?: "Unexpected error", 500, cause)
                }
            }
        }
    }

    suspend fun requestOtp(phone: String, role: String? = null): RequestOtpResponse =
        httpClient.post("auth/request-otp") {
            setBody(RequestOtpRequest(phone = phone, role = role))
        }.body()

    suspend fun verifyOtp(phone: String, code: String): AuthTokenResponse {
        val auth = httpClient.post("auth/verify-otp") {
            setBody(VerifyOtpRequest(phone = phone, code = code))
        }.body<AuthTokenResponse>()

        tokenStore.saveSession(
            SessionTokens(
                accessToken = auth.accessToken,
                refreshToken = auth.refreshToken,
                userId = auth.user.id,
                role = auth.user.role,
                phoneE164 = auth.user.phoneE164
            )
        )
        return auth
    }

    suspend fun refreshSessionIfNeeded(): Boolean = refreshMutex.withLock {
        val current = tokenStore.currentSession() ?: return@withLock false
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
                    phoneE164 = refreshed.user.phoneE164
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
        authenticatedPut("users/me/fcm-token", UpdateFcmTokenRequest(fcmToken = fcmToken))

    suspend fun listProperties(): PropertyListResponse = authenticatedGet("properties")

    suspend fun createProperty(request: CreatePropertyRequest): PropertyDto =
        authenticatedPost("properties", request)

    suspend fun listUnits(propertyId: String? = null): UnitListResponse {
        val path = if (!propertyId.isNullOrBlank()) "units?propertyId=$propertyId" else "units"
        return authenticatedGet(path)
    }

    suspend fun createUnit(request: CreateUnitRequest): UnitDto =
        authenticatedPost("units", request)

    suspend fun listLeases(): LeaseListResponse = authenticatedGet("leases")

    suspend fun createLease(request: CreateLeaseRequest): LeaseDto =
        authenticatedPost("leases", request)

    suspend fun listInvoices(leaseId: String? = null): InvoiceListResponse {
        val path = if (!leaseId.isNullOrBlank()) "invoices?leaseId=$leaseId" else "invoices"
        return authenticatedGet(path)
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

    private suspend inline fun <reified T> authenticatedGet(path: String): T =
        executeWithAutoRefresh { token ->
            httpClient.get(path) {
                bearerAuth(token)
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
            val refreshed = refreshSessionIfNeeded()
            if (!refreshed) {
                throw ApiException.Unauthorized()
            }
            val nextSession = tokenStore.currentSession() ?: throw ApiException.Unauthorized()
            block(nextSession.accessToken)
        }
    }
}
