package ke.p_pay.config

data class AppConfig(
    val serverPort: Int,
    val appEnv: String,
    val runMigrationsOnStartup: Boolean,
    val databasePooledUrl: String,
    val databaseDirectUrl: String,
    val databaseDirectUser: String?,
    val databaseDirectPassword: String?,
    val dbPoolMaxSize: Int,
    val jwtPrivateKeyPem: String,
    val jwtPublicKeyPem: String,
    val jwtIssuer: String,
    val jwtAudience: String,
    val jwtAccessTtlSeconds: Long,
    val jwtRefreshTtlSeconds: Long,
    val paystackBaseUrl: String,
    val paystackSecretKey: String,
    val paystackPublicKey: String,
    val paystackCallbackUrl: String,
    val fcmCredentialsPath: String,
    val corsAllowedOrigins: List<String>,
    val otpRateLimitPerWindow: Int,
    val paymentInitRateLimitPerWindow: Int
) {
    companion object {
        fun fromEnv(env: Map<String, String> = System.getenv()): AppConfig {
            fun required(name: String): String =
                env[name]?.trim()?.takeIf { it.isNotEmpty() }
                    ?: error("Missing required environment variable: $name")

            val pooledUrl = required("DATABASE_POOLED_URL")
            require(pooledUrl.contains("-pooler")) {
                "DATABASE_POOLED_URL must point to a Neon pooled endpoint (-pooler)"
            }

            val directUrl = required("DATABASE_DIRECT_URL")
            val poolSize = (env["DB_POOL_MAX_SIZE"]?.trim()?.toIntOrNull() ?: 10).coerceIn(1, 10)

            val origins = (env["CORS_ALLOWED_ORIGINS"] ?: "http://localhost:8080")
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            require(origins.isNotEmpty() && origins.none { it == "*" }) {
                "CORS_ALLOWED_ORIGINS must specify explicit origins and must not contain '*'"
            }

            return AppConfig(
                serverPort = env["SERVER_PORT"]?.trim()?.toIntOrNull() ?: 8080,
                appEnv = env["APP_ENV"]?.trim()?.takeIf { it.isNotEmpty() } ?: "production",
                runMigrationsOnStartup = env["RUN_MIGRATIONS_ON_STARTUP"]?.trim()?.toBooleanStrictOrNull() ?: false,
                databasePooledUrl = pooledUrl,
                databaseDirectUrl = directUrl,
                databaseDirectUser = env["DATABASE_DIRECT_USER"]?.trim()?.takeIf { it.isNotEmpty() },
                databaseDirectPassword = env["DATABASE_DIRECT_PASSWORD"],
                dbPoolMaxSize = poolSize,
                jwtPrivateKeyPem = required("JWT_PRIVATE_KEY_PEM").replace("\\n", "\n"),
                jwtPublicKeyPem = required("JWT_PUBLIC_KEY_PEM").replace("\\n", "\n"),
                jwtIssuer = required("JWT_ISSUER"),
                jwtAudience = required("JWT_AUDIENCE"),
                jwtAccessTtlSeconds = env["JWT_ACCESS_TTL_SECONDS"]?.trim()?.toLongOrNull() ?: 900L,
                jwtRefreshTtlSeconds = env["JWT_REFRESH_TTL_SECONDS"]?.trim()?.toLongOrNull() ?: 2_592_000L,
                paystackBaseUrl = env["PAYSTACK_BASE_URL"]?.trim()?.takeIf { it.isNotEmpty() } ?: "https://api.paystack.co",
                paystackSecretKey = required("PAYSTACK_SECRET_KEY"),
                paystackPublicKey = required("PAYSTACK_PUBLIC_KEY"),
                paystackCallbackUrl = env["PAYSTACK_CALLBACK_URL"]?.trim().orEmpty(),
                fcmCredentialsPath = required("FCM_CREDENTIALS_PATH"),
                corsAllowedOrigins = origins,
                otpRateLimitPerWindow = env["OTP_RATE_LIMIT_PER_WINDOW"]?.trim()?.toIntOrNull() ?: 5,
                paymentInitRateLimitPerWindow = env["PAYMENT_INIT_RATE_LIMIT_PER_WINDOW"]?.trim()?.toIntOrNull() ?: 20
            )
        }
    }
}