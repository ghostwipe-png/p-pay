package ke.p_pay.android.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ApiErrorResponse(
    val error: String,
    val message: String? = null
)

@Serializable
data class RequestOtpRequest(
    val phone: String = "",
    val role: String? = null,
    val email: String? = null
)

@Serializable
data class RequestOtpResponse(
    val phone: String? = null,
    @SerialName("expires_in_seconds") val expiresInSeconds: Long? = null,
    @SerialName("delivery_channel") val deliveryChannel: String? = null,
    val message: String? = null
)

@Serializable
data class VerifyOtpRequest(
    val phone: String = "",
    val code: String,
    val email: String? = null
)

@Serializable
data class RefreshTokenRequest(
    @SerialName("refresh_token") val refreshToken: String
)

@Serializable
data class LogoutRequest(
    @SerialName("refresh_token") val refreshToken: String
)

@Serializable
data class UserDto(
    val id: String,
    val phone: String? = null,
    @SerialName("phone_e164") val phoneE164: String? = null,
    @SerialName("full_name") val fullName: String? = null,
    val email: String? = null,
    val role: String,
    @SerialName("is_active") val isActive: Boolean = true,
    @SerialName("fcm_token_registered") val fcmTokenRegistered: Boolean = false
) {
    val resolvedPhone: String
        get() = phoneE164 ?: phone.orEmpty()
}

@Serializable
data class AuthTokenResponse(
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String,
    @SerialName("token_type") val tokenType: String = "Bearer",
    @SerialName("expires_in_seconds") val expiresInSeconds: Long,
    val user: UserDto
)

@Serializable
data class UpdateProfileRequest(
    @SerialName("full_name") val fullName: String? = null,
    val email: String? = null
)

@Serializable
data class UpdateFcmTokenRequest(
    @SerialName("fcm_token") val fcmToken: String
)

@Serializable
data class PropertyDto(
    val id: String,
    @SerialName("owner_id") val ownerId: String,
    val name: String,
    val county: String,
    val town: String? = null,
    @SerialName("address_line") val addressLine: String? = null,
    @SerialName("created_at") val createdAt: String? = null
)

@Serializable
data class PropertyListResponse(
    val items: List<PropertyDto>
)

@Serializable
data class CreatePropertyRequest(
    val name: String,
    val county: String,
    val town: String? = null,
    @SerialName("address_line") val addressLine: String? = null
)

@Serializable
data class UnitDto(
    val id: String,
    @SerialName("property_id") val propertyId: String,
    val code: String,
    @SerialName("monthly_rent_kes") val monthlyRentKes: Long,
    @SerialName("deposit_kes") val depositKes: Long,
    @SerialName("occupancy_status") val occupancyStatus: String,
    @SerialName("created_at") val createdAt: String? = null
)

@Serializable
data class UnitListResponse(
    val items: List<UnitDto>
)

@Serializable
data class CreateUnitRequest(
    @SerialName("property_id") val propertyId: String,
    val code: String,
    @SerialName("monthly_rent_kes") val monthlyRentKes: Long,
    @SerialName("deposit_kes") val depositKes: Long
)

@Serializable
data class LeaseDto(
    val id: String,
    @SerialName("unit_id") val unitId: String,
    @SerialName("unit_code") val unitCode: String? = null,
    @SerialName("property_id") val propertyId: String? = null,
    @SerialName("property_name") val propertyName: String? = null,
    @SerialName("tenant_user_id") val tenantUserId: String,
    @SerialName("tenant_phone") val tenantPhone: String? = null,
    @SerialName("monthly_rent_kes") val monthlyRentKes: Long,
    @SerialName("deposit_kes") val depositKes: Long,
    @SerialName("billing_day_of_month") val billingDayOfMonth: Int,
    val status: String,
    @SerialName("start_date") val startDate: String,
    @SerialName("end_date") val endDate: String? = null
)

@Serializable
data class LeaseListResponse(
    val items: List<LeaseDto>
)

@Serializable
data class CreateLeaseRequest(
    @SerialName("unit_id") val unitId: String,
    @SerialName("tenant_phone") val tenantPhone: String,
    @SerialName("monthly_rent_kes") val monthlyRentKes: Long,
    @SerialName("deposit_kes") val depositKes: Long,
    @SerialName("billing_day_of_month") val billingDayOfMonth: Int,
    @SerialName("start_date") val startDate: String,
    @SerialName("end_date") val endDate: String? = null
)

@Serializable
data class InvoiceDto(
    val id: String,
    @SerialName("lease_id") val leaseId: String,
    @SerialName("unit_code") val unitCode: String? = null,
    @SerialName("property_name") val propertyName: String? = null,
    @SerialName("billing_period") val billingPeriod: String,
    @SerialName("due_date") val dueDate: String,
    @SerialName("amount_kes") val amountKes: Long,
    @SerialName("amount_paid_kes") val amountPaidKes: Long,
    @SerialName("balance_kes") val balanceKes: Long,
    val status: String
)

@Serializable
data class InvoiceListResponse(
    val items: List<InvoiceDto>
)

@Serializable
data class CreateInvoiceRequest(
    @SerialName("lease_id") val leaseId: String,
    @SerialName("billing_period") val billingPeriod: String,
    @SerialName("due_date") val dueDate: String,
    @SerialName("amount_kes") val amountKes: Long,
    val description: String? = null
)

@Serializable
data class LedgerEntryDto(
    val id: String,
    @SerialName("lease_id") val leaseId: String,
    @SerialName("invoice_id") val invoiceId: String? = null,
    @SerialName("payment_id") val paymentId: String? = null,
    @SerialName("entry_type") val entryType: String,
    val direction: String,
    @SerialName("amount_kes") val amountKes: Long,
    val reference: String,
    val description: String? = null,
    @SerialName("created_at") val createdAt: String
)

@Serializable
data class LedgerStatementResponse(
    @SerialName("lease_id") val leaseId: String,
    @SerialName("total_debits_kes") val totalDebitsKes: Long,
    @SerialName("total_credits_kes") val totalCreditsKes: Long,
    @SerialName("net_balance_kes") val netBalanceKes: Long,
    val entries: List<LedgerEntryDto>
)

@Serializable
data class InitiatePaymentRequest(
    @SerialName("lease_id") val leaseId: String,
    @SerialName("invoice_id") val invoiceId: String? = null,
    @SerialName("amount_kes") val amountKes: Long,
    val phone: String,
    val channel: String = "mobile_money"
)

@Serializable
data class PaymentDto(
    val id: String,
    @SerialName("lease_id") val leaseId: String,
    @SerialName("invoice_id") val invoiceId: String? = null,
    val reference: String,
    @SerialName("amount_kes") val amountKes: Long,
    @SerialName("phone_e164") val phoneE164: String,
    val channel: String,
    val status: String,
    @SerialName("authorization_url") val authorizationUrl: String? = null,
    @SerialName("display_text") val displayText: String? = null,
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String
)

@Serializable
data class PaymentListResponse(
    val items: List<PaymentDto>
)

@Serializable
data class NotificationDto(
    val id: String,
    @SerialName("recipient_user_id") val recipientUserId: String,
    val title: String,
    val body: String,
    @SerialName("delivery_status") val deliveryStatus: String,
    @SerialName("created_at") val createdAt: String
)

@Serializable
data class NotificationListResponse(
    val items: List<NotificationDto>
)

@Serializable
data class SendNotificationRequest(
    @SerialName("recipient_user_id") val recipientUserId: String,
    val title: String,
    val body: String,
    val data: Map<String, String> = emptyMap()
)

@Serializable
data class ArrearsSummaryItemDto(
    @SerialName("lease_id") val leaseId: String,
    @SerialName("unit_id") val unitId: String,
    @SerialName("unit_code") val unitCode: String,
    @SerialName("property_id") val propertyId: String,
    @SerialName("property_name") val propertyName: String,
    @SerialName("tenant_user_id") val tenantUserId: String,
    @SerialName("tenant_phone") val tenantPhone: String,
    @SerialName("tenant_full_name") val tenantFullName: String? = null,
    @SerialName("overdue_invoice_count") val overdueInvoiceCount: Int,
    @SerialName("total_arrears_kes") val totalArrearsKes: Long
)

@Serializable
data class ArrearsReportDto(
    @SerialName("total_outstanding_kes") val totalOutstandingKes: Long,
    @SerialName("leases_in_arrears") val leasesInArrears: Int,
    val items: List<ArrearsSummaryItemDto>
)
