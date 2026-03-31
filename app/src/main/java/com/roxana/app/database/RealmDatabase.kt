package com.roxana.app.database

import io.realm.kotlin.Realm
import io.realm.kotlin.RealmConfiguration
import com.roxana.app.database.models.HeartRateData
import com.roxana.app.database.models.UserProfile
import com.roxana.app.database.models.DrivingTrip
import com.roxana.app.database.models.DriverProfile

/**
 * Singleton para gestionar la instancia de Realm Database
 */
object RealmDatabase {
    
    private var realm: Realm? = null
    
    /**
     * Inicializa la base de datos Realm
     * Llama esto en tu Application o MainActivity antes de usar la BD
     */
    fun initialize() {
        if (realm == null) {
            val config = RealmConfiguration.Builder(
                schema = setOf(
                    HeartRateData::class,
                    UserProfile::class,
                    DrivingTrip::class,
                    DriverProfile::class
                )
            )
                .name("siac_database.realm") // Nombre de tu base de datos
                .schemaVersion(2) // Versión del esquema incrementada
                .build()
            
            realm = Realm.open(config)
        }
    }
    
    /**
     * Obtiene la instancia de Realm
     */
    fun getInstance(): Realm {
        return realm ?: throw IllegalStateException(
            "Realm no ha sido inicializado. Llama a initialize() primero."
        )
    }
    
    /**
     * Cierra la base de datos (llamar cuando la app se cierre)
     */
    fun close() {
        realm?.close()
        realm = null
    }
}
