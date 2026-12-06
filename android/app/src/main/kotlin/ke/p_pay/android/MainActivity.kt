package ke.p_pay.android

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import ke.p_pay.android.ui.PPayNavHost
import ke.p_pay.android.ui.theme.PPayTheme
import ke.p_pay.android.viewmodel.AuthViewModel
import ke.p_pay.android.viewmodel.PaymentsNotificationsViewModel
import ke.p_pay.android.viewmodel.PortfolioViewModel

class MainActivity : ComponentActivity() {

    private val app: PPayApplication
        get() = application as PPayApplication

    private val authViewModel: AuthViewModel by viewModels {
        AuthViewModel.Factory(app)
    }

    private val portfolioViewModel: PortfolioViewModel by viewModels {
        PortfolioViewModel.Factory(app)
    }

    private val paymentsViewModel: PaymentsNotificationsViewModel by viewModels {
        PaymentsNotificationsViewModel.Factory(app)
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        app.syncFcmTokenIfAuthenticated()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestNotificationPermissionIfNeeded()

        setContent {
            PPayTheme {
                PPayNavHost(
                    authViewModel = authViewModel,
                    portfolioViewModel = portfolioViewModel,
                    paymentsViewModel = paymentsViewModel
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        app.syncFcmTokenIfAuthenticated()
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED

        if (!granted) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
