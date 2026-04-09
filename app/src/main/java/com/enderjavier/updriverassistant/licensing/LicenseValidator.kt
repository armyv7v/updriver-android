package com.enderjavier.updriverassistant.licensing

import org.json.JSONArray
import org.json.JSONObject
import java.util.Base64

object LicenseValidator {
    fun validate(
        license: StoredLicense?,
        identity: DeviceIdentity,
        signatureVerifier: LicenseSignatureVerifier = KeyStoreLicenseSignatureVerifier,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): LicenseValidationResult {
        if (license == null || license.licenseToken.isBlank()) {
            return LicenseValidationResult(
                validity = LicenseValidity.MISSING,
                reason = "No hay licencia almacenada",
            )
        }

        val parts = license.licenseToken.split('.')
        if (parts.size != 3) {
            return LicenseValidationResult(
                validity = LicenseValidity.MALFORMED,
                reason = "El token no tiene formato JWT/JWS valido",
            )
        }

        val payloadJson = decodeBase64Url(parts[1]) ?: return LicenseValidationResult(
            validity = LicenseValidity.MALFORMED,
            reason = "No pude decodificar el payload de la licencia",
        )

        val payload = runCatching { JSONObject(payloadJson) }.getOrNull() ?: return LicenseValidationResult(
            validity = LicenseValidity.MALFORMED,
            reason = "El payload de la licencia no es JSON valido",
        )

        val installationId = payload.optString("installationId")
        if (installationId.isNotBlank() && installationId != identity.installationId) {
            return LicenseValidationResult(
                validity = LicenseValidity.INSTALLATION_MISMATCH,
                snapshot = payload.toSnapshot(),
                reason = "La licencia pertenece a otra instalacion",
            )
        }

        val deviceFingerprint = payload.optString("deviceFingerprint")
        if (deviceFingerprint.isNotBlank() && deviceFingerprint != identity.deviceFingerprint) {
            return LicenseValidationResult(
                validity = LicenseValidity.DEVICE_MISMATCH,
                snapshot = payload.toSnapshot(),
                reason = "La licencia pertenece a otro dispositivo",
            )
        }

        val expiresAt = payload.optLong("exp", 0L)
            .takeIf { it > 0L }
            ?.let { it * 1000L }
        if (expiresAt != null && expiresAt <= nowEpochMs) {
            return LicenseValidationResult(
                validity = LicenseValidity.EXPIRED,
                snapshot = payload.toSnapshot(),
                reason = "La licencia esta expirada",
            )
        }

        val signatureOk = signatureVerifier.verify(
            signingInput = "${parts[0]}.${parts[1]}".toByteArray(Charsets.UTF_8),
            signature = decodeBase64UrlBytes(parts[2]) ?: ByteArray(0),
        )

        if (!signatureOk) {
            return LicenseValidationResult(
                validity = LicenseValidity.UNSIGNED,
                snapshot = payload.toSnapshot(),
                reason = "La licencia no pudo validar su firma con la configuracion actual",
            )
        }

        return LicenseValidationResult(
            validity = LicenseValidity.VALID,
            snapshot = payload.toSnapshot(),
            reason = "Licencia valida",
        )
    }

    private fun JSONObject.toSnapshot(): LicenseSnapshot {
        return LicenseSnapshot(
            licenseId = optString("sub"),
            status = optString("status", "active"),
            plan = optString("plan").takeIf { it.isNotBlank() },
            expiresAtEpochMs = optLong("exp", 0L).takeIf { it > 0L }?.let { it * 1000L },
            deviceFingerprint = optString("deviceFingerprint"),
            installationId = optString("installationId"),
        )
    }

    private fun decodeBase64Url(value: String): String? {
        return decodeBase64UrlBytes(value)?.toString(Charsets.UTF_8)
    }

    private fun decodeBase64UrlBytes(value: String): ByteArray? {
        return runCatching { Base64.getUrlDecoder().decode(value) }.getOrNull()
    }
}

interface LicenseSignatureVerifier {
    fun verify(signingInput: ByteArray, signature: ByteArray): Boolean
}

object NoOpLicenseSignatureVerifier : LicenseSignatureVerifier {
    override fun verify(signingInput: ByteArray, signature: ByteArray): Boolean {
        return false
    }
}

object KeyStoreLicenseSignatureVerifier : LicenseSignatureVerifier {
    override fun verify(signingInput: ByteArray, signature: ByteArray): Boolean {
        return try {
            val keyStore = java.security.KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            val publicKey = keyStore.getCertificate("updriver-license-device-key")?.publicKey
                ?: return false
            
            val verifier = java.security.Signature.getInstance("SHA256withECDSA")
            verifier.initVerify(publicKey)
            verifier.update(signingInput)
            verifier.verify(signature)
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
}
