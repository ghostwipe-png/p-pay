package ke.p_pay.notifications

import kotlinx.serialization.Serializable

@Serializable
data class SendNotificationRequest(
    val recipientUserId: String,
    val title: String,
    val body: String,
    val data: Map<String, String> = emptyMap()
)

@Serializable
data class NotificationResponse(
    val id: String,
    val recipientUserId: String,
    val title: String,
    val body: String,
    val deliveryStatus: String,
    val createdAt: String
)

@Serializable
data class NotificationListResponse(
    val items: List<NotificationResponse>
)

@Serializable
data class ArrearsSummaryItem(
    val leaseId: String,
    val unitId: String,
    val unitCode: String,
    val propertyId: String,
    val propertyName: String,
    val tenantUserId: String,
    val tenantPhone: String,
    val tenantFullName: String?,
    val overdueInvoiceCount: Int,
    val totalArrearsKes: Long
)

@Serializable
data class ArrearsReportResponse(
    val totalOutstandingKes: Long,
    val leasesInArrears: Int,
    val items: List<ArrearsSummaryItem>
)
