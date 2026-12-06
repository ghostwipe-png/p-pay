package ke.p_pay.payments

import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.Duration
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import ke.p_pay.common.AppException
import ke.p_pay.common.ValidationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class PaystackChargeInitRequest(
    val email: String,
    val amount: Long,
    val currency: String = "KES",
    val reference: String,
    val callback_url: String? = null,
    val mobile_money: PaystackMobileMoneyPayload? = null
)

@Serializable
data class PaystackMobileMoneyPayload(
    val phone: String,
    val provider: String = "mpesa"
)

@Serializable
data class PaystackChargeInitData(
    val reference: String? = null,
    val status: String? = null,
    val authorization_url: String? = null,
    val display_text: String? = null
)

@Serializable
data class PaystackChargeInitResponse(
    val status: Boolean,
    val message: String? = null,
    val data: PaystackChargeInitData? = null
)

data class PaystackChargeResult(
    val reference: String,
    val status: String,
    val authorizationUrl: String?,
    val displayText: String?
)

class PaystackClient(
    private val baseUrl: String,
    private val secretKey: String,
    private val callbackUrl: String
) {
    private val httpClient: HttpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(10))
        .build()

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun initializeCharge(
        reference: String,
        amountKes: Long,
        phoneE164: String,
        channel: String
    ): PaystackChargeResult {
        require(amountKes > 0L) { "Charge amount must be positive" }

        val normalizedChannel = channel.trim().lowercase()
        val mobileMoneyPayload = when (normalizedChannel) {
            "mobile_money", "mpesa", "" -> PaystackMobileMoneyPayload(
                phone = phoneE164,
                provider = "mpesa"
            )
            "card", "bank" -> null
            else -> throw ValidationException("Unsupported payment channel: $channel")
        }

        val emailAddress = "tenant.${phoneE164.filter { it.isDigit() }}@p-pay.ke"
        val payload = PaystackChargeInitRequest(
            email = emailAddress,
            amount = amountKes * 100L,
            currency = "KES",
            reference = reference,
            callback_url = callbackUrl.takeIf { it.isNotBlank() },
            mobile_money = mobileMoneyPayload
        )

        val requestBody = json.encodeToString(PaystackChargeInitRequest.serializer(), payload)
        val endpoint = URI.create("${baseUrl.trimEnd('/')}/charge")

        val request = HttpRequest.newBuilder(endpoint)
            .timeout(Duration.ofSeconds(20))
            .header("Authorization", "Bearer $secretKey")
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(requestBody, StandardCharsets.UTF_8))
            .build()

        val response = try {
            httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
        } catch (ex: Exception) {
            throw AppException("Failed to reach Paystack charge endpoint", ex)
        }

        if (response.statusCode() !in 200..299) {
            throw AppException("Paystack charge request failed with HTTP ${response.statusCode()}")
        }

        val parsed = try {
            json.decodeFromString(PaystackChargeInitResponse.serializer(), response.body())
        } catch (ex: Exception) {
            throw AppException("Invalid response payload from Paystack", ex)
        }

        if (!parsed.status) {
            throw AppException(parsed.message ?: "Paystack declined payment initialization")
        }

        val data = parsed.data ?: throw AppException("Paystack response missing charge data")
        return PaystackChargeResult(
            reference = data.reference ?: reference,
            status = data.status ?: "PENDING",
            authorizationUrl = data.authorization_url,
            displayText = data.display_text
        )
    }

    fun verifyWebhookSignature(rawBodyBytes: ByteArray, providedSignatureHeader: String?): Boolean {
        val signatureHex = providedSignatureHeader?.trim()?.lowercase()
        if (signatureHex.isNullOrEmpty() || secretKey.isBlank()) {
            return false
        }

        val mac = Mac.getInstance("HmacSHA512")
        val keySpec = SecretKeySpec(secretKey.toByteArray(StandardCharsets.UTF_8), "HmacSHA512")
        mac.init(keySpec)
        val computedBytes = mac.doFinal(rawBodyBytes)
        val computedHex = computedBytes.joinToString("") { "%02x".format(it) }

        return MessageDigest.isEqual(
            computedHex.toByteArray(StandardCharsets.US_ASCII),
            signatureHex.toByteArray(StandardCharsets.US_ASCII)
        )
    }
}
