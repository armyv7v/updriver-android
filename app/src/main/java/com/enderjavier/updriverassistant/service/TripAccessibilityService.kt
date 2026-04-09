package com.enderjavier.updriverassistant.service

import android.accessibilityservice.AccessibilityService
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.enderjavier.updriverassistant.config.OperationContextStore
import com.enderjavier.updriverassistant.diagnostics.LiveDiagnosticsBus
import com.enderjavier.updriverassistant.diagnostics.LiveDiagnosticsSnapshot
import com.enderjavier.updriverassistant.domain.DriverProfile
import com.enderjavier.updriverassistant.domain.TripDecisionEngine
import com.enderjavier.updriverassistant.domain.TripOfferParser
import com.enderjavier.updriverassistant.history.TripHistoryStore
import com.enderjavier.updriverassistant.overlay.DecisionOverlayController
import com.enderjavier.updriverassistant.licensing.LicenseStore
import com.enderjavier.updriverassistant.licensing.LicenseValidity
import com.enderjavier.updriverassistant.licensing.DeviceIdentityProvider
import com.enderjavier.updriverassistant.config.DriverProfileStore

class TripAccessibilityService : AccessibilityService() {
    companion object {
        private const val MIN_EVENT_INTERVAL_MS = 50L
        private const val PREVIEW_MAX_CHARS = 320
        private const val MAX_TEXT_TO_SCAN = 8000
        private val STRONG_OFFER_SIGNATURES = listOf(
            "solicitud de viaje",
            "ofrece tu tarifa",
            "aceptar por clp",
            "aceptar por $",
            "aceptar por",
        )
    }

    private val parser = TripOfferParser()
    private val engine = TripDecisionEngine()
    private lateinit var overlayController: DecisionOverlayController
    private var lastProcessedAt = 0L
    private var lastFingerprint = ""
    private var lastFingerprintAt = 0L
    private var lastOfferSeenAt = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        DeviceIdentityProvider.initialize(this)
        OperationContextStore.initialize(this)
        TripHistoryStore.initialize(this)
        DriverProfileStore.initialize(this)
        LicenseStore.initialize(this)
        overlayController = DecisionOverlayController(this)
        LiveDiagnosticsBus.update(
            LiveDiagnosticsSnapshot(
                enabled = true,
                parseStatus = "READY",
            ),
        )
        Log.d("TripAccessibility", "Service connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val packageName = event?.packageName?.toString().orEmpty()
        val eventName = event?.eventType?.toEventName() ?: "UNKNOWN"

        val now = SystemClock.elapsedRealtime()
        if (now - lastProcessedAt < MIN_EVENT_INTERVAL_MS) {
            return
        }
        lastProcessedAt = now

        val licenseState = LicenseStore.state.value
        if (licenseState.validation.validity != LicenseValidity.VALID) {
            overlayController.hide()
            if (packageName.isNotBlank()) {
                LiveDiagnosticsBus.update(
                    LiveDiagnosticsSnapshot(
                        enabled = true,
                        packageName = packageName,
                        eventType = eventName,
                        parseStatus = "LICENSE_INVALID",
                    )
                )
            }
            return
        }

        val start = SystemClock.elapsedRealtime()
        val root = rootInActiveWindow ?: return
        val rawText = flattenNodeTree(root).trim()
        val normalizedText = rawText.lowercase()
        val hasOfferSignature = isOfferScreen(normalizedText)
        val fingerprint = normalizedText.replace(Regex("""\s+"""), " ").trim()

        if (fingerprint.isNotBlank() && fingerprint == lastFingerprint && now - lastFingerprintAt < 1200L) {
            return
        }

        if (!hasOfferSignature) {
            if (now - lastOfferSeenAt > 2000L) {
                overlayController.hide()
            }
            if (packageName.isNotBlank()) {
                LiveDiagnosticsBus.update(
                    LiveDiagnosticsSnapshot(
                        enabled = true,
                        packageName = packageName,
                        eventType = eventName,
                        parseStatus = "NO_OFFER_SIGNATURE",
                        rawPreview = rawText.take(PREVIEW_MAX_CHARS),
                    ),
                )
            }
            return
        }

        lastOfferSeenAt = now

        if (rawText.isBlank()) {
            overlayController.hide()
            LiveDiagnosticsBus.update(
                LiveDiagnosticsSnapshot(
                    enabled = true,
                    packageName = packageName,
                    eventType = eventName,
                    parseStatus = "NO_TEXT",
                    rawPreview = rawText.take(PREVIEW_MAX_CHARS),
                ),
            )
            return
        }

        lastFingerprint = fingerprint
        lastFingerprintAt = now

        val parsed = parser.parseDetailed(rawText)
        val offer = parsed.offer
        if (offer == null) {
            overlayController.hide()
            LiveDiagnosticsBus.update(
                LiveDiagnosticsSnapshot(
                    enabled = true,
                    packageName = packageName,
                    eventType = eventName,
                    parseStatus = "PARSE_FAIL",
                    latencyMs = SystemClock.elapsedRealtime() - start,
                    rawPreview = rawText.take(PREVIEW_MAX_CHARS),
                    parsedPayout = parsed.diagnostics.payout,
                    parsedPickupKm = parsed.diagnostics.pickupKm,
                    parsedRouteKm = parsed.diagnostics.routeKm,
                    parsedEffectiveKm = parsed.diagnostics.effectiveKm,
                    parsedDurationMin = parsed.diagnostics.durationMin,
                    parseConfidence = parsed.diagnostics.confidence,
                    parseNotes = parsed.diagnostics.notes,
                ),
            )
            return
        }

        val currentContext = OperationContextStore.current()
        val currentProfile = DriverProfileStore.current()
        val decision = engine.evaluate(offer, currentProfile, currentContext)
        overlayController.show(decision)
        TripHistoryStore.recordDecision(
            packageName = packageName,
            rawPreview = rawText.take(PREVIEW_MAX_CHARS),
            offer = offer,
            context = currentContext,
            result = decision,
        )

        LiveDiagnosticsBus.update(
            LiveDiagnosticsSnapshot(
                enabled = true,
                packageName = packageName,
                eventType = eventName,
                parseStatus = "PARSE_OK",
                recommendation = decision.recommendation,
                score = decision.score,
                latencyMs = SystemClock.elapsedRealtime() - start,
                rawPreview = rawText.take(PREVIEW_MAX_CHARS),
                parsedPayout = parsed.diagnostics.payout,
                parsedPickupKm = parsed.diagnostics.pickupKm,
                parsedRouteKm = parsed.diagnostics.routeKm,
                parsedEffectiveKm = parsed.diagnostics.effectiveKm,
                parsedDurationMin = parsed.diagnostics.durationMin,
                parseConfidence = parsed.diagnostics.confidence,
                parseNotes = parsed.diagnostics.notes,
            ),
        )
    }

    override fun onInterrupt() {
        overlayController.hide()
        LiveDiagnosticsBus.update(
            LiveDiagnosticsSnapshot(
                enabled = false,
                parseStatus = "INTERRUPTED",
            ),
        )
    }

    override fun onDestroy() {
        super.onDestroy()
        LiveDiagnosticsBus.update(
            LiveDiagnosticsSnapshot(
                enabled = false,
                parseStatus = "STOPPED",
            ),
        )
    }

    private fun flattenNodeTree(node: AccessibilityNodeInfo): String {
        val chunks = mutableListOf<String>()
        val result = collectTextFast(node, chunks, 0)
        return result
    }

    private fun collectTextFast(
        node: AccessibilityNodeInfo,
        chunks: MutableList<String>,
        totalLength: Int,
    ): String {
        var currentLength = totalLength

        node.text?.toString()?.takeIf { it.isNotBlank() }?.let {
            chunks.add(it)
            currentLength += it.length
            if (currentLength > MAX_TEXT_TO_SCAN) {
                return chunks.joinToString(separator = "\n")
            }
        }
        node.contentDescription?.toString()?.takeIf { it.isNotBlank() }?.let {
            chunks.add(it)
            currentLength += it.length
            if (currentLength > MAX_TEXT_TO_SCAN) {
                return chunks.joinToString(separator = "\n")
            }
        }

        for (index in 0 until node.childCount) {
            val child = node.getChild(index) ?: continue
            val result = collectTextFast(child, chunks, currentLength)
            child.recycle()
            if (result.length > MAX_TEXT_TO_SCAN) return result
            currentLength = result.length
        }
        return chunks.joinToString(separator = "\n")
    }

    private fun isOfferScreen(normalizedText: String): Boolean {
        val hasStrongSignal = STRONG_OFFER_SIGNATURES.any(normalizedText::contains)
        val hasMoney = Regex("""(?:clp|\$)\s*[0-9.,]{3,}""").containsMatchIn(normalizedText)
        val hasDistance = Regex("""[0-9]+(?:[.,][0-9]+)?\s*km""").containsMatchIn(normalizedText)

        return hasStrongSignal && hasMoney && hasDistance
    }

    private fun Int.toEventName(): String {
        return when (this) {
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> "TYPE_WINDOW_CONTENT_CHANGED"
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> "TYPE_WINDOW_STATE_CHANGED"
            AccessibilityEvent.TYPE_VIEW_SCROLLED -> "TYPE_VIEW_SCROLLED"
            AccessibilityEvent.TYPE_VIEW_CLICKED -> "TYPE_VIEW_CLICKED"
            else -> "EVENT_$this"
        }
    }
}
