package com.roxana.app.data.datalayer

import android.content.Context
import android.util.Log
import com.google.android.gms.wearable.*
import com.roxana.app.data.datalayer.DataLayerConstants.CAPABILITY_WEAR_APP
import com.roxana.app.data.datalayer.DataLayerConstants.KEY_ALERT_TYPE_CONFIG
import com.roxana.app.data.datalayer.DataLayerConstants.KEY_ALERT_DURATION
import com.roxana.app.data.datalayer.DataLayerConstants.KEY_BLOOD_TYPE
import com.roxana.app.data.datalayer.DataLayerConstants.KEY_CONTACT_NAME
import com.roxana.app.data.datalayer.DataLayerConstants.KEY_CONTACT_PHONE
import com.roxana.app.data.datalayer.DataLayerConstants.KEY_FALL_DETECTION_ENABLED
import com.roxana.app.data.datalayer.DataLayerConstants.KEY_HIGH_HR_ENABLED
import com.roxana.app.data.datalayer.DataLayerConstants.KEY_HR_HIGH
import com.roxana.app.data.datalayer.DataLayerConstants.KEY_HR_LOW
import com.roxana.app.data.datalayer.DataLayerConstants.KEY_LOW_HR_ENABLED
import com.roxana.app.data.datalayer.DataLayerConstants.KEY_MONITOR_MODE
import com.roxana.app.data.datalayer.DataLayerConstants.KEY_MONITOR_INTERVAL
import com.roxana.app.data.datalayer.DataLayerConstants.KEY_MOVEMENT_THRESHOLD
import com.roxana.app.data.datalayer.DataLayerConstants.KEY_NOTIFICATIONS_ENABLED
import com.roxana.app.data.datalayer.DataLayerConstants.KEY_SENSITIVITY
import com.roxana.app.data.datalayer.DataLayerConstants.KEY_VIBRATION_ENABLED
import com.roxana.app.data.datalayer.DataLayerConstants.PATH_ALERT_ACKNOWLEDGED
import com.roxana.app.data.datalayer.DataLayerConstants.PATH_EMERGENCY_CONTACT
import com.roxana.app.data.datalayer.DataLayerConstants.PATH_MEDICAL_DATA
import com.roxana.app.data.datalayer.DataLayerConstants.PATH_START_MONITORING
import com.roxana.app.data.datalayer.DataLayerConstants.PATH_STOP_MONITORING
import com.roxana.app.data.datalayer.DataLayerConstants.PATH_USER_SETTINGS
import kotlinx.coroutines.tasks.await

/**
 * Clase que maneja el envío de datos desde el teléfono Android hacia el Galaxy Watch 6.
 *
 * Esta clase se encarga de sincronizar la configuración del usuario, los contactos
 * de emergencia y los datos médicos desde la app móvil hacia el reloj inteligente.
 * También envía comandos como "iniciar monitoreo" o "detener monitoreo".
 *
 * A diferencia del WearDataSender que envía muchos mensajes rápidos (datos de sensores),
 * esta clase envía principalmente Data Items que persisten y se sincronizan
 * automáticamente incluso si los dispositivos se desconectan temporalmente.
 *
 * Uso típico:
 * val sender = PhoneDataSender(context)
 * sender.syncUserSettings(sensitivity = 4, alertType = "ambas", monitorMode = "automatico")
 * sender.syncEmergencyContact("María López", "+524491234567", "Esposa")
 */
class PhoneDataSender(private val context: Context) {

    private val TAG = "PhoneDataSender"

    // Clientes del Data Layer API
    private val dataClient: DataClient = Wearable.getDataClient(context)
    private val messageClient: MessageClient = Wearable.getMessageClient(context)
    private val capabilityClient: CapabilityClient = Wearable.getCapabilityClient(context)

    /**
     * Encuentra el ID del Galaxy Watch 6 conectado.
     * Necesitamos saber a quién enviarle los mensajes y datos.
     *
     * Retorna el nodeId del reloj, o null si no hay ninguno conectado.
     */
    private suspend fun getConnectedWatchNodeId(): String? {
        return try {
            // Buscamos dispositivos con la capacidad "siac_wear_app"
            val nodes = capabilityClient
                .getCapability(CAPABILITY_WEAR_APP, CapabilityClient.FILTER_REACHABLE)
                .await()
                .nodes

            // Tomamos el primero que encontremos (normalmente solo hay un reloj)
            val watchNode = nodes.firstOrNull()

            if (watchNode != null) {
                Log.d(TAG, "Reloj encontrado: ${watchNode.displayName}")
            } else {
                Log.w(TAG, "No se encontró ningún reloj conectado")
            }

            watchNode?.id

        } catch (e: Exception) {
            Log.e(TAG, "Error buscando reloj: ${e.message}")
            null
        }
    }


    // ========== SINCRONIZACIÓN DE CONFIGURACIÓN ==========

    /**
     * Sincroniza la configuración del usuario con el reloj.
     * Estos ajustes determinan cómo el reloj detecta fatiga y qué tipo de alertas muestra.
     *
     * Los datos se sincronizan automáticamente incluso si el reloj está desconectado
     * temporalmente. Cuando se reconecte, recibirá la configuración más reciente.
     *
     * @param sensitivity Sensibilidad de detección de fatiga (1 = menos sensible, 5 = más sensible)
     * @param alertType Tipo de alerta: "visual", "sonora", o "ambas"
     * @param monitorMode Modo de monitoreo: "automatico" o "manual"
     * @param hrHigh Umbral superior de HR
     * @param hrLow Umbral inferior de HR
     * @param movementThreshold Umbral de movimiento
     * @param monitorInterval Intervalo de monitoreo (segundos)
     * @param alertDuration Duración de alerta (segundos)
     * @param notificationsEnabled Notificaciones habilitadas
     * @param highHrEnabled Alerta de HR alta habilitada
     * @param lowHrEnabled Alerta de HR baja habilitada
     * @param fallDetectionEnabled Detección de caídas habilitada
     * @param vibrationEnabled Vibración habilitada
     * @return true si se sincronizó correctamente
     */
    suspend fun syncUserSettings(
        sensitivity: Int,
        alertType: String,
        monitorMode: String,
        hrHigh: Int,
        hrLow: Int,
        movementThreshold: Float,
        monitorInterval: Int,
        alertDuration: Int,
        notificationsEnabled: Boolean,
        highHrEnabled: Boolean,
        lowHrEnabled: Boolean,
        fallDetectionEnabled: Boolean,
        vibrationEnabled: Boolean
    ): Boolean {
        return try {
            // Creamos un PutDataRequest con la configuración
            val putDataReq = PutDataRequest.create(PATH_USER_SETTINGS).apply {
                // Agregamos los datos usando DataMap
                data = DataMap().apply {
                    putInt(KEY_SENSITIVITY, sensitivity)
                    putString(KEY_ALERT_TYPE_CONFIG, alertType)
                    putString(KEY_MONITOR_MODE, monitorMode)
                    putInt(KEY_HR_HIGH, hrHigh)
                    putInt(KEY_HR_LOW, hrLow)
                    putFloat(KEY_MOVEMENT_THRESHOLD, movementThreshold)
                    putInt(KEY_MONITOR_INTERVAL, monitorInterval)
                    putInt(KEY_ALERT_DURATION, alertDuration)
                    putBoolean(KEY_NOTIFICATIONS_ENABLED, notificationsEnabled)
                    putBoolean(KEY_HIGH_HR_ENABLED, highHrEnabled)
                    putBoolean(KEY_LOW_HR_ENABLED, lowHrEnabled)
                    putBoolean(KEY_FALL_DETECTION_ENABLED, fallDetectionEnabled)
                    putBoolean(KEY_VIBRATION_ENABLED, vibrationEnabled)
                    putLong("timestamp", System.currentTimeMillis())  // Para forzar actualización
                }.toByteArray()
            }

            // Enviamos los datos al reloj
            dataClient.putDataItem(putDataReq).await()

            Log.d(TAG, "Configuración sincronizada - Sensibilidad: $sensitivity, Alertas: $alertType")
            true

        } catch (e: Exception) {
            Log.e(TAG, "Error sincronizando configuración: ${e.message}")
            false
        }
    }

    /**
     * Sincroniza el contacto de emergencia principal con el reloj.
     * Este contacto es el que recibirá la ubicación en caso de emergencia.
     *
     * Es importante que el reloj tenga esta información actualizada para poder
     * mostrarla en la pantalla de emergencia y saber a quién enviar alertas.
     *
     * @param name Nombre del contacto
     * @param phone Número de teléfono (debe incluir código de país)
     * @param relation Relación con el usuario (ej: "Esposa", "Hermano", "Amigo")
     * @return true si se sincronizó correctamente
     */
    suspend fun syncEmergencyContact(
        name: String,
        phone: String,
        relation: String
    ): Boolean {
        return try {
            val putDataReq = PutDataRequest.create(PATH_EMERGENCY_CONTACT).apply {
                data = DataMap().apply {
                    putString(KEY_CONTACT_NAME, name)
                    putString(KEY_CONTACT_PHONE, phone)
                    putString("relation", relation)
                    putLong("timestamp", System.currentTimeMillis())
                }.toByteArray()
            }

            dataClient.putDataItem(putDataReq).await()

            Log.d(TAG, "Contacto de emergencia sincronizado: $name - $phone")
            true

        } catch (e: Exception) {
            Log.e(TAG, "Error sincronizando contacto de emergencia: ${e.message}")
            false
        }
    }

    /**
     * Sincroniza los datos médicos del usuario con el reloj.
     * Esta información es crítica para servicios de emergencia y se mostrará
     * en la pantalla de emergencia del Galaxy Watch 6.
     *
     * @param bloodType Tipo de sangre (ej: "O+", "A-", "B+")
     * @param allergies Alergias del usuario (separadas por comas)
     * @param medications Medicamentos que toma actualmente
     * @param conditions Condiciones médicas o enfermedades
     * @param medicalNote Nota médica adicional importante
     * @return true si se sincronizó correctamente
     */
    suspend fun syncMedicalData(
        bloodType: String,
        allergies: String,
        medications: String,
        conditions: String,
        medicalNote: String
    ): Boolean {
        return try {
            val putDataReq = PutDataRequest.create(PATH_MEDICAL_DATA).apply {
                data = DataMap().apply {
                    putString(KEY_BLOOD_TYPE, bloodType)
                    putString("allergies", allergies)
                    putString("medications", medications)
                    putString("conditions", conditions)
                    putString("medical_note", medicalNote)
                    putLong("timestamp", System.currentTimeMillis())
                }.toByteArray()
            }

            dataClient.putDataItem(putDataReq).await()

            Log.d(TAG, "Datos médicos sincronizados - Tipo de sangre: $bloodType")
            true

        } catch (e: Exception) {
            Log.e(TAG, "Error sincronizando datos médicos: ${e.message}")
            false
        }
    }


    // ========== COMANDOS Y MENSAJES ==========

    /**
     * Envía comando al reloj para iniciar el monitoreo de sensores.
     * El Galaxy Watch 6 comenzará a leer HR y acelerómetro y enviará
     * los datos en tiempo real al teléfono.
     *
     * @return true si se envió correctamente
     */
    suspend fun sendStartMonitoringCommand(): Boolean {
        return try {
            val nodeId = getConnectedWatchNodeId() ?: return false

            messageClient.sendMessage(
                nodeId,
                PATH_START_MONITORING,
                ByteArray(0)  // Mensaje vacío, solo necesitamos la señal
            ).await()

            Log.d(TAG, "Comando 'Iniciar monitoreo' enviado al reloj")
            true

        } catch (e: Exception) {
            Log.e(TAG, "Error enviando comando de inicio: ${e.message}")
            false
        }
    }

    /**
     * Envía comando al reloj para detener el monitoreo de sensores.
     * El Galaxy Watch 6 dejará de leer sensores y de enviar datos.
     *
     * @return true si se envió correctamente
     */
    suspend fun sendStopMonitoringCommand(): Boolean {
        return try {
            val nodeId = getConnectedWatchNodeId() ?: return false

            messageClient.sendMessage(
                nodeId,
                PATH_STOP_MONITORING,
                ByteArray(0)
            ).await()

            Log.d(TAG, "Comando 'Detener monitoreo' enviado al reloj")
            true

        } catch (e: Exception) {
            Log.e(TAG, "Error enviando comando de detención: ${e.message}")
            false
        }
    }

    /**
     * Envía confirmación al reloj de que recibimos su alerta de fatiga.
     * Esto permite al reloj saber que el teléfono está procesando la alerta.
     *
     * @return true si se envió correctamente
     */
    suspend fun sendAlertAcknowledgement(): Boolean {
        return try {
            val nodeId = getConnectedWatchNodeId() ?: return false

            messageClient.sendMessage(
                nodeId,
                PATH_ALERT_ACKNOWLEDGED,
                ByteArray(0)
            ).await()

            Log.d(TAG, "Confirmación de alerta enviada al reloj")
            true

        } catch (e: Exception) {
            Log.e(TAG, "Error enviando confirmación: ${e.message}")
            false
        }
    }


    // ========== UTILIDADES ==========

    /**
     * Verifica si hay un Galaxy Watch 6 conectado actualmente.
     * Útil para mostrar en la UI si estamos sincronizados con el reloj.
     *
     * @return true si hay un reloj conectado
     */
    suspend fun isWatchConnected(): Boolean {
        return getConnectedWatchNodeId() != null
    }

    /**
     * Obtiene información sobre el reloj conectado.
     * Útil para mostrar en la UI qué dispositivo está sincronizado.
     *
     * @return Par de (nombre del dispositivo, nodeId) o null si no hay reloj conectado
     */
    suspend fun getConnectedWatchInfo(): Pair<String, String>? {
        return try {
            val nodes = capabilityClient
                .getCapability(CAPABILITY_WEAR_APP, CapabilityClient.FILTER_REACHABLE)
                .await()
                .nodes

            val watchNode = nodes.firstOrNull()
            watchNode?.let { Pair(it.displayName, it.id) }

        } catch (e: Exception) {
            Log.e(TAG, "Error obteniendo info del reloj: ${e.message}")
            null
        }
    }

    /**
     * Borra todos los datos sincronizados del reloj.
     * Útil cuando el usuario cierra sesión o elimina su cuenta.
     *
     * Esta función envía datos vacíos a cada ruta para "limpiar" la información
     * sincronizada en el reloj. Es una forma efectiva de resetear el estado.
     *
     * @return true si se borraron correctamente
     */
    suspend fun clearAllSyncedData(): Boolean {
        return try {
            // En lugar de intentar borrar los Data Items directamente (lo cual requiere
            // métodos que varían entre versiones del API), enviamos datos vacíos
            // para sobrescribir la información existente. Esto logra efectivamente
            // el mismo resultado: limpiar los datos sincronizados en el reloj.

            // Limpiamos configuración del usuario
            val emptySettings = PutDataRequest.create(PATH_USER_SETTINGS).apply {
                data = DataMap().apply {
                    putInt(KEY_SENSITIVITY, 0)
                    putString(KEY_ALERT_TYPE_CONFIG, "")
                    putString(KEY_MONITOR_MODE, "")
                    putLong("timestamp", System.currentTimeMillis())
                }.toByteArray()
            }
            dataClient.putDataItem(emptySettings).await()

            // Limpiamos contacto de emergencia
            val emptyContact = PutDataRequest.create(PATH_EMERGENCY_CONTACT).apply {
                data = DataMap().apply {
                    putString(KEY_CONTACT_NAME, "")
                    putString(KEY_CONTACT_PHONE, "")
                    putString("relation", "")
                    putLong("timestamp", System.currentTimeMillis())
                }.toByteArray()
            }
            dataClient.putDataItem(emptyContact).await()

            // Limpiamos datos médicos
            val emptyMedical = PutDataRequest.create(PATH_MEDICAL_DATA).apply {
                data = DataMap().apply {
                    putString(KEY_BLOOD_TYPE, "")
                    putString("allergies", "")
                    putString("medications", "")
                    putString("conditions", "")
                    putString("medical_note", "")
                    putLong("timestamp", System.currentTimeMillis())
                }.toByteArray()
            }
            dataClient.putDataItem(emptyMedical).await()

            Log.d(TAG, "Datos sincronizados limpiados del reloj")
            true

        } catch (e: Exception) {
            Log.e(TAG, "Error limpiando datos: ${e.message}")
            false
        }
    }
}