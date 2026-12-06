package ke.p_pay.units

import kotlinx.serialization.Serializable

@Serializable
data class CreateUnitRequest(
    val code: String,
    val label: String,
    val monthlyRentKes: Long,
    val depositKes: Long
)

@Serializable
data class UpdateUnitRequest(
    val code: String,
    val label: String,
    val monthlyRentKes: Long,
    val depositKes: Long,
    val status: String
)

@Serializable
data class UnitResponse(
    val id: String,
    val propertyId: String,
    val code: String,
    val label: String,
    val monthlyRentKes: Long,
    val depositKes: Long,
    val status: String,
    val createdAt: String
)

@Serializable
data class UnitListResponse(
    val items: List<UnitResponse>
)
