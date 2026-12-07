package ke.p_pay.auth

import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import org.slf4j.LoggerFactory

@Serializable
private data class MobitechSendSmsRequest(
    val mobile: String,
    @SerialName("response_type") val responseType: String = "json",
    @SerialName("sender_name") val senderName: String,
    @SerialName("service_id") val serviceId: Int = 0,
    val message: String
)

class MobitechSmsClient(
    private val apiKey: String,
    private val senderId: String = "FULL_CIRCLE",
    private val serviceId: Int = 0,
    private val endpointUrl: String = "https://app.mobitechtechnologies.com/sms/sendsms"
) {
    private val logger = LoggerFactory.getLogger("MobitechSmsClient")
    private val json = Json { ignoreUnknownKeys = true }
    private val httpClient: HttpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(15))
        .build()

    suspend fun sendOtpSms(e164Phone: String, code: String, ttlMinutes: Int = 5) {
        if (apiKey.isBlank()) {
            logger.warn("MOBITECH_API_KEY is blank; skipping live SMS dispatch")
            return
        }

        val bodyText = "Your P-Pay verification code is $code. It expires in $ttlMinutes minutes."
        val payload = json.encodeToString(
            MobitechSendSmsRequest(
                mobile = e164Phone,
                responseType = "json",
                senderName = senderId.trim(),
                serviceId = serviceId,
                message = bodyText
            )
        )

        val request = HttpRequest.newBuilder()
            .uri(URI.create(endpointUrl.trim()))
            .timeout(Duration.ofSeconds(20))
            .header("h_api_key", apiKey.trim())
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(payload))
            .build()

        val response = httpClient.sendAsync(request, HttpResponse.BodyHandlers.ofString()).get()
        val statusCodeHttp = response.statusCode()
        val rawBody = response.body()

        if (statusCodeHttp !in 200..299) {
            logger.error("Mobitech SMS failed with HTTP $statusCodeHttp: $rawBody")
            throw IllegalStateException("Failed to send verification SMS")
        }

        val gatewayError = parseGatewayError(rawBody)
        if (gatewayError != null) {
            logger.error("Mobitech SMS rejected for ${e164Phone.take(6)}***: $gatewayError | raw=$rawBody")
            throw IllegalStateException("Failed to send verification SMS: $gatewayError")
        }

        logger.info("Mobitech SMS response for ${e164Phone.take(6)}***: $rawBody")
    }

    private fun parseGatewayError(rawBody: String): String? {
        val parsed = runCatching { json.parseToJsonElement(rawBody) }.getOrNull() ?: return null
        val rootObj: JsonObject = when (parsed) {
            is JsonObject -> parsed
            is JsonArray -> parsed.firstOrNull() as? JsonObject ?: return null
            else -> return null
        }

        val statusCode = (rootObj["status_code"] as? JsonPrimitive)?.contentOrNull?.toIntOrNull()
            ?: (rootObj["statusCode"] as? JsonPrimitive)?.contentOrNull?.toIntOrNull()
            ?: (rootObj["code"] as? JsonPrimitive)?.contentOrNull?.toIntOrNull()

        val statusDesc = (rootObj["status_desc"] as? JsonPrimitive)?.contentOrNull
            ?: (rootObj["message"] as? JsonPrimitive)?.contentOrNull
            ?: (rootObj["description"] as? JsonPrimitive)?.contentOrNull

        if (statusCode != null && statusCode !in setOf(1000, 200, 0)) {
            return "$statusCode - ${statusDesc ?: "Gateway error"}"
        }

        return null
    }
}
