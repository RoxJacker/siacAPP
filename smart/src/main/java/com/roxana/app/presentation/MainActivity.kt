package com.roxana.app.presentation

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
        timeText = { 
            TimeText(
                timeTextStyle = TimeTextDefaults.timeTextStyle(
                    color = Color.White.copy(alpha = 0.8f)
                )
            ) 
        }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF1E293B),
                            Color(0xFF0F172A)
                        )
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // Logo SIAC con animación
                AnimatedLogo()

                Spacer(modifier = Modifier.height(12.dp))

                // Ícono de corazón con animación de latido
                HeartIcon(state.heartRate, state.fatigueLevel)

                Spacer(modifier = Modifier.height(8.dp))

                // Frecuencia cardíaca con animación
                AnimatedHeartRate(state.heartRate, state.fatigueLevel)

                Spacer(modifier = Modifier.height(4.dp))

                // Estado con ícono
                StatusText(state.fatigueLevel, state.isMonitoring)

                Spacer(modifier = Modifier.height(16.dp))

                // Botón de control mejorado
                ControlButton(
                    isMonitoring = state.isMonitoring,
                    hasPermissions = hasPermissions,
                    onRequestPermissions = onRequestPermissions,
                    onToggleMonitoring = {
                        if (state.isMonitoring) {
                            viewModel.stopMonitoring()
                        } else {
                            viewModel.startMonitoring()
                        }
                    }
                )
            }
        }
    }
}

@Composable
fun AnimatedLogo() {
    val infiniteTransition = rememberInfiniteTransition(label = "logo")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.7f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alpha"
    )

    Text(
        text = "🚗 SIAC",
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
        color = Color(0xFF60A5FA).copy(alpha = alpha),
        textAlign = TextAlign.Center
    )
}

@Composable
fun HeartIcon(heartRate: Int, fatigueLevel: String) {
    val infiniteTransition = rememberInfiniteTransition(label = "heart")
    
    // Animación de latido más rápida cuando hay fatiga
    val scale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when {
                    heartRate == 0 -> 2000
                    fatigueLevel == "critica" -> 400
                    fatigueLevel == "leve" -> 600
                    else -> 800
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scale"
    )

    val heartColor = when {
        heartRate == 0 -> Color.Gray
        fatigueLevel == "critica" -> Color(0xFFEF4444)
        fatigueLevel == "leve" -> Color(0xFFFBBF24)
        else -> Color(0xFF10B981)
    }

    Box(
        modifier = Modifier
            .size(48.dp)
            .scale(scale)
            .background(
                heartColor.copy(alpha = 0.2f),
                CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "❤️",
            fontSize = 32.sp,
            modifier = Modifier.scale(scale)
        )
    }
}

@Composable
fun AnimatedHeartRate(heartRate: Int, fatigueLevel: String) {
    val bpmColor = when {
        heartRate == 0 -> Color.Gray
        fatigueLevel == "critica" -> Color(0xFFEF4444)
        fatigueLevel == "leve" -> Color(0xFFFBBF24)
        else -> Color(0xFF10B981)
    }

    Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.Center
    ) {
        Text(
            text = "$heartRate",
            fontSize = 42.sp,
            fontWeight = FontWeight.Bold,
            color = bpmColor
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = "bpm",
            fontSize = 18.sp,
            fontWeight = FontWeight.Normal,
            color = bpmColor.copy(alpha = 0.8f),
            modifier = Modifier.padding(bottom = 4.dp)
        )
    }
}

@Composable
fun StatusText(fatigueLevel: String, isMonitoring: Boolean) {
    val (icon, text, color) = when (fatigueLevel) {
        "critica" -> Triple("🚨", "¡FATIGA CRÍTICA!", Color(0xFFEF4444))
        "leve" -> Triple("⚠️", "Fatiga Leve", Color(0xFFFBBF24))
        else -> if (isMonitoring) {
            Triple("✅", "Estado Normal", Color(0xFF10B981))
        } else {
            Triple("⏸️", "Monitoreo Inactivo", Color.Gray)
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Text(text = icon, fontSize = 16.sp)
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = text,
            fontSize = 13.sp,
            fontWeight = if (fatigueLevel == "critica") FontWeight.Bold else FontWeight.Normal,
            color = color
        )
    }
}

@Composable
fun ControlButton(
    isMonitoring: Boolean,
    hasPermissions: Boolean,
    onRequestPermissions: () -> Unit,
    onToggleMonitoring: () -> Unit
) {
    val buttonColor = if (isMonitoring) {
        Color(0xFFEF4444)
    } else {
        Color(0xFF3B82F6)
    }

    val buttonText = if (!hasPermissions) {
        "Permitir Sensores y Ubicacion"
    } else if (isMonitoring) {
        "⏹️ Detener"
    } else {
        "▶️ Iniciar"
    }

    Button(
        onClick = {
            if (!hasPermissions) {
                onRequestPermissions()
            } else {
                onToggleMonitoring()
            }
        },
        colors = ButtonDefaults.buttonColors(
            backgroundColor = buttonColor
        ),
        modifier = Modifier
            .fillMaxWidth(0.85f)
            .height(40.dp)
    ) {
        Text(
            text = buttonText,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

