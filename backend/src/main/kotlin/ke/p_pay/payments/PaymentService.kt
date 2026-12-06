package ke.p_pay.payments

import java.time.format.DateTimeFormatter
import java.util.UUID
import javax.sql.DataSource
import ke.p_pay.common.ForbiddenException
import ke.p_pay.common.NotFoundException
import ke.p_pay.common.PhoneNormalizer
import ke.p_pay.common.ValidationException
import ke.p_pay.invoices.InvoiceRepository
import ke.p_pay.leases.LeaseRepository
import ke.p_pay.ledger.LedgerRepository
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import org.slf4j.LoggerFactory

class PaymentService(
    private val dataSource: DataSource,
    private val paymentRepository: PaymentRepository,
    private val leaseRepository: LeaseRepository,
    private val invoiceRepository: InvoiceRepository,
    private val ledgerRepository: LedgerRepository,
    private val paystackClient: PaystackClient
) {
    private val logger = LoggerFactory.getLogger(PaymentService::class.java)
    private val json = Json { ignoreUnknownKeys = true }

    fun listPayments(actorId: UUID, actorRole: String): PaymentListResponse {
        val items = when (actorRole) {
            "LANDLORD", "AGENT" -> paymentRepository.listByOwner(actorId)
            "TENANT" -> paymentRepository.listByTenant(actorId)
            else -> throw ForbiddenException("Unsupported role for payment access")
        }
        return PaymentListResponse(items = items.map { it.toResponse() })
    }

    fun getPayment(paymentId: UUID, actorId: UUID, actorRole: String): PaymentResponse {
        val payment = paymentRepository.findById(paymentId)
            ?: throw NotFoundException("Payment not found")

        val authorized = when (actorRole) {
            "LANDLORD", "AGENT" -> payment.ownerId == actorId
            "TENANT" -> payment.tenantUserId == actorId
            else -> false
        }
        if (!authorized) {
            throw ForbiddenException("You do not have access to this payment")
        }
        return payment.toResponse()
    }

    fun initiatePayment(
        actorId: UUID,
        actorRole: String,
        request: InitiatePaymentRequest
    ): PaymentResponse {
        if (request.amountKes <= 0L) {
            throw ValidationException("Payment amountKes must be greater than zero")
        }

        val leaseId = parseUuid(request.leaseId, "leaseId")
        val invoiceId = request.invoiceId?.trim()?.takeIf { it.isNotEmpty() }?.let {
            parseUuid(it, "invoiceId")
        }
        val normalizedPhone = request.phone?.trim()?.takeIf { it.isNotEmpty() }?.let {
            PhoneNormalizer.normalizeKenyanPhone(it)
                ?: throw ValidationException("Invalid Kenyan mobile phone number", "invalid_phone")
        } ?: ""

        val lease = leaseRepository.findById(leaseId)
            ?: throw NotFoundException("Lease not found")

        val authorized = when (actorRole) {
            "TENANT" -> lease.tenantUserId == actorId
            "LANDLORD", "AGENT" -> lease.ownerId == actorId
            else -> false
        }
        if (!authorized) {
            throw ForbiddenException("You do not have access to initiate payments for this lease")
        }

        if (invoiceId != null) {
            val invoice = invoiceRepository.findById(invoiceId)
                ?: throw NotFoundException("Invoice not found")
            if (invoice.leaseId != leaseId) {
                throw ValidationException("Invoice does not belong to the specified lease")
            }
        }

        val reference = "PPAY-${UUID.randomUUID().toString().replace("-", "").take(16).uppercase()}"
        val charge = paystackClient.initializeCharge(
            reference = reference,
            amountKes = request.amountKes,
            phoneE164 = normalizedPhone,
            channel = request.channel
        )

        return paymentRepository.createInitiated(
            leaseId = leaseId,
            invoiceId = invoiceId,
            reference = charge.reference,
            amountKes = request.amountKes,
            phoneE164 = normalizedPhone,
            channel = request.channel.trim().lowercase().ifEmpty { "mobile_money" },
            authorizationUrl = charge.authorizationUrl,
            displayText = charge.displayText
        ).toResponse()
    }

    fun handlePaystackWebhook(rawBodyBytes: ByteArray, signatureHeader: String?): WebhookAckResponse {
        if (!paystackClient.verifyWebhookSignature(rawBodyBytes, signatureHeader)) {
            throw ForbiddenException("Invalid Paystack webhook signature")
        }

        val rootObject = try {
            json.parseToJsonElement(rawBodyBytes.toString(Charsets.UTF_8)).jsonObject
        } catch (_: Exception) {
            throw ValidationException("Malformed webhook JSON payload")
        }

        val eventName = rootObject["event"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val dataObject = rootObject["data"] as? JsonObject
        val reference = dataObject?.get("reference")?.jsonPrimitive?.contentOrNull?.trim()
        val amountSubunit = dataObject?.get("amount")?.jsonPrimitive?.longOrNull

        if (eventName.isEmpty() || reference.isNullOrEmpty()) {
            throw ValidationException("Webhook payload missing event or data.reference")
        }

        val eventKey = "$eventName:$reference"

        dataSource.connection.use { conn ->
            val previousAutoCommit = conn.autoCommit
            conn.autoCommit = false
            try {
                val isFirstTime = paymentRepository.tryMarkWebhookProcessed(conn, eventKey, eventName)
                if (!isFirstTime) {
                    conn.commit()
                    return WebhookAckResponse(status = "accepted", duplicate = true)
                }

                val payment = paymentRepository.findByReferenceForUpdate(conn, reference)
                if (payment == null) {
                    logger.warn("Webhook received for unknown payment reference: {}", reference)
                    conn.commit()
                    return WebhookAckResponse(status = "accepted", duplicate = false)
                }

                when (eventName) {
                    "charge.success" -> {
                        val paidKes = amountSubunit?.let { it / 100L } ?: payment.amountKes
                        if (paidKes != payment.amountKes) {
                            logger.warn(
                                "Webhook amount mismatch for reference {}: expected {} KES, got {} KES",
                                reference,
                                payment.amountKes,
                                paidKes
                            )
                            paymentRepository.updateStatus(conn, payment.id, "AMOUNT_MISMATCH")
                        } else if (payment.status != "PAID") {
                            paymentRepository.updateStatus(conn, payment.id, "PAID")
                            if (payment.invoiceId != null) {
                                paymentRepository.applyPaymentToInvoice(conn, payment.invoiceId, payment.amountKes)
                            }
                            ledgerRepository.appendEntry(
                                conn = conn,
                                leaseId = payment.leaseId,
                                invoiceId = payment.invoiceId,
                                paymentId = payment.id,
                                entryType = "RENT_PAYMENT",
                                direction = "CREDIT",
                                amountKes = payment.amountKes,
                                reference = payment.reference,
                                description = "Paystack payment settled (${payment.channel})"
                            )
                        }
                    }

                    "charge.failed", "transfer.failed" -> {
                        if (payment.status != "PAID") {
                            paymentRepository.updateStatus(conn, payment.id, "FAILED")
                        }
                    }

                    else -> {
                        logger.info("Ignoring unhandled Paystack webhook event: {}", eventName)
                    }
                }

                conn.commit()
                return WebhookAckResponse(status = "accepted", duplicate = false)
            } catch (ex: Exception) {
                conn.rollback()
                throw ex
            } finally {
                conn.autoCommit = previousAutoCommit
            }
        }
    }

    private fun parseUuid(raw: String, field: String): UUID =
        try {
            UUID.fromString(raw.trim())
        } catch (_: IllegalArgumentException) {
            throw ValidationException("Invalid UUID format for $field")
        }

    private fun PaymentRecord.toResponse(): PaymentResponse = PaymentResponse(
        id = id.toString(),
        leaseId = leaseId.toString(),
        invoiceId = invoiceId?.toString(),
        reference = reference,
        amountKes = amountKes,
        phoneE164 = phoneE164,
        channel = channel,
        status = status,
        authorizationUrl = authorizationUrl,
        displayText = displayText,
        createdAt = DateTimeFormatter.ISO_INSTANT.format(createdAt),
        updatedAt = DateTimeFormatter.ISO_INSTANT.format(updatedAt)
    )
}