package com.enderjavier.updriverassistant.licensing

import android.content.Context
import android.content.SharedPreferences
import java.security.MessageDigest
import java.util.UUID

data class DeviceIdentity(
    val installationId: String,
    val deviceFingerprint: String,
    val publicKeyPem: String,
)

object DeviceIdentityProvider {
    private const val PREFS_NAME = "updriver_license_identity"
    private const val KEY_INSTALLATION_ID = "installation_id"

    private var prefs: SharedPreferences? = null

    fun initialize(context: Context) {
        if (prefs != null) {
            return
        }

        prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        ensureInstallationId()
        KeystoreSigner.ensureKeyPair()
    }

    fun getIdentity(): DeviceIdentity {
        val installationId = ensureInstallationId()
        val publicKeyPem = KeystoreSigner.getPublicKeyPem()
        val fingerprint = sha256Hex(KeystoreSigner.getPublicKeyEncoded())

        return DeviceIdentity(
            installationId = installationId,
            deviceFingerprint = fingerprint,
            publicKeyPem = publicKeyPem,
        )
    }

    private fun ensureInstallationId(): String {
        val sharedPrefs = requireNotNull(prefs) { "DeviceIdentityProvider no esta inicializado" }
        val current = sharedPrefs.getString(KEY_INSTALLATION_ID, null)
        if (!current.isNullOrBlank()) {
            return current
        }

        val created = UUID.randomUUID().toString()
        sharedPrefs.edit().putString(KEY_INSTALLATION_ID, created).apply()
        return created
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString(separator = "") { byte -> "%02x".format(byte) }
    }
}
