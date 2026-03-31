package com.roxana.app.database.repository

import com.roxana.app.database.RealmDatabase
import com.roxana.app.database.models.DriverProfile
import io.realm.kotlin.ext.query
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * Repositorio para gestionar el perfil médico del conductor
 */
class DriverProfileRepository {

    private val realm = RealmDatabase.getInstance()

    /**
     * Guarda o actualiza el perfil del conductor
     */
    suspend fun saveProfile(profile: DriverProfile): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                realm.write {
                    // Buscar si ya existe un perfil para este usuario
                    val existing = query<DriverProfile>("userId == $0", profile.userId)
                        .first()
                        .find()
                    
                    if (existing != null) {
                        // Actualizar existente
                        existing.age = profile.age
                        existing.bloodType = profile.bloodType
                        existing.weight = profile.weight
                        existing.height = profile.height
                        existing.emergencyDoctorName = profile.emergencyDoctorName
                        existing.emergencyDoctorPhone = profile.emergencyDoctorPhone
                        existing.medicalInsurance = profile.medicalInsurance
                        existing.insuranceNumber = profile.insuranceNumber
                        existing.hasHypertension = profile.hasHypertension
                        existing.hasDiabetes = profile.hasDiabetes
                        existing.hasHeartDisease = profile.hasHeartDisease
                        existing.hasEpilepsy = profile.hasEpilepsy
                        existing.hasAsthma = profile.hasAsthma
                        existing.hasSleepApnea = profile.hasSleepApnea
                        existing.otherConditions = profile.otherConditions
                        existing.currentMedications = profile.currentMedications
                        existing.medicationSchedule = profile.medicationSchedule
                        existing.medicationAffectsDriving = profile.medicationAffectsDriving
                        existing.allergies = profile.allergies
                        existing.restingHeartRate = profile.restingHeartRate
                        existing.maxSafeHeartRate = profile.maxSafeHeartRate
                        existing.alertSensitivity = profile.alertSensitivity
                        existing.yearsOfExperience = profile.yearsOfExperience
                        existing.licenseType = profile.licenseType
                        existing.professionalDriver = profile.professionalDriver
                        existing.lastUpdated = System.currentTimeMillis()
                    } else {
                        // Crear nuevo
                        profile.lastUpdated = System.currentTimeMillis()
                        copyToRealm(profile)
                    }
                }
                true
            } catch (e: Exception) {
                e.printStackTrace()
                false
            }
        }
    }

    /**
     * Obtiene el perfil del conductor en tiempo real
     */
    fun getProfile(userId: String): Flow<DriverProfile?> {
        return realm.query<DriverProfile>("userId == $0", userId)
            .asFlow()
            .map { it.list.firstOrNull() }
    }

    /**
     * Obtiene el perfil del conductor (suspendida)
     */
    suspend fun getProfileSync(userId: String): DriverProfile? {
        return withContext(Dispatchers.IO) {
            realm.query<DriverProfile>("userId == $0", userId)
                .first()
                .find()
        }
    }

    /**
     * Actualiza estadísticas de viajes
     */
    suspend fun updateTripStats(userId: String, tripsCompleted: Int, hoursAdded: Float, incidents: Int): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                realm.write {
                    val profile = query<DriverProfile>("userId == $0", userId)
                        .first()
                        .find()
                    
                    profile?.let {
                        it.totalTrips += tripsCompleted
                        it.totalHoursDriving += hoursAdded
                        it.totalIncidents += incidents
                        it.lastUpdated = System.currentTimeMillis()
                    }
                }
                true
            } catch (e: Exception) {
                e.printStackTrace()
                false
            }
        }
    }

    /**
     * Elimina el perfil del conductor
     */
    suspend fun deleteProfile(userId: String): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                realm.write {
                    val profile = query<DriverProfile>("userId == $0", userId)
                        .first()
                        .find()
                    
                    profile?.let { delete(it) }
                }
                true
            } catch (e: Exception) {
                e.printStackTrace()
                false
            }
        }
    }
}
