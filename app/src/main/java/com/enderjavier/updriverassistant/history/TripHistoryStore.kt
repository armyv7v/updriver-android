package com.enderjavier.updriverassistant.history

import android.content.Context
import android.content.SharedPreferences
import com.enderjavier.updriverassistant.domain.CityMode
import com.enderjavier.updriverassistant.domain.DecisionResult
import com.enderjavier.updriverassistant.domain.OperationContext
import com.enderjavier.updriverassistant.domain.Recommendation
import com.enderjavier.updriverassistant.domain.TimeSlot
import com.enderjavier.updriverassistant.domain.TripOffer
import com.enderjavier.updriverassistant.domain.VehicleType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class TripHistoryEntry(
    val createdAtEpochMs: Long,
    val packageName: String,
    val rawPreview: String,
    val recommendation: Recommendation,
    val score: Int,
    val payout: Double,
    val totalKm: Double,
    val pickupKm: Double,
    val durationMin: Double,
    val effectiveKm: Double,
    val payoutPerKm: Double,
    val payoutPerHour: Double,
    val cityMode: CityMode,
    val timeSlot: TimeSlot,
    val vehicleType: VehicleType,
    val demandLevel: Int,
    val safetyLevel: Int,
)

data class TripAnalyticsSummary(
    val totalTrips: Int = 0,
    val takeRecommendations: Int = 0,
    val reviewRecommendations: Int = 0,
    val discardRecommendations: Int = 0,
    val averageScore: Int = 0,
)

data class ContextAnalyticsEntry(
    val key: String,
    val totalTrips: Int,
    val averageScore: Int,
    val takeRate: Int,
)

data class TripHistoryState(
    val entries: List<TripHistoryEntry> = emptyList(),
    val analytics: TripAnalyticsSummary = TripAnalyticsSummary(),
    val byCityMode: List<ContextAnalyticsEntry> = emptyList(),
    val byTimeSlot: List<ContextAnalyticsEntry> = emptyList(),
    val byVehicleType: List<ContextAnalyticsEntry> = emptyList(),
)

object TripHistoryStore {
    private const val PREFS_NAME = "updriver_history"
    private const val KEY_ENTRIES = "entries"
    private const val MAX_ENTRIES = 40
    private const val DEDUPE_WINDOW_MS = 8_000L

    private var prefs: SharedPreferences? = null
    private val mutableState = MutableStateFlow(TripHistoryState())
    val state: StateFlow<TripHistoryState> = mutableState.asStateFlow()

    fun initialize(context: Context) {
        if (prefs != null) {
            return
        }

        prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        mutableState.value = loadState()
    }

    fun recordDecision(
        packageName: String,
        rawPreview: String,
        offer: TripOffer,
        context: OperationContext,
        result: DecisionResult,
    ) {
        val currentEntries = mutableState.value.entries
        val now = System.currentTimeMillis()

        val newEntry = TripHistoryEntry(
            createdAtEpochMs = now,
            packageName = packageName,
            rawPreview = rawPreview,
            recommendation = result.recommendation,
            score = result.score,
            payout = offer.payout,
            totalKm = offer.totalKm,
            pickupKm = offer.pickupKm,
            durationMin = offer.durationMin,
            effectiveKm = result.effectiveKm,
            payoutPerKm = result.payoutPerKm,
            payoutPerHour = result.payoutPerHour,
            cityMode = context.cityMode,
            timeSlot = context.timeSlot,
            vehicleType = context.vehicleType,
            demandLevel = context.demandLevel,
            safetyLevel = context.safetyLevel,
        )

        if (shouldSkip(currentEntries.firstOrNull(), newEntry)) {
            return
        }

        val updatedEntries = listOf(newEntry) + currentEntries.take(MAX_ENTRIES - 1)
        persist(updatedEntries)
        mutableState.value = buildState(updatedEntries)
    }

    private fun shouldSkip(lastEntry: TripHistoryEntry?, newEntry: TripHistoryEntry): Boolean {
        if (lastEntry == null) {
            return false
        }

        val sameCore = lastEntry.packageName == newEntry.packageName &&
            lastEntry.recommendation == newEntry.recommendation &&
            lastEntry.score == newEntry.score &&
            lastEntry.rawPreview == newEntry.rawPreview

        return sameCore && newEntry.createdAtEpochMs - lastEntry.createdAtEpochMs < DEDUPE_WINDOW_MS
    }

    private fun loadState(): TripHistoryState {
        val serialized = prefs?.getString(KEY_ENTRIES, null).orEmpty()
        if (serialized.isBlank()) {
            return TripHistoryState()
        }

        val entries = runCatching {
            val array = JSONArray(serialized)
            List(array.length()) { index -> array.getJSONObject(index).toEntry() }
        }.getOrDefault(emptyList())

        return buildState(entries)
    }

    private fun persist(entries: List<TripHistoryEntry>) {
        val array = JSONArray()
        entries.forEach { entry -> array.put(entry.toJson()) }
        prefs?.edit()?.putString(KEY_ENTRIES, array.toString())?.apply()
    }

    private fun buildState(entries: List<TripHistoryEntry>): TripHistoryState {
        return TripHistoryState(
            entries = entries,
            analytics = TripAnalyticsSummary(
                totalTrips = entries.size,
                takeRecommendations = entries.count { it.recommendation == Recommendation.TAKE },
                reviewRecommendations = entries.count { it.recommendation == Recommendation.REVIEW },
                discardRecommendations = entries.count { it.recommendation == Recommendation.DISCARD },
                averageScore = entries.takeIf { it.isNotEmpty() }?.let { list -> list.sumOf { it.score } / list.size } ?: 0,
            ),
            byCityMode = buildContext(entries) { it.cityMode.name },
            byTimeSlot = buildContext(entries) { it.timeSlot.name },
            byVehicleType = buildContext(entries) { it.vehicleType.name },
        )
    }

    private fun buildContext(
        entries: List<TripHistoryEntry>,
        selector: (TripHistoryEntry) -> String,
    ): List<ContextAnalyticsEntry> {
        return entries
            .groupBy(selector)
            .map { (key, bucket) ->
                ContextAnalyticsEntry(
                    key = key,
                    totalTrips = bucket.size,
                    averageScore = bucket.sumOf { it.score } / bucket.size,
                    takeRate = (bucket.count { it.recommendation == Recommendation.TAKE } * 100) / bucket.size,
                )
            }
            .sortedWith(compareByDescending<ContextAnalyticsEntry> { it.totalTrips }.thenByDescending { it.averageScore })
    }

    private fun TripHistoryEntry.toJson(): JSONObject {
        return JSONObject()
            .put("createdAtEpochMs", createdAtEpochMs)
            .put("packageName", packageName)
            .put("rawPreview", rawPreview)
            .put("recommendation", recommendation.name)
            .put("score", score)
            .put("payout", payout)
            .put("totalKm", totalKm)
            .put("pickupKm", pickupKm)
            .put("durationMin", durationMin)
            .put("effectiveKm", effectiveKm)
            .put("payoutPerKm", payoutPerKm)
            .put("payoutPerHour", payoutPerHour)
            .put("cityMode", cityMode.name)
            .put("timeSlot", timeSlot.name)
            .put("vehicleType", vehicleType.name)
            .put("demandLevel", demandLevel)
            .put("safetyLevel", safetyLevel)
    }

    private fun JSONObject.toEntry(): TripHistoryEntry {
        return TripHistoryEntry(
            createdAtEpochMs = getLong("createdAtEpochMs"),
            packageName = getString("packageName"),
            rawPreview = getString("rawPreview"),
            recommendation = Recommendation.valueOf(getString("recommendation")),
            score = getInt("score"),
            payout = getDouble("payout"),
            totalKm = getDouble("totalKm"),
            pickupKm = getDouble("pickupKm"),
            durationMin = getDouble("durationMin"),
            effectiveKm = if (has("effectiveKm")) getDouble("effectiveKm") else getDouble("totalKm") + getDouble("pickupKm"),
            payoutPerKm = getDouble("payoutPerKm"),
            payoutPerHour = getDouble("payoutPerHour"),
            cityMode = CityMode.valueOf(getString("cityMode")),
            timeSlot = TimeSlot.valueOf(getString("timeSlot")),
            vehicleType = VehicleType.valueOf(getString("vehicleType")),
            demandLevel = getInt("demandLevel"),
            safetyLevel = getInt("safetyLevel"),
        )
    }
}
