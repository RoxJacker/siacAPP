package com.roxana.app.ui

import android.os.Bundle
import androidx.activity.viewModels
import com.roxana.app.ui.BaseActivity
import androidx.lifecycle.lifecycleScope
import com.roxana.app.ui.viewmodel.HeartRateViewModel
import kotlinx.coroutines.launch

/**
 * EJEMPLO de cómo usar la base de datos en tu Activity
 * 
 * Este archivo es solo de REFERENCIA - no es necesario que lo uses tal cual
 * Copia el código que necesites a tus Activities reales
 */
class ExampleUsageActivity : BaseActivity() {
    
    private val viewModel: HeartRateViewModel by viewModels()
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // EJEMPLO 1: Guardar una medición de frecuencia cardíaca
        saveHeartRateExample()
        
        // EJEMPLO 2: Observar cambios en tiempo real
        observeHeartRatesExample()
        
        // EJEMPLO 3: Obtener promedio del día
        getAverageExample()
        
        // EJEMPLO 4: Limpiar registros antiguos
        cleanOldRecordsExample()
    }
    
    /**
     * Ejemplo de cómo guardar una medición
     */
    private fun saveHeartRateExample() {
        // Cuando recibas datos del Galaxy Watch o de sensores:
        val heartRate = 75 // BPM que recibes del sensor
        
        viewModel.saveHeartRate(
            heartRate = heartRate,
            userId = "user123",
            deviceType = "watch",
            activityType = "running",
            notes = "Entrenamiento matutino"
        )
    }
    
    /**
     * Ejemplo de cómo observar cambios en tiempo real
     */
    private fun observeHeartRatesExample() {
        // Observar todas las mediciones de hoy
        lifecycleScope.launch {
            viewModel.todayHeartRates.collect { heartRates ->
                // Aquí se ejecuta automáticamente cada vez que cambia la BD
                println("Total de mediciones hoy: ${heartRates.size}")
                
                heartRates.forEach { data ->
                    println("BPM: ${data.heartRate}, Hora: ${data.timestamp}")
                }
                
                // Aquí actualizarías tu RecyclerView, gráficos, etc.
            }
        }
    }
    
    /**
     * Ejemplo de cómo obtener el promedio del día
     */
    private fun getAverageExample() {
        viewModel.getTodayAverage { average ->
            println("Promedio de hoy: $average BPM")
            // Aquí actualizarías tu UI con el promedio
        }
    }
    
    /**
     * Ejemplo de cómo limpiar registros antiguos
     */
    private fun cleanOldRecordsExample() {
        // Eliminar registros más antiguos de 30 días
        viewModel.cleanOldRecords(daysToKeep = 30)
    }
}
