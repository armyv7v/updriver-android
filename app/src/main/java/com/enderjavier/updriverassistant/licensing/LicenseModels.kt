package com.enderjavier.updriverassistant.licensing

data class ActivationStartRequest(
    val licenseCode: String,
    val installationId: String,
    val deviceFingerprint: String,
    val publicKeyPem: String,
    val appVersion: String,
    val platform: String = "android",
)

data class ActivationStartResponse(
    val activationId: String,
    val challenge: String,
    val licenseStatus: String,
)

data class ActivationConfirmRequest(
    val activationId: String,
    val signature: String,
    val installationId: String,
)

data class ActivationConfirmResponse(
    val licenseToken: String,
    val refreshToken: String?,
    val expiresAtEpochMs: Long?,
    val plan: String?,
)

data class RevalidateLicenseRequest(
    val licenseToken: String,
    val installationId: String,
    val deviceFingerprint: String,
)

data class LicenseSnapshot(
    val licenseId: String,
    val status: String,
    val plan: String?,
    val expiresAtEpochMs: Long?,
    val deviceFingerprint: String,
    val installationId: String,
)

enum class LicenseValidity {
    VALID,
    MISSING,
    MALFORMED,
    EXPIRED,
    INSTALLATION_MISMATCH,
    DEVICE_MISMATCH,
    UNSIGNED,
}

data class LicenseValidationResult(
    val validity: LicenseValidity,
    val snapshot: LicenseSnapshot? = null,
    val reason: String,
)
