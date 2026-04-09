package com.enderjavier.updriverassistant.licensing

interface LicenseApi {
    suspend fun startActivation(request: ActivationStartRequest): ActivationStartResponse

    suspend fun confirmActivation(request: ActivationConfirmRequest): ActivationConfirmResponse

    suspend fun revalidate(request: RevalidateLicenseRequest): ActivationConfirmResponse

    suspend fun getCurrentLicense(): LicenseSnapshot
}
