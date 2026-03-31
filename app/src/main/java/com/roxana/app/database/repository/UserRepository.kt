package com.roxana.app.database.repository

import com.roxana.app.database.RealmDatabase
import com.roxana.app.database.models.UserProfile
import io.realm.kotlin.ext.query
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.mongodb.kbson.ObjectId

/**
 * Repositorio para gestionar el perfil del usuario
 */
class UserRepository {
    
    private val realm = RealmDatabase.getInstance()
    
    /**
     * Crea o actualiza el perfil del usuario
     */
    suspend fun saveUserProfile(
        name: String,
        email: String,
        age: Int,
        weight: Float,
        height: Float,
        gender: String,
        targetHeartRate: Int
    ) {
        realm.write {
            // Buscar si ya existe un perfil
            val existingProfile = query<UserProfile>().first().find()
            
            if (existingProfile != null) {
                // Actualizar perfil existente
                existingProfile.name = name
                existingProfile.email = email
                existingProfile.age = age
                existingProfile.weight = weight
                existingProfile.height = height
                existingProfile.gender = gender
                existingProfile.targetHeartRate = targetHeartRate
                existingProfile.updatedAt = System.currentTimeMillis()
            } else {
                // Crear nuevo perfil
                val profile = UserProfile().apply {
                    this.name = name
                    this.email = email
                    this.age = age
                    this.weight = weight
                    this.height = height
                    this.gender = gender
                    this.targetHeartRate = targetHeartRate
                    this.createdAt = System.currentTimeMillis()
                    this.updatedAt = System.currentTimeMillis()
                }
                copyToRealm(profile)
            }
        }
    }
    
    /**
     * Obtiene el perfil del usuario como Flow
     */
    fun getUserProfile(): Flow<UserProfile?> {
        return realm.query<UserProfile>()
            .first()
            .asFlow()
            .map { it.obj }
    }
    
    /**
     * Obtiene el perfil del usuario de forma síncrona
     */
    suspend fun getUserProfileSync(): UserProfile? {
        return realm.query<UserProfile>().first().find()
    }
    
    /**
     * Elimina el perfil del usuario
     */
    suspend fun deleteUserProfile() {
        realm.write {
            val profile = query<UserProfile>().first().find()
            profile?.let { delete(it) }
        }
    }
}
