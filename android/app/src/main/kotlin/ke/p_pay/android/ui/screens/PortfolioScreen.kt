package ke.p_pay.android.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import ke.p_pay.android.viewmodel.PortfolioUiState

@Composable
fun PortfolioScreen(
    uiState: PortfolioUiState,
    onRefresh: () -> Unit,
    onSelectLeaseForLedger: (String) -> Unit,
    onCreateProperty: (name: String, county: String, town: String?, addressLine: String?) -> Unit,
    onCreateUnit: (propertyId: String, code: String, monthlyRentKes: Long, depositKes: Long) -> Unit,
    onCreateLease: (
        unitId: String,
        tenantPhone: String,
        monthlyRentKes: Long,
        depositKes: Long,
        billingDayOfMonth: Int,
        startDate: String,
        endDate: String?
    ) -> Unit,
    onCreateInvoice: (
        leaseId: String,
        billingPeriod: String,
        dueDate: String,
        amountKes: Long,
        description: String?
    ) -> Unit,
    onNavigateToPayments: () -> Unit,
    onLogout: () -> Unit,
    onClearMessages: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val isManager = uiState.profile?.role in setOf("LANDLORD", "AGENT", "ADMIN")

    var propName by rememberSaveable { mutableStateOf("") }
    var propCounty by rememberSaveable { mutableStateOf("") }
    var propTown by rememberSaveable { mutableStateOf("") }
    var propAddress by rememberSaveable { mutableStateOf("") }

    var unitPropertyId by rememberSaveable { mutableStateOf("") }
    var unitCode by rememberSaveable { mutableStateOf("") }
    var unitRent by rememberSaveable { mutableStateOf("") }
    var unitDeposit by rememberSaveable { mutableStateOf("") }

    var leaseUnitId by rememberSaveable { mutableStateOf("") }
    var leaseTenantPhone by rememberSaveable { mutableStateOf("") }
    var leaseRent by rememberSaveable { mutableStateOf("") }
    var leaseDeposit by rememberSaveable { mutableStateOf("") }
    var leaseBillingDay by rememberSaveable { mutableStateOf("5") }
    var leaseStartDate by rememberSaveable { mutableStateOf("2026-12-01") }

    var invoiceLeaseId by rememberSaveable { mutableStateOf("") }
    var invoicePeriod by rememberSaveable { mutableStateOf("2026-12") }
    var invoiceDueDate by rememberSaveable { mutableStateOf("2026-12-05") }
    var invoiceAmount by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(uiState.properties) {
        if (unitPropertyId.isBlank() && uiState.properties.isNotEmpty()) {
            unitPropertyId = uiState.properties.first().id
        }
    }

    LaunchedEffect(uiState.units) {
        if (leaseUnitId.isBlank() && uiState.units.isNotEmpty()) {
            leaseUnitId = uiState.units.first().id
        }
    }

    LaunchedEffect(uiState.leases, uiState.selectedLeaseIdForLedger) {
        val targetLease = uiState.selectedLeaseIdForLedger ?: uiState.leases.firstOrNull()?.id
        if (!targetLease.isNullOrBlank()) {
            invoiceLeaseId = targetLease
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
                    Column {
                        Text(
                            text = "P-Pay Portfolio",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${uiState.profile?.resolvedPhone?.ifBlank { null } ?: "Account"} • ${uiState.profile?.role ?: "USER"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onRefresh) { Text("Sync") }
                        OutlinedButton(onClick = onLogout) { Text("Sign Out") }
                    }
                }
            }

            if (uiState.isLoading) {
                item {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }

            item {
                Button(
                    onClick = onNavigateToPayments,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Payments, Arrears & Notifications")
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
                            Text("New Property", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            OutlinedTextField(
                                value = propName,
                                onValueChange = { propName = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Property Name") },
                                singleLine = true
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = propCounty,
                                    onValueChange = { propCounty = it },
                                    modifier = Modifier.weight(1f),
                                    label = { Text("County") },
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = propTown,
                                    onValueChange = { propTown = it },
                                    modifier = Modifier.weight(1f),
                                    label = { Text("Town") },
                                    singleLine = true
                                )
                            }
                            OutlinedTextField(
                                value = propAddress,
                                onValueChange = { propAddress = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Address Line") },
                                singleLine = true
                            )
                            Button(
                                onClick = {
                                    onCreateProperty(propName, propCounty, propTown, propAddress)
                                    propName = ""
                                    propCounty = ""
                                    propTown = ""
                                    propAddress = ""
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Save Property")
                            }
                        }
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
                            Text("New Unit", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            OutlinedTextField(
                                value = unitPropertyId,
                                onValueChange = { unitPropertyId = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Property ID") },
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = unitCode,
                                onValueChange = { unitCode = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Unit Code (e.g. A1)") },
                                singleLine = true
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = unitRent,
                                    onValueChange = { unitRent = it.filter { c -> c.isDigit() } },
                                    modifier = Modifier.weight(1f),
                                    label = { Text("Monthly Rent (KES)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                )
                                OutlinedTextField(
                                    value = unitDeposit,
                                    onValueChange = { unitDeposit = it.filter { c -> c.isDigit() } },
                                    modifier = Modifier.weight(1f),
                                    label = { Text("Deposit (KES)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                )
                            }
                            Button(
                                onClick = {
                                    onCreateUnit(
                                        unitPropertyId,
                                        unitCode,
                                        unitRent.toLongOrNull() ?: 0L,
                                        unitDeposit.toLongOrNull() ?: 0L
                                    )
                                    unitCode = ""
                                    unitRent = ""
                                    unitDeposit = ""
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Add Unit")
                            }
                        }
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
                            Text("Create Lease", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            OutlinedTextField(
                                value = leaseUnitId,
                                onValueChange = { leaseUnitId = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Unit ID") },
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = leaseTenantPhone,
                                onValueChange = { leaseTenantPhone = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Tenant Phone (07..., 011..., or +254...)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = leaseRent,
                                    onValueChange = { leaseRent = it.filter { c -> c.isDigit() } },
                                    modifier = Modifier.weight(1f),
                                    label = { Text("Rent (KES)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                )
                                OutlinedTextField(
                                    value = leaseDeposit,
                                    onValueChange = { leaseDeposit = it.filter { c -> c.isDigit() } },
                                    modifier = Modifier.weight(1f),
                                    label = { Text("Deposit (KES)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = leaseBillingDay,
                                    onValueChange = { leaseBillingDay = it.filter { c -> c.isDigit() } },
                                    modifier = Modifier.weight(1f),
                                    label = { Text("Billing Day (1-28)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                )
                                OutlinedTextField(
                                    value = leaseStartDate,
                                    onValueChange = { leaseStartDate = it },
                                    modifier = Modifier.weight(1f),
                                    label = { Text("Start Date (YYYY-MM-DD)") },
                                    singleLine = true
                                )
                            }
                            Button(
                                onClick = {
                                    onCreateLease(
                                        leaseUnitId,
                                        leaseTenantPhone,
                                        leaseRent.toLongOrNull() ?: 0L,
                                        leaseDeposit.toLongOrNull() ?: 0L,
                                        leaseBillingDay.toIntOrNull() ?: 5,
                                        leaseStartDate,
                                        null
                                    )
                                    leaseTenantPhone = ""
                                    leaseRent = ""
                                    leaseDeposit = ""
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Activate Lease")
                            }
                        }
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
                            Text("Issue Invoice", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            OutlinedTextField(
                                value = invoiceLeaseId,
                                onValueChange = { invoiceLeaseId = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Lease ID") },
                                singleLine = true
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = invoicePeriod,
                                    onValueChange = { invoicePeriod = it },
                                    modifier = Modifier.weight(1f),
                                    label = { Text("Period (YYYY-MM)") },
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = invoiceDueDate,
                                    onValueChange = { invoiceDueDate = it },
                                    modifier = Modifier.weight(1f),
                                    label = { Text("Due Date (YYYY-MM-DD)") },
                                    singleLine = true
                                )
                            }
                            OutlinedTextField(
                                value = invoiceAmount,
                                onValueChange = { invoiceAmount = it.filter { c -> c.isDigit() } },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Amount (KES)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                            Button(
                                onClick = {
                                    onCreateInvoice(
                                        invoiceLeaseId,
                                        invoicePeriod,
                                        invoiceDueDate,
                                        invoiceAmount.toLongOrNull() ?: 0L,
                                        null
                                    )
                                    invoiceAmount = ""
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Issue Invoice")
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Properties (${uiState.properties.size}) • Units (${uiState.units.size}) • Leases (${uiState.leases.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            items(uiState.leases, key = { it.id }) { lease ->
                val isSelected = uiState.selectedLeaseIdForLedger == lease.id
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surface
                        }
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "${lease.propertyName ?: "Property"} • Unit ${lease.unitCode ?: lease.unitId}",
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Rent: KES ${lease.monthlyRentKes} • Status: ${lease.status}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        FilterChip(
                            selected = isSelected,
                            onClick = { onSelectLeaseForLedger(lease.id) },
                            label = { Text("View Ledger") }
                        )
                    }
                }
            }

            item {
                Text(
                    text = "Invoices (${uiState.invoices.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            items(uiState.invoices, key = { it.id }) { invoice ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "${invoice.billingPeriod} • Due ${invoice.dueDate} • ${invoice.status}",
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Billed: KES ${invoice.amountKes} | Paid: KES ${invoice.amountPaidKes} | Balance: KES ${invoice.balanceKes}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            item {
                val statement = uiState.ledgerStatement
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Append-Only Ledger Statement",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (statement == null) {
                            Text(
                                text = "Select a lease above to inspect debit/credit entries.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Text(
                                text = "Debits: KES ${statement.totalDebitsKes} • Credits: KES ${statement.totalCreditsKes} • Net Balance: KES ${statement.netBalanceKes}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            HorizontalDivider()
                            statement.entries.forEach { entry ->
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${entry.direction} • KES ${entry.amountKes} • ${entry.entryType}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Ref: ${entry.reference} • ${entry.createdAt}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
