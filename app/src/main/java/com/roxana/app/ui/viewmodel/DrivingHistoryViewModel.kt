package com.roxana.app.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.roxana.app.database.models.DrivingTrip
import com.roxana.app.database.repository.DriverStats
import com.roxana.app.database.repository.DrivingTripRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.mongodb.kbson.ObjectId
import java.text.SimpleDateFormat
import java.util.*

/**
 * ViewModel para gestionar el historial de viajes
 */
class DrivingHistoryViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = DrivingTripRepository()
    
    private val _trips = MutableStateFlow<List<DrivingTrip>>(emptyList())
    val trips: StateFlow<List<DrivingTrip>> = _trips
    
    private val _stats = MutableStateFlow<DriverStats?>(null)
    val stats: StateFlow<DriverStats?> = _stats
    
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    /**
     * Carga todos los viajes del usuario
     */
    fun loadTrips(userId: String) {
        viewModelScope.launch {
            _isLoading.value = true
            repository.getAllTrips(userId).collect { tripsList ->
                _trips.value = tripsList
                _isLoading.value = false
            }
        }
    }

    /**
     * Carga los viajes de hoy
     */
    fun loadTodayTrips(userId: String) {
        viewModelScope.launch {
            _isLoading.value = true
            repository.getTodayTrips(userId).collect { tripsList ->
                _trips.value = tripsList
                _isLoading.value = false
            }
        }
    }

    /**
     * Carga viajes en un rango de fechas
     */
    fun loadTripsInRange(userId: String, startTime: Long, endTime: Long) {
        viewModelScope.launch {
            _isLoading.value = true
            repository.getTripsInRange(userId, startTime, endTime).collect { tripsList ->
                _trips.value = tripsList
                _isLoading.value = false
            }
        }
    }

    /**
     * Carga las estadísticas del conductor
     */
    fun loadStats(userId: String) {
        viewModelScope.launch {
            val stats = repository.getDriverStats(userId)
            _stats.value = stats
        }
    }

    /**
     * Inicia un nuevo viaje
     */
    fun startTrip(
        userId: String,
        startLat: Double,
        startLng: Double
    ): String {
        val tripId = ObjectId().toHexString()
        
        val trip = DrivingTrip().apply {
            this.userId = userId
            this.tripId = tripId
            this.startTime = System.currentTimeMillis()
            this.startLatitude = startLat
            this.startLongitude = startLng
            this.tripStatus = "in_progress"
        }
        
        viewModelScope.launch {
            repository.saveTrip(trip)
        }
        
        return tripId
    }

    /**
     * Finaliza un viaje
     */
    fun finishTrip(
        tripId: String,
        endLat: Double,
        endLng: Double,
        distanceKm: Float,
        avgHR: Int,
        maxHR: Int,
        minHR: Int,
        fatigueAlerts: Int,
        mildFatigue: Int,
        criticalFatigue: Int,
        emergencyCalled: Boolean
    ) {
        viewModelScope.launch {
            repository.updateTrip(tripId) { trip ->
                trip.endTime = System.currentTimeMillis()
                trip.endLatitude = endLat
                trip.endLongitude = endLng
                trip.duration = trip.endTime - trip.startTime
                trip.distanceKm = distanceKm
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
                var score = 100
                score -= fatigueAlerts * 5
                score -= criticalFatigue * 15
                if (emergencyCalled) score -= 30
                
                val hours = trip.duration / (1000 * 60 * 60)
                if (hours > 2 && fatigueAlerts == 0) score += 10
                
                trip.safetyScore = score.coerceIn(0, 100)
            }
        }
    }

    /**
     * Elimina un viaje
     */
    fun deleteTrip(tripId: String) {
        viewModelScope.launch {
            repository.deleteTrip(tripId)
        }
    }

    /**
     * Genera un reporte en texto del viaje
     */
    fun generateTripReport(trip: DrivingTrip): String {
        val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        val duration = formatDuration(trip.duration)
        
        return buildString {
            appendLine("═══════════════════════════════════")
            appendLine("    REPORTE DE VIAJE - SIAC")
            appendLine("═══════════════════════════════════")
            appendLine()
            appendLine("📅 Fecha: ${dateFormat.format(Date(trip.startTime))}")
            appendLine("⏱️ Duración: $duration")
            appendLine("📍 Distancia: ${String.format("%.1f", trip.distanceKm)} km")
            appendLine()
            appendLine("───────────────────────────────────")
            appendLine("  MÉTRICAS DE SALUD")
            appendLine("───────────────────────────────────")
            appendLine("❤️ Frecuencia Cardíaca Promedio: ${trip.avgHeartRate} BPM")
            appendLine("📈 BPM Máximo: ${trip.maxHeartRate}")
            appendLine("📉 BPM Mínimo: ${trip.minHeartRate}")
            appendLine()
            appendLine("───────────────────────────────────")
            appendLine("  ALERTAS DE FATIGA")
            appendLine("───────────────────────────────────")
            appendLine("⚠️ Total de Alertas: ${trip.fatigueAlertsCount}")
            appendLine("🟡 Fatiga Leve: ${trip.mildFatigueCount}")
            appendLine("🔴 Fatiga Crítica: ${trip.criticalFatigueCount}")
            appendLine()
            appendLine("───────────────────────────────────")
            appendLine("  DESCANSOS")
            appendLine("───────────────────────────────────")
            appendLine("☕ Pausas: ${trip.breaksCount}")
            appendLine("⏸️ Tiempo de Descanso: ${formatDuration(trip.totalBreakTime)}")
            appendLine()
            appendLine("───────────────────────────────────")
            appendLine("  PUNTUACIÓN DE SEGURIDAD")
            appendLine("───────────────────────────────────")
            appendLine("🏆 Puntuación: ${trip.safetyScore}/100")
            appendLine("✓ Completado Seguramente: ${if (trip.completedSafely) "Sí" else "No"}")
            if (trip.emergencyCalled) {
                appendLine("🚨 EMERGENCIA ACTIVADA")
            }
            appendLine()
            appendLine("═══════════════════════════════════")
            appendLine("Sistema Inteligente de Asistencia")
            appendLine("en Conducción (SIAC)")
            appendLine("═══════════════════════════════════")
            
            if (trip.notes.isNotEmpty()) {
                appendLine()
                appendLine("📝 Notas:")
                appendLine(trip.notes)
            }
        }
    }

    /**
     * Formatea una duración en milisegundos a formato legible
     */
    private fun formatDuration(millis: Long): String {
        val seconds = (millis / 1000) % 60
        val minutes = (millis / (1000 * 60)) % 60
        val hours = millis / (1000 * 60 * 60)
        
        return when {
            hours > 0 -> String.format("%dh %02dm", hours, minutes)
            minutes > 0 -> String.format("%dm %02ds", minutes, seconds)
            else -> String.format("%ds", seconds)
        }
    }
}
