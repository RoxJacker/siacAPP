package com.roxana.app.database.repository

import com.roxana.app.database.RealmDatabase
import com.roxana.app.database.models.DrivingTrip
import io.realm.kotlin.ext.query
import io.realm.kotlin.query.Sort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.mongodb.kbson.ObjectId

/**
 * Repositorio para gestionar el historial de viajes del conductor.
 * Maneja todas las operaciones CRUD sobre los viajes registrados.
 */
class DrivingTripRepository {

    private val realm = RealmDatabase.getInstance()

    /**
     * Guarda un nuevo viaje en la base de datos
     */
    suspend fun saveTrip(trip: DrivingTrip): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                realm.write {
                    copyToRealm(trip)
                }
                true
            } catch (e: Exception) {
                e.printStackTrace()
                false
            }
        }
    }

    /**
     * Obtiene todos los viajes de un usuario en tiempo real
     */
    fun getAllTrips(userId: String): Flow<List<DrivingTrip>> {
        return realm.query<DrivingTrip>("userId == $0", userId)
            .sort("startTime", Sort.DESCENDING)
            .asFlow()
            .map { it.list }
    }

    /**
     * Obtiene los viajes de hoy
     */
    fun getTodayTrips(userId: String): Flow<List<DrivingTrip>> {
        val startOfDay = getStartOfDayTimestamp()
        return realm.query<DrivingTrip>(
            "userId == $0 AND startTime >= $1",
            userId,
            startOfDay
        )
            .sort("startTime", Sort.DESCENDING)
            .asFlow()
            .map { it.list }
    }

    /**
     * Obtiene viajes en un rango de fechas
     */
    fun getTripsInRange(userId: String, startTime: Long, endTime: Long): Flow<List<DrivingTrip>> {
        return realm.query<DrivingTrip>(
            "userId == $0 AND startTime >= $1 AND startTime <= $2",
            userId,
            startTime,
            endTime
        )
            .sort("startTime", Sort.DESCENDING)
            .asFlow()
            .map { it.list }
    }

    /**
     * Obtiene un viaje específico por ID
     */
    suspend fun getTripById(tripId: String): DrivingTrip? {
        return withContext(Dispatchers.IO) {
            realm.query<DrivingTrip>("tripId == $0", tripId)
                .first()
                .find()
        }
    }

    /**
     * Actualiza un viaje existente
     */
    suspend fun updateTrip(tripId: String, updateBlock: (DrivingTrip) -> Unit): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                realm.write {
                    val trip = query<DrivingTrip>("tripId == $0", tripId)
                        .first()
                        .find()
                    
                    trip?.let { updateBlock(it) }
                }
                true
            } catch (e: Exception) {
                e.printStackTrace()
                false
            }
        }
    }

    /**
     * Finaliza un viaje en progreso
     */
    suspend fun finishTrip(
        tripId: String,
        endTime: Long,
        endLat: Double,
        endLng: Double,
        avgHR: Int,
        maxHR: Int,
        minHR: Int,
        fatigueAlerts: Int,
        mildFatigue: Int,
        criticalFatigue: Int,
        emergencyCalled: Boolean
    ): Boolean {
        return updateTrip(tripId) { trip ->
            trip.endTime = endTime
            trip.endLatitude = endLat
            trip.endLongitude = endLng
            trip.duration = endTime - trip.startTime
            trip.avgHeartRate = avgHR
            trip.maxHeartRate = maxHR
            trip.minHeartRate = minHR
            trip.fatigueAlertsCount = fatigueAlerts
            trip.mildFatigueCount = mildFatigue
            trip.criticalFatigueCount = criticalFatigue
            trip.tripStatus = "completed"
            trip.completedSafely = criticalFatigue == 0 && !emergencyCalled
            trip.emergencyCalled = emergencyCalled
            
            // Calcular puntuación de seguridad
            trip.safetyScore = calculateSafetyScore(
                fatigueAlerts,
                criticalFatigue,
                emergencyCalled,
                trip.duration
            )
        }
    }

    /**
     * Calcula la puntuación de seguridad de un viaje
     */
    private fun calculateSafetyScore(
        fatigueAlerts: Int,
        criticalFatigue: Int,
        emergencyCalled: Boolean,
        duration: Long
    ): Int {
        var score = 100
        
        // Penalizar por alertas de fatiga
        score -= fatigueAlerts * 5
        score -= criticalFatigue * 15
        
        // Penalizar si se llamó a emergencias
        if (emergencyCalled) score -= 30
        
        // Bonificación por viajes largos sin incidentes
        val hours = duration / (1000 * 60 * 60)
        if (hours > 2 && fatigueAlerts == 0) {
            score += 10
        }
        
        return score.coerceIn(0, 100)
    }

    /**
     * Elimina un viaje
     */
    suspend fun deleteTrip(tripId: String): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                realm.write {
                    val trip = query<DrivingTrip>("tripId == $0", tripId)
                        .first()
                        .find()
                    
                    trip?.let { delete(it) }
                }
                true
            } catch (e: Exception) {
                e.printStackTrace()
                false
            }
        }
    }

    /**
     * Obtiene estadísticas generales del conductor
     */
    suspend fun getDriverStats(userId: String): DriverStats {
        return withContext(Dispatchers.IO) {
            val trips = realm.query<DrivingTrip>("userId == $0", userId).find()
            
            val totalTrips = trips.size
            val totalDistance = trips.sumOf { it.distanceKm.toDouble() }.toFloat()
            val totalDuration = trips.sumOf { it.duration }
            val totalAlerts = trips.sumOf { it.fatigueAlertsCount }
            val avgSafetyScore = if (totalTrips > 0) {
                trips.sumOf { it.safetyScore } / totalTrips
            } else 100
            
            DriverStats(
                totalTrips = totalTrips,
                totalDistanceKm = totalDistance,
                totalHours = (totalDuration / (1000f * 60f * 60f)),
                totalFatigueAlerts = totalAlerts,
                avgSafetyScore = avgSafetyScore
            )
        }
    }

    private fun getStartOfDayTimestamp(): Long {
        val calendar = java.util.Calendar.getInstance()
        calendar.set(java.util.Calendar.HOUR_OF_DAY, 0)
        calendar.set(java.util.Calendar.MINUTE, 0)
        calendar.set(java.util.Calendar.SECOND, 0)
        calendar.set(java.util.Calendar.MILLISECOND, 0)
        return calendar.timeInMillis
    }
}

/**
 * Clase de datos para estadísticas del conductor
 */
data class DriverStats(
    val totalTrips: Int,
    val totalDistanceKm: Float,
    val totalHours: Float,
    val totalFatigueAlerts: Int,
    val avgSafetyScore: Int
)
