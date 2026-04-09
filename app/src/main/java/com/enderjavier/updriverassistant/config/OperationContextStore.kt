package com.enderjavier.updriverassistant.config

import android.content.Context
import android.content.SharedPreferences
import com.enderjavier.updriverassistant.domain.CityMode
import com.enderjavier.updriverassistant.domain.OperationContext
import com.enderjavier.updriverassistant.domain.TimeSlot
import com.enderjavier.updriverassistant.domain.VehicleType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object OperationContextStore {
    private const val PREFS_NAME = "updriver_context"
    private const val KEY_CITY_MODE = "city_mode"
    private const val KEY_TIME_SLOT = "time_slot"
    private const val KEY_VEHICLE_TYPE = "vehicle_type"
    private const val KEY_DEMAND_LEVEL = "demand_level"
    private const val KEY_SAFETY_LEVEL = "safety_level"

    private var prefs: SharedPreferences? = null
    private val mutableState = MutableStateFlow(OperationContext())
    val state: StateFlow<OperationContext> = mutableState.asStateFlow()

    fun initialize(context: Context) {
        if (prefs != null) {
            return
        }

        prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        mutableState.value = load()
    }

    fun current(): OperationContext = mutableState.value

    fun updateCityMode(cityMode: CityMode) = update { it.copy(cityMode = cityMode) }

    fun updateTimeSlot(timeSlot: TimeSlot) = update { it.copy(timeSlot = timeSlot) }

    fun updateVehicleType(vehicleType: VehicleType) = update { it.copy(vehicleType = vehicleType) }

    fun updateDemandLevel(demandLevel: Int) = update { it.copy(demandLevel = demandLevel.coerceIn(1, 5)) }

    fun updateSafetyLevel(safetyLevel: Int) = update { it.copy(safetyLevel = safetyLevel.coerceIn(1, 5)) }

    private fun update(transform: (OperationContext) -> OperationContext) {
        val updated = transform(mutableState.value)
        mutableState.value = updated
        persist(updated)
    }

    private fun load(): OperationContext {
        val sharedPrefs = prefs ?: return OperationContext()
        return OperationContext(
            cityMode = sharedPrefs.getString(KEY_CITY_MODE, CityMode.INTERMEDIATE.name)?.let(CityMode::valueOf)
                ?: CityMode.INTERMEDIATE,
            timeSlot = sharedPrefs.getString(KEY_TIME_SLOT, TimeSlot.NORMAL.name)?.let(TimeSlot::valueOf)
                ?: TimeSlot.NORMAL,
            vehicleType = sharedPrefs.getString(KEY_VEHICLE_TYPE, VehicleType.CAR.name)?.let(VehicleType::valueOf)
                ?: VehicleType.CAR,
            demandLevel = sharedPrefs.getInt(KEY_DEMAND_LEVEL, 3).coerceIn(1, 5),
            safetyLevel = sharedPrefs.getInt(KEY_SAFETY_LEVEL, 3).coerceIn(1, 5),
        )
    }

    private fun persist(context: OperationContext) {
        prefs?.edit()
            ?.putString(KEY_CITY_MODE, context.cityMode.name)
            ?.putString(KEY_TIME_SLOT, context.timeSlot.name)
            ?.putString(KEY_VEHICLE_TYPE, context.vehicleType.name)
            ?.putInt(KEY_DEMAND_LEVEL, context.demandLevel)
            ?.putInt(KEY_SAFETY_LEVEL, context.safetyLevel)
            ?.apply()
    }
}
