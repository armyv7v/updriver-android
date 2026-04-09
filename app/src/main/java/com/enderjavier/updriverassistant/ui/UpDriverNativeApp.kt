@file:OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

package com.enderjavier.updriverassistant.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Badge
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.Button
import androidx.compose.material3.Slider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.enderjavier.updriverassistant.config.OperationContextStore
import com.enderjavier.updriverassistant.diagnostics.LiveDiagnosticsBus
import com.enderjavier.updriverassistant.domain.CityMode
import com.enderjavier.updriverassistant.domain.OperationContext
import com.enderjavier.updriverassistant.domain.TimeSlot
import com.enderjavier.updriverassistant.domain.VehicleType
import com.enderjavier.updriverassistant.history.ContextAnalyticsEntry
import com.enderjavier.updriverassistant.history.TripHistoryEntry
import com.enderjavier.updriverassistant.history.TripHistoryStore
import com.enderjavier.updriverassistant.licensing.DeviceIdentityProvider
import com.enderjavier.updriverassistant.overlay.DecisionOverlayController
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.remember
import com.enderjavier.updriverassistant.domain.Recommendation
import com.enderjavier.updriverassistant.domain.DecisionResult
import com.enderjavier.updriverassistant.domain.DriverProfile
import com.enderjavier.updriverassistant.licensing.LicenseStore
import com.enderjavier.updriverassistant.licensing.LicenseValidity
import com.enderjavier.updriverassistant.config.DriverProfileStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val checklist = listOf(
    "Servicio de accesibilidad conectado",
    "Overlay listo para mostrar recomendacion",
    "Motor local de scoring configurado",
    "Parser de texto base activo",
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun UpDriverNativeApp(
    onNavigateToActivation: () -> Unit = {}
) {
    val diagnostics by LiveDiagnosticsBus.state.collectAsState()
    val operationContext by OperationContextStore.state.collectAsState()
    val historyState by TripHistoryStore.state.collectAsState()
    val licenseState by LicenseStore.state.collectAsState()
    val context = LocalContext.current
    val overlayController = remember { DecisionOverlayController(context) }
    val driverProfile by DriverProfileStore.state.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("UpDriver Native") },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (licenseState.validation.validity != LicenseValidity.VALID) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "⚠️ Servicio Pausado",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.error,
                            )
                            Text(
                                text = "La lectura en pantalla y los overlays están deshabilitados debido a que la licencia no es válida o expiró.",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Button(onClick = onNavigateToActivation, modifier = Modifier.fillMaxWidth()) {
                                Text("Ir a Activación")
                            }
                        }
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Asistente de toma de decisiones en vivo",
                            style = MaterialTheme.typography.headlineSmall,
                        )
                        Text(
                            text = "Esta app ya no esta pensada para screenshots manuales. La meta es leer texto visible en Android y darte una recomendacion inmediata.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Overlay de Prueba",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(text = "Dispara un overlay sintético para validar la visualización.")
                        Button(
                            onClick = {
                                // Construir un DecisionResult sintético para pruebas
                                val profile = DriverProfile(
                                    name = "Test",
                                    minPayoutPerKm = 300.0,
                                    maxPickupKm = 4.0,
                                    minPayoutPerHour = 6000.0,
                                    minSafetyLevel = 3,
                                )
                                val testResult = DecisionResult(
                                    score = 85,
                                    payoutPerKm = 350.0,
                                    payoutPerHour = 12000.0,
                                    effectiveKm = 8.5,
                                    recommendation = Recommendation.TAKE,
                                    reasons = listOf("prueba"),
                                    appliedProfile = profile,
                                )
                                overlayController.show(testResult)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Mostrar Overlay de Prueba")
                        }
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Activación de Licencia",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Button(
                            onClick = { onNavigateToActivation() },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Activar Nueva Licencia")
                        }
                        Text(
                            text = "Los usuarios con licencia activada tienen funcionalidad completa. Sin licencia, el sistema opera en modo demo.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                LicenseStatusCard(licenseState)
            }

            item {
                OperationContextCard(operationContext)
            }

            item {
                ProfileConfigurationCard(driverProfile)
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Arquitectura inicial",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text("1. AccessibilityService captura texto expuesto por la UI")
                        Text("2. Parser transforma texto en una oferta")
                        Text("3. DecisionEngine calcula score local")
                        Text("4. Overlay muestra tomar, revisar o descartar")
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Modo diagnostico",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "Ultima oferta real capturada",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text("Paquete target: ${diagnostics.lastTargetPackage}")
                                Text("Estado target: ${diagnostics.lastTargetStatus}")
                                Text("Recomendacion target: ${diagnostics.lastTargetRecommendation ?: "-"}")
                                Text("Score target: ${diagnostics.lastTargetScore ?: "-"}")
                                if (diagnostics.lastTargetPreview.isNotBlank()) {
                                    Text(
                                        text = diagnostics.lastTargetPreview,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                } else {
                                    Text(
                                        text = "Todavia no se guardo una oferta real. Hace una prueba y despues volve aca.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Badge { Text(if (diagnostics.enabled) "ON" else "OFF") }
                            Text(diagnostics.parseStatus, style = MaterialTheme.typography.bodyLarge)
                        }
                        Text("Paquete: ${diagnostics.packageName}")
                        Text("Evento: ${diagnostics.eventType}")
                        Text("Recomendacion: ${diagnostics.recommendation ?: "-"}")
                        Text("Score: ${diagnostics.score ?: "-"}")
                        Text("Latencia: ${diagnostics.latencyMs ?: "-"} ms")
                        Text("Confianza parseo: ${diagnostics.parseConfidence ?: "-"}/100")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            MetricBadge("monto ${diagnostics.parsedPayout?.toInt() ?: "-"}")
                            MetricBadge("pickup ${diagnostics.parsedPickupKm ?: "-"} km")
                            MetricBadge("ruta ${diagnostics.parsedRouteKm ?: "-"} km")
                            MetricBadge("operativo ${diagnostics.parsedEffectiveKm ?: "-"} km")
                            MetricBadge("dur ${diagnostics.parsedDurationMin?.toInt() ?: "-"} min")
                        }
                        if (diagnostics.parseNotes.isNotEmpty()) {
                            Text(
                                text = diagnostics.parseNotes.joinToString(separator = " | "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (diagnostics.lastError.isNotBlank()) {
                            Text(
                                text = "Error: ${diagnostics.lastError}",
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        if (diagnostics.rawPreview.isNotBlank()) {
                            Text(
                                text = diagnostics.rawPreview,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            Text(
                                text = "Todavia no hay captura viva. Cuando el servicio vea un evento util, lo vas a ver aca.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        if (diagnostics.recentEvents.isNotEmpty()) {
                            Text(
                                text = "Eventos recientes",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            diagnostics.recentEvents.forEachIndexed { index, item ->
                                Text(
                                    text = "${index + 1}. ${item.packageName} | ${item.eventType} | ${item.parseStatus} | ${item.latencyMs ?: "-"} ms",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Historial local",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = "Cada decision valida que pasa por accesibilidad queda guardada localmente. Sin memoria no hay calibracion seria.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            MetricBadge("${historyState.analytics.totalTrips} viajes")
                            MetricBadge("${historyState.analytics.averageScore} score prom")
                            MetricBadge("${historyState.analytics.takeRecommendations} tomar")
                            MetricBadge("${historyState.analytics.reviewRecommendations} revisar")
                            MetricBadge("${historyState.analytics.discardRecommendations} descartar")
                        }
                    }
                }
            }

            if (historyState.byCityMode.isNotEmpty()) {
                item {
                    ContextAnalyticsCard(
                        title = "Lectura por ciudad",
                        entries = historyState.byCityMode,
                    )
                }
            }

            if (historyState.byTimeSlot.isNotEmpty()) {
                item {
                    ContextAnalyticsCard(
                        title = "Lectura por franja",
                        entries = historyState.byTimeSlot,
                    )
                }
            }

            if (historyState.byVehicleType.isNotEmpty()) {
                item {
                    ContextAnalyticsCard(
                        title = "Lectura por vehiculo",
                        entries = historyState.byVehicleType,
                    )
                }
            }

            if (historyState.entries.isNotEmpty()) {
                item {
                    Text(
                        text = "Ultimas decisiones",
                        style = MaterialTheme.typography.titleLarge,
                    )
                }

                items(historyState.entries, key = { entry -> entry.createdAtEpochMs }) { entry ->
                    HistoryEntryCard(entry)
                }
            }

            items(checklist) { item ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(16.dp)) {
                        Text(text = item, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun LicenseStatusCard(licenseState: com.enderjavier.updriverassistant.licensing.LicenseState) {
    val identity = runCatching { DeviceIdentityProvider.getIdentity() }.getOrNull()

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Licencia",
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = "Estado local actual del licensing. Todavia falta backend, pero esto ya deja visible identidad, token y validacion.",
                style = MaterialTheme.typography.bodyMedium,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricBadge("estado ${licenseState.validation.validity.name}")
                MetricBadge("plan ${licenseState.activeLicense?.plan ?: "-"}")
                MetricBadge("token ${if (licenseState.activeLicense != null) "si" else "no"}")
            }
            Text(
                text = "Motivo: ${licenseState.validation.reason}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (identity != null) {
                Text(
                    text = "installationId: ${identity.installationId}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "fingerprint: ${identity.deviceFingerprint.take(24)}...",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OperationContextCard(context: OperationContext) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Calibracion operativa",
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = "Esto SI cambia la recomendacion en vivo. Si el contexto real cambia y no lo calibras, el score miente.",
                style = MaterialTheme.typography.bodyMedium,
            )
            EnumSelector(
                label = "Ciudad",
                values = CityMode.entries,
                selected = context.cityMode,
                labelFor = { cityLabel(it) },
                onSelect = OperationContextStore::updateCityMode,
            )
            EnumSelector(
                label = "Franja",
                values = TimeSlot.entries,
                selected = context.timeSlot,
                labelFor = { timeSlotLabel(it) },
                onSelect = OperationContextStore::updateTimeSlot,
            )
            EnumSelector(
                label = "Vehiculo",
                values = VehicleType.entries,
                selected = context.vehicleType,
                labelFor = { vehicleLabel(it) },
                onSelect = OperationContextStore::updateVehicleType,
            )
            StepSelector(
                label = "Demanda",
                value = context.demandLevel,
                onSelect = OperationContextStore::updateDemandLevel,
            )
            StepSelector(
                label = "Seguridad",
                value = context.safetyLevel,
                onSelect = OperationContextStore::updateSafetyLevel,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> EnumSelector(
    label: String,
    values: List<T>,
    selected: T,
    labelFor: (T) -> String,
    onSelect: (T) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            values.forEach { value ->
                FilterChip(
                    selected = value == selected,
                    onClick = { onSelect(value) },
                    label = { Text(labelFor(value)) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StepSelector(
    label: String,
    value: Int,
    onSelect: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            (1..5).forEach { step ->
                Card(
                    modifier = Modifier.clickable { onSelect(step) },
                ) {
                    Text(
                        text = step.toString(),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        color = if (step == value) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ContextAnalyticsCard(
    title: String,
    entries: List<ContextAnalyticsEntry>,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(text = title, style = MaterialTheme.typography.titleLarge)
            entries.forEach { entry ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(entry.key.replace('_', ' '), style = MaterialTheme.typography.titleMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            MetricBadge("${entry.totalTrips} viajes")
                            MetricBadge("${entry.averageScore} score prom")
                            MetricBadge("${entry.takeRate}% tomar")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoryEntryCard(entry: TripHistoryEntry) {
    val formatter = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault())

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = formatter.format(Date(entry.createdAtEpochMs)),
                style = MaterialTheme.typography.titleMedium,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricBadge(entry.recommendation.name)
                MetricBadge("${entry.score}/100")
                MetricBadge("${entry.payoutPerKm.toInt()}/km")
                MetricBadge("${entry.effectiveKm} km op")
                MetricBadge("${entry.payoutPerHour.toInt()}/h")
                MetricBadge(entry.cityMode.name)
                MetricBadge(entry.timeSlot.name)
                MetricBadge(entry.vehicleType.name)
            }
            Text(
                text = "Oferta ${entry.payout.toInt()} | ruta ${entry.totalKm} km | pickup ${entry.pickupKm} km | operativo ${entry.effectiveKm} km | ${entry.durationMin.toInt()} min",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = "${entry.packageName} | demanda ${entry.demandLevel}/5 | seguridad ${entry.safetyLevel}/5",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (entry.rawPreview.isNotBlank()) {
                Text(
                    text = entry.rawPreview,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun MetricBadge(label: String) {
    Badge {
        Text(label)
    }
}

private fun cityLabel(cityMode: CityMode): String {
    return when (cityMode) {
        CityMode.LARGE -> "Grande"
        CityMode.INTERMEDIATE -> "Intermedia"
        CityMode.SMALL -> "Chica"
    }
}

private fun timeSlotLabel(timeSlot: TimeSlot): String {
    return when (timeSlot) {
        TimeSlot.PEAK -> "Hora pico"
        TimeSlot.NORMAL -> "Normal"
        TimeSlot.NIGHT -> "Noche"
    }
}

private fun vehicleLabel(vehicleType: VehicleType): String {
    return when (vehicleType) {
        VehicleType.MOTORBIKE -> "Moto"
        VehicleType.CAR -> "Carro"
        VehicleType.VAN -> "Camioneta"
    }
}

@Composable
private fun ProfileConfigurationCard(profile: DriverProfile) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Tarifas y Perfil (${profile.name})",
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = "Configura tus topes mínimos. El motor de decisión usará estos valores para determinar si un viaje vale la pena (Tomar) o no (Descartar/Revisar).",
                style = MaterialTheme.typography.bodyMedium,
            )

            // Tarifa por Km
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Tarifa mínima por Km: $${profile.minPayoutPerKm.toInt()}", style = MaterialTheme.typography.titleMedium)
                Slider(
                    value = profile.minPayoutPerKm.toFloat(),
                    onValueChange = { DriverProfileStore.updateMinPayoutPerKm(it.toDouble()) },
                    valueRange = 300f..2500f,
                    steps = 44, // roughly 50 unit steps
                )
                Text(
                    text = "Afecta el coeficiente de eficiencia. Si la tarifa por km es mucho menor a este valor, el viaje perderá puntos y probablemente caiga en REVISAR o DESCARTAR.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Tarifa por Hora
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Tarifa mínima por Hora: $${profile.minPayoutPerHour.toInt()}", style = MaterialTheme.typography.titleMedium)
                Slider(
                    value = profile.minPayoutPerHour.toFloat(),
                    onValueChange = { DriverProfileStore.updateMinPayoutPerHour(it.toDouble()) },
                    valueRange = 6000f..25000f,
                    steps = 38, // roughly 500 unit steps
                )
                Text(
                    text = "Afecta el rendimiento por hora. Depende de los minutos estimados. Si pagan bien el km pero el viaje toma muchísimo tiempo, este parámetro lo penaliza enviando recomendación a DESCARTAR.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Pickup Maximum
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Distancia máxima de Pickup: ${String.format(Locale.getDefault(), "%.1f", profile.maxPickupKm)} km", style = MaterialTheme.typography.titleMedium)
                Slider(
                    value = profile.maxPickupKm.toFloat(),
                    onValueChange = { DriverProfileStore.updateMaxPickupKm(it.toDouble()) },
                    valueRange = 0.5f..8.0f,
                    steps = 15,
                )
                Text(
                    text = "Penalización por pickups largos. Si el pasajero está muy lejos (ej. mayor a este máximo), el viaje reduce drásticamente su score, sugiriendo DESCARTAR para cuidar tu margen.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
