package ke.p_pay.ledger

import java.time.format.DateTimeFormatter
import java.util.UUID
import ke.p_pay.common.ForbiddenException
import ke.p_pay.common.NotFoundException
import ke.p_pay.leases.LeaseRepository

class LedgerService(
    private val ledgerRepository: LedgerRepository,
    private val leaseRepository: LeaseRepository
) {
    fun getLeaseLedger(leaseId: UUID, actorId: UUID, actorRole: String): LeaseLedgerSummaryResponse {
        val lease = leaseRepository.findById(leaseId)
            ?: throw NotFoundException("Lease not found")

        val authorized = when (actorRole) {
            "LANDLORD", "AGENT" -> lease.ownerId == actorId
            "TENANT" -> lease.tenantUserId == actorId
            else -> false
        }
        if (!authorized) {
            throw ForbiddenException("You do not have access to this lease ledger")
        }

        val entries = ledgerRepository.listByLease(leaseId)
        val totalDebits = entries.filter { it.direction == "DEBIT" }.sumOf { it.amountKes }
        val totalCredits = entries.filter { it.direction == "CREDIT" }.sumOf { it.amountKes }

        return LeaseLedgerSummaryResponse(
            leaseId = leaseId.toString(),
            totalDebitsKes = totalDebits,
            totalCreditsKes = totalCredits,
            netBalanceKes = totalDebits - totalCredits,
            items = entries.map { it.toResponse() }
        )
    }

    private fun LedgerEntryRecord.toResponse(): LedgerEntryResponse = LedgerEntryResponse(
        id = id.toString(),
        leaseId = leaseId.toString(),
        invoiceId = invoiceId?.toString(),
        paymentId = paymentId?.toString(),
        entryType = entryType,
        direction = direction,
        amountKes = amountKes,
        reference = reference,
        description = description,
        createdAt = DateTimeFormatter.ISO_INSTANT.format(createdAt)
    )
}
