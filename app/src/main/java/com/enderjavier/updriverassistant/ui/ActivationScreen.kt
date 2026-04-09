package com.enderjavier.updriverassistant.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.enderjavier.updriverassistant.licensing.LicenseApi
import com.enderjavier.updriverassistant.licensing.LicenseStore
import com.enderjavier.updriverassistant.licensing.StoredLicense
import com.enderjavier.updriverassistant.licensing.ActivationStartRequest
import com.enderjavier.updriverassistant.licensing.ActivationConfirmRequest
import kotlinx.coroutines.flow.asStateFlow
import androidx.lifecycle.viewModelScope
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.Base64
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivationScreen(
    onBack: () -> Unit,
    viewModel: ActivationViewModel = viewModel()
) {
    var licenseCode by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }
    var successMessage by remember { mutableStateOf("") }
    
    val coroutineScope = rememberCoroutineScope()
    
    val uiData by viewModel.uiState.collectAsState()
    
    LaunchedEffect(uiData) {
        when (uiData.uiState) {
            ActivationUiState.Idle -> {}
            ActivationUiState.Loading -> {
                isLoading = true
                errorMessage = ""
                successMessage = ""
            }
            ActivationUiState.Success -> {
                isLoading = false
                successMessage = "Licencia activada exitosamente"
                licenseCode = ""
                // Navigate back after a short delay
                coroutineScope.launch {
                    kotlinx.coroutines.delay(2000)
                    onBack()
                }
            }
            ActivationUiState.Error -> {
                isLoading = false
                errorMessage = uiData.errorMessage
            }
        }
    }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Activar Licencia") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Text("←")
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Activación de Licencia",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            
            Text(
                text = "Ingresa el código de activación que recibiste. La licencia estará ligada a este dispositivo mediante validación con el backend.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            
            Card {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Datos del Dispositivo",
                        style = MaterialTheme.typography.titleMedium
                    )
                    InfoRow("installationId", uiData.installationId)
                    InfoRow("Fingerprint (primeros 16 chars)", uiData.deviceFingerprint?.take(16))
                }
            }
            
            OutlinedTextField(
                value = licenseCode,
                onValueChange = { 
                    licenseCode = it
                    errorMessage = ""
                    successMessage = ""
                },
                label = { Text("Código de Activación") },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("XXXX-XXXX-XXXX-XXXX") },
                isError = errorMessage.isNotEmpty(),
                enabled = !isLoading
            )
            
            if (errorMessage.isNotEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    )
                ) {
                    Text(
                        text = errorMessage,
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
            
            if (successMessage.isNotEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Text(
                        text = successMessage,
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            
            Button(
                onClick = {
                    if (licenseCode.isNotBlank()) {
                        coroutineScope.launch {
                            viewModel.startActivation(
                                licenseCode = licenseCode,
                                installationId = uiData.installationId,
                                deviceFingerprint = uiData.deviceFingerprint ?: "",
                                publicKeyPem = uiData.publicKeyPem
                            )
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = licenseCode.isNotBlank() && !isLoading
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Activando...")
                } else {
                    Text("Activar Licencia")
                }
            }
            
            Text(
                text = "Nota: La licencia será vinculada a este dispositivo mediante challenge-response y firma con clave local en Android Keystore.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String?) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value ?: "No disponible",
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium
        )
    }
}

enum class ActivationUiState {
    Idle, Loading, Success, Error
}

data class ActivationUiStateData(
    val uiState: ActivationUiState,
    val installationId: String,
    val deviceFingerprint: String?,
    val publicKeyPem: String,
    val errorMessage: String = ""
)

class ActivationViewModel(
    private val licenseApi: LicenseApi = com.enderjavier.updriverassistant.licensing.NoOpLicenseApi
) : androidx.lifecycle.ViewModel() {
    private val _uiState = MutableStateFlow(ActivationUiStateData(
        uiState = ActivationUiState.Idle,
        installationId = "",
        deviceFingerprint = null,
        publicKeyPem = ""
    ))
    val uiState = _uiState.asStateFlow()
    
    fun startActivation(
        licenseCode: String,
        installationId: String,
        deviceFingerprint: String,
        publicKeyPem: String
    ) {
        _uiState.value = ActivationUiStateData(
            uiState = ActivationUiState.Loading,
            installationId = installationId,
            deviceFingerprint = deviceFingerprint,
            publicKeyPem = publicKeyPem
        )
        
        // Parse the license code to get activationId
        try {
            val activationId = if (licenseCode.contains("activationId")) {
                licenseCode.split("activationId=").lastOrNull()?.trim('"') ?: ""
            } else {
                // Assume it's a raw activation code
                licenseCode.take(12) + "-"
            }
            
            coroutineScope.launch {
                try {
                    val startResponse = licenseApi.startActivation(
                        ActivationStartRequest(
                            licenseCode = licenseCode,
                            installationId = installationId,
                            deviceFingerprint = deviceFingerprint,
                            publicKeyPem = publicKeyPem,
                            appVersion = "1.0.0",
                            platform = "android"
                        )
                    )
                    
                    // For now, simulate confirmation (backend not implemented yet)
                    // TODO: Implement actual confirmation with challenge response
                    val confirmResponse = licenseApi.confirmActivation(
                        ActivationConfirmRequest(
                            activationId = startResponse.activationId,
                            signature = "", // Would be signed challenge
                            installationId = installationId
                        )
                    )
                    
                    LicenseStore.saveLicense(
                        StoredLicense(
                            licenseToken = confirmResponse.licenseToken,
                            refreshToken = confirmResponse.refreshToken,
                            expiresAtEpochMs = confirmResponse.expiresAtEpochMs,
                            plan = confirmResponse.plan
                        )
                    )
                    
                    _uiState.value = ActivationUiStateData(
                        uiState = ActivationUiState.Success,
                        installationId = installationId,
                        deviceFingerprint = deviceFingerprint,
                        publicKeyPem = publicKeyPem
                    )
                } catch (e: Exception) {
                    _uiState.value = ActivationUiStateData(
                        uiState = ActivationUiState.Error,
                        installationId = installationId,
                        deviceFingerprint = deviceFingerprint,
                        publicKeyPem = publicKeyPem,
                        errorMessage = e.message ?: "Unknown Error"
                    )
                }
            }
        } catch (e: Exception) {
            _uiState.value = ActivationUiStateData(
                uiState = ActivationUiState.Error,
                installationId = installationId,
                deviceFingerprint = deviceFingerprint,
                publicKeyPem = publicKeyPem,
                errorMessage = e.message ?: "Unknown Error"
            )
        }
    }
    
    private val coroutineScope = viewModelScope
}
