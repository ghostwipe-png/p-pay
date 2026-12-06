package ke.p_pay.android.auth

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SessionTokens(
    val accessToken: String,
    val refreshToken: String,
    val userId: String,
    val role: String,
    val phoneE164: String? = null
)

class TokenStore(context: Context) {
    private val appContext = context.applicationContext

    private val prefs: SharedPreferences = createEncryptedPrefs(appContext)

    private val _sessionFlow = MutableStateFlow(readSessionFromPrefs())
    val sessionFlow: StateFlow<SessionTokens?> = _sessionFlow.asStateFlow()

    fun currentSession(): SessionTokens? = _sessionFlow.value

    @Synchronized
    fun saveSession(session: SessionTokens) {
        prefs.edit()
            .putString(KEY_ACCESS_TOKEN, session.accessToken)
            .putString(KEY_REFRESH_TOKEN, session.refreshToken)
            .putString(KEY_USER_ID, session.userId)
            .putString(KEY_ROLE, session.role)
            .putString(KEY_PHONE_E164, session.phoneE164)
            .apply()
        _sessionFlow.value = session
    }

    @Synchronized
    fun updateTokens(accessToken: String, refreshToken: String) {
        val existing = _sessionFlow.value ?: return
        val updated = existing.copy(
            accessToken = accessToken,
            refreshToken = refreshToken
        )
        prefs.edit()
            .putString(KEY_ACCESS_TOKEN, accessToken)
            .putString(KEY_REFRESH_TOKEN, refreshToken)
            .apply()
        _sessionFlow.value = updated
    }

    @Synchronized
    fun clearSession() {
        prefs.edit().clear().apply()
        _sessionFlow.value = null
    }

    private fun readSessionFromPrefs(): SessionTokens? {
        val access = prefs.getString(KEY_ACCESS_TOKEN, null)?.takeIf { it.isNotBlank() } ?: return null
        val refresh = prefs.getString(KEY_REFRESH_TOKEN, null)?.takeIf { it.isNotBlank() } ?: return null
        val userId = prefs.getString(KEY_USER_ID, null)?.takeIf { it.isNotBlank() } ?: return null
        val role = prefs.getString(KEY_ROLE, null)?.takeIf { it.isNotBlank() } ?: return null
        val phone = prefs.getString(KEY_PHONE_E164, null)
        return SessionTokens(
            accessToken = access,
            refreshToken = refresh,
            userId = userId,
            role = role,
            phoneE164 = phone
        )
    }

    private fun createEncryptedPrefs(context: Context): SharedPreferences {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()

        return EncryptedSharedPreferences.create(
            context,
            PREFS_FILE_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    companion object {
        private const val PREFS_FILE_NAME = "p_pay_secure_session_prefs"
        private const val KEY_ACCESS_TOKEN = "access_token"
        private const val KEY_REFRESH_TOKEN = "refresh_token"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_ROLE = "role"
        private const val KEY_PHONE_E164 = "phone_e164"
    }
}
