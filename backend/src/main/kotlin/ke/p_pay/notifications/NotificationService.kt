package ke.p_pay.notifications

import java.time.format.DateTimeFormatter
import java.util.UUID
import ke.p_pay.common.ForbiddenException
import ke.p_pay.common.NotFoundException
import ke.p_pay.common.ValidationException

class NotificationService(
    private val notificationRepository: NotificationRepository,
    private val fcmService: FcmService
) {
    fun listNotifications(actorId: UUID): NotificationListResponse {
        val items = notificationRepository.listByRecipient(actorId)
        return NotificationListResponse(items = items.map { it.toResponse() })
    }

    fun sendNotification(
        actorId: UUID,
        actorRole: String,
        request: SendNotificationRequest
    ): NotificationResponse {
        if (actorRole !in setOf("LANDLORD", "AGENT", "ADMIN")) {
            throw ForbiddenException("Only landlords, agents, or admins can dispatch notifications")
        }

        val cleanTitle = request.title.trim()
        val cleanBody = request.body.trim()
        if (cleanTitle.isEmpty()) {
            throw ValidationException("Notification title must not be blank")
        }
        if (cleanBody.isEmpty()) {
            throw ValidationException("Notification body must not be blank")
        }

        val recipientId = try {
            UUID.fromString(request.recipientUserId.trim())
        } catch (_: IllegalArgumentException) {
            throw ValidationException("Invalid UUID format for recipientUserId")
        }

        val recipient = notificationRepository.findRecipientDevice(recipientId)
            ?: throw NotFoundException("Recipient user not found")

        val deliveryStatus = if (!recipient.isActive) {
            "SKIPPED_INACTIVE_USER"
        } else {
            val token = recipient.fcmToken?.trim()?.takeIf { it.isNotEmpty() }
            if (token == null) {
                "SKIPPED_NO_TOKEN"
            } else {
                fcmService.sendPush(
                    token = token,
                    title = cleanTitle,
                    body = cleanBody,
                    data = request.data
                )
            }
        }

        val saved = notificationRepository.recordNotification(
            recipientUserId = recipientId,
            title = cleanTitle,
            body = cleanBody,
            deliveryStatus = deliveryStatus
        )
        return saved.toResponse()
    }

    fun getArrearsReport(actorId: UUID, actorRole: String): ArrearsReportResponse {
        val items = when (actorRole) {
            "LANDLORD", "AGENT" -> notificationRepository.listArrearsByOwner(actorId)
            "TENANT" -> notificationRepository.listArrearsByTenant(actorId)
            else -> throw ForbiddenException("Unsupported role for arrears reporting")
        }

        val mapped = items.map { item ->
            ArrearsSummaryItem(
                leaseId = item.leaseId.toString(),
                unitId = item.unitId.toString(),
                unitCode = item.unitCode,
                propertyId = item.propertyId.toString(),
                propertyName = item.propertyName,
                tenantUserId = item.tenantUserId.toString(),
                tenantPhone = item.tenantPhone,
                tenantFullName = item.tenantFullName,
                overdueInvoiceCount = item.overdueInvoiceCount,
                totalArrearsKes = item.totalArrearsKes
            )
        }

        return ArrearsReportResponse(
            totalOutstandingKes = mapped.sumOf { it.totalArrearsKes },
            leasesInArrears = mapped.size,
            items = mapped
        )
    }

    private fun NotificationRecord.toResponse(): NotificationResponse = NotificationResponse(
        id = id.toString(),
        recipientUserId = recipientUserId.toString(),
        title = title,
        body = body,
        deliveryStatus = deliveryStatus,
        createdAt = DateTimeFormatter.ISO_INSTANT.format(createdAt)
    )
}
