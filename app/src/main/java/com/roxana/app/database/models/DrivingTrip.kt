package com.roxana.app.database.models

import io.realm.kotlin.types.RealmObject
import io.realm.kotlin.types.annotations.PrimaryKey
import org.mongodb.kbson.ObjectId

/**
 * Modelo de datos para almacenar historial de viajes del conductor.
 * Registra cada sesión de conducción con todas las métricas importantes
 * para análisis de seguridad y generación de reportes.
 */
class DrivingTrip : RealmObject {
    @PrimaryKey
    var _id: ObjectId = ObjectId()
    
    // Identificación
    var userId: String = "" // ID del conductor
    var tripId: String = "" // ID único del viaje
    
    // Tiempos
    var startTime: Long = 0L // Timestamp de inicio de conducción
    var endTime: Long = 0L // Timestamp de fin de conducción
    var duration: Long = 0L // Duración total en milisegundos
    
    // Ubicaciones
    var startLatitude: Double = 0.0
    var startLongitude: Double = 0.0
    var endLatitude: Double = 0.0
    var endLongitude: Double = 0.0
    var startAddress: String = "" // Dirección de inicio (opcional)
    var endAddress: String = "" // Dirección de fin (opcional)
    
    // Distancia recorrida en kilómetros
    var distanceKm: Float = 0f
    
    // Métricas de salud
    var avgHeartRate: Int = 0 // Promedio de BPM durante el viaje
    var maxHeartRate: Int = 0 // BPM máximo registrado
    var minHeartRate: Int = 0 // BPM mínimo registrado
    
    // Alertas de fatiga
    var fatigueAlertsCount: Int = 0 // Número total de alertas
    var mildFatigueCount: Int = 0 // Alertas de fatiga leve
    var criticalFatigueCount: Int = 0 // Alertas de fatiga crítica
    
    // Pausas/descansos
    var breaksCount: Int = 0 // Número de descansos tomados
    var totalBreakTime: Long = 0L // Tiempo total de descansos en milisegundos
    
    // Estado del viaje
    var tripStatus: String = "completed" // "in_progress", "completed", "interrupted"
    var completedSafely: Boolean = true // Si se completó sin incidentes graves
    
    // Notas y observaciones
    var notes: String = "" // Notas adicionales del conductor
    var emergencyCalled: Boolean = false // Si se llamó a emergencias durante el viaje
    
    // Puntuación de seguridad (0-100)
    var safetyScore: Int = 100 // Calculado basado en alertas y comportamiento
}
