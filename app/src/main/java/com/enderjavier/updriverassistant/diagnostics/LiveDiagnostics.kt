package com.enderjavier.updriverassistant.diagnostics

import com.enderjavier.updriverassistant.domain.Recommendation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class LiveEventRecord(
    val packageName: String,
    val eventType: String,
    val parseStatus: String,
    val latencyMs: Long?,
)

data class LiveDiagnosticsSnapshot(
    val enabled: Boolean = false,
    val packageName: String = "-",
    val eventType: String = "-",
    val parseStatus: String = "IDLE",
    val recommendation: Recommendation? = null,
    val score: Int? = null,
    val latencyMs: Long? = null,
    val rawPreview: String = "",
    val parsedPayout: Double? = null,
    val parsedPickupKm: Double? = null,
    val parsedRouteKm: Double? = null,
    val parsedEffectiveKm: Double? = null,
    val parsedDurationMin: Double? = null,
    val parseConfidence: Int? = null,
    val parseNotes: List<String> = emptyList(),
    val lastError: String = "",
    val recentEvents: List<LiveEventRecord> = emptyList(),
    val lastTargetPackage: String = "-",
    val lastTargetStatus: String = "-",
    val lastTargetRecommendation: Recommendation? = null,
    val lastTargetScore: Int? = null,
    val lastTargetPreview: String = "",
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
)

object LiveDiagnosticsBus {
    private const val MAX_RECENT_EVENTS = 8

    private val mutableState = MutableStateFlow(LiveDiagnosticsSnapshot())
    val state: StateFlow<LiveDiagnosticsSnapshot> = mutableState.asStateFlow()

    fun update(snapshot: LiveDiagnosticsSnapshot) {
        val current = mutableState.value
        val record = LiveEventRecord(
            packageName = snapshot.packageName,
            eventType = snapshot.eventType,
            parseStatus = snapshot.parseStatus,
            latencyMs = snapshot.latencyMs,
        )

        val isTargetHit = snapshot.packageName.isNotBlank() &&
            snapshot.packageName != "-" &&
            snapshot.parseStatus != "NO_OFFER_SIGNATURE"

        mutableState.value = snapshot.copy(
            recentEvents = listOf(record) + current.recentEvents.take(MAX_RECENT_EVENTS - 1),
            lastTargetPackage = if (isTargetHit) snapshot.packageName else current.lastTargetPackage,
            lastTargetStatus = if (isTargetHit) snapshot.parseStatus else current.lastTargetStatus,
            lastTargetRecommendation = if (isTargetHit) snapshot.recommendation else current.lastTargetRecommendation,
            lastTargetScore = if (isTargetHit) snapshot.score else current.lastTargetScore,
            lastTargetPreview = if (isTargetHit) snapshot.rawPreview else current.lastTargetPreview,
            updatedAtEpochMs = System.currentTimeMillis(),
        )
    }
}
