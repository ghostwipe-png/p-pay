package ke.p_pay.payments

import kotlinx.serialization.Serializable

@Serializable
data class InitiatePaymentRequest(
    val leaseId: String,
    val invoiceId: String? = null,
    val amountKes: Long,
    val phone: String,
    val channel: String = "mobile_money"
)

@Serializable
data class PaymentResponse(
    val id: String,
    val leaseId: String,
    val invoiceId: String?,
    val reference: String,
    val amountKes: Long,
    val phoneE164: String,
    val channel: String,
    val status: String,
    val authorizationUrl: String?,
    val displayText: String?,
    val createdAt: String,
    val updatedAt: String
)

@Serializable
data class PaymentListResponse(
    val items: List<PaymentResponse>
)

@Serializable
data class WebhookAckResponse(
    val status: String,
    val duplicate: Boolean = false
)
