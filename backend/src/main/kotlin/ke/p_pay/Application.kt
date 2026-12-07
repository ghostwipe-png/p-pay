package ke.p_pay

import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.calllogging.CallLogging
import ke.p_pay.auth.AuthRepository
import ke.p_pay.auth.AuthService
import ke.p_pay.auth.JwtService
import ke.p_pay.auth.MobitechSmsClient
import ke.p_pay.auth.authRoutes
import ke.p_pay.config.AppConfig
import ke.p_pay.config.DatabaseConfig
import ke.p_pay.config.MigrationConfig
import ke.p_pay.config.SecurityConfig
import ke.p_pay.invoices.InvoiceRepository
import ke.p_pay.invoices.InvoiceService
import ke.p_pay.invoices.invoiceRoutes
import ke.p_pay.leases.LeaseRepository
import ke.p_pay.leases.LeaseService
import ke.p_pay.leases.leaseRoutes
import ke.p_pay.ledger.LedgerRepository
import ke.p_pay.ledger.LedgerService
import ke.p_pay.ledger.ledgerRoutes
import ke.p_pay.notifications.FcmService
import ke.p_pay.notifications.NotificationRepository
import ke.p_pay.notifications.NotificationService
import ke.p_pay.notifications.notificationRoutes
import ke.p_pay.payments.PaymentRepository
import ke.p_pay.payments.PaymentService
import ke.p_pay.payments.PaystackClient
import ke.p_pay.payments.paymentRoutes
import ke.p_pay.plugins.configureAuthentication
import ke.p_pay.plugins.configureHealthCheck
import ke.p_pay.plugins.configureRateLimit
import ke.p_pay.plugins.configureRouting
import ke.p_pay.plugins.configureSerialization
import ke.p_pay.plugins.configureStatusPages
import ke.p_pay.properties.PropertyRepository
import ke.p_pay.properties.PropertyService
import ke.p_pay.properties.propertyRoutes
import ke.p_pay.units.UnitRepository
import ke.p_pay.units.UnitService
import ke.p_pay.units.unitRoutes
import ke.p_pay.users.UserRepository
import ke.p_pay.users.UserService
import ke.p_pay.users.userRoutes

fun main(args: Array<String>) {
    io.ktor.server.netty.EngineMain.main(args)
}

fun Application.module() {
    val config = AppConfig.fromEnv()
    val keyPair = SecurityConfig.loadRsaKeyPair(
        publicKeyPem = config.jwtPublicKeyPem,
        privateKeyPem = config.jwtPrivateKeyPem
    )

    if (config.runMigrationsOnStartup) {
        MigrationConfig.runMigrations(
            directUrl = config.databaseDirectUrl,
            directUser = config.databaseDirectUser,
            directPassword = config.databaseDirectPassword
        )
    }

    val runtimeDataSource = DatabaseConfig.createPooledDataSource(config)
    DatabaseConfig.connectExposed(runtimeDataSource)

    install(CallLogging)
    configureSerialization()
    configureAuthentication(config, keyPair)
    configureRateLimit(config)
    configureStatusPages()
    configureHealthCheck(runtimeDataSource)

    val jwtService = JwtService(config, keyPair)
    val mobitechSmsClient = MobitechSmsClient(
        apiKey = System.getenv("MOBITECH_API_KEY").orEmpty(),
        senderId = System.getenv("MOBITECH_SENDER_ID")?.takeIf { it.isNotBlank() } ?: "FULL_CIRCLE",
        serviceId = System.getenv("MOBITECH_SERVICE_ID")?.toIntOrNull() ?: 0,
        endpointUrl = System.getenv("MOBITECH_ENDPOINT_URL")?.takeIf { it.isNotBlank() }
            ?: "https://app.mobitechtechnologies.com/sms/sendsms"
    )
    val authRepository = AuthRepository(runtimeDataSource)
    val authService = AuthService(
        authRepository = authRepository,
        jwtService = jwtService,
        mobitechSmsClient = mobitechSmsClient
    )

    val userRepository = UserRepository(runtimeDataSource)
    val userService = UserService(userRepository)

    val propertyRepository = PropertyRepository(runtimeDataSource)
    val propertyService = PropertyService(propertyRepository)

    val unitRepository = UnitRepository(runtimeDataSource)
    val unitService = UnitService(unitRepository, propertyRepository)

    val leaseRepository = LeaseRepository(runtimeDataSource)
    val leaseService = LeaseService(leaseRepository, unitRepository, propertyRepository)

    val ledgerRepository = LedgerRepository(runtimeDataSource)
    val ledgerService = LedgerService(ledgerRepository, leaseRepository)

    val invoiceRepository = InvoiceRepository(runtimeDataSource)
    val invoiceService = InvoiceService(invoiceRepository, leaseRepository)

    val paystackClient = PaystackClient(
        baseUrl = config.paystackBaseUrl,
        secretKey = config.paystackSecretKey,
        callbackUrl = config.paystackCallbackUrl
    )
    val paymentRepository = PaymentRepository(runtimeDataSource)
    val paymentService = PaymentService(
        dataSource = runtimeDataSource,
        paymentRepository = paymentRepository,
        leaseRepository = leaseRepository,
        invoiceRepository = invoiceRepository,
        ledgerRepository = ledgerRepository,
        paystackClient = paystackClient
    )

    val fcmService = FcmService(
        projectId = System.getenv("FCM_PROJECT_ID"),
        credentialsJson = System.getenv("FCM_CREDENTIALS_JSON"),
        credentialsFilePath = config.fcmCredentialsPath
    )
    val notificationRepository = NotificationRepository(runtimeDataSource)
    val notificationService = NotificationService(notificationRepository, fcmService)

    configureRouting {
        authRoutes(authService)
        userRoutes(userService)
        propertyRoutes(propertyService)
        unitRoutes(unitService)
        leaseRoutes(leaseService)
        invoiceRoutes(invoiceService)
        ledgerRoutes(ledgerService)
        paymentRoutes(paymentService)
        notificationRoutes(notificationService)
    }
}
