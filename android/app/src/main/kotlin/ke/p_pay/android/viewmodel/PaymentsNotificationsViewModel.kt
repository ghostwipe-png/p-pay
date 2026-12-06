package ke.p_pay.android.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import ke.p_pay.android.PPayApplication
import ke.p_pay.android.network.ApiException
import ke.p_pay.android.network.ArrearsReportDto
import ke.p_pay.android.network.InitiatePaymentRequest
import ke.p_pay.android.network.NotificationDto
import ke.p_pay.android.network.PPayApiClient
import ke.p_pay.android.network.PaymentDto
import ke.p_pay.android.network.SendNotificationRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PaymentsNotificationsUiState(
    val payments: List<PaymentDto> = emptyList(),
    val notifications: List<NotificationDto> = emptyList(),
    val arrearsReport: ArrearsReportDto? = null,
    val lastInitiatedPayment: PaymentDto? = null,
    val isLoading: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

class PaymentsNotificationsViewModel(
    private val app: PPayApplication,
    private val apiClient: PPayApiClient
) : ViewModel() {

    private val _uiState = MutableStateFlow(PaymentsNotificationsUiState())
    val uiState: StateFlow<PaymentsNotificationsUiState> = _uiState.asStateFlow()

    fun refreshAll() {
        if (app.tokenStore.currentSession() == null) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val payments = apiClient.listPayments().items
                val notifications = apiClient.listNotifications().items
                val arrears = runCatching { apiClient.getArrearsReport() }.getOrNull()

                _uiState.update {
                    it.copy(
                        payments = payments,
                        notifications = notifications,
                        arrearsReport = arrears,
                        isLoading = false,
                        errorMessage = null
                    )
                }
            } catch (ex: ApiException) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = ex.message ?: "Failed to load payments and notifications."
                    )
                }
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Unexpected error loading payments and notifications."
                    )
                }
            }
        }
    }

    fun initiatePayment(
        leaseId: String,
        invoiceId: String?,
        amountKes: Long,
        phone: String,
        channel: String = "mobile_money"
    ) {
        val cleanPhone = phone.trim()
        if (leaseId.isBlank() || cleanPhone.isEmpty() || amountKes <= 0L) {
            _uiState.update { it.copy(errorMessage = "Enter a valid lease, phone number, and amount.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, statusMessage = null) }
            try {
                val created = apiClient.initiatePayment(
                    InitiatePaymentRequest(
                        leaseId = leaseId,
                        invoiceId = invoiceId?.trim()?.takeIf { it.isNotEmpty() },
                        amountKes = amountKes,
                        phone = cleanPhone,
                        channel = channel.trim().ifEmpty { "mobile_money" }
                    )
                )
                _uiState.update {
                    it.copy(
                        payments = listOf(created) + it.payments,
                        lastInitiatedPayment = created,
                        isLoading = false,
                        statusMessage = "STK/charge prompt initiated (${created.reference})."
                    )
                }
            } catch (ex: ApiException) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = ex.message ?: "Failed to initiate payment."
                    )
                }
            }
        }
    }

    fun sendNotification(
        recipientUserId: String,
        title: String,
        body: String
    ) {
        val cleanTitle = title.trim()
        val cleanBody = body.trim()
        if (recipientUserId.isBlank() || cleanTitle.isEmpty() || cleanBody.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Select a recipient and enter title and message.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, statusMessage = null) }
            try {
                val created = apiClient.sendNotification(
                    SendNotificationRequest(
                        recipientUserId = recipientUserId.trim(),
                        title = cleanTitle,
                        body = cleanBody
                    )
                )
                _uiState.update {
                    it.copy(
                        notifications = listOf(created) + it.notifications,
                        isLoading = false,
                        statusMessage = "Notification status: ${created.deliveryStatus}."
                    )
                }
            } catch (ex: ApiException) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = ex.message ?: "Failed to send notification."
                    )
                }
            }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, statusMessage = null) }
    }

    class Factory(private val app: PPayApplication) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(PaymentsNotificationsViewModel::class.java)) {
                return PaymentsNotificationsViewModel(app = app, apiClient = app.apiClient) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
