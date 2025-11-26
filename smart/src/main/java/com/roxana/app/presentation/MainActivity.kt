package com.roxana.app.presentation

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.material.*
import com.roxana.app.presentation.theme.SIACTheme
import com.roxana.app.utils.HealthPermissionsHelper

class MainActivity : ComponentActivity() {

    private val viewModel: MonitoringViewModel by viewModels()
    private lateinit var permissionsHelper: HealthPermissionsHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        permissionsHelper = HealthPermissionsHelper(this)

        setContent {
            SIACTheme {
                MainScreen(
                    viewModel = viewModel,
                    hasPermissions = permissionsHelper.hasPermissions(),
                    onRequestPermissions = {
                        permissionsHelper.requestPermissions { granted ->
                            if (granted) {
                                viewModel.startMonitoring()
                            }
                        }
                    }
                )
            }
        }
    }
}

@Composable
fun MainScreen(
    viewModel: MonitoringViewModel,
    hasPermissions: Boolean,
    onRequestPermissions: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Scaffold(
        timeText = { TimeText() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "SIAC",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Frecuencia cardíaca
            Text(
                text = "${state.heartRate} bpm",
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                color = when {
                    state.heartRate == 0 -> Color.Gray
                    state.fatigueLevel == "critica" -> Color.Red
                    state.fatigueLevel == "leve" -> Color.Yellow
                    else -> Color.Green
                }
            )

            Spacer(modifier = Modifier.height(4.dp))

            // Estado
            Text(
                text = when (state.fatigueLevel) {
                    "critica" -> "¡FATIGA CRÍTICA!"
                    "leve" -> "Fatiga leve"
                    else -> if (state.isMonitoring) "Normal" else "Inactivo"
                },
                fontSize = 14.sp,
                color = Color.LightGray
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Botón de control
            Button(
                onClick = {
                    if (!hasPermissions) {
                        onRequestPermissions()
                    } else {
                        if (state.isMonitoring) {
                            viewModel.stopMonitoring()
                        } else {
                            viewModel.startMonitoring()
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    backgroundColor = if (state.isMonitoring) Color.Red else Color.Blue
                )
            ) {
                Text(
                    text = if (state.isMonitoring) "Detener" else "Iniciar"
                )
            }
        }
    }
}