package ke.p_pay.units

import java.time.format.DateTimeFormatter
import java.util.UUID
import ke.p_pay.common.ConflictException
import ke.p_pay.common.ForbiddenException
import ke.p_pay.common.NotFoundException
import ke.p_pay.common.ValidationException
import ke.p_pay.properties.PropertyRepository

class UnitService(
    private val unitRepository: UnitRepository,
    private val propertyRepository: PropertyRepository
) {
    fun listUnits(propertyId: UUID, actorId: UUID, actorRole: String): UnitListResponse {
        requireOwnedProperty(propertyId, actorId, actorRole)
        val items = unitRepository.listByProperty(propertyId).map { it.toResponse() }
        return UnitListResponse(items = items)
    }

    fun getUnit(propertyId: UUID, unitId: UUID, actorId: UUID, actorRole: String): UnitResponse {
        requireOwnedProperty(propertyId, actorId, actorRole)
        val record = unitRepository.findById(unitId)
            ?: throw NotFoundException("Unit not found")
        if (record.propertyId != propertyId) {
            throw NotFoundException("Unit not found in specified property")
        }
        return record.toResponse()
    }

    fun createUnit(
        propertyId: UUID,
        actorId: UUID,
        actorRole: String,
        request: CreateUnitRequest
    ): UnitResponse {
        requireOwnedProperty(propertyId, actorId, actorRole)
        val code = request.code.trim()
        val label = request.label.trim()
        validateUnitFields(code, label, request.monthlyRentKes, request.depositKes)

        if (unitRepository.findByPropertyAndCode(propertyId, code) != null) {
            throw ConflictException("Unit code '$code' already exists in this property")
        }

        return unitRepository.create(
            propertyId = propertyId,
            code = code,
            label = label,
            monthlyRentKes = request.monthlyRentKes,
            depositKes = request.depositKes
        ).toResponse()
    }

    fun updateUnit(
        propertyId: UUID,
        unitId: UUID,
        actorId: UUID,
        actorRole: String,
        request: UpdateUnitRequest
    ): UnitResponse {
        requireOwnedProperty(propertyId, actorId, actorRole)
        val existing = unitRepository.findById(unitId)
            ?: throw NotFoundException("Unit not found")
        if (existing.propertyId != propertyId) {
            throw NotFoundException("Unit not found in specified property")
        }

        val code = request.code.trim()
        val label = request.label.trim()
        val normalizedStatus = request.status.trim().uppercase()
        validateUnitFields(code, label, request.monthlyRentKes, request.depositKes)
        if (normalizedStatus !in ALLOWED_STATUSES) {
            throw ValidationException("Unit status must be VACANT, OCCUPIED, or MAINTENANCE")
        }

        val duplicate = unitRepository.findByPropertyAndCode(propertyId, code)
        if (duplicate != null && duplicate.id != unitId) {
            throw ConflictException("Unit code '$code' already exists in this property")
        }

        val updated = unitRepository.update(
            unitId = unitId,
            propertyId = propertyId,
            code = code,
            label = label,
            monthlyRentKes = request.monthlyRentKes,
            depositKes = request.depositKes,
            status = normalizedStatus
        ) ?: throw NotFoundException("Unit not found")

        return updated.toResponse()
    }

    private fun requireOwnedProperty(propertyId: UUID, actorId: UUID, actorRole: String) {
        if (actorRole !in setOf("LANDLORD", "AGENT")) {
            throw ForbiddenException("Only landlords or agents can manage units")
        }
        val property = propertyRepository.findById(propertyId)
            ?: throw NotFoundException("Property not found")
        if (property.ownerId != actorId) {
            throw ForbiddenException("You do not have access to this property")
        }
    }

    private fun validateUnitFields(code: String, label: String, monthlyRentKes: Long, depositKes: Long) {
        if (code.length < 1 || code.length > 32) {
            throw ValidationException("Unit code must be between 1 and 32 characters")
        }
        if (label.length < 2 || label.length > 120) {
            throw ValidationException("Unit label must be between 2 and 120 characters")
        }
        if (monthlyRentKes <= 0L) {
            throw ValidationException("Monthly rent must be greater than zero")
        }
        if (depositKes < 0L) {
            throw ValidationException("Deposit amount cannot be negative")
        }
    }

    private fun UnitRecord.toResponse(): UnitResponse = UnitResponse(
        id = id.toString(),
        propertyId = propertyId.toString(),
        code = code,
        label = label,
        monthlyRentKes = monthlyRentKes,
        depositKes = depositKes,
        status = status,
        createdAt = DateTimeFormatter.ISO_INSTANT.format(createdAt)
    )

    companion object {
        private val ALLOWED_STATUSES = setOf("VACANT", "OCCUPIED", "MAINTENANCE")
    }
}
