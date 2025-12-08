package com.roxana.app.data.repository

import android.content.Context
import android.content.Intent
import android.util.Log
import com.roxana.app.data.models.SensorData
import io.realm.kotlin.Realm
import io.realm.kotlin.RealmConfiguration
import io.realm.kotlin.ext.query
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Repositorio para leer datos de sensores desde MongoDB Atlas.
 * El teléfono usa esto para obtener datos que el reloj escribe.
 */
class SensorDataRepository(private val context: Context) {

    private val TAG = "SensorDataRepository"
    private val realm: Realm
    private var monitoringJob: Job? = null
    
    init {
        // Configuración compartida con el reloj
        val config = RealmConfiguration.Builder(
            schema = setOf(SensorData::class)
        )
            .name("sensor_data.realm")
            .deleteRealmIfMigrationNeeded()
            .build()
        
        realm = Realm.open(config)
        Log.d(TAG, "Realm inicializado para lectura de sensores")
    }

    /**
     * Obtiene los últimos datos de sensores del usuario.
     */
    suspend fun getLatestSensorData(userId: String): SensorData? {
        return withContext(Dispatchers.IO) {
            try {
                realm.query<SensorData>("user_id == $0", userId)
                    .sort("timestamp", io.realm.kotlin.query.Sort.DESCENDING)
                    .first()
                    .find()
            } catch (e: Exception) {
                Log.e(TAG, "Error obteniendo datos: ${e.message}")
                null
            }
        }
    }

    /**
     * Monitorea cambios en los datos de sensores y envía broadcasts.
     * Este método se ejecuta en bucle y envía actualizaciones cada segundo.
     */
    fun startMonitoring(userId: String, scope: CoroutineScope) {
        monitoringJob?.cancel()
        
        monitoringJob = scope.launch(Dispatchers.IO) {
            var lastTimestamp = 0L
            
            while (isActive) {
                try {
                    val sensorData = realm.query<SensorData>("user_id == $0", userId)
                        .sort("timestamp", io.realm.kotlin.query.Sort.DESCENDING)
                        .first()
                        .find()
                    
                    // Solo enviar broadcast si hay datos nuevos
                    if (sensorData != null && sensorData.timestamp > lastTimestamp) {
                        lastTimestamp = sensorData.timestamp
                        
                        // Enviar broadcast con los datos
                        val intent = Intent("com.roxana.app.ACTION_SENSOR_UPDATE")
                        intent.putExtra("hr", sensorData.heart_rate)
                        intent.putExtra("movement", sensorData.movement)
                        intent.putExtra("fatigue_level", sensorData.fatigue_level)
                        intent.putExtra("timestamp", sensorData.timestamp)
                        context.sendBroadcast(intent)
                        
                        Log.d(TAG, "Datos actualizados: HR=${sensorData.heart_rate}, Fatiga=${sensorData.fatigue_level}")
                    }
                    
                } catch (e: Exception) {
                    Log.e(TAG, "Error monitoreando datos: ${e.message}")
                }
                
                delay(1000) // Consultar cada segundo
            }
        }
    }

    /**
     * Detiene el monitoreo de cambios.
     */
    fun stopMonitoring() {
        monitoringJob?.cancel()
        monitoringJob = null
    }

    fun close() {
        stopMonitoring()
        realm.close()
    }
}
