package ke.p_pay.android.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import ke.p_pay.android.network.InvoiceDto
import ke.p_pay.android.network.LeaseDto
import ke.p_pay.android.viewmodel.PaymentsNotificationsUiState

@Composable
fun PaymentsNotificationsScreen(
    uiState: PaymentsNotificationsUiState,
    actorRole: String?,
    defaultPhone: String?,
    leases: List<LeaseDto>,
    invoices: List<InvoiceDto>,
    onRefresh: () -> Unit,
    onInitiatePayment: (leaseId: String, invoiceId: String?, amountKes: Long, phone: String, channel: String) -> Unit,
    onSendNotification: (recipientUserId: String, title: String, body: String) -> Unit,
    onBackToPortfolio: () -> Unit,
    onClearMessages: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val isManager = actorRole in setOf("LANDLORD", "AGENT", "ADMIN")

    var paymentLeaseId by rememberSaveable { mutableStateOf("") }
    var paymentInvoiceId by rememberSaveable { mutableStateOf("") }
    var paymentAmount by rememberSaveable { mutableStateOf("") }
    var paymentPhone by rememberSaveable { mutableStateOf(defaultPhone.orEmpty()) }
    var paymentChannel by rememberSaveable { mutableStateOf("mobile_money") }

    var notifRecipientId by rememberSaveable { mutableStateOf("") }
    var notifTitle by rememberSaveable { mutableStateOf("") }
    var notifBody by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(leases, defaultPhone) {
        if (paymentLeaseId.isBlank() && leases.isNotEmpty()) {
            paymentLeaseId = leases.first().id
        }
        if (paymentPhone.isBlank() && !defaultPhone.isNullOrBlank()) {
            paymentPhone = defaultPhone
        }
        if (notifRecipientId.isBlank() && leases.isNotEmpty()) {
            notifRecipientId = leases.first().tenantUserId
        }
    }

    LaunchedEffect(invoices, paymentLeaseId) {
        if (paymentInvoiceId.isBlank() && paymentLeaseId.isNotBlank()) {
            val matching = invoices.firstOrNull { it.leaseId == paymentLeaseId && it.balanceKes > 0L }
                ?: invoices.firstOrNull { it.leaseId == paymentLeaseId }
            if (matching != null) {
                paymentInvoiceId = matching.id
                if (paymentAmount.isBlank() && matching.balanceKes > 0L) {
                    paymentAmount = matching.balanceKes.toString()
                }
            }
        }
    }

    LaunchedEffect(uiState.errorMessage, uiState.statusMessage) {
        val msg = uiState.errorMessage ?: uiState.statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            onClearMessages()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Payments & Alerts",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onRefresh) { Text("Sync") }
                        OutlinedButton(onClick = onBackToPortfolio) { Text("Portfolio") }
                    }
                }
            }

            if (uiState.isLoading) {
                item {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Initiate M-Pesa / Paystack Charge",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        OutlinedTextField(
                            value = paymentLeaseId,
                            onValueChange = { paymentLeaseId = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Lease ID") },
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = paymentInvoiceId,
                            onValueChange = { paymentInvoiceId = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Invoice ID (Optional)") },
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = paymentPhone,
                            onValueChange = { paymentPhone = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Payer Phone (07..., 011..., or +254...)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = paymentAmount,
                                onValueChange = { paymentAmount = it.filter { c -> c.isDigit() } },
                                modifier = Modifier.weight(1f),
                                label = { Text("Amount (KES)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                            OutlinedTextField(
                                value = paymentChannel,
                                onValueChange = { paymentChannel = it },
                                modifier = Modifier.weight(1f),
                                label = { Text("Channel") },
                                singleLine = true
                            )
                        }
                        Button(
                            onClick = {
                                onInitiatePayment(
                                    paymentLeaseId,
                                    paymentInvoiceId.takeIf { it.isNotBlank() },
                                    paymentAmount.toLongOrNull() ?: 0L,
                                    paymentPhone,
                                    paymentChannel
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Send Charge Prompt")
                        }

                        val latest = uiState.lastInitiatedPayment
                        if (latest != null) {
                            Text(
                                text = "Ref: ${latest.reference} • Status: ${latest.status}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                            if (!latest.displayText.isNullOrBlank()) {
                                Text(
                                    text = latest.displayText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            if (isManager) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Send Push Alert via Backend FCM",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            OutlinedTextField(
                                value = notifRecipientId,
                                onValueChange = { notifRecipientId = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Recipient User ID") },
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = notifTitle,
                                onValueChange = { notifTitle = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Alert Title") },
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = notifBody,
                                onValueChange = { notifBody = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Alert Message") },
                                minLines = 2,
                                maxLines = 4
                            )
                            Button(
                                onClick = {
                                    onSendNotification(notifRecipientId, notifTitle, notifBody)
                                    notifTitle = ""
                                    notifBody = ""
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Dispatch Notification")
                            }
                        }
                    }
                }
            }

            item {
                val report = uiState.arrearsReport
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Overdue Arrears Report",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (report == null || report.items.isEmpty()) {
                            Text(
                                text = "No overdue arrears.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Text(
                                text = "Total Arrears: KES ${report.totalOutstandingKes} across ${report.leasesInArrears} lease(s)",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.error
                            )
                            report.items.forEach { item ->
                                Text(
                                    text = "${item.propertyName} • Unit ${item.unitCode} • KES ${item.totalArrearsKes} (${item.overdueInvoiceCount} overdue)",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Payments (${uiState.payments.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            items(uiState.payments, key = { it.id }) { payment ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "${payment.reference} • KES ${payment.amountKes} • ${payment.status}",
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${payment.phoneE164} • ${payment.channel} • ${payment.createdAt}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                Text(
                    text = "Notifications (${uiState.notifications.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            items(uiState.notifications, key = { it.id }) { notif ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "${notif.title} • ${notif.deliveryStatus}",
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = notif.body,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}
