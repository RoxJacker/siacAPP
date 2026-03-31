package com.roxana.app.database.repository

import com.roxana.app.database.RealmDatabase
import com.roxana.app.database.models.HeartRateData
import io.realm.kotlin.ext.query
import io.realm.kotlin.query.Sort
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.mongodb.kbson.ObjectId

/**
 * Repositorio para gestionar operaciones de frecuencia cardíaca
 * en la base de datos Realm
 */
class HeartRateRepository {
    
    private val realm = RealmDatabase.getInstance()
    
    /**
     * Guarda una nueva medición de frecuencia cardíaca
     */
    suspend fun saveHeartRate(
        heartRate: Int,
        userId: String = "default_user",
        deviceType: String = "watch",
        activityType: String = "unknown",
        notes: String = ""
    ) {
        realm.write {
            val data = HeartRateData().apply {
                this.heartRate = heartRate
                this.timestamp = System.currentTimeMillis()
                this.userId = userId
                this.deviceType = deviceType
                this.activityType = activityType
                this.notes = notes
            }
            copyToRealm(data)
        }
    }
    
    /**
     * Obtiene todas las mediciones de frecuencia cardíaca
     * como un Flow que se actualiza automáticamente
     */
    fun getAllHeartRates(): Flow<List<HeartRateData>> {
        return realm.query<HeartRateData>()
            .sort("timestamp", Sort.DESCENDING)
            .asFlow()
            .map { results -> results.list.toList() }
    }
    
    /**
     * Obtiene las mediciones de frecuencia cardíaca del día actual
     */
    fun getTodayHeartRates(): Flow<List<HeartRateData>> {
        val startOfDay = getStartOfDayTimestamp()
        return realm.query<HeartRateData>("timestamp >= $0", startOfDay)
            .sort("timestamp", Sort.DESCENDING)
            .asFlow()
            .map { results -> results.list.toList() }
    }
    
    /**
     * Obtiene mediciones de un rango de fechas específico
     */
    fun getHeartRatesInRange(startTime: Long, endTime: Long): Flow<List<HeartRateData>> {
        return realm.query<HeartRateData>(
            "timestamp >= $0 AND timestamp <= $1",
            startTime,
            endTime
        )
            .sort("timestamp", Sort.DESCENDING)
            .asFlow()
            .map { results -> results.list.toList() }
    }
    
    /**
     * Obtiene el promedio de frecuencia cardíaca del día
     */
    suspend fun getTodayAverageHeartRate(): Int {
        val startOfDay = getStartOfDayTimestamp()
        val results = realm.query<HeartRateData>("timestamp >= $0", startOfDay)
            .find()
        
        return if (results.isNotEmpty()) {
            results.map { it.heartRate }.average().toInt()
        } else {
            0
        }
    }
    
    /**
     * Elimina una medición por su ID
     */
    suspend fun deleteHeartRate(id: ObjectId) {
        realm.write {
            val data = query<HeartRateData>("_id == $0", id).first().find()
            data?.let { delete(it) }
        }
    }
    
    /**
     * Elimina todas las mediciones
     */
    suspend fun deleteAllHeartRates() {
        realm.write {
            val allData = query<HeartRateData>().find()
            delete(allData)
        }
    }
    
    /**
     * Elimina mediciones más antiguas que X días
     */
    suspend fun deleteOldRecords(daysToKeep: Int = 30) {
        val cutoffTime = System.currentTimeMillis() - (daysToKeep * 24 * 60 * 60 * 1000L)
        realm.write {
            val oldData = query<HeartRateData>("timestamp < $0", cutoffTime).find()
            delete(oldData)
        }
    }
    
    // Helper para obtener el timestamp del inicio del día
    private fun getStartOfDayTimestamp(): Long {
        val calendar = java.util.Calendar.getInstance()
        calendar.set(java.util.Calendar.HOUR_OF_DAY, 0)
        calendar.set(java.util.Calendar.MINUTE, 0)
        calendar.set(java.util.Calendar.SECOND, 0)
        calendar.set(java.util.Calendar.MILLISECOND, 0)
        return calendar.timeInMillis
    }
}
