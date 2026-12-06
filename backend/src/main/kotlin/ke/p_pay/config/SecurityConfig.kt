package ke.p_pay.config

import java.security.KeyFactory
import java.security.interfaces.RSAPrivateKey
import java.security.interfaces.RSAPublicKey
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

data class RsaKeyPair(
    val publicKey: RSAPublicKey,
    val privateKey: RSAPrivateKey
)

object SecurityConfig {
    fun loadRsaKeyPair(publicKeyPem: String, privateKeyPem: String): RsaKeyPair {
        val publicKey = parsePublicKey(publicKeyPem)
        val privateKey = parsePrivateKey(privateKeyPem)
        return RsaKeyPair(publicKey = publicKey, privateKey = privateKey)
    }

    internal fun parsePublicKey(pem: String): RSAPublicKey {
        val cleaned = pem
            .replace("-----BEGIN PUBLIC KEY-----", "")
            .replace("-----END PUBLIC KEY-----", "")
            .replace(Regex("\\s+"), "")
        val decoded = Base64.getDecoder().decode(cleaned)
        val spec = X509EncodedKeySpec(decoded)
        return KeyFactory.getInstance("RSA").generatePublic(spec) as RSAPublicKey
    }

    internal fun parsePrivateKey(pem: String): RSAPrivateKey {
        val cleaned = pem
            .replace("-----BEGIN PRIVATE KEY-----", "")
            .replace("-----END PRIVATE KEY-----", "")
            .replace(Regex("\\s+"), "")
        val decoded = Base64.getDecoder().decode(cleaned)
        val spec = PKCS8EncodedKeySpec(decoded)
        return KeyFactory.getInstance("RSA").generatePrivate(spec) as RSAPrivateKey
    }
}
