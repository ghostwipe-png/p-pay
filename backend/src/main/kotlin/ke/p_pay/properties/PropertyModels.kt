package ke.p_pay.properties

import kotlinx.serialization.Serializable

@Serializable
data class CreatePropertyRequest(
    val name: String,
    val county: String,
    val town: String,
    val addressLine: String? = null
)

@Serializable
data class UpdatePropertyRequest(
    val name: String,
    val county: String,
    val town: String,
    val addressLine: String? = null
)

@Serializable
data class PropertyResponse(
    val id: String,
    val ownerId: String,
    val name: String,
    val county: String,
    val town: String,
    val addressLine: String?,
    val unitCount: Int,
    val createdAt: String
)

@Serializable
data class PropertyListResponse(
    val items: List<PropertyResponse>
)
