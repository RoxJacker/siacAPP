package com.roxana.app.data.datalayer

import android.content.Context
import android.util.Log
import com.google.android.gms.wearable.*
import com.roxana.app.data.datalayer.DataLayerConstants.CAPABILITY_PHONE_APP
import com.roxana.app.data.datalayer.DataLayerConstants.KEY_ALERT_LEVEL
import com.roxana.app.data.datalayer.DataLayerConstants.KEY_FATIGUE_LEVEL
import com.roxana.app.data.datalayer.DataLayerConstants.KEY_HEART_RATE
import com.roxana.app.data.datalayer.DataLayerConstants.KEY_HR
import com.roxana.app.data.datalayer.DataLayerConstants.KEY_LATITUDE
import com.roxana.app.data.datalayer.DataLayerConstants.KEY_LONGITUDE
import com.roxana.app.data.datalayer.DataLayerConstants.KEY_MOVEMENT
import com.roxana.app.data.datalayer.DataLayerConstants.KEY_MOVEMENT_MAGNITUDE
import com.roxana.app.data.datalayer.DataLayerConstants.MESSAGE_TIMEOUT_MS
import com.roxana.app.data.datalayer.DataLayerConstants.PATH_ALERT_CANCELLED
import com.roxana.app.data.datalayer.DataLayerConstants.PATH_EMERGENCY_LOCATION
import com.roxana.app.data.datalayer.DataLayerConstants.PATH_EMERGENCY_SIGNAL
import com.roxana.app.data.datalayer.DataLayerConstants.PATH_FATIGUE_ALERT
import com.roxana.app.data.datalayer.DataLayerConstants.PATH_HR_DATA
import com.roxana.app.data.datalayer.DataLayerConstants.PATH_LOCATION_UPDATE
import com.roxana.app.data.datalayer.DataLayerConstants.PATH_MOVEMENT_DATA
import com.roxana.app.data.datalayer.DataLayerConstants.PATH_SENSOR_COMBINED
import com.roxana.app.data.datalayer.DataLayerConstants.PATH_USER_OK
import kotlinx.coroutines.tasks.await

/**
 * Clase que maneja el envío de datos desde el Galaxy Watch 6 hacia el teléfono.
 *
 * Esta clase es como una estación de radio: toma los datos de los sensores del reloj
 * y los transmite al teléfono Android para que los procese, muestre en la UI
 * y guarde en MongoDB.
 *
 * Uso típico:
 * val sender = WearDataSender(context)
 * sender.sendHeartRate(75)
 * sender.sendFatigueAlert("critica", 150)
 */
class WearDataSender(private val context: Context) {

    private val TAG = "WearDataSender"

    // Clientes del Data Layer API
    private val messageClient: MessageClient = Wearable.getMessageClient(context)
    private val capabilityClient: CapabilityClient = Wearable.getCapabilityClient(context)

    /**
     * Encuentra el ID del teléfono conectado.
     * Necesitamos saber a quién enviarle los mensajes.
     *
     * Retorna el nodeId del teléfono, o null si no hay ninguno conectado.
     */
    private suspend fun getConnectedPhoneNodeId(): String? {
        return try {
            // Buscamos dispositivos con la capacidad "siac_phone_app"
            val nodes = capabilityClient
                .getCapability(CAPABILITY_PHONE_APP, CapabilityClient.FILTER_REACHABLE)
                .await()
                .nodes

            // Tomamos el primero que encontremos
            val phoneNode = nodes.firstOrNull()

            if (phoneNode != null) {
                Log.d(TAG, "Teléfono encontrado: ${phoneNode.displayName}")
            } else {
                Log.w(TAG, "No se encontró ningún teléfono conectado")
            }

            phoneNode?.id

        } catch (e: Exception) {
            Log.e(TAG, "Error buscando teléfono: ${e.message}")
            null
        }
    }


    // ========== ENVÍO DE DATOS DE SENSORES ==========

    /**
     * Envía la frecuencia cardíaca al teléfono.
     * Esto se llama cada vez que el sensor de HR del Galaxy Watch 6 toma una lectura.
     *
     * @param heartRate Frecuencia cardíaca en latidos por minuto
     * @return true si se envió correctamente, false si hubo error
     */
    suspend fun sendHeartRate(heartRate: Int): Boolean {
        return try {
            val nodeId = getConnectedPhoneNodeId() ?: return false

            // Empaquetamos los datos en un DataMap
            val dataMap = DataMap().apply {
                putInt(KEY_HEART_RATE, heartRate)
                putLong("timestamp", System.currentTimeMillis())
            }

            // Enviamos el mensaje
            messageClient.sendMessage(
                nodeId,
                PATH_HR_DATA,
                dataMap.toByteArray()
            ).await()

            Log.d(TAG, "HR enviado: $heartRate bpm")
            true

        } catch (e: Exception) {
            Log.e(TAG, "Error enviando HR: ${e.message}")
            false
        }
    }

    /**
     * Envía datos de movimiento (acelerómetro) al teléfono.
     *
     * @param magnitude Magnitud del movimiento calculada como sqrt(x² + y² + z²)
     * @return true si se envió correctamente
     */
    suspend fun sendMovement(magnitude: Float): Boolean {
        return try {
            val nodeId = getConnectedPhoneNodeId() ?: return false

            val dataMap = DataMap().apply {
                putFloat(KEY_MOVEMENT_MAGNITUDE, magnitude)
                putLong("timestamp", System.currentTimeMillis())
            }

            messageClient.sendMessage(
                nodeId,
                PATH_MOVEMENT_DATA,
                dataMap.toByteArray()
            ).await()

            Log.d(TAG, "Movimiento enviado: $magnitude")
            true

        } catch (e: Exception) {
            Log.e(TAG, "Error enviando movimiento: ${e.message}")
            false
        }
    }

    /**
     * Envía datos combinados de sensores: HR + movimiento + nivel de fatiga.
     * Este es el mensaje más completo y es el que usarás más frecuentemente.
     *
     * @param heartRate Frecuencia cardíaca actual
     * @param movement Magnitud del movimiento
     * @param fatigueLevel "normal", "leve", o "critica"
     * @return true si se envió correctamente
     */
    suspend fun sendCombinedSensorData(
        heartRate: Int,
        movement: Float,
        fatigueLevel: String
    ): Boolean {
        return try {
            val nodeId = getConnectedPhoneNodeId() ?: return false

            val dataMap = DataMap().apply {
                putInt(KEY_HR, heartRate)
                putFloat(KEY_MOVEMENT, movement)
                putString(KEY_FATIGUE_LEVEL, fatigueLevel)
                putLong("timestamp", System.currentTimeMillis())
            }

            messageClient.sendMessage(
                nodeId,
                PATH_SENSOR_COMBINED,
                dataMap.toByteArray()
            ).await()

            Log.d(TAG, "Datos combinados enviados - HR: $heartRate, Mov: $movement, Fatiga: $fatigueLevel")
            true

        } catch (e: Exception) {
            Log.e(TAG, "Error enviando datos combinados: ${e.message}")
            false
        }
    }


    // ========== ENVÍO DE ALERTAS Y EMERGENCIAS ==========

    /**
     * Envía una alerta de fatiga al teléfono.
     * Esto hará que la app móvil muestre la pantalla roja de alerta
     * y comience la cuenta regresiva de 30 segundos.
     *
     * @param alertLevel "leve", "moderada", o "critica"
     * @param currentHR Frecuencia cardíaca en el momento de la alerta
     * @return true si se envió correctamente
     */
    suspend fun sendFatigueAlert(alertLevel: String, currentHR: Int): Boolean {
        return try {
            val nodeId = getConnectedPhoneNodeId() ?: return false

            val dataMap = DataMap().apply {
                putString(KEY_ALERT_LEVEL, alertLevel)
                putInt(KEY_HR, currentHR)
                putLong("timestamp", System.currentTimeMillis())
            }

            messageClient.sendMessage(
                nodeId,
                PATH_FATIGUE_ALERT,
                dataMap.toByteArray()
            ).await()

            Log.w(TAG, "¡Alerta de fatiga enviada! Nivel: $alertLevel")
            true

        } catch (e: Exception) {
            Log.e(TAG, "Error enviando alerta de fatiga: ${e.message}")
            false
        }
    }

    /**
     * Envía una señal de emergencia al teléfono.
     * Se usa cuando el usuario presiona el botón de emergencia manual en el reloj.
     * El teléfono debe enviar inmediatamente la ubicación al contacto de emergencia.
     *
     * @return true si se envió correctamente
     */
    suspend fun sendEmergencySignal(): Boolean {
        return try {
            val nodeId = getConnectedPhoneNodeId() ?: return false

            val dataMap = DataMap().apply {
                putLong("timestamp", System.currentTimeMillis())
            }

            messageClient.sendMessage(
                nodeId,
                PATH_EMERGENCY_SIGNAL,
                dataMap.toByteArray()
            ).await()

            Log.e(TAG, "¡SEÑAL DE EMERGENCIA ENVIADA!")
            true

        } catch (e: Exception) {
            Log.e(TAG, "Error enviando señal de emergencia: ${e.message}")
            false
        }
    }

    /**
     * Envía confirmación de que el usuario está bien.
     * Se usa cuando el usuario presiona "Estoy bien" durante una alerta.
     * Esto cancela la cuenta regresiva en el teléfono.
     *
     * @return true si se envió correctamente
     */
    suspend fun sendUserOk(): Boolean {
        return try {
            val nodeId = getConnectedPhoneNodeId() ?: return false

            val dataMap = DataMap().apply {
                putLong("timestamp", System.currentTimeMillis())
            }

            messageClient.sendMessage(
                nodeId,
                PATH_USER_OK,
                dataMap.toByteArray()
            ).await()

            Log.d(TAG, "Confirmación 'Estoy bien' enviada")
            true

        } catch (e: Exception) {
            Log.e(TAG, "Error enviando confirmación: ${e.message}")
            false
        }
    }

    /**
     * Envía señal de que el usuario canceló una alerta desde el reloj.
     *
     * @return true si se envió correctamente
     */
    suspend fun sendAlertCancelled(): Boolean {
        return try {
            val nodeId = getConnectedPhoneNodeId() ?: return false

            val dataMap = DataMap().apply {
                putLong("timestamp", System.currentTimeMillis())
            }

            messageClient.sendMessage(
                nodeId,
                PATH_ALERT_CANCELLED,
                dataMap.toByteArray()
            ).await()

            Log.d(TAG, "Alerta cancelada enviada")
            true

        } catch (e: Exception) {
            Log.e(TAG, "Error enviando cancelación: ${e.message}")
            false
        }
    }


    // ========== ENVÍO DE UBICACIÓN ==========

    /**
     * Envía la ubicación actual del GPS del Galaxy Watch 6 al teléfono.
     * Esta es una actualización normal de ubicación.
     *
     * @param latitude Latitud
     * @param longitude Longitud
     * @param accuracy Precisión en metros
     * @return true si se envió correctamente
     */
    suspend fun sendLocationUpdate(
        latitude: Double,
        longitude: Double,
        accuracy: Float
    ): Boolean {
        return try {
            val nodeId = getConnectedPhoneNodeId() ?: return false

            val dataMap = DataMap().apply {
                putDouble(KEY_LATITUDE, latitude)
                putDouble(KEY_LONGITUDE, longitude)
                putFloat("accuracy", accuracy)
                putLong("timestamp", System.currentTimeMillis())
            }

            messageClient.sendMessage(
                nodeId,
                PATH_LOCATION_UPDATE,
                dataMap.toByteArray()
            ).await()

            Log.d(TAG, "Ubicación enviada: ($latitude, $longitude) ±${accuracy}m")
            true

        } catch (e: Exception) {
            Log.e(TAG, "Error enviando ubicación: ${e.message}")
            false
        }
    }

    /**
     * Envía la ubicación en situación de EMERGENCIA.
     * Esta ubicación tiene mayor prioridad y se procesa inmediatamente.
     *
     * @param latitude Latitud
     * @param longitude Longitud
     * @return true si se envió correctamente
     */
    suspend fun sendEmergencyLocation(latitude: Double, longitude: Double): Boolean {
        return try {
            val nodeId = getConnectedPhoneNodeId() ?: return false

            val dataMap = DataMap().apply {
                putDouble(KEY_LATITUDE, latitude)
                putDouble(KEY_LONGITUDE, longitude)
                putLong("timestamp", System.currentTimeMillis())
            }

            messageClient.sendMessage(
                nodeId,
                PATH_EMERGENCY_LOCATION,
                dataMap.toByteArray()
            ).await()

            Log.e(TAG, "¡Ubicación de emergencia enviada! ($latitude, $longitude)")
            true

        } catch (e: Exception) {
            Log.e(TAG, "Error enviando ubicación de emergencia: ${e.message}")
            false
        }
    }


    // ========== UTILIDADES ==========

    /**
     * Verifica si hay un teléfono conectado actualmente.
     * Útil para mostrar en la UI si estamos sincronizados o no.
     *
     * @return true si hay un teléfono conectado
     */
    suspend fun isPhoneConnected(): Boolean {
        return getConnectedPhoneNodeId() != null
    }
}