package com.enderjavier.updriverassistant.licensing

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class StoredLicense(
    val licenseToken: String,
    val refreshToken: String?,
    val expiresAtEpochMs: Long?,
    val plan: String?,
)

data class LicenseState(
    val isInitialized: Boolean = false,
    val activeLicense: StoredLicense? = null,
    val validation: LicenseValidationResult = LicenseValidationResult(
        validity = LicenseValidity.MISSING,
        reason = "Licencia no evaluada",
    ),
)

object LicenseStore {
    private const val PREFS_NAME = "updriver_license_store"
    private const val KEY_LICENSE_TOKEN = "license_token"
    private const val KEY_REFRESH_TOKEN = "refresh_token"
    private const val KEY_EXPIRES_AT = "expires_at"
    private const val KEY_PLAN = "plan"

    private var prefs: SharedPreferences? = null
    private val mutableState = MutableStateFlow(LicenseState())
    val state: StateFlow<LicenseState> = mutableState.asStateFlow()

    fun initialize(context: Context) {
        if (prefs != null) {
            return
        }

        prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val license = loadLicense()
        val validation = runCatching {
            DeviceIdentityProvider.getIdentity()
        }.map { identity ->
            LicenseValidator.validate(license, identity)
        }.getOrElse {
            LicenseValidationResult(
                validity = LicenseValidity.MALFORMED,
                reason = it.message ?: "No pude evaluar la licencia local",
            )
        }
        mutableState.value = LicenseState(
            isInitialized = true,
            activeLicense = license,
            validation = validation,
        )
    }

    fun saveLicense(license: StoredLicense) {
        val sharedPrefs = requireNotNull(prefs) { "LicenseStore no esta inicializado" }
        sharedPrefs.edit()
            .putString(KEY_LICENSE_TOKEN, license.licenseToken)
            .putString(KEY_REFRESH_TOKEN, license.refreshToken)
            .putString(KEY_PLAN, license.plan)
            .putLong(KEY_EXPIRES_AT, license.expiresAtEpochMs ?: -1L)
            .apply()

        mutableState.value = LicenseState(
            isInitialized = true,
            activeLicense = license,
            validation = validateCurrentLicense(),
        )
    }

    fun clearLicense() {
        val sharedPrefs = requireNotNull(prefs) { "LicenseStore no esta inicializado" }
        sharedPrefs.edit().clear().apply()
        mutableState.value = LicenseState(
            isInitialized = true,
            activeLicense = null,
            validation = validateCurrentLicense(),
        )
    }

    fun refreshValidation() {
        mutableState.value = mutableState.value.copy(validation = validateCurrentLicense())
    }

    private fun loadLicense(): StoredLicense? {
        val sharedPrefs = requireNotNull(prefs) { "LicenseStore no esta inicializado" }
        val token = sharedPrefs.getString(KEY_LICENSE_TOKEN, null) ?: return null
        val refreshToken = sharedPrefs.getString(KEY_REFRESH_TOKEN, null)
        val expiresAt = sharedPrefs.getLong(KEY_EXPIRES_AT, -1L).takeIf { it > 0L }
        val plan = sharedPrefs.getString(KEY_PLAN, null)

        return StoredLicense(
            licenseToken = token,
            refreshToken = refreshToken,
            expiresAtEpochMs = expiresAt,
            plan = plan,
        )
    }

    private fun validateCurrentLicense(): LicenseValidationResult {
        val license = loadLicense()
        val identity = runCatching { DeviceIdentityProvider.getIdentity() }.getOrElse {
            return LicenseValidationResult(
                validity = LicenseValidity.MALFORMED,
                reason = it.message ?: "No pude cargar identidad del dispositivo",
            )
        }

        return LicenseValidator.validate(license, identity)
    }
}
