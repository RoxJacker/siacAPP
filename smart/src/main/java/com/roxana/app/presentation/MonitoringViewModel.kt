package com.roxana.app.presentation

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.roxana.app.data.datalayer.WearDataSender
import com.roxana.app.data.sensors.SensorManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class MonitoringState(
    val heartRate: Int = 0,
    val movement: Float = 0f,
    val fatigueLevel: String = "normal",
    val isMonitoring: Boolean = false
)

class MonitoringViewModel(application: Application) : AndroidViewModel(application) {

    private val sensorManager = SensorManager(application)
    private val dataSender = WearDataSender(application)

    private val _state = MutableStateFlow(MonitoringState())
    val state: StateFlow<MonitoringState> = _state

    init {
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
                }
            }
        }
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
}