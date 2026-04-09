package com.enderjavier.updriverassistant

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.enderjavier.updriverassistant.config.OperationContextStore
import com.enderjavier.updriverassistant.history.TripHistoryStore
import com.enderjavier.updriverassistant.licensing.DeviceIdentityProvider
import com.enderjavier.updriverassistant.licensing.LicenseStore
import com.enderjavier.updriverassistant.ui.ActivationScreen
import com.enderjavier.updriverassistant.ui.UpDriverNativeApp
import com.enderjavier.updriverassistant.ui.theme.UpDriverTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DeviceIdentityProvider.initialize(applicationContext)
        LicenseStore.initialize(applicationContext)
        OperationContextStore.initialize(applicationContext)
        TripHistoryStore.initialize(applicationContext)
        setContent {
            UpDriverTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    var currentScreen by remember { mutableStateOf("main") }

                    if (currentScreen == "main") {
                        UpDriverNativeApp(
                            onNavigateToActivation = {
                                currentScreen = "activation"
                            }
                        )
                    } else if (currentScreen == "activation") {
                        ActivationScreen(
                            onBack = {
                                currentScreen = "main"
                            }
                        )
                    }
                }
            }
        }
    }
}
