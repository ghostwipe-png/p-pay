package ke.p_pay.android.network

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
    val expiresInSeconds: Long? = null,
    val deliveryChannel: String? = null,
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
    val refreshToken: String
)

@Serializable
data class LogoutRequest(
    val refreshToken: String
)

@Serializable
data class UserDto(
    val id: String,
    val phone: String? = null,
    val phoneE164: String? = null,
    val fullName: String? = null,
    val email: String? = null,
    val role: String,
    val isActive: Boolean = true,
    val fcmTokenRegistered: Boolean = false
) {
    val resolvedPhone: String
        get() = phoneE164 ?: phone.orEmpty()
}

@Serializable
data class AuthTokenResponse(
    val accessToken: String,
    val refreshToken: String,
    val tokenType: String = "Bearer",
    val expiresInSeconds: Long,
    val user: UserDto
)

@Serializable
data class UpdateProfileRequest(
    val fullName: String? = null,
    val email: String? = null
)

@Serializable
data class UpdateFcmTokenRequest(
    val fcmToken: String
)

@Serializable
data class PropertyDto(
    val id: String,
    val ownerId: String,
    val name: String,
    val county: String,
    val town: String? = null,
    val addressLine: String? = null,
    val createdAt: String? = null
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
    val addressLine: String? = null
)

@Serializable
data class UnitDto(
    val id: String,
    val propertyId: String,
    val code: String,
    val monthlyRentKes: Long,
    val depositKes: Long,
    val occupancyStatus: String,
    val createdAt: String? = null
)

@Serializable
data class UnitListResponse(
    val items: List<UnitDto>
)

@Serializable
data class CreateUnitRequest(
    val propertyId: String,
    val code: String,
    val monthlyRentKes: Long,
    val depositKes: Long
)

@Serializable
data class LeaseDto(
    val id: String,
    val unitId: String,
    val unitCode: String? = null,
    val propertyId: String? = null,
    val propertyName: String? = null,
    val tenantUserId: String,
    val tenantPhone: String? = null,
    val monthlyRentKes: Long,
    val depositKes: Long,
    val billingDayOfMonth: Int,
    val status: String,
    val startDate: String,
    val endDate: String? = null
)

@Serializable
data class LeaseListResponse(
    val items: List<LeaseDto>
)

@Serializable
data class CreateLeaseRequest(
    val unitId: String,
    val tenantPhone: String,
    val monthlyRentKes: Long,
    val depositKes: Long,
    val billingDayOfMonth: Int,
    val startDate: String,
    val endDate: String? = null
)

@Serializable
data class InvoiceDto(
    val id: String,
    val leaseId: String,
    val unitCode: String? = null,
    val propertyName: String? = null,
    val billingPeriod: String,
    val dueDate: String,
    val amountKes: Long,
    val amountPaidKes: Long,
    val balanceKes: Long,
    val status: String
)

@Serializable
data class InvoiceListResponse(
    val items: List<InvoiceDto>
)

@Serializable
data class CreateInvoiceRequest(
    val leaseId: String,
    val billingPeriod: String,
    val dueDate: String,
    val amountKes: Long,
    val description: String? = null
)

@Serializable
data class LedgerEntryDto(
    val id: String,
    val leaseId: String,
    val invoiceId: String? = null,
    val paymentId: String? = null,
    val entryType: String,
    val direction: String,
    val amountKes: Long,
    val reference: String,
    val description: String? = null,
    val createdAt: String
)

@Serializable
data class LedgerStatementResponse(
    val leaseId: String,
    val totalDebitsKes: Long,
    val totalCreditsKes: Long,
    val netBalanceKes: Long,
    val entries: List<LedgerEntryDto>
)

@Serializable
data class InitiatePaymentRequest(
    val leaseId: String,
    val invoiceId: String? = null,
    val amountKes: Long,
    val phone: String,
    val channel: String = "mobile_money"
)

@Serializable
data class PaymentDto(
    val id: String,
    val leaseId: String,
    val invoiceId: String? = null,
    val reference: String,
    val amountKes: Long,
    val phoneE164: String,
    val channel: String,
    val status: String,
    val authorizationUrl: String? = null,
    val displayText: String? = null,
    val createdAt: String,
    val updatedAt: String
)

@Serializable
data class PaymentListResponse(
    val items: List<PaymentDto>
)

@Serializable
data class NotificationDto(
    val id: String,
    val recipientUserId: String,
    val title: String,
    val body: String,
    val deliveryStatus: String,
    val createdAt: String
)

@Serializable
data class NotificationListResponse(
    val items: List<NotificationDto>
)

@Serializable
data class SendNotificationRequest(
    val recipientUserId: String,
    val title: String,
    val body: String,
    val data: Map<String, String> = emptyMap()
)

@Serializable
data class ArrearsSummaryItemDto(
    val leaseId: String,
    val unitId: String,
    val unitCode: String,
    val propertyId: String,
    val propertyName: String,
    val tenantUserId: String,
    val tenantPhone: String,
    val tenantFullName: String? = null,
    val overdueInvoiceCount: Int,
    val totalArrearsKes: Long
)

@Serializable
data class ArrearsReportDto(
    val totalOutstandingKes: Long,
    val leasesInArrears: Int,
    val items: List<ArrearsSummaryItemDto>
)
