package ke.p_pay.leases

import kotlinx.serialization.Serializable

@Serializable
data class CreateLeaseRequest(
    val unitId: String,
    val tenantUserId: String,
    val startDate: String,
    val endDate: String? = null,
    val monthlyRentKes: Long,
    val depositKes: Long,
    val billingDayOfMonth: Int = 1
)

@Serializable
data class UpdateLeaseStatusRequest(
    val status: String,
    val endDate: String? = null
)

@Serializable
data class LeaseResponse(
    val id: String,
    val unitId: String,
    val propertyId: String,
    val tenantUserId: String,
    val tenantPhone: String,
    val tenantFullName: String?,
    val startDate: String,
    val endDate: String?,
    val monthlyRentKes: Long,
    val depositKes: Long,
    val billingDayOfMonth: Int,
    val status: String,
    val createdAt: String
)

@Serializable
data class LeaseListResponse(
    val items: List<LeaseResponse>
)
