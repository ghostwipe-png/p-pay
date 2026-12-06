package ke.p_pay.ledger

import kotlinx.serialization.Serializable

@Serializable
data class LedgerEntryResponse(
    val id: String,
    val leaseId: String,
    val invoiceId: String?,
    val paymentId: String?,
    val entryType: String,
    val direction: String,
    val amountKes: Long,
    val reference: String,
    val description: String,
    val createdAt: String
)

@Serializable
data class LeaseLedgerSummaryResponse(
    val leaseId: String,
    val totalDebitsKes: Long,
    val totalCreditsKes: Long,
    val netBalanceKes: Long,
    val items: List<LedgerEntryResponse>
)
