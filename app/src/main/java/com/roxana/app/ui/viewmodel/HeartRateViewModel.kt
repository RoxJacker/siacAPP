package com.roxana.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.roxana.app.database.models.HeartRateData
import com.roxana.app.database.repository.HeartRateRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/**
 * ViewModel para gestionar datos de frecuencia cardíaca
 */
class HeartRateViewModel : ViewModel() {
    
    private val repository = HeartRateRepository()
    
    // Flow que emite automáticamente cuando hay cambios en la BD
    val allHeartRates: Flow<List<HeartRateData>> = repository.getAllHeartRates()
    val todayHeartRates: Flow<List<HeartRateData>> = repository.getTodayHeartRates()
    
    /**
     * Guarda una nueva medición de frecuencia cardíaca
     */
    fun saveHeartRate(
        heartRate: Int,
        userId: String = "default_user",
        deviceType: String = "watch",
        activityType: String = "unknown",
        notes: String = ""
    ) {
        viewModelScope.launch {
            repository.saveHeartRate(heartRate, userId, deviceType, activityType, notes)
        }
    }
    
    /**
     * Obtiene el promedio del día
     */
    fun getTodayAverage(onResult: (Int) -> Unit) {
        viewModelScope.launch {
            val average = repository.getTodayAverageHeartRate()
            onResult(average)
        }
    }
    
    /**
     * Obtiene mediciones en un rango de fechas
     */
    fun getHeartRatesInRange(startTime: Long, endTime: Long): Flow<List<HeartRateData>> {
        return repository.getHeartRatesInRange(startTime, endTime)
    }
    
    /**
     * Elimina mediciones antiguas (más de 30 días por defecto)
     */
    fun cleanOldRecords(daysToKeep: Int = 30) {
        viewModelScope.launch {
            repository.deleteOldRecords(daysToKeep)
        }
    }
}
