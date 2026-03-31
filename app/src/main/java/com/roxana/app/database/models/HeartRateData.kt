package com.roxana.app.database.models

import io.realm.kotlin.types.RealmObject
import io.realm.kotlin.types.annotations.PrimaryKey
import org.mongodb.kbson.ObjectId

/**
 * Modelo de datos para almacenar mediciones de frecuencia cardíaca
 * en la base de datos Realm
 */
class HeartRateData : RealmObject {
    @PrimaryKey
    var _id: ObjectId = ObjectId() // ID único generado automáticamente
    
    var heartRate: Int = 0 // Frecuencia cardíaca en BPM
    var timestamp: Long = 0L // Timestamp en milisegundos
    var userId: String = "" // ID del usuario (si tienes múltiples usuarios)
    var deviceType: String = "" // "watch" o "phone"
    var activityType: String = "" // "running", "walking", "resting", etc.
    var notes: String = "" // Notas opcionales
}
