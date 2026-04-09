package com.enderjavier.updriverassistant.licensing


/**
 * Implementación de prueba sin backend.
 * En producción se debe reemplazar con la implementación real.
 */
object NoOpLicenseApi : LicenseApi {
    override suspend fun startActivation(request: ActivationStartRequest): ActivationStartResponse {
        // Simula el desafío desde el backend
        return ActivationStartResponse(
            activationId = "act-${request.licenseCode.take(8)}",
            challenge = "simulated-challenge",
            licenseStatus = "PENDING_ACTIVATION"
        )
    }

    override suspend fun confirmActivation(request: ActivationConfirmRequest): ActivationConfirmResponse {
        // [BYPASS DEBUG]: Genera un JWT y lo autofirma con la llave del dispositivo
        val headerJson = """{"alg":"ES256","typ":"JWT"}"""
        val expiresEpochSec = (System.currentTimeMillis() + 31536000000L) / 1000
        val payloadJson = """{"sub":"debug-license-123","status":"active","plan":"debug-premium","installationId":"${request.installationId}","exp":$expiresEpochSec}"""

        val encoder = java.util.Base64.getUrlEncoder().withoutPadding()
        val b64Header = encoder.encodeToString(headerJson.toByteArray())
        val b64Payload = encoder.encodeToString(payloadJson.toByteArray())

        val signingInput = "$b64Header.$b64Payload".toByteArray(Charsets.UTF_8)
        val signatureRaw = java.util.Base64.getDecoder().decode(KeystoreSigner.signChallenge(signingInput))
        val b64Signature = encoder.encodeToString(signatureRaw)

        val validDebugToken = "$b64Header.$b64Payload.$b64Signature"

        return ActivationConfirmResponse(
            licenseToken = validDebugToken,
            refreshToken = "simulated-refresh-token",
            expiresAtEpochMs = System.currentTimeMillis() + 31536000000L, // 1 year
            plan = "debug-premium"
        )
    }

    override suspend fun revalidate(request: RevalidateLicenseRequest): ActivationConfirmResponse {
        // Simula revalidación exitosa
        return ActivationConfirmResponse(
            licenseToken = request.licenseToken,
            refreshToken = "simulated-refresh-token",
            expiresAtEpochMs = System.currentTimeMillis() + 31536000000L,
            plan = "premium"
        )
    }

    override suspend fun getCurrentLicense(): LicenseSnapshot {
        // Retorna licencia local si existe, o estado inicial
        return LicenseSnapshot(
            licenseId = "",
            status = "NO_LICENSE",
            plan = null,
            expiresAtEpochMs = null,
            deviceFingerprint = "",
            installationId = ""
        )
    }
}
