package ke.p_pay.auth

import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import org.slf4j.LoggerFactory

@Serializable
private data class ResendSendEmailRequest(
    val from: String,
    val to: List<String>,
    val subject: String,
    val html: String,
    val text: String
)

class ResendEmailClient(
    private val apiKey: String,
    private val fromAddress: String = "P-Pay <noreply@opinionplus.online>",
    private val endpointUrl: String = "https://api.resend.com/emails"
) {
    private val logger = LoggerFactory.getLogger("ResendEmailClient")
    private val json = Json { ignoreUnknownKeys = true }
    private val httpClient: HttpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(15))
        .build()

    suspend fun sendOtpEmail(
        recipientEmail: String,
        code: String,
        ttlMinutes: Int = 5,
        isResend: Boolean = false
    ) {
        val cleanedEmail = recipientEmail.trim()
        require(cleanedEmail.isNotBlank()) { "Recipient email must not be blank" }

        if (apiKey.isBlank()) {
            logger.warn("RESEND_API_KEY is blank; skipping live email dispatch for ${maskEmail(cleanedEmail)}")
            return
        }

        val actionLabel = if (isResend) "resent" else "verification"
        val subject = if (isResend) {
            "Your new P-Pay verification code: $code"
        } else {
            "Your P-Pay verification code: $code"
        }

        val textBody = """
            Your P-Pay $actionLabel code is $code.
            It expires in $ttlMinutes minutes.

            If you did not request this code, ignore this email.
        """.trimIndent()

        val htmlBody = """
            <div style="font-family: Arial, sans-serif; line-height: 1.5; color: #111827;">
              <h2 style="margin-bottom: 8px;">P-Pay Verification Code</h2>
              <p>Use the code below to complete your ${if (isResend) "resent " else ""}verification. It expires in <strong>$ttlMinutes minutes</strong>.</p>
              <div style="font-size: 28px; font-weight: bold; letter-spacing: 6px; padding: 12px 16px; background: #f3f4f6; display: inline-block; border-radius: 6px; margin: 8px 0;">
                $code
              </div>
              <p style="font-size: 12px; color: #6b7280; margin-top: 16px;">If you did not request this code, you can safely ignore this email.</p>
            </div>
        """.trimIndent()

        val payload = json.encodeToString(
            ResendSendEmailRequest(
                from = fromAddress.trim(),
                to = listOf(cleanedEmail),
                subject = subject,
                html = htmlBody,
                text = textBody
            )
        )

        val request = HttpRequest.newBuilder()
            .uri(URI.create(endpointUrl.trim()))
            .timeout(Duration.ofSeconds(20))
            .header("Authorization", "Bearer ${apiKey.trim()}")
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(payload))
            .build()

        val response = httpClient.sendAsync(request, HttpResponse.BodyHandlers.ofString()).get()
        val statusCode = response.statusCode()
        val rawBody = response.body()

        if (statusCode !in 200..299) {
            val apiError = parseResendError(rawBody) ?: "HTTP $statusCode"
            logger.error("Resend OTP email failed for ${maskEmail(cleanedEmail)}: $apiError | raw=$rawBody")
            throw IllegalStateException("Failed to send verification email: $apiError")
        }

        logger.info("Resend OTP email sent for ${maskEmail(cleanedEmail)} (HTTP $statusCode): $rawBody")
    }

    private fun parseResendError(rawBody: String): String? {
        val obj = runCatching { json.parseToJsonElement(rawBody) as? JsonObject }.getOrNull() ?: return null
        val message = (obj["message"] as? JsonPrimitive)?.contentOrNull
        val name = (obj["name"] as? JsonPrimitive)?.contentOrNull
        return when {
            message != null && name != null -> "$name: $message"
            message != null -> message
            name != null -> name
            else -> null
        }
    }

    private fun maskEmail(email: String): String {
        val parts = email.split("@", limit = 2)
        if (parts.size != 2) return "***"
        val userPrefix = parts[0].take(2)
        return "$userPrefix***@${parts[1]}"
    }
}
