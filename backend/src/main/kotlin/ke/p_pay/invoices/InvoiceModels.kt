package ke.p_pay.invoices

import kotlinx.serialization.Serializable

@Serializable
data class CreateInvoiceRequest(
    val leaseId: String,
    val billingPeriodStart: String,
    val billingPeriodEnd: String,
    val dueDate: String,
    val amountKes: Long,
    val description: String? = null
)

@Serializable
data class InvoiceResponse(
    val id: String,
    val leaseId: String,
    val unitId: String,
    val propertyId: String,
    val tenantUserId: String,
    val billingPeriodStart: String,
    val billingPeriodEnd: String,
    val dueDate: String,
    val amountKes: Long,
    val amountPaidKes: Long,
    val balanceKes: Long,
    val status: String,
    val description: String?,
    val createdAt: String
)

@Serializable
data class InvoiceListResponse(
    val items: List<InvoiceResponse>
)
