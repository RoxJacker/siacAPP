package com.roxana.app.database.models

import io.realm.kotlin.types.RealmObject
import io.realm.kotlin.types.annotations.PrimaryKey
import org.mongodb.kbson.ObjectId

/**
 * Modelo de datos para el perfil del usuario
 */
class UserProfile : RealmObject {
    @PrimaryKey
    var _id: ObjectId = ObjectId()
    
    var name: String = ""
    var email: String = ""
    var age: Int = 0
    var weight: Float = 0f // en kg
    var height: Float = 0f // en cm
    var gender: String = "" // "male", "female", "other"
    var targetHeartRate: Int = 0 // BPM objetivo
    var createdAt: Long = 0L
    var updatedAt: Long = 0L
}
