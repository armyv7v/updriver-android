package com.enderjavier.updriverassistant.config

import android.content.Context
import android.content.SharedPreferences
import com.enderjavier.updriverassistant.domain.DriverProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object DriverProfileStore {
    private const val PREFS_NAME = "updriver_profile"
    private const val KEY_NAME = "profile_name"
    private const val KEY_MIN_PAYOUT_PER_KM = "min_payout_per_km"
    private const val KEY_MAX_PICKUP_KM = "max_pickup_km"
    private const val KEY_MIN_PAYOUT_PER_HOUR = "min_payout_per_hour"
    private const val KEY_MIN_SAFETY_LEVEL = "min_safety_level"

    private var prefs: SharedPreferences? = null
    private val mutableState = MutableStateFlow(defaultProfile())
    val state: StateFlow<DriverProfile> = mutableState.asStateFlow()

    fun initialize(context: Context) {
        if (prefs != null) {
            return
        }

        prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        mutableState.value = load()
    }

    fun current(): DriverProfile = mutableState.value

    fun updateMinPayoutPerKm(value: Double) = update { it.copy(minPayoutPerKm = value) }

    fun updateMaxPickupKm(value: Double) = update { it.copy(maxPickupKm = value) }

    fun updateMinPayoutPerHour(value: Double) = update { it.copy(minPayoutPerHour = value) }

    fun updateMinSafetyLevel(value: Int) = update { it.copy(minSafetyLevel = value) }

    private fun update(transform: (DriverProfile) -> DriverProfile) {
        val updated = transform(mutableState.value)
        mutableState.value = updated
        persist(updated)
    }

    private fun load(): DriverProfile {
        val sharedPrefs = prefs ?: return defaultProfile()
        return DriverProfile(
            name = sharedPrefs.getString(KEY_NAME, "Calibrado") ?: "Calibrado",
            minPayoutPerKm = sharedPrefs.getFloat(KEY_MIN_PAYOUT_PER_KM, 800f).toDouble(),
            maxPickupKm = sharedPrefs.getFloat(KEY_MAX_PICKUP_KM, 3.0f).toDouble(),
            minPayoutPerHour = sharedPrefs.getFloat(KEY_MIN_PAYOUT_PER_HOUR, 15000f).toDouble(),
            minSafetyLevel = sharedPrefs.getInt(KEY_MIN_SAFETY_LEVEL, 3),
        )
    }

    private fun persist(profile: DriverProfile) {
        prefs?.edit()
            ?.putString(KEY_NAME, profile.name)
            ?.putFloat(KEY_MIN_PAYOUT_PER_KM, profile.minPayoutPerKm.toFloat())
            ?.putFloat(KEY_MAX_PICKUP_KM, profile.maxPickupKm.toFloat())
            ?.putFloat(KEY_MIN_PAYOUT_PER_HOUR, profile.minPayoutPerHour.toFloat())
            ?.putInt(KEY_MIN_SAFETY_LEVEL, profile.minSafetyLevel)
            ?.apply()
    }

    private fun defaultProfile() = DriverProfile(
        name = "Calibrado",
        minPayoutPerKm = 800.0,
        maxPickupKm = 3.0,
        minPayoutPerHour = 15000.0,
        minSafetyLevel = 3,
    )
}
