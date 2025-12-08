package com.roxana.app.data.models

import io.realm.kotlin.types.RealmObject
import io.realm.kotlin.types.annotations.PrimaryKey
import org.mongodb.kbson.ObjectId

/**
 * Modelo de datos de sensores que se lee desde MongoDB Atlas.
 * El teléfono lee estos datos que el reloj escribe.
 */
class SensorData : RealmObject {
    @PrimaryKey
    var _id: ObjectId = ObjectId()
    
    var user_id: String = "" // ID del usuario que está usando el reloj
    var heart_rate: Int = 0 // BPM
    var movement: Float = 0f // Magnitud del movimiento (m/s²)
    var fatigue_level: String = "normal" // "normal", "leve", "critica"
    var timestamp: Long = System.currentTimeMillis()
    var device_id: String = "" // ID del reloj
}
