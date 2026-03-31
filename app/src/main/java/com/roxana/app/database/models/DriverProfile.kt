package com.roxana.app.database.models

import io.realm.kotlin.types.RealmObject
import io.realm.kotlin.types.annotations.PrimaryKey
import org.mongodb.kbson.ObjectId

/**
 * Perfil médico del conductor - Información crítica para asistencia en conducción.
 * Esta información es vital para personalizar alertas y para paramédicos
 * en caso de emergencia.
 */
class DriverProfile : RealmObject {
    @PrimaryKey
    var _id: ObjectId = ObjectId()
    
    var userId: String = "" // Relación con User
    
    // Información básica
    var age: Int = 0 // Edad del conductor
    var bloodType: String = "" // Tipo de sangre (A+, O-, etc.)
    var weight: Float = 0f // Peso en kg
    var height: Float = 0f // Altura en cm
    
    // Información de contacto médico
    var emergencyDoctorName: String = "" // Nombre del médico de cabecera
    var emergencyDoctorPhone: String = "" // Teléfono del médico
    var medicalInsurance: String = "" // Aseguradora médica
    var insuranceNumber: String = "" // Número de póliza
    
    // Condiciones médicas
    var hasHypertension: Boolean = false // Presión alta
    var hasDiabetes: Boolean = false // Diabetes
    var hasHeartDisease: Boolean = false // Enfermedad cardíaca
    var hasEpilepsy: Boolean = false // Epilepsia
    var hasAsthma: Boolean = false // Asma
    var hasSleepApnea: Boolean = false // Apnea del sueño
    var otherConditions: String = "" // Otras condiciones separadas por comas
    
    // Medicamentos
    var currentMedications: String = "" // Lista de medicamentos que toma
    var medicationSchedule: String = "" // Horarios de medicación
    var medicationAffectsDriving: Boolean = false // Si los medicamentos causan somnolencia
    
    // Alergias
    var allergies: String = "" // Alergias medicamentosas o alimentarias
    
    // Preferencias de monitoreo
    var restingHeartRate: Int = 70 // BPM en reposo (para calibración)
    var maxSafeHeartRate: Int = 160 // BPM máximo seguro para este conductor
    var alertSensitivity: String = "medium" // "low", "medium", "high"
    
    // Experiencia de conducción
    var yearsOfExperience: Int = 0 // Años conduciendo
    var licenseType: String = "" // Tipo de licencia (A, B, C, etc.)
    var professionalDriver: Boolean = false // ¿Es conductor profesional?
    
    // Historial de viajes
    var totalTrips: Int = 0 // Total de viajes registrados
    var totalHoursDriving: Float = 0f // Horas totales conduciendo
    var totalIncidents: Int = 0 // Incidentes de fatiga registrados
    
    // Última actualización
    var lastUpdated: Long = 0L // Timestamp de última modificación
}
