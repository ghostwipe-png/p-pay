package ke.p_pay.notifications

import com.google.auth.oauth2.GoogleCredentials
import java.io.ByteArrayInputStream
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration
import ke.p_pay.common.AppException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.slf4j.LoggerFactory

@Serializable
private data class FcmNotificationPayload(
    val title: String,
    val body: String
)

@Serializable
private data class FcmMessageBody(
    val token: String,
    val notification: FcmNotificationPayload,
    val data: Map<String, String>? = null
)

@Serializable
private data class FcmSendRequest(
    val message: FcmMessageBody
)

class FcmService(
    private val projectId: String?,
    private val credentialsJson: String?,
    private val credentialsFilePath: String?
) {
    private val logger = LoggerFactory.getLogger(FcmService::class.java)
    private val httpClient: HttpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(10))
        .build()

    private val json = Json {
        encodeDefaults = false
        ignoreUnknownKeys = true
    }

    private val fcmScope = "https://www.googleapis.com/auth/firebase.messaging"

    fun sendPush(
        token: String,
        title: String,
        body: String,
        data: Map<String, String> = emptyMap()
    ): String {
        val resolvedProjectId = projectId?.trim()?.takeIf { it.isNotEmpty() }
            ?: throw AppException("FCM project ID is not configured")

        val credentials = loadCredentials().createScoped(listOf(fcmScope))
        credentials.refreshIfExpired()
        val accessToken = credentials.accessToken?.tokenValue
            ?: throw AppException("Failed to obtain Google OAuth2 access token for FCM")

        val payload = FcmSendRequest(
            message = FcmMessageBody(
                token = token,
                notification = FcmNotificationPayload(title = title, body = body),
                data = data.takeIf { it.isNotEmpty() }
            )
        )
        val bodyJson = json.encodeToString(FcmSendRequest.serializer(), payload)
        val endpoint = URI.create(
            "https://fcm.googleapis.com/v1/projects/$resolvedProjectId/messages:send"
        )

        val request = HttpRequest.newBuilder(endpoint)
            .timeout(Duration.ofSeconds(15))
            .header("Authorization", "Bearer $accessToken")
            .header("Content-Type", "application/json; charset=UTF-8")
            .POST(HttpRequest.BodyPublishers.ofString(bodyJson, StandardCharsets.UTF_8))
            .build()

        val response = try {
            httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
        } catch (ex: Exception) {
            logger.warn("FCM v1 request failed: {}", ex.message)
            return "FAILED"
        }

        return if (response.statusCode() in 200..299) {
            "SENT"
        } else {
            logger.warn("FCM v1 non-2xx response ({}): {}", response.statusCode(), response.body())
            "FAILED"
        }
    }

    private fun loadCredentials(): GoogleCredentials {
        val rawJson = credentialsJson?.trim()?.takeIf { it.isNotEmpty() }
        if (rawJson != null) {
            return GoogleCredentials.fromStream(
                ByteArrayInputStream(rawJson.toByteArray(StandardCharsets.UTF_8))
            )
        }

        val pathStr = credentialsFilePath?.trim()?.takeIf { it.isNotEmpty() }
        if (pathStr != null) {
            val path = Path.of(pathStr)
            if (Files.isRegularFile(path)) {
                Files.newInputStream(path).use { stream ->
                    return GoogleCredentials.fromStream(stream)
                }
            }
        }

        return GoogleCredentials.getApplicationDefault()
    }
}
