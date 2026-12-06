package ke.p_pay.config

import com.google.auth.oauth2.GoogleCredentials
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import java.io.File
import java.io.FileInputStream
import org.slf4j.LoggerFactory

object FirebaseConfig {
    private val logger = LoggerFactory.getLogger(FirebaseConfig::class.java)

    fun initializeIfConfigured(credentialsPath: String): Boolean {
        val trimmedPath = credentialsPath.trim()
        if (trimmedPath.isEmpty()) {
            logger.warn("FCM_CREDENTIALS_PATH is empty; skipping Firebase Admin initialization")
            return false
        }

        val credFile = File(trimmedPath)
        if (!credFile.exists() || !credFile.isFile) {
            logger.warn("FCM credentials file not found at configured path; skipping Firebase Admin initialization")
            return false
        }

        if (FirebaseApp.getApps().isNotEmpty()) {
            return true
        }

        FileInputStream(credFile).use { stream ->
            val options = FirebaseOptions.builder()
                .setCredentials(GoogleCredentials.fromStream(stream))
                .build()
            FirebaseApp.initializeApp(options)
        }
        logger.info("Firebase Admin SDK initialized successfully")
        return true
    }
}
