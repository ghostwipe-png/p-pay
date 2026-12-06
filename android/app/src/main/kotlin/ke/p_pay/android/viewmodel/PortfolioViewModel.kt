package ke.p_pay.android.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import ke.p_pay.android.PPayApplication
import ke.p_pay.android.network.ApiException
import ke.p_pay.android.network.CreateInvoiceRequest
import ke.p_pay.android.network.CreateLeaseRequest
import ke.p_pay.android.network.CreatePropertyRequest
import ke.p_pay.android.network.CreateUnitRequest
import ke.p_pay.android.network.InvoiceDto
import ke.p_pay.android.network.LeaseDto
import ke.p_pay.android.network.LedgerEntryDto
import ke.p_pay.android.network.LedgerStatementResponse
import ke.p_pay.android.network.PropertyDto
import ke.p_pay.android.network.UnitDto
import ke.p_pay.android.network.UserDto
import ke.p_pay.android.network.PPayApiClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PortfolioUiState(
    val profile: UserDto? = null,
    val properties: List<PropertyDto> = emptyList(),
    val units: List<UnitDto> = emptyList(),
    val leases: List<LeaseDto> = emptyList(),
    val invoices: List<InvoiceDto> = emptyList(),
    val selectedLeaseIdForLedger: String? = null,
    val ledgerStatement: LedgerStatementResponse? = null,
    val isLoading: Boolean = false,
    val isLedgerLoading: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

class PortfolioViewModel(
    private val app: PPayApplication,
    private val apiClient: PPayApiClient
) : ViewModel() {

    private val _uiState = MutableStateFlow(PortfolioUiState())
    val uiState: StateFlow<PortfolioUiState> = _uiState.asStateFlow()

    fun refreshAll() {
        if (app.tokenStore.currentSession() == null) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val profile = apiClient.getMe()
                val props = apiClient.listProperties().items
                val units = apiClient.listUnits().items
                val leases = apiClient.listLeases().items
                val invoices = apiClient.listInvoices().items

                val activeLeaseId = _uiState.value.selectedLeaseIdForLedger
                    ?.takeIf { id -> leases.any { it.id == id } }
                    ?: leases.firstOrNull()?.id

                val ledger = if (activeLeaseId != null) {
                    runCatching { apiClient.getLedgerStatement(activeLeaseId) }.getOrNull()
                } else {
                    null
                }

                _uiState.update {
                    it.copy(
                        profile = profile,
                        properties = props,
                        units = units,
                        leases = leases,
                        invoices = invoices,
                        selectedLeaseIdForLedger = activeLeaseId,
                        ledgerStatement = ledger,
                        isLoading = false,
                        errorMessage = null
                    )
                }
            } catch (ex: ApiException) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = ex.message ?: "Failed to load portfolio data.")
                }
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = "Unexpected error loading portfolio data.")
                }
            }
        }
    }

    fun selectLeaseForLedger(leaseId: String) {
        _uiState.update { it.copy(selectedLeaseIdForLedger = leaseId, isLedgerLoading = true, errorMessage = null) }
        viewModelScope.launch {
            try {
                val statement = apiClient.getLedgerStatement(leaseId)
                _uiState.update {
                    it.copy(
                        selectedLeaseIdForLedger = leaseId,
                        ledgerStatement = statement,
                        isLedgerLoading = false
                    )
                }
            } catch (ex: ApiException) {
                _uiState.update {
                    it.copy(
                        isLedgerLoading = false,
                        errorMessage = ex.message ?: "Failed to load ledger statement."
                    )
                }
            }
        }
    }

    fun createProperty(name: String, county: String, town: String?, addressLine: String?) {
        val cleanName = name.trim()
        val cleanCounty = county.trim()
        if (cleanName.isEmpty() || cleanCounty.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Property name and county are required.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, statusMessage = null) }
            try {
                val created = apiClient.createProperty(
                    CreatePropertyRequest(
                        name = cleanName,
                        county = cleanCounty,
                        town = town?.trim()?.takeIf { it.isNotEmpty() },
                        addressLine = addressLine?.trim()?.takeIf { it.isNotEmpty() }
                    )
                )
                _uiState.update {
                    it.copy(
                        properties = listOf(created) + it.properties,
                        isLoading = false,
                        statusMessage = "Property \"${created.name}\" created."
                    )
                }
            } catch (ex: ApiException) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = ex.message ?: "Failed to create property.")
                }
            }
        }
    }

    fun createUnit(propertyId: String, code: String, monthlyRentKes: Long, depositKes: Long) {
        val cleanCode = code.trim()
        if (propertyId.isBlank() || cleanCode.isEmpty() || monthlyRentKes <= 0L || depositKes < 0L) {
            _uiState.update { it.copy(errorMessage = "Enter valid unit code and rent/deposit amounts.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, statusMessage = null) }
            try {
                val created = apiClient.createUnit(
                    CreateUnitRequest(
                        propertyId = propertyId,
                        code = cleanCode,
                        monthlyRentKes = monthlyRentKes,
                        depositKes = depositKes
                    )
                )
                _uiState.update {
                    it.copy(
                        units = listOf(created) + it.units,
                        isLoading = false,
                        statusMessage = "Unit ${created.code} added."
                    )
                }
            } catch (ex: ApiException) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = ex.message ?: "Failed to create unit.")
                }
            }
        }
    }

    fun createLease(
        unitId: String,
        tenantPhone: String,
        monthlyRentKes: Long,
        depositKes: Long,
        billingDayOfMonth: Int,
        startDate: String,
        endDate: String?
    ) {
        val cleanPhone = tenantPhone.trim()
        val cleanStart = startDate.trim()
        if (unitId.isBlank() || cleanPhone.isEmpty() || cleanStart.isEmpty() || monthlyRentKes <= 0L) {
            _uiState.update { it.copy(errorMessage = "Complete unit, tenant phone, rent, and start date.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, statusMessage = null) }
            try {
                val created = apiClient.createLease(
                    CreateLeaseRequest(
                        unitId = unitId,
                        tenantPhone = cleanPhone,
                        monthlyRentKes = monthlyRentKes,
                        depositKes = depositKes,
                        billingDayOfMonth = billingDayOfMonth.coerceIn(1, 28),
                        startDate = cleanStart,
                        endDate = endDate?.trim()?.takeIf { it.isNotEmpty() }
                    )
                )
                refreshAll()
                _uiState.update {
                    it.copy(
                        selectedLeaseIdForLedger = created.id,
                        statusMessage = "Lease created for ${created.tenantPhone ?: cleanPhone}."
                    )
                }
            } catch (ex: ApiException) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = ex.message ?: "Failed to create lease.")
                }
            }
        }
    }

    fun createInvoice(
        leaseId: String,
        billingPeriod: String,
        dueDate: String,
        amountKes: Long,
        description: String?
    ) {
        val cleanPeriod = billingPeriod.trim()
        val cleanDue = dueDate.trim()
        if (leaseId.isBlank() || cleanPeriod.isEmpty() || cleanDue.isEmpty() || amountKes <= 0L) {
            _uiState.update { it.copy(errorMessage = "Complete lease, billing period, due date, and amount.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, statusMessage = null) }
            try {
                val created = apiClient.createInvoice(
                    CreateInvoiceRequest(
                        leaseId = leaseId,
                        billingPeriod = cleanPeriod,
                        dueDate = cleanDue,
                        amountKes = amountKes,
                        description = description?.trim()?.takeIf { it.isNotEmpty() }
                    )
                )
                val ledger = runCatching { apiClient.getLedgerStatement(leaseId) }.getOrNull()
                _uiState.update {
                    it.copy(
                        invoices = listOf(created) + it.invoices,
                        selectedLeaseIdForLedger = leaseId,
                        ledgerStatement = ledger ?: it.ledgerStatement,
                        isLoading = false,
                        statusMessage = "Invoice ${created.billingPeriod} issued."
                    )
                }
            } catch (ex: ApiException) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = ex.message ?: "Failed to issue invoice.")
                }
            }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, statusMessage = null) }
    }

    val ledgerEntries: List<LedgerEntryDto>
        get() = _uiState.value.ledgerStatement?.entries.orEmpty()

    class Factory(private val app: PPayApplication) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(PortfolioViewModel::class.java)) {
                return PortfolioViewModel(app = app, apiClient = app.apiClient) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
