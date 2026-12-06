package ke.p_pay.properties

import java.time.format.DateTimeFormatter
import java.util.UUID
import ke.p_pay.common.ForbiddenException
import ke.p_pay.common.NotFoundException
import ke.p_pay.common.ValidationException

class PropertyService(private val propertyRepository: PropertyRepository) {
    fun listProperties(actorId: UUID, actorRole: String): PropertyListResponse {
        requireLandlordOrAgent(actorRole)
        val items = propertyRepository.listByOwner(actorId).map { it.toResponse() }
        return PropertyListResponse(items = items)
    }

    fun getProperty(propertyId: UUID, actorId: UUID, actorRole: String): PropertyResponse {
        requireLandlordOrAgent(actorRole)
        val record = propertyRepository.findById(propertyId)
            ?: throw NotFoundException("Property not found")
        if (record.ownerId != actorId) {
            throw ForbiddenException("You do not have access to this property")
        }
        return record.toResponse()
    }

    fun createProperty(actorId: UUID, actorRole: String, request: CreatePropertyRequest): PropertyResponse {
        requireLandlordOrAgent(actorRole)
        val name = request.name.trim()
        val county = request.county.trim()
        val town = request.town.trim()
        val addressLine = request.addressLine?.trim()?.takeIf { it.isNotEmpty() }

        validateFields(name, county, town, addressLine)
        return propertyRepository.create(
            ownerId = actorId,
            name = name,
            county = county,
            town = town,
            addressLine = addressLine
        ).toResponse()
    }

    fun updateProperty(
        propertyId: UUID,
        actorId: UUID,
        actorRole: String,
        request: UpdatePropertyRequest
    ): PropertyResponse {
        requireLandlordOrAgent(actorRole)
        val existing = propertyRepository.findById(propertyId)
            ?: throw NotFoundException("Property not found")
        if (existing.ownerId != actorId) {
            throw ForbiddenException("You do not have access to this property")
        }

        val name = request.name.trim()
        val county = request.county.trim()
        val town = request.town.trim()
        val addressLine = request.addressLine?.trim()?.takeIf { it.isNotEmpty() }

        validateFields(name, county, town, addressLine)
        val updated = propertyRepository.update(
            propertyId = propertyId,
            ownerId = actorId,
            name = name,
            county = county,
            town = town,
            addressLine = addressLine
        ) ?: throw NotFoundException("Property not found")

        return updated.toResponse()
    }

    private fun requireLandlordOrAgent(role: String) {
        if (role !in setOf("LANDLORD", "AGENT")) {
            throw ForbiddenException("Only landlords or agents can manage properties")
        }
    }

    private fun validateFields(name: String, county: String, town: String, addressLine: String?) {
        if (name.length < 2 || name.length > 160) {
            throw ValidationException("Property name must be between 2 and 160 characters")
        }
        if (county.length < 2 || county.length > 80) {
            throw ValidationException("County must be between 2 and 80 characters")
        }
        if (town.length < 2 || town.length > 80) {
            throw ValidationException("Town must be between 2 and 80 characters")
        }
        if (addressLine != null && addressLine.length > 240) {
            throw ValidationException("Address line must not exceed 240 characters")
        }
    }

    private fun PropertyRecord.toResponse(): PropertyResponse = PropertyResponse(
        id = id.toString(),
        ownerId = ownerId.toString(),
        name = name,
        county = county,
        town = town,
        addressLine = addressLine,
        unitCount = unitCount,
        createdAt = DateTimeFormatter.ISO_INSTANT.format(createdAt)
    )
}
