package ke.p_pay.android.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import ke.p_pay.android.ui.screens.AuthScreen
import ke.p_pay.android.ui.screens.PaymentsNotificationsScreen
import ke.p_pay.android.ui.screens.PortfolioScreen
import ke.p_pay.android.viewmodel.AuthViewModel
import ke.p_pay.android.viewmodel.PaymentsNotificationsViewModel
import ke.p_pay.android.viewmodel.PortfolioViewModel

private object Routes {
    const val AUTH = "auth"
    const val PORTFOLIO = "portfolio"
    const val PAYMENTS = "payments"
}

@Composable
fun PPayNavHost(
    authViewModel: AuthViewModel,
    portfolioViewModel: PortfolioViewModel,
    paymentsViewModel: PaymentsNotificationsViewModel
) {
    val navController = rememberNavController()
    val authState by authViewModel.uiState.collectAsState()
    val portfolioState by portfolioViewModel.uiState.collectAsState()
    val paymentsState by paymentsViewModel.uiState.collectAsState()

    val isAuthenticated = authState.session != null

    LaunchedEffect(isAuthenticated) {
        if (isAuthenticated) {
            portfolioViewModel.refreshAll()
            paymentsViewModel.refreshAll()
            navController.navigate(Routes.PORTFOLIO) {
                popUpTo(Routes.AUTH) { inclusive = true }
                launchSingleTop = true
            }
        } else {
            navController.navigate(Routes.AUTH) {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = if (isAuthenticated) Routes.PORTFOLIO else Routes.AUTH
    ) {
        composable(Routes.AUTH) {
            AuthScreen(
                uiState = authState,
                onPhoneChanged = authViewModel::onPhoneChanged,
                onEmailChanged = authViewModel::onEmailChanged,
                onRoleSelected = authViewModel::onRoleSelected,
                onOtpCodeChanged = authViewModel::onOtpCodeChanged,
                onRequestOtp = authViewModel::requestOtp,
                onResendOtp = authViewModel::resendOtp,
                onVerifyOtp = authViewModel::verifyOtp,
                onClearMessages = authViewModel::clearMessages
            )
        }

        composable(Routes.PORTFOLIO) {
            PortfolioScreen(
                uiState = portfolioState,
                onRefresh = {
                    portfolioViewModel.refreshAll()
                    paymentsViewModel.refreshAll()
                },
                onSelectLeaseForLedger = portfolioViewModel::selectLeaseForLedger,
                onCreateProperty = portfolioViewModel::createProperty,
                onCreateUnit = portfolioViewModel::createUnit,
                onCreateLease = portfolioViewModel::createLease,
                onCreateInvoice = portfolioViewModel::createInvoice,
                onNavigateToPayments = {
                    paymentsViewModel.refreshAll()
                    navController.navigate(Routes.PAYMENTS) {
                        launchSingleTop = true
                    }
                },
                onLogout = authViewModel::logout,
                onClearMessages = portfolioViewModel::clearMessages
            )
        }

        composable(Routes.PAYMENTS) {
            PaymentsNotificationsScreen(
                uiState = paymentsState,
                actorRole = authState.session?.role,
                defaultPhone = authState.session?.phoneE164,
                leases = portfolioState.leases,
                invoices = portfolioState.invoices,
                onRefresh = paymentsViewModel::refreshAll,
                onInitiatePayment = { leaseId, invoiceId, amountKes, phone, channel ->
                    paymentsViewModel.initiatePayment(leaseId, invoiceId, amountKes, phone, channel)
                },
                onSendNotification = paymentsViewModel::sendNotification,
                onBackToPortfolio = {
                    navController.popBackStack(Routes.PORTFOLIO, inclusive = false)
                },
                onClearMessages = paymentsViewModel::clearMessages
            )
        }
    }
}
