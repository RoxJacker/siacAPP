package com.roxana.app.data.repository

import android.util.Log
import com.roxana.app.data.database.RealmConfig
import com.roxana.app.data.models.Settings
import io.realm.kotlin.ext.query
import org.mongodb.kbson.ObjectId

class SettingsRepository {

    private val TAG = "SettingsRepository"
    private val realm = RealmConfig.getRealm()

    /**
     * Obtiene la configuración del usuario.
     */
    fun obtenerSettings(userId: String): Settings? {
        return try {
            realm.query<Settings>("id_usuario == $0", userId)
                .first()
                .find()
        } catch (e: Exception) {
            Log.e(TAG, "Error al obtener settings: ${e.message}", e)
            null
        }
    }

    /**
     * Actualiza la configuración del usuario.
     */
    suspend fun actualizarSettings(
        userId: String,
        sensibilidad: Int? = null,
        tipoAlertas: String? = null,
        modoMonitor: String? = null,
        intervalo: Int? = null,
        umbralHrAlto: Int? = null,
        umbralHrBajo: Int? = null
    ): Boolean {
        return try {
            realm.write {
                val settings = query<Settings>("id_usuario == $0", userId)
                    .first()
                    .find()

                if (settings != null) {
                    sensibilidad?.let { settings.sensibilidad_fatiga = it }
                    tipoAlertas?.let { settings.tipo_alertas = it }
                    modoMonitor?.let { settings.modo_monitor = it }
                    intervalo?.let { settings.intervalo_monitoreo = it }
                    umbralHrAlto?.let { settings.umbral_hr_alto = it }
                    umbralHrBajo?.let { settings.umbral_hr_bajo = it }
                    settings.marcarActualizada()

                    Log.d(TAG, "Settings actualizados para usuario: $userId")
                    true
                } else {
                    Log.w(TAG, "Settings no encontrados para usuario: $userId")
                    false
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error al actualizar settings: ${e.message}", e)
            false
        }
    }
}