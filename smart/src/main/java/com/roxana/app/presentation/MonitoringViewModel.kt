package com.roxana.app.presentation

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.roxana.app.data.datalayer.WearDataSender
import com.roxana.app.data.sensors.SensorManager
import com.roxana.app.utils.WatchAlertNotifier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

data class MonitoringState(
    val heartRate: Int = 0,
    val movement: Float = 0f,
    val fatigueLevel: String = "normal",
    val isMonitoring: Boolean = false,
    val sensitivity: Int = 1, // Sensibilidad mínima para que los umbrales sean fijos
    val hrHigh: Int = 76, // Umbral para fatiga leve
    val movementThreshold: Float = 2.0f,
    val alertType: String = "ambas",
    val monitorMode: String = "manual",
    val alertDuration: Int = 30
)

class MonitoringViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val sensorManager = SensorManager(application)
    private val dataSender = WearDataSender(application)
    private val fusedLocationClient = LocationServices.getFusedLocationProviderClient(application)
    private val prefs = appContext.getSharedPreferences("wear_prefs", Context.MODE_PRIVATE)
    private var lastAlertAt: Long = 0L
    private var lastAlertLevel: String? = null
    private var lastCollisionAt: Long = 0L

    private val _state = MutableStateFlow(
        MonitoringState(
            sensitivity = 1,
            hrHigh = 76
        )
    )
    val state: StateFlow<MonitoringState> = _state

    init {
        applySettingsToState()
        registerSettingsReceiver()

        viewModelScope.launch {
            sensorManager.movement.collect { movement ->
                val currentState = _state.value
                _state.value = currentState.copy(movement = movement)

                if (currentState.isMonitoring) {
                    maybeSendCollisionAlert(movement)
                }
            }
        }

        viewModelScope.launch {
            sensorManager.heartRate.collect { hr ->
                val currentState = _state.value
                val fatigueLevel = sensorManager.calcularNivelFatiga(hr, currentState.movement)

                _state.value = currentState.copy(
                    heartRate = hr,
                    fatigueLevel = fatigueLevel
                )

                        // Enviar datos al teléfono
                        if (currentState.isMonitoring && hr > 0) {
                            android.util.Log.d("MonitoringViewModel", "Intentando enviar HR y datos combinados vía Wearable...")

                            // Aseguramos envío del HR puro para que el HomeFragment lo muestre
                            viewModelScope.launch {
                                dataSender.sendHeartRate(hr)
                            }

                            // Además enviamos el paquete combinado (HR + movimiento + fatiga)
                            viewModelScope.launch {
                                dataSender.sendCombinedSensorData(hr, currentState.movement, fatigueLevel)
                            }

                            maybeSendFatigueAlert(fatigueLevel, hr)
                }
            }
        }

    }

    private fun maybeSendFatigueAlert(fatigueLevel: String, hr: Int) {
        if (fatigueLevel == "normal") return

        val now = System.currentTimeMillis()
        val cooldownMs = (_state.value.alertDuration.coerceAtLeast(10) * 1000).toLong()
        if (lastAlertLevel == fatigueLevel && now - lastAlertAt < cooldownMs) return

        lastAlertLevel = fatigueLevel
        lastAlertAt = now

        viewModelScope.launch {
            dataSender.sendFatigueAlert(fatigueLevel, hr)
        }
    }

    private fun maybeSendCollisionAlert(movement: Float) {
        if (movement < COLLISION_THRESHOLD) return

        val now = System.currentTimeMillis()
        if (now - lastCollisionAt < COLLISION_COOLDOWN_MS) return

        lastCollisionAt = now
        viewModelScope.launch {
            sendEmergencyLocationIfAvailable()
            dataSender.sendEmergencySignal()
        }
    }

    private suspend fun sendEmergencyLocationIfAvailable() {
        try {
            val location = fusedLocationClient
                .getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                .await()
            if (location != null) {
                dataSender.sendEmergencyLocation(location.latitude, location.longitude)
            }
        } catch (e: SecurityException) {
            // Permiso de ubicacion no concedido.
        } catch (e: Exception) {
            // Error obteniendo ubicacion; ignoramos para no bloquear emergencia.
        }
    }

    private fun registerSettingsReceiver() {
        val filter = IntentFilter("com.roxana.app.ACTION_SETTINGS_UPDATED")
        appContext.registerReceiver(settingsReceiver, filter)
    }

    private val settingsReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            applySettingsToState()
        }
    }

    private fun applySettingsToState() {
        val sensitivity = prefs.getInt("sensitivity", 3)
        val hrHigh = prefs.getInt("hr_high", 130) // Conduccion: umbral base para fatiga leve
        val movementThreshold = prefs.getFloat("movement_threshold", 2.0f)
        val alertType = prefs.getString("alert_type", "ambas") ?: "ambas"
        val monitorMode = prefs.getString("monitor_mode", "manual") ?: "manual"
        val alertDuration = prefs.getInt("alert_duration", 30)

        _state.value = _state.value.copy(
            sensitivity = sensitivity,
            hrHigh = hrHigh,
            movementThreshold = movementThreshold,
            alertType = alertType,
            monitorMode = monitorMode,
            alertDuration = alertDuration
        )
    }

    fun startMonitoring() {
        viewModelScope.launch {
            sensorManager.startMonitoring()
            _state.value = _state.value.copy(isMonitoring = true)
        }
    }

    fun stopMonitoring() {
        viewModelScope.launch {
            sensorManager.stopMonitoring()
            _state.value = _state.value.copy(isMonitoring = false)
        }
    }

    override fun onCleared() {
        super.onCleared()
        appContext.unregisterReceiver(settingsReceiver)
    }

    private companion object {
        private const val COLLISION_THRESHOLD = 8.0f
        private const val COLLISION_COOLDOWN_MS = 3 * 60 * 1000L
    }
}