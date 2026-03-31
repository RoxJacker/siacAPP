package com.roxana.app.data.services

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.util.Log
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.maps.model.LatLng
import com.roxana.app.database.models.DriverProfile
import com.roxana.app.database.models.DrivingTrip
import com.roxana.app.database.repository.DriverProfileRepository
import com.roxana.app.database.repository.DrivingTripRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import org.mongodb.kbson.ObjectId

/**
 * Manager centralizado para todas las funciones de asistencia en conducción.
 * 
 * Este manager facilita la integración de todas las características:
 * - Detección automática de conducción
 * - Registro de viajes
 * - Búsqueda de áreas de descanso
 * - Gestión de perfil médico
 * 
 * USO:
 * ```kotlin
 * val manager = DrivingAssistanceManager(context, lifecycleOwner, userId)
 * manager.initialize()
 * 
 * // Escuchar eventos de conducción
 * manager.setDrivingListener(object : DrivingAssistanceManager.DrivingListener {
 *     override fun onDrivingStarted() {
 *         // Activar monitoreo de BPM
 *     }
 *     override fun onDrivingStopped(trip: DrivingTrip) {
 *         // Viaje guardado automáticamente
 *     }
 * })
 * ```
 */
class DrivingAssistanceManager(
    private val context: Context,
    private val lifecycleOwner: LifecycleOwner,
    private val userId: String
) {

    companion object {
        private const val TAG = "DrivingAssistance"
    }

    // Repositorios
    private val tripRepository = DrivingTripRepository()
    private val profileRepository = DriverProfileRepository()
    
    // Helpers
    private val restAreaFinder = RestAreaFinder(context)
    
    // Estado actual
    private var currentTripId: String? = null
    private var isMonitoring = false
    private var listener: DrivingListener? = null
    
    // Métricas acumuladas del viaje actual
    private var bpmReadings = mutableListOf<Int>()
    private var fatigueAlertsCount = 0
    private var criticalFatigueCount = 0
    private var emergencyCalled = false
    
    /**
     * Inicializa el manager y comienza a escuchar eventos
     */
    fun initialize() {
        Log.d(TAG, "Inicializando DrivingAssistanceManager")
        
        // Iniciar servicio de detección
        startDetectionService()
        
        // Registrar receiver para eventos
        registerDrivingReceiver()
        
        isMonitoring = true
    }

    /**
     * Define el listener para eventos de conducción
     */
    fun setDrivingListener(listener: DrivingListener) {
        this.listener = listener
    }

    /**
     * Inicia el servicio de detección automática
     */
    private fun startDetectionService() {
        val serviceIntent = Intent(context, DrivingDetectionService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(serviceIntent)
        } else {
            context.startService(serviceIntent)
        }
        Log.d(TAG, "Servicio de detección iniciado")
    }

    /**
     * Registra el receiver para broadcasts de conducción
     */
    private fun registerDrivingReceiver() {
        val filter = IntentFilter().apply {
            addAction("com.roxana.app.ACTION_DRIVING_STARTED")
            addAction("com.roxana.app.ACTION_DRIVING_STOPPED")
        }
        context.registerReceiver(drivingReceiver, filter)
    }

    /**
     * Receiver de eventos de conducción
     */
    private val drivingReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                "com.roxana.app.ACTION_DRIVING_STARTED" -> {
                    handleDrivingStarted()
                }
                "com.roxana.app.ACTION_DRIVING_STOPPED" -> {
                    val distance = intent.getFloatExtra("distance", 0f)
                    handleDrivingStopped(distance)
                }
            }
        }
    }

    /**
     * Maneja el inicio de conducción
     */
    private fun handleDrivingStarted() {
        Log.d(TAG, "🚗 Conducción iniciada")
        
        // Resetear métricas
        bpmReadings.clear()
        fatigueAlertsCount = 0
        criticalFatigueCount = 0
        emergencyCalled = false
        
        // Crear nuevo viaje
        currentTripId = ObjectId().toHexString()
        
        lifecycleOwner.lifecycleScope.launch {
            val trip = DrivingTrip().apply {
                this.userId = this@DrivingAssistanceManager.userId
                tripId = currentTripId!!
                startTime = System.currentTimeMillis()
                // startLatitude y startLongitude se actualizarán cuando obtengas ubicación
                tripStatus = "in_progress"
            }
            
            tripRepository.saveTrip(trip)
        }
        
        // Notificar al listener
        listener?.onDrivingStarted()
    }

    /**
     * Maneja la detención de conducción
     */
    private fun handleDrivingStopped(distanceKm: Float) {
        Log.d(TAG, "🛑 Conducción detenida")
        
        currentTripId?.let { tripId ->
            lifecycleOwner.lifecycleScope.launch {
                // Calcular métricas
                val avgBPM = if (bpmReadings.isNotEmpty()) {
                    bpmReadings.average().toInt()
                } else 0
                
                val maxBPM = bpmReadings.maxOrNull() ?: 0
                val minBPM = bpmReadings.minOrNull() ?: 0
                
                // Actualizar viaje
                tripRepository.updateTrip(tripId) { trip ->
                    trip.endTime = System.currentTimeMillis()
                    trip.duration = trip.endTime - trip.startTime
                    trip.distanceKm = distanceKm
                    trip.avgHeartRate = avgBPM
                    trip.maxHeartRate = maxBPM
                    trip.minHeartRate = minBPM
                    trip.fatigueAlertsCount = fatigueAlertsCount
                    trip.mildFatigueCount = fatigueAlertsCount - criticalFatigueCount
                    trip.criticalFatigueCount = criticalFatigueCount
                    trip.tripStatus = "completed"
                    trip.completedSafely = criticalFatigueCount == 0 && !emergencyCalled
                    trip.emergencyCalled = emergencyCalled
                    
                    // Calcular puntuación
                    var score = 100
                    score -= fatigueAlertsCount * 5
                    score -= criticalFatigueCount * 15
                    if (emergencyCalled) score -= 30
                    trip.safetyScore = score.coerceIn(0, 100)
                }
                
                // Actualizar estadísticas del perfil
                val hours = (System.currentTimeMillis() - System.currentTimeMillis()) / (1000f * 60f * 60f)
                profileRepository.updateTripStats(
                    userId = userId,
                    tripsCompleted = 1,
                    hoursAdded = hours,
                    incidents = criticalFatigueCount
                )
                
                // Obtener el viaje completo para enviarlo al listener
                val completedTrip = tripRepository.getTripById(tripId)
                completedTrip?.let {
                    listener?.onDrivingStopped(it)
                }
            }
        }
        
        currentTripId = null
    }

    /**
     * Registra una lectura de BPM durante el viaje
     */
    fun recordHeartRate(bpm: Int) {
        if (currentTripId != null && bpm > 0) {
            bpmReadings.add(bpm)
        }
    }

    /**
     * Registra una alerta de fatiga
     */
    fun recordFatigueAlert(isCritical: Boolean) {
        if (currentTripId != null) {
            fatigueAlertsCount++
            if (isCritical) {
                criticalFatigueCount++
            }
        }
    }

    /**
     * Marca que se llamó a emergencias
     */
    fun recordEmergencyCall() {
        if (currentTripId != null) {
            emergencyCalled = true
        }
    }

    /**
     * Busca áreas de descanso cercanas
     */
    suspend fun findNearbyRestAreas(
        currentLocation: LatLng,
        radiusMeters: Int = 5000
    ): List<RestArea> {
        return restAreaFinder.findNearbyRestAreas(currentLocation, radiusMeters)
    }

    /**
     * Obtiene el Intent para navegar a un área de descanso
     */
    fun getNavigationIntent(restArea: RestArea): Intent {
        return restAreaFinder.getNavigationIntent(restArea)
    }

    /**
     * Obtiene todos los viajes del usuario
     */
    fun getAllTrips(): Flow<List<DrivingTrip>> {
        return tripRepository.getAllTrips(userId)
    }

    /**
     * Obtiene los viajes de hoy
     */
    fun getTodayTrips(): Flow<List<DrivingTrip>> {
        return tripRepository.getTodayTrips(userId)
    }

    /**
     * Obtiene estadísticas del conductor
     */
    suspend fun getDriverStats() = tripRepository.getDriverStats(userId)

    /**
     * Obtiene el perfil médico del conductor
     */
    fun getDriverProfile(): Flow<DriverProfile?> {
        return profileRepository.getProfile(userId)
    }

    /**
     * Guarda/actualiza el perfil médico del conductor
     */
    suspend fun saveDriverProfile(profile: DriverProfile): Boolean {
        profile.userId = userId
        return profileRepository.saveProfile(profile)
    }

    /**
     * Limpia recursos y desregistra receivers
     */
    fun cleanup() {
        try {
            context.unregisterReceiver(drivingReceiver)
            isMonitoring = false
            Log.d(TAG, "Manager limpiado correctamente")
        } catch (e: Exception) {
            Log.e(TAG, "Error al limpiar manager", e)
        }
    }

    /**
     * Interface para escuchar eventos de conducción
     */
    interface DrivingListener {
        /**
         * Se llama cuando se detecta que el usuario comenzó a conducir
         */
        fun onDrivingStarted()

        /**
         * Se llama cuando el usuario deja de conducir y el viaje se guarda
         */
        fun onDrivingStopped(trip: DrivingTrip)
    }
}
