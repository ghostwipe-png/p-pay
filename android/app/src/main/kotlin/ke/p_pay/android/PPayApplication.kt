package ke.p_pay.android

import android.app.Application
import com.google.firebase.messaging.FirebaseMessaging
import ke.p_pay.android.auth.TokenStore
import ke.p_pay.android.network.PPayApiClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class PPayApplication : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var tokenStore: TokenStore
        private set

    lateinit var apiClient: PPayApiClient
        private set

    override fun onCreate() {
        super.onCreate()
        tokenStore = TokenStore(this)
        apiClient = PPayApiClient(tokenStore = tokenStore)
        syncFcmTokenIfAuthenticated()
    }

    fun syncFcmTokenIfAuthenticated() {
        if (tokenStore.currentSession() == null) return
        runCatching {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                val cleanToken = token?.trim().orEmpty()
                if (cleanToken.isNotEmpty() && tokenStore.currentSession() != null) {
                    appScope.launch {
                        runCatching {
                            apiClient.updateFcmToken(cleanToken)
                        }
                    }
                }
            }
        }
    }
}
