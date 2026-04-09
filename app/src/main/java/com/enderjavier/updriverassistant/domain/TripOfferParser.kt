package com.enderjavier.updriverassistant.domain

import java.text.Normalizer

data class ParseDiagnostics(
    val payout: Double?,
    val pickupKm: Double?,
    val routeKm: Double?,
    val effectiveKm: Double?,
    val durationMin: Double?,
    val confidence: Int,
    val notes: List<String>,
)

data class ParsedTripOffer(
    val offer: TripOffer?,
    val diagnostics: ParseDiagnostics,
)

class TripOfferParser {
    private data class NumericMatch(
        val value: Double,
        val text: String,
    )

    private val amountPattern = Regex(
        """(?:\$|cop|clp|tarifa|precio|ganancia|ganaras|ganas|pago|oferta)?\s*([0-9][0-9o.,]{3,})""",
        RegexOption.IGNORE_CASE,
    )
    private val kmPattern = Regex(
        """([0-9]+(?:[.,][0-9]+)?)\s*(?:km|kms|kilometros?|klm|metro|metros)""",
        RegexOption.IGNORE_CASE,
    )
    private val minPattern = Regex(
        """([0-9]+)\s*(?:min|mins|minutos?|m\b)""",
        RegexOption.IGNORE_CASE,
    )

    fun parse(rawText: String): TripOffer? {
        return parseDetailed(rawText).offer
    }

    fun parseDetailed(rawText: String): ParsedTripOffer {
        val text = normalizeForSearch(rawText)
        val notes = mutableListOf<String>()

        val payout = findAmountByLabels(
            text,
            listOf("oferta", "pago", "ganancia", "ganaras", "ganas", "tarifa", "precio", "aceptar por"),
        ) ?: findHighestAmount(text)
        if (payout != null) notes += "Monto detectado" else notes += "Monto faltante"

        val labeledPickup = findNearbyNumber(
            text,
            listOf("pickup", "a recoger", "recoger", "recogida", "distancia al pasajero", "llegar al pasajero"),
            "(?:km)",
        )
        if (labeledPickup != null) notes += "Pickup etiquetado"

        val labeledTotal = findNearbyNumber(
            text,
            listOf("distancia total", "total", "recorrido total", "trayecto total"),
            "(?:km)",
        )
        if (labeledTotal != null) notes += "Ruta total etiquetada"

        val routeSegments = collectNearbyNumbers(
            text,
            listOf("destino adicional", "destino", "parada", "recorrido", "trayecto", "viaje"),
            "(?:km)",
        )
        if (routeSegments.isNotEmpty()) notes += "Segmentos de ruta detectados: ${routeSegments.size}"

        val labeledDuration = findNearbyNumber(
            text,
            listOf("duracion", "tiempo", "estimado", "llegada", "demora", "tardar"),
            "(?:min|m\\b)",
        )

        val kmMatches = collectMatches(kmPattern, text)
            .map { entry ->
                if (entry.text.contains("metro", ignoreCase = true)) entry.value / 1000.0 else entry.value
            }
            .filter { it > 0.0 && it < 500.0 }
            .dedupeCloseValues()

        val minMatches = collectMatches(minPattern, text)
            .map { it.value }
            .filter { it > 0.0 && it < 600.0 }

        val (pickupKm, totalKm) = selectPickupAndTotal(kmMatches, labeledPickup, labeledTotal, routeSegments)
        val duration = labeledDuration ?: minMatches.firstOrNull()
        if (duration != null) notes += "Duracion detectada" else notes += "Duracion faltante"
        val effectiveKm = if (pickupKm != null && totalKm != null) pickupKm + totalKm else null

        var confidence = 0
        if (payout != null) confidence += 30
        if (pickupKm != null) confidence += 20
        if (totalKm != null) confidence += 30
        if (duration != null) confidence += 20
        if (labeledTotal != null) confidence += 10
        if (routeSegments.size > 1) confidence += 5
        confidence = confidence.coerceIn(0, 100)

        val offer = if (payout == null || totalKm == null || duration == null) {
            null
        } else {
            TripOffer(
                payout = payout,
                totalKm = totalKm,
                pickupKm = pickupKm ?: 0.0,
                durationMin = duration,
            )
        }

        return ParsedTripOffer(
            offer = offer,
            diagnostics = ParseDiagnostics(
                payout = payout,
                pickupKm = pickupKm,
                routeKm = totalKm,
                effectiveKm = effectiveKm,
                durationMin = duration,
                confidence = confidence,
                notes = notes,
            ),
        )
    }

    private fun normalizeForSearch(rawText: String): String {
        return normalizeSpacing(
            stripAccents(rawText)
                .lowercase()
                .replace("0ferta", "oferta")
                .replace("rec0gida", "recogida")
                .replace("trayect0", "trayecto")
                .replace(Regex("([0-9])([.,])[oO]\\b"), "$1$20")
                .replace("|", "1")
                .replace(Regex("[oO](?=\\d)"), "0")
                .replace(Regex("(?<=\\d)[oO]"), "0")
                .replace(Regex("(?<=\\d)[sS](?=\\d)"), "5")
                .replace(Regex("(?<=\\d)[bB](?=\\d)"), "8")
                .replace(Regex("\\bki?m\\b"), "km")
                .replace(Regex("\\bkms?\\b"), "km")
                .replace(Regex("\\bminu?tos?\\b"), "min")
                .replace(Regex("\\bmins?\\b"), "min")
                .replace(Regex("\\s*:\\s*"), ": "),
        )
    }

    private fun stripAccents(text: String): String {
        return Normalizer.normalize(text, Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
    }

    private fun normalizeSpacing(text: String): String {
        return text
            .replace("\r", "\n")
            .replace(Regex("[ \\t]+"), " ")
            .replace(Regex("\\n{2,}"), "\n")
            .trim()
    }

    private fun collectMatches(pattern: Regex, text: String): List<NumericMatch> {
        return pattern.findAll(text).mapNotNull { match ->
            val raw = match.groupValues.getOrNull(1) ?: return@mapNotNull null
            val normalized = normalizeMetric(raw) ?: return@mapNotNull null

            NumericMatch(
                value = normalized,
                text = match.value,
            )
        }.toList()
    }

    private fun findNearbyNumber(text: String, labels: List<String>, unitPattern: String): Double? {
        return collectNearbyNumbers(text, labels, unitPattern).firstOrNull()
    }

    private fun collectNearbyNumbers(text: String, labels: List<String>, unitPattern: String): List<Double> {
        val values = mutableListOf<Double>()

        labels.forEach { label ->
            val pattern = Regex(
                """$label[^0-9]{0,24}([0-9]+(?:[.,][0-9]+)?)\s*$unitPattern""",
                RegexOption.IGNORE_CASE,
            )
            pattern.findAll(text).forEach { match ->
                val rawValue = match.groupValues.getOrNull(1) ?: return@forEach
                val value = normalizeMetric(rawValue) ?: return@forEach
                values += value
            }
        }

        return values
    }

    private fun findAmountByLabels(text: String, labels: List<String>): Double? {
        labels.forEach { label ->
            val pattern = Regex(
                """$label[^0-9]{0,24}(?:cop|clp|\$)?\s*([0-9][0-9o.,]{3,})""",
                RegexOption.IGNORE_CASE,
            )
            val match = pattern.find(text) ?: return@forEach
            val rawValue = match.groupValues.getOrNull(1) ?: return@forEach
            val value = normalizeAmount(rawValue) ?: return@forEach
            if (value >= 1000.0) {
                return value
            }
        }

        return null
    }

    private fun findHighestAmount(text: String): Double? {
        return collectMatches(amountPattern, text)
            .mapNotNull { normalizeAmount(it.text.filter { char -> char.isDigit() || char == '.' || char == ',' || char == 'o' || char == 'O' }) }
            .filter { it >= 1000.0 }
            .maxOrNull()
    }

    private fun selectPickupAndTotal(
        kmMatches: List<Double>,
        labeledPickup: Double?,
        labeledTotal: Double?,
        routeSegments: List<Double>,
    ): Pair<Double?, Double?> {
        val ordered = kmMatches.sorted()
        
        // Heurística: si hay al menos 3 valores únicos y el orden sugiere secuencia
        val canInferSequence = ordered.size >= 3 && 
                               (ordered[1] - ordered[0]) <= (ordered[2] - ordered[1]) * 0.5
        
        val pickupKm = labeledPickup ?: ordered.firstOrNull()
        
        // Filtrar segmentos que claramente son adicionales (mucho más grandes que pickup)
        val filteredSegments = routeSegments
            .filter { it > 0.0 }
            .dedupeCloseValues()
            .filter { segment -> 
                val baseDistance = pickupKm ?: 0.0
                when {
                    // Segmentos claramente adicionales (al menos 3x el pickup)
                    baseDistance > 0 && segment > baseDistance * 3.0 -> true
                    // Si hay estructura clara de secuencia, usar mediana como fallback
                    canInferSequence -> segment > baseDistance + 0.5
                    // Otherwise, requiere 1.5x para considerar como adicional
                    else -> segment > baseDistance * 1.5
                }
            }
        
        val summedSegments = filteredSegments
            .sum()
            .takeIf { it > 0.0 }
        
        // Decisión final usando prioridad: labeledTotal > summedSegments > fallbackSequence
        val fallbackRoute = when {
            labeledTotal != null -> labeledTotal
            canInferSequence && ordered.size >= 3 -> {
                // Si hay secuencia clara, usar la suma de los últimos valores como ruta
                ordered.subList(1, minOf(ordered.size, 3)).sum().takeIf { it > pickupKm ?: 0.0 }
            }
            ordered.size > 1 -> ordered.lastOrNull()
            else -> null
        }
        
        val totalKm = when {
            labeledTotal != null -> labeledTotal
            summedSegments != null && summedSegments > (pickupKm ?: 0.0) -> summedSegments
            else -> fallbackRoute
        }
        
        return pickupKm to totalKm
    }

    private fun List<Double>.dedupeCloseValues(tolerance: Double = 0.25): List<Double> {
        val unique = mutableListOf<Double>()

        sorted().forEach { value ->
            val hasCloseValue = unique.any { existing -> kotlin.math.abs(existing - value) <= tolerance }
            if (!hasCloseValue) {
                unique += value
            }
        }

        return unique
    }

    private fun normalizeAmount(value: String): Double? {
        return value
            .replace("o", "0", ignoreCase = true)
            .replace(".", "")
            .replace(",", "")
            .toDoubleOrNull()
    }

    private fun normalizeMetric(value: String): Double? {
        val sanitized = value
            .replace(" ", "")
            .replace("o", "0", ignoreCase = true)

        val normalized = if (sanitized.contains(",") && sanitized.contains(".")) {
            sanitized.replace(".", "").replace(",", ".")
        } else {
            sanitized.replace(",", ".")
        }

        return normalized.toDoubleOrNull()
    }
}
