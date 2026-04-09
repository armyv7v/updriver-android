package com.enderjavier.updriverassistant.licensing

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.Signature
import java.security.PrivateKey
import java.security.PublicKey
import java.util.Base64

object KeystoreSigner {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "updriver-license-device-key"
    private const val SIGNATURE_ALGORITHM = "SHA256withECDSA"

    fun ensureKeyPair() {
        val keyStore = openKeyStore()
        if (keyStore.containsAlias(KEY_ALIAS)) {
            return
        }

        val generator = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY,
        )
            .setAlgorithmParameterSpec(java.security.spec.ECGenParameterSpec("secp256r1"))
            .setDigests(KeyProperties.DIGEST_SHA256, KeyProperties.DIGEST_SHA512)
            .setUserAuthenticationRequired(false)
            .build()

        generator.initialize(spec)
        generator.generateKeyPair()
    }

    fun signChallenge(challenge: ByteArray): String {
        val privateKey = openKeyStore().getKey(KEY_ALIAS, null) as? PrivateKey
            ?: error("No existe clave privada para licensing")

        val signature = Signature.getInstance(SIGNATURE_ALGORITHM)
        signature.initSign(privateKey)
        signature.update(challenge)
        return Base64.getEncoder().encodeToString(signature.sign())
    }

    fun getPublicKeyPem(): String {
        val base64 = Base64.getMimeEncoder(64, "\n".toByteArray()).encodeToString(getPublicKeyEncoded())
        return buildString {
            appendLine("-----BEGIN PUBLIC KEY-----")
            appendLine(base64)
            append("-----END PUBLIC KEY-----")
        }
    }

    fun getPublicKeyEncoded(): ByteArray {
        val certificate = openKeyStore().getCertificate(KEY_ALIAS)
            ?: error("No existe certificado publico para licensing")
        val publicKey = certificate.publicKey as? PublicKey
            ?: error("La clave publica de licensing es nula")
        return publicKey.encoded
    }

    private fun openKeyStore(): KeyStore {
        return KeyStore.getInstance(ANDROID_KEYSTORE).apply {
            load(null)
        }
    }
}
