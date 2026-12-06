package ke.p_pay.android.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import ke.p_pay.android.PPayApplication
import ke.p_pay.android.auth.SessionTokens
import ke.p_pay.android.network.ApiException
import ke.p_pay.android.network.PPayApiClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AuthUiState(
    val phone: String = "",
    val selectedRole: String = "LANDLORD",
    val otpCode: String = "",
    val otpSent: Boolean = false,
    val isLoading: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val session: SessionTokens? = null
)

class AuthViewModel(
    private val app: PPayApplication,
    private val apiClient: PPayApiClient
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        AuthUiState(session = app.tokenStore.currentSession())
    )
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            app.tokenStore.sessionFlow.collect { currentSession ->
                _uiState.update { state ->
                    state.copy(
                        session = currentSession,
                        otpSent = if (currentSession != null) false else state.otpSent
                    )
                }
            }
        }
    }

    fun onPhoneChanged(value: String) {
        _uiState.update {
            it.copy(phone = value, errorMessage = null, statusMessage = null)
        }
    }

    fun onRoleSelected(role: String) {
        val normalized = role.trim().uppercase().takeIf {
            it in setOf("LANDLORD", "AGENT", "TENANT")
        } ?: "LANDLORD"
        _uiState.update {
            it.copy(selectedRole = normalized, errorMessage = null)
        }
    }

    fun onOtpCodeChanged(value: String) {
        _uiState.update {
            it.copy(otpCode = value.filter { ch -> ch.isDigit() }.take(8), errorMessage = null)
        }
    }

    fun requestOtp() {
        val cleanPhone = _uiState.value.phone.trim()
        if (cleanPhone.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Enter a valid phone number.") }
            return
        }

        val roleToSend = if (_uiState.value.selectedRole == "TENANT") "TENANT" else "LANDLORD"

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, statusMessage = null) }
            try {
                val res = apiClient.requestOtp(phone = cleanPhone, role = roleToSend)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        otpSent = true,
                        statusMessage = res.message
                    )
                }
            } catch (ex: ApiException) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = ex.message ?: "Failed to send OTP.")
                }
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = "Unexpected error requesting OTP.")
                }
            }
        }
    }

    fun verifyOtp() {
        val cleanPhone = _uiState.value.phone.trim()
        val cleanCode = _uiState.value.otpCode.trim()
        if (cleanPhone.isEmpty() || cleanCode.length < 4) {
            _uiState.update { it.copy(errorMessage = "Enter phone number and verification code.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, statusMessage = null) }
            try {
                val auth = apiClient.verifyOtp(phone = cleanPhone, code = cleanCode)
                app.syncFcmTokenIfAuthenticated()
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        otpCode = "",
                        otpSent = false,
                        errorMessage = null,
                        statusMessage = "Signed in as ${auth.user.role}."
                    )
                }
            } catch (ex: ApiException) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = ex.message ?: "OTP verification failed.")
                }
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = "Unexpected error verifying OTP.")
                }
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            apiClient.logout()
            _uiState.update {
                AuthUiState(session = null)
            }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, statusMessage = null) }
    }

    class Factory(private val app: PPayApplication) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(AuthViewModel::class.java)) {
                return AuthViewModel(app = app, apiClient = app.apiClient) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
