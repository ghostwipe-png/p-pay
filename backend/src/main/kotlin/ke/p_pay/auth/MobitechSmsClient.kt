package ke.p_pay.auth

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import org.slf4j.LoggerFactory

@Serializable
private data class MobitechSendSmsRequest(
    val mobile: String,
    val message: String,
    @SerialName("sender_name") val senderName: String,
    @SerialName("service_id") val serviceId: Int = 0
)

class MobitechSmsClient(
    private val apiKey: String,
    private val senderId: String = "FULL_CIRCLE",
    private val serviceId: Int = 0,
    private val endpointUrl: String = "https://textapi.mobitechtechnologies.com/sms/sendsms"
) {
    private val logger = LoggerFactory.getLogger("MobitechSmsClient")
    private val json = Json { ignoreUnknownKeys = true }
    private val client = HttpClient(CIO) {
        install(ContentNegotiation) {
            json(json)
        }
    }

    suspend fun sendOtpSms(e164Phone: String, code: String, ttlMinutes: Int = 5) {
        if (apiKey.isBlank()) {
            logger.warn("MOBITECH_API_KEY is blank; skipping live SMS dispatch")
            return
        }

        val recipient = e164Phone.removePrefix("+")
        val bodyText = "Your P-Pay verification code is $code. It expires in $ttlMinutes minutes."

        val response = client.post(endpointUrl) {
            header("h_api_key", apiKey.trim())
            contentType(ContentType.Application.Json)
            setBody(
                MobitechSendSmsRequest(
                    mobile = recipient,
                    message = bodyText,
                    senderName = senderId.trim(),
                    serviceId = serviceId
                )
            )
        }

        val rawBody = response.bodyAsText()
        if (!response.status.isSuccess()) {
            logger.error("Mobitech SMS failed with HTTP ${response.status.value}: $rawBody")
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

        val statusCode = (rootObj["status_code"] as? JsonPrimitive)?.intOrNull
            ?: (rootObj["statusCode"] as? JsonPrimitive)?.intOrNull
            ?: (rootObj["code"] as? JsonPrimitive)?.intOrNull

        val statusDesc = (rootObj["status_desc"] as? JsonPrimitive)?.contentOrNull
            ?: (rootObj["message"] as? JsonPrimitive)?.contentOrNull
            ?: (rootObj["description"] as? JsonPrimitive)?.contentOrNull

        // Mobitech returns HTTP 200 even on application-level errors (e.g., status_code != 1000 / 200)
        if (statusCode != null && statusCode !in setOf(1000, 200, 0)) {
            return statusDesc ?: "Gateway status_code=$statusCode"
        }

        return null
    }
}
