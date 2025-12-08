package com.roxana.app.data.datalayer

import android.content.Intent
import android.util.Log
import com.google.android.gms.wearable.*
import com.roxana.app.data.datalayer.DataLayerConstants.KEY_ALERT_LEVEL
import com.roxana.app.data.datalayer.DataLayerConstants.KEY_ALERT_TYPE
import com.roxana.app.data.datalayer.DataLayerConstants.KEY_FATIGUE_LEVEL
import com.roxana.app.data.datalayer.DataLayerConstants.KEY_HEART_RATE
import com.roxana.app.data.datalayer.DataLayerConstants.KEY_HR
import com.roxana.app.data.datalayer.DataLayerConstants.KEY_LATITUDE
import com.roxana.app.data.datalayer.DataLayerConstants.KEY_LONGITUDE
import com.roxana.app.data.datalayer.DataLayerConstants.KEY_MOVEMENT
import com.roxana.app.data.datalayer.DataLayerConstants.KEY_MOVEMENT_MAGNITUDE
import com.roxana.app.data.datalayer.DataLayerConstants.PATH_ALERT_CANCELLED
import com.roxana.app.data.datalayer.DataLayerConstants.PATH_EMERGENCY_LOCATION
import com.roxana.app.data.datalayer.DataLayerConstants.PATH_EMERGENCY_SIGNAL
import com.roxana.app.data.datalayer.DataLayerConstants.PATH_FATIGUE_ALERT
import com.roxana.app.data.datalayer.DataLayerConstants.PATH_HR_DATA
import com.roxana.app.data.datalayer.DataLayerConstants.PATH_LOCATION_UPDATE
import com.roxana.app.data.datalayer.DataLayerConstants.PATH_MOVEMENT_DATA
import com.roxana.app.data.datalayer.DataLayerConstants.PATH_SENSOR_COMBINED
import com.roxana.app.data.datalayer.DataLayerConstants.PATH_USER_OK

/**
 * Servicio que escucha mensajes y datos enviados desde el Galaxy Watch 6.
 * Este servicio se ejecuta en segundo plano en el teléfono Android y procesa
 * automáticamente todo lo que llega desde el reloj inteligente.
 *
 * Es el corazón de la comunicación: recibe datos de sensores, alertas de fatiga,
 * señales de emergencia y ubicaciones del reloj.
 */
class PhoneDataListenerService : WearableListenerService() {

    private val TAG = "PhoneDataListener"

    /**
     * Se llama cuando llega un MENSAJE desde el reloj.
     * Los mensajes son instantáneos y no persisten. Son perfectos para
     * datos que cambian constantemente como HR y alertas.
     */
    override fun onMessageReceived(messageEvent: MessageEvent) {
        Log.d(TAG, "Mensaje recibido del reloj: ${messageEvent.path}")

        when (messageEvent.path) {
            PATH_HR_DATA -> {
                // Datos de frecuencia cardíaca en tiempo real
                handleHeartRateData(messageEvent.data)
            }

            PATH_MOVEMENT_DATA -> {
                // Datos del acelerómetro (movimiento)
                handleMovementData(messageEvent.data)
            }

            PATH_SENSOR_COMBINED -> {
                // HR + movimiento + nivel de fatiga calculado por el reloj
                handleCombinedSensorData(messageEvent.data)
            }

            PATH_FATIGUE_ALERT -> {
                // ¡ALERTA! El reloj detectó fatiga
                handleFatigueAlert(messageEvent.data)
            }

            PATH_EMERGENCY_SIGNAL -> {
                // ¡EMERGENCIA! El usuario activó emergencia manual
                handleEmergencySignal(messageEvent.data)
            }

            PATH_LOCATION_UPDATE -> {
                // Actualización normal de ubicación del GPS del reloj
                handleLocationUpdate(messageEvent.data)
            }

            PATH_EMERGENCY_LOCATION -> {
                // Ubicación enviada en situación de emergencia
                handleEmergencyLocation(messageEvent.data)
            }

            PATH_USER_OK -> {
                // El usuario presionó "Estoy bien" en el reloj
                handleUserOk(messageEvent.data)
            }

            PATH_ALERT_CANCELLED -> {
                // El usuario canceló la alerta desde el reloj
                handleAlertCancelled(messageEvent.data)
            }

            else -> {
                Log.w(TAG, "Ruta de mensaje no reconocida: ${messageEvent.path}")
            }
        }
    }

    /**
     * Se llama cuando cambia el estado de conexión con el reloj.
     */
    override fun onPeerConnected(peer: Node) {
        Log.d(TAG, "Reloj conectado: ${peer.displayName} (${peer.id})")

        // Notificamos a la app que el reloj está conectado
        val intent = Intent("com.roxana.app.ACTION_WATCH_CONNECTED")
        intent.putExtra("device_name", peer.displayName)
        intent.putExtra("device_id", peer.id)
        sendBroadcast(intent)
    }

    override fun onPeerDisconnected(peer: Node) {
        Log.d(TAG, "Reloj desconectado: ${peer.displayName}")

        // Notificamos a la app que el reloj se desconectó
        val intent = Intent("com.roxana.app.ACTION_WATCH_DISCONNECTED")
        sendBroadcast(intent)
    }


    // ========== MANEJADORES DE DATOS DE SENSORES ==========

    /**
     * Procesa datos de frecuencia cardíaca recibidos del Galaxy Watch 6.
     * Estos datos llegan aproximadamente cada segundo mientras el monitoreo está activo.
     */
    private fun handleHeartRateData(data: ByteArray) {
        try {
            val dataMap = DataMap.fromByteArray(data)
            val heartRate = dataMap.getInt(KEY_HEART_RATE, 0)
            val timestamp = dataMap.getLong("timestamp", System.currentTimeMillis())

            Log.d(TAG, "HR recibido: $heartRate bpm")

            // Guardar último HR en caché simple para que pantallas lo muestren de inmediato
            saveLastHr(heartRate, timestamp)

            // Enviamos broadcast para que el Dashboard actualice la UI
            val intent = Intent("com.roxana.app.ACTION_HR_UPDATE")
            intent.putExtra("heart_rate", heartRate)
            intent.putExtra("timestamp", timestamp)
            sendBroadcast(intent)

            // Aquí también podrías guardar en una base de datos local
            // para mostrar gráficas históricas

        } catch (e: Exception) {
            Log.e(TAG, "Error procesando HR: ${e.message}")
        }
    }

    /**
     * Procesa datos de movimiento (acelerómetro) del reloj.
     * La magnitud del movimiento nos ayuda a detectar si la persona está activa o quieta.
     */
    private fun handleMovementData(data: ByteArray) {
        try {
            val dataMap = DataMap.fromByteArray(data)
            val magnitude = dataMap.getFloat(KEY_MOVEMENT_MAGNITUDE, 0f)
            val timestamp = dataMap.getLong("timestamp", System.currentTimeMillis())

            Log.d(TAG, "Movimiento recibido: $magnitude")

            val intent = Intent("com.roxana.app.ACTION_MOVEMENT_UPDATE")
            intent.putExtra("movement", magnitude)
            intent.putExtra("timestamp", timestamp)
            sendBroadcast(intent)

        } catch (e: Exception) {
            Log.e(TAG, "Error procesando movimiento: ${e.message}")
        }
    }

    /**
     * Procesa datos combinados: HR + movimiento + nivel de fatiga.
     * Este es el mensaje más completo que envía el reloj.
     */
    private fun handleCombinedSensorData(data: ByteArray) {
        try {
            val dataMap = DataMap.fromByteArray(data)
            val hr = dataMap.getInt(KEY_HR, 0)
            val movement = dataMap.getFloat(KEY_MOVEMENT, 0f)
            val fatigueLevel = dataMap.getString(KEY_FATIGUE_LEVEL, "normal")
            val timestamp = dataMap.getLong("timestamp", System.currentTimeMillis())

            Log.d(TAG, "Datos combinados - HR: $hr, Mov: $movement, Fatiga: $fatigueLevel")

            // Guardar último HR también desde paquete combinado
            saveLastHr(hr, timestamp)

            val intent = Intent("com.roxana.app.ACTION_SENSOR_UPDATE")
            intent.putExtra("hr", hr)
            intent.putExtra("movement", movement)
            intent.putExtra("fatigue_level", fatigueLevel)
            intent.putExtra("timestamp", timestamp)
            sendBroadcast(intent)

            // Si el nivel es crítico, podríamos disparar una pre-alerta aquí
            if (fatigueLevel == "critica") {
                Log.w(TAG, "¡Nivel de fatiga crítico detectado!")
            }

        } catch (e: Exception) {
            Log.e(TAG, "Error procesando datos combinados: ${e.message}")
        }
    }

    private fun saveLastHr(hr: Int, timestamp: Long) {
        try {
            val prefs = getSharedPreferences("sensor_cache", MODE_PRIVATE)
            prefs.edit()
                .putInt("last_hr", hr)
                .putLong("last_hr_ts", timestamp)
                .apply()
        } catch (_: Exception) {
        }
    }


    // ========== MANEJADORES DE ALERTAS Y EMERGENCIAS ==========

    /**
     * ¡ALERTA DE FATIGA!
     * El reloj detectó que el usuario está experimentando fatiga.
     * Debemos mostrar la pantalla de alerta y comenzar la cuenta regresiva.
     */
    private fun handleFatigueAlert(data: ByteArray) {
        try {
            val dataMap = DataMap.fromByteArray(data)
            val alertLevel = dataMap.getString(KEY_ALERT_LEVEL, "leve")
            val hr = dataMap.getInt(KEY_HR, 0)
            val timestamp = dataMap.getLong("timestamp", System.currentTimeMillis())

            Log.w(TAG, "¡ALERTA DE FATIGA! Nivel: $alertLevel, HR: $hr")

            // Iniciamos la Activity de alerta (pantalla roja con cuenta regresiva)
            val intent = Intent("com.roxana.app.ACTION_FATIGUE_ALERT")
            intent.putExtra("alert_level", alertLevel)
            intent.putExtra("hr", hr)
            intent.putExtra("timestamp", timestamp)
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            sendBroadcast(intent)

            // También podríamos iniciar una notificación con sonido y vibración

        } catch (e: Exception) {
            Log.e(TAG, "Error procesando alerta de fatiga: ${e.message}")
        }
    }

    /**
     * ¡EMERGENCIA MANUAL!
     * El usuario presionó el botón de emergencia en el reloj.
     * Debemos enviar la ubicación inmediatamente al contacto de emergencia.
     */
    private fun handleEmergencySignal(data: ByteArray) {
        try {
            Log.e(TAG, "¡SEÑAL DE EMERGENCIA RECIBIDA!")

            // Iniciamos el protocolo de emergencia
            val intent = Intent("com.roxana.app.ACTION_EMERGENCY_SIGNAL")
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            sendBroadcast(intent)

            // Aquí se debe activar inmediatamente:
            // 1. Obtener ubicación actual
            // 2. Enviar SMS al contacto de emergencia
            // 3. Guardar evento en MongoDB
            // 4. Mostrar pantalla de emergencia

        } catch (e: Exception) {
            Log.e(TAG, "Error procesando señal de emergencia: ${e.message}")
        }
    }

    /**
     * Actualización de ubicación del GPS del Galaxy Watch 6.
     * Esto nos permite mostrar la posición del usuario en tiempo real en el mapa.
     */
    private fun handleLocationUpdate(data: ByteArray) {
        try {
            val dataMap = DataMap.fromByteArray(data)
            val latitude = dataMap.getDouble(KEY_LATITUDE, 0.0)
            val longitude = dataMap.getDouble(KEY_LONGITUDE, 0.0)
            val accuracy = dataMap.getFloat("accuracy", 0f)
            val timestamp = dataMap.getLong("timestamp", System.currentTimeMillis())

            Log.d(TAG, "Ubicación recibida: ($latitude, $longitude) ±${accuracy}m")

            val intent = Intent("com.roxana.app.ACTION_LOCATION_UPDATE")
            intent.putExtra("latitude", latitude)
            intent.putExtra("longitude", longitude)
            intent.putExtra("accuracy", accuracy)
            intent.putExtra("timestamp", timestamp)
            sendBroadcast(intent)

        } catch (e: Exception) {
            Log.e(TAG, "Error procesando ubicación: ${e.message}")
        }
    }

    /**
     * Ubicación enviada en situación de emergencia.
     * Esta es de mayor prioridad y debe procesarse inmediatamente.
     */
    private fun handleEmergencyLocation(data: ByteArray) {
        try {
            val dataMap = DataMap.fromByteArray(data)
            val latitude = dataMap.getDouble(KEY_LATITUDE, 0.0)
            val longitude = dataMap.getDouble(KEY_LONGITUDE, 0.0)

            Log.e(TAG, "¡UBICACIÓN DE EMERGENCIA! ($latitude, $longitude)")

            val intent = Intent("com.roxana.app.ACTION_EMERGENCY_LOCATION")
            intent.putExtra("latitude", latitude)
            intent.putExtra("longitude", longitude)
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            sendBroadcast(intent)

            // Aquí se debe:
            // 1. Enviar SMS inmediatamente al contacto de emergencia
            // 2. Guardar en MongoDB
            // 3. Posiblemente llamar a servicios de emergencia

        } catch (e: Exception) {
            Log.e(TAG, "Error procesando ubicación de emergencia: ${e.message}")
        }
    }

    /**
     * El usuario presionó "Estoy bien" en el reloj.
     * Debemos cancelar todas las alertas y detener cuentas regresivas.
     */
    private fun handleUserOk(data: ByteArray) {
        Log.d(TAG, "Usuario confirmó que está bien")

        val intent = Intent("com.roxana.app.ACTION_USER_OK")
        sendBroadcast(intent)

        // Cancelar notificaciones, detener alertas, etc.
    }

    /**
     * El usuario canceló una alerta desde el reloj.
     */
    private fun handleAlertCancelled(data: ByteArray) {
        Log.d(TAG, "Usuario canceló la alerta")

        val intent = Intent("com.roxana.app.ACTION_ALERT_CANCELLED")
        sendBroadcast(intent)
    }
}