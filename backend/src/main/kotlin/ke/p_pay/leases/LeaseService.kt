package ke.p_pay.leases

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.UUID
import ke.p_pay.common.ConflictException
import ke.p_pay.common.ForbiddenException
import ke.p_pay.common.NotFoundException
import ke.p_pay.common.ValidationException
import ke.p_pay.properties.PropertyRepository
import ke.p_pay.units.UnitRepository

class LeaseService(
    private val leaseRepository: LeaseRepository,
    private val unitRepository: UnitRepository,
    private val propertyRepository: PropertyRepository
) {
    fun listLeases(actorId: UUID, actorRole: String): LeaseListResponse {
        val items = when (actorRole) {
            "LANDLORD", "AGENT" -> leaseRepository.listByOwner(actorId)
            "TENANT" -> leaseRepository.listByTenant(actorId)
            else -> throw ForbiddenException("Unsupported role for lease access")
        }
        return LeaseListResponse(items = items.map { it.toResponse() })
    }

    fun getLease(leaseId: UUID, actorId: UUID, actorRole: String): LeaseResponse {
        val lease = leaseRepository.findById(leaseId)
            ?: throw NotFoundException("Lease not found")

        val authorized = when (actorRole) {
            "LANDLORD", "AGENT" -> lease.ownerId == actorId
            "TENANT" -> lease.tenantUserId == actorId
            else -> false
        }
        if (!authorized) {
            throw ForbiddenException("You do not have access to this lease")
        }
        return lease.toResponse()
    }

    fun createLease(actorId: UUID, actorRole: String, request: CreateLeaseRequest): LeaseResponse {
        if (actorRole !in setOf("LANDLORD", "AGENT")) {
            throw ForbiddenException("Only landlords or agents can create leases")
        }

        val unitId = parseUuid(request.unitId, "unitId")
        val tenantUserId = parseUuid(request.tenantUserId, "tenantUserId")
        val startDate = parseIsoDate(request.startDate, "startDate")
        val endDate = request.endDate?.trim()?.takeIf { it.isNotEmpty() }?.let {
            parseIsoDate(it, "endDate")
        }

        if (endDate != null && endDate.isBefore(startDate)) {
            throw ValidationException("Lease endDate cannot be earlier than startDate")
        }
        if (request.monthlyRentKes <= 0L) {
            throw ValidationException("Monthly rent must be greater than zero")
        }
        if (request.depositKes < 0L) {
            throw ValidationException("Deposit amount cannot be negative")
        }
        if (request.billingDayOfMonth !in 1..28) {
            throw ValidationException("billingDayOfMonth must be between 1 and 28")
        }

        val unit = unitRepository.findById(unitId)
            ?: throw NotFoundException("Unit not found")
        val property = propertyRepository.findById(unit.propertyId)
            ?: throw NotFoundException("Property not found")
        if (property.ownerId != actorId) {
            throw ForbiddenException("You do not own the property for this unit")
        }

        if (leaseRepository.hasActiveLeaseForUnit(unitId)) {
            throw ConflictException("Unit already has an active lease")
        }

        val tenant = leaseRepository.findTenantById(tenantUserId)
            ?: throw NotFoundException("Tenant user not found")
        if (!tenant.isActive) {
            throw ValidationException("Tenant account is inactive")
        }

        return leaseRepository.createAndMarkUnitOccupied(
            unitId = unit.id,
            propertyId = property.id,
            tenantUserId = tenant.id,
            startDate = startDate,
            endDate = endDate,
            monthlyRentKes = request.monthlyRentKes,
            depositKes = request.depositKes,
            billingDayOfMonth = request.billingDayOfMonth
        ).toResponse()
    }

    fun updateLeaseStatus(
        leaseId: UUID,
        actorId: UUID,
        actorRole: String,
        request: UpdateLeaseStatusRequest
    ): LeaseResponse {
        if (actorRole !in setOf("LANDLORD", "AGENT")) {
            throw ForbiddenException("Only landlords or agents can update lease status")
        }

        val lease = leaseRepository.findById(leaseId)
            ?: throw NotFoundException("Lease not found")
        if (lease.ownerId != actorId) {
            throw ForbiddenException("You do not have access to this lease")
        }

        val targetStatus = request.status.trim().uppercase()
        if (targetStatus !in ALLOWED_STATUSES) {
            throw ValidationException("Lease status must be ACTIVE, TERMINATED, or EXPIRED")
        }

        val endDate = request.endDate?.trim()?.takeIf { it.isNotEmpty() }?.let {
            parseIsoDate(it, "endDate")
        } ?: if (targetStatus == "TERMINATED" || targetStatus == "EXPIRED") {
            LocalDate.now()
        } else {
            null
        }

        if (endDate != null && endDate.isBefore(lease.startDate)) {
            throw ValidationException("Lease endDate cannot be earlier than startDate")
        }

        return leaseRepository.updateStatusAndReleaseUnitIfEnded(
            leaseId = lease.id,
            unitId = lease.unitId,
            propertyId = lease.propertyId,
            status = targetStatus,
            endDate = endDate
        ).toResponse()
    }

    private fun parseUuid(raw: String, field: String): UUID =
        try {
            UUID.fromString(raw.trim())
        } catch (_: IllegalArgumentException) {
            throw ValidationException("Invalid UUID format for $field")
        }

    private fun parseIsoDate(raw: String, field: String): LocalDate =
        try {
            LocalDate.parse(raw.trim(), DateTimeFormatter.ISO_LOCAL_DATE)
        } catch (_: DateTimeParseException) {
            throw ValidationException("Invalid ISO date format for $field; expected YYYY-MM-DD")
        }

    private fun LeaseRecord.toResponse(): LeaseResponse = LeaseResponse(
        id = id.toString(),
        unitId = unitId.toString(),
        propertyId = propertyId.toString(),
        tenantUserId = tenantUserId.toString(),
        tenantPhone = tenantPhone,
        tenantFullName = tenantFullName,
        startDate = startDate.format(DateTimeFormatter.ISO_LOCAL_DATE),
        endDate = endDate?.format(DateTimeFormatter.ISO_LOCAL_DATE),
        monthlyRentKes = monthlyRentKes,
        depositKes = depositKes,
        billingDayOfMonth = billingDayOfMonth,
        status = status,
        createdAt = DateTimeFormatter.ISO_INSTANT.format(createdAt)
    )

    companion object {
        private val ALLOWED_STATUSES = setOf("ACTIVE", "TERMINATED", "EXPIRED")
    }
}
