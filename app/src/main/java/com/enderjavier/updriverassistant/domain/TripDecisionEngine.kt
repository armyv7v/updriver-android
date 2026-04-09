package com.enderjavier.updriverassistant.domain

import kotlin.math.roundToInt

data class TripOffer(
    val payout: Double,
    val totalKm: Double,
    val pickupKm: Double,
    val durationMin: Double,
)

data class DriverProfile(
    val name: String,
    val minPayoutPerKm: Double,
    val maxPickupKm: Double,
    val minPayoutPerHour: Double,
    val minSafetyLevel: Int,
)

enum class CityMode {
    LARGE,
    INTERMEDIATE,
    SMALL,
}

enum class TimeSlot {
    PEAK,
    NORMAL,
    NIGHT,
}

enum class VehicleType {
    MOTORBIKE,
    CAR,
    VAN,
}

data class OperationContext(
    val cityMode: CityMode = CityMode.INTERMEDIATE,
    val timeSlot: TimeSlot = TimeSlot.NORMAL,
    val vehicleType: VehicleType = VehicleType.CAR,
    val demandLevel: Int = 3,
    val safetyLevel: Int = 3,
)

data class DecisionResult(
    val score: Int,
    val payoutPerKm: Double,
    val payoutPerHour: Double,
    val effectiveKm: Double,
    val recommendation: Recommendation,
    val reasons: List<String>,
    val appliedProfile: DriverProfile,
)

enum class Recommendation {
    TAKE,
    REVIEW,
    DISCARD,
}

class TripDecisionEngine {
    fun evaluate(
        offer: TripOffer,
        profile: DriverProfile,
        context: OperationContext = OperationContext(),
    ): DecisionResult {
        val appliedProfile = applyContext(profile, context)
        val effectiveKm = offer.pickupKm + offer.totalKm
        val payoutPerKm = if (effectiveKm > 0) offer.payout / effectiveKm else 0.0
        val payoutPerHour = if (offer.durationMin > 0) offer.payout * 60.0 / offer.durationMin else 0.0

        val efficiencyScore = clamp((payoutPerKm / appliedProfile.minPayoutPerKm) * 35.0, 0.0, 35.0)
        val pickupPenalty = clamp(((offer.pickupKm - appliedProfile.maxPickupKm) / appliedProfile.maxPickupKm) * 20.0, 0.0, 20.0)
        val hourlyScore = clamp((payoutPerHour / appliedProfile.minPayoutPerHour) * 20.0, 0.0, 20.0)
        val demandScore = clamp((context.demandLevel.toDouble() / 5.0) * 10.0, 0.0, 10.0)
        val safetyScore = clamp((context.safetyLevel.toDouble() / 5.0) * 15.0, 0.0, 15.0)

        val score = clamp(
            efficiencyScore + hourlyScore + demandScore + safetyScore - pickupPenalty,
            0.0,
            100.0,
        ).roundToInt()

        val recommendation = when {
            score >= 75 && context.safetyLevel >= appliedProfile.minSafetyLevel -> Recommendation.TAKE
            score < 50 || context.safetyLevel < appliedProfile.minSafetyLevel -> Recommendation.DISCARD
            else -> Recommendation.REVIEW
        }

        val reasons = buildList {
            if (payoutPerKm >= appliedProfile.minPayoutPerKm) {
                add("La tarifa por km supera tu minimo objetivo.")
            } else {
                add("La tarifa por km queda por debajo de tu umbral.")
            }

            if (offer.pickupKm <= appliedProfile.maxPickupKm) {
                add("La distancia hasta el pasajero es razonable.")
            } else {
                add("El pickup es largo y puede comerte margen.")
            }

            if (payoutPerHour >= appliedProfile.minPayoutPerHour) {
                add("El rendimiento por hora pinta bien.")
            } else {
                add("El rendimiento por hora esta flojo para este viaje.")
            }

            if (context.safetyLevel < appliedProfile.minSafetyLevel) {
                add("La zona no cumple tu minimo de seguridad.")
            }

            addAll(contextReasoning(context))
        }

        return DecisionResult(
            score = score,
            payoutPerKm = payoutPerKm,
            payoutPerHour = payoutPerHour,
            effectiveKm = effectiveKm,
            recommendation = recommendation,
            reasons = reasons,
            appliedProfile = appliedProfile,
        )
    }

    private fun applyContext(profile: DriverProfile, context: OperationContext): DriverProfile {
        var minPayoutPerKm = profile.minPayoutPerKm
        var maxPickupKm = profile.maxPickupKm
        var minPayoutPerHour = profile.minPayoutPerHour
        var minSafetyLevel = profile.minSafetyLevel

        when (context.cityMode) {
            CityMode.LARGE -> {
                maxPickupKm -= 0.4
                minPayoutPerHour += 1200.0
            }
            CityMode.SMALL -> {
                minPayoutPerKm -= 40.0
                maxPickupKm += 0.4
                minPayoutPerHour -= 1000.0
            }
            CityMode.INTERMEDIATE -> Unit
        }

        when (context.timeSlot) {
            TimeSlot.PEAK -> {
                minPayoutPerKm += 80.0
                maxPickupKm -= 0.3
                minPayoutPerHour += 1500.0
            }
            TimeSlot.NIGHT -> {
                minPayoutPerKm += 50.0
                maxPickupKm -= 0.2
                minPayoutPerHour += 1000.0
                minSafetyLevel += 1
            }
            TimeSlot.NORMAL -> Unit
        }

        when (context.vehicleType) {
            VehicleType.MOTORBIKE -> {
                minPayoutPerKm -= 70.0
                maxPickupKm += 0.3
                minPayoutPerHour -= 1500.0
            }
            VehicleType.VAN -> {
                minPayoutPerKm += 120.0
                maxPickupKm -= 0.4
                minPayoutPerHour += 2500.0
            }
            VehicleType.CAR -> Unit
        }

        return DriverProfile(
            name = profile.name,
            minPayoutPerKm = clamp(minPayoutPerKm, 300.0, 5000.0),
            maxPickupKm = clamp(maxPickupKm, 0.8, 8.0),
            minPayoutPerHour = clamp(minPayoutPerHour, 6000.0, 50000.0),
            minSafetyLevel = clamp(minSafetyLevel.toDouble(), 1.0, 5.0).roundToInt(),
        )
    }

    private fun contextReasoning(context: OperationContext): List<String> {
        val reasons = mutableListOf<String>()

        when (context.cityMode) {
            CityMode.LARGE -> reasons += "Ciudad grande: el trafico castiga mas el rendimiento por hora y un pickup largo duele mas."
            CityMode.SMALL -> reasons += "Ciudad chica: hay menos friccion operativa, asi que se puede tolerar algo mas de pickup."
            CityMode.INTERMEDIATE -> Unit
        }

        when (context.timeSlot) {
            TimeSlot.PEAK -> reasons += "Hora pico: como suele haber mas oferta, conviene ponerse mas selectivo."
            TimeSlot.NIGHT -> reasons += "Noche: subo exigencia de seguridad y un poco el piso economico."
            TimeSlot.NORMAL -> Unit
        }

        when (context.vehicleType) {
            VehicleType.MOTORBIKE -> reasons += "Moto: la estructura de costos es mas liviana y el pickup suele pesar menos."
            VehicleType.VAN -> reasons += "Camioneta: costos mas altos, asi que el umbral economico tiene que subir."
            VehicleType.CAR -> Unit
        }

        return reasons
    }

    private fun clamp(value: Double, min: Double, max: Double): Double {
        return value.coerceIn(min, max)
    }
}
