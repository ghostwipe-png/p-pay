package ke.p_pay.invoices

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.UUID
import ke.p_pay.common.ConflictException
import ke.p_pay.common.ForbiddenException
import ke.p_pay.common.NotFoundException
import ke.p_pay.common.ValidationException
import ke.p_pay.leases.LeaseRepository

class InvoiceService(
    private val invoiceRepository: InvoiceRepository,
    private val leaseRepository: LeaseRepository
) {
    fun listInvoices(actorId: UUID, actorRole: String): InvoiceListResponse {
        val items = when (actorRole) {
            "LANDLORD", "AGENT" -> invoiceRepository.listByOwner(actorId)
            "TENANT" -> invoiceRepository.listByTenant(actorId)
            else -> throw ForbiddenException("Unsupported role for invoice access")
        }
        return InvoiceListResponse(items = items.map { it.toResponse() })
    }

    fun getInvoice(invoiceId: UUID, actorId: UUID, actorRole: String): InvoiceResponse {
        val invoice = invoiceRepository.findById(invoiceId)
            ?: throw NotFoundException("Invoice not found")

        val authorized = when (actorRole) {
            "LANDLORD", "AGENT" -> invoice.ownerId == actorId
            "TENANT" -> invoice.tenantUserId == actorId
            else -> false
        }
        if (!authorized) {
            throw ForbiddenException("You do not have access to this invoice")
        }
        return invoice.toResponse()
    }

    fun createInvoice(actorId: UUID, actorRole: String, request: CreateInvoiceRequest): InvoiceResponse {
        if (actorRole !in setOf("LANDLORD", "AGENT")) {
            throw ForbiddenException("Only landlords or agents can create invoices")
        }

        val leaseId = parseUuid(request.leaseId, "leaseId")
        val periodStart = parseIsoDate(request.billingPeriodStart, "billingPeriodStart")
        val periodEnd = parseIsoDate(request.billingPeriodEnd, "billingPeriodEnd")
        val dueDate = parseIsoDate(request.dueDate, "dueDate")
        val description = request.description?.trim()?.takeIf { it.isNotEmpty() }

        if (periodEnd.isBefore(periodStart)) {
            throw ValidationException("billingPeriodEnd cannot be earlier than billingPeriodStart")
        }
        if (dueDate.isBefore(periodStart)) {
            throw ValidationException("dueDate cannot be earlier than billingPeriodStart")
        }
        if (request.amountKes <= 0L) {
            throw ValidationException("Invoice amountKes must be greater than zero")
        }
        if (description != null && description.length > 240) {
            throw ValidationException("Invoice description must not exceed 240 characters")
        }

        val lease = leaseRepository.findById(leaseId)
            ?: throw NotFoundException("Lease not found")
        if (lease.ownerId != actorId) {
            throw ForbiddenException("You do not own the lease for this invoice")
        }

        if (invoiceRepository.existsForLeaseAndPeriod(leaseId, periodStart, periodEnd)) {
            throw ConflictException("An invoice already exists for this lease and billing period")
        }

        return invoiceRepository.create(
            leaseId = leaseId,
            periodStart = periodStart,
            periodEnd = periodEnd,
            dueDate = dueDate,
            amountKes = request.amountKes,
            description = description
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

    private fun InvoiceRecord.toResponse(): InvoiceResponse = InvoiceResponse(
        id = id.toString(),
        leaseId = leaseId.toString(),
        unitId = unitId.toString(),
        propertyId = propertyId.toString(),
        tenantUserId = tenantUserId.toString(),
        billingPeriodStart = billingPeriodStart.format(DateTimeFormatter.ISO_LOCAL_DATE),
        billingPeriodEnd = billingPeriodEnd.format(DateTimeFormatter.ISO_LOCAL_DATE),
        dueDate = dueDate.format(DateTimeFormatter.ISO_LOCAL_DATE),
        amountKes = amountKes,
        amountPaidKes = amountPaidKes,
        balanceKes = balanceKes,
        status = status,
        description = description,
        createdAt = DateTimeFormatter.ISO_INSTANT.format(createdAt)
    )
}
