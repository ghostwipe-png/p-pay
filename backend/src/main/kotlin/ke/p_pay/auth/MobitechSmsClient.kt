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
    private val client = HttpClient(CIO) {
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true })
        }
    }

    suspend fun sendOtpSms(e164Phone: String, code: String, ttlMinutes: Int = 5) {
        if (apiKey.isBlank()) {
            logger.warn("MOBITECH_API_KEY is blank; skipping live SMS dispatch")
            return
        }
        // Strip leading '+' if Mobitech expects digits like 2547...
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
        logger.info("Mobitech SMS dispatched for ${e164Phone.take(6)}***")
    }
}
