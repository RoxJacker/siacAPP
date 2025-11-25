package com.roxana.app.data.repository

import android.util.Log
import com.roxana.app.data.database.RealmConfig
import com.roxana.app.data.models.MedicalData
import io.realm.kotlin.ext.query

class MedicalDataRepository {

    private val TAG = "MedicalDataRepository"
    private val realm = RealmConfig.getRealm()

    /**
     * Obtiene los datos médicos del usuario.
     */
    fun obtenerDatosMedicos(userId: String): MedicalData? {
        return try {
            realm.query<MedicalData>("id_usuario == $0", userId)
                .first()
                .find()
        } catch (e: Exception) {
            Log.e(TAG, "Error al obtener datos médicos: ${e.message}", e)
            null
        }
    }

    /**
     * Actualiza los datos médicos del usuario.
     */
    suspend fun actualizarDatosMedicos(
        userId: String,
        tipoSangre: String? = null,
        alergias: String? = null,
        medicamentos: String? = null,
        padecimientos: String? = null,
        nota: String? = null,
        contactoMedico: String? = null,
        telefonoMedico: String? = null
    ): Boolean {
        return try {
            realm.write {
                val medicalData = query<MedicalData>("id_usuario == $0", userId)
                    .first()
                    .find()

                if (medicalData != null) {
                    tipoSangre?.let { medicalData.tipo_sangre = it }
                    alergias?.let { medicalData.alergias = it }
                    medicamentos?.let { medicalData.medicamentos = it }
                    padecimientos?.let { medicalData.padecimientos = it }
                    nota?.let { medicalData.nota = it }
                    contactoMedico?.let { medicalData.contacto_medico = it }
                    telefonoMedico?.let { medicalData.telefono_medico = it }
                    medicalData.marcarActualizada()

                    Log.d(TAG, "Datos médicos actualizados")
                    true
                } else {
                    false
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error al actualizar datos médicos: ${e.message}", e)
            false
        }
    }
}