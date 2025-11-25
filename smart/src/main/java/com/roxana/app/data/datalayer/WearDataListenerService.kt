package com.roxana.app.data.datalayer

import android.content.Intent
import android.util.Log
import com.google.android.gms.wearable.*
import com.roxana.app.data.datalayer.DataLayerConstants.KEY_ALERT_TYPE_CONFIG
import com.roxana.app.data.datalayer.DataLayerConstants.KEY_BLOOD_TYPE
import com.roxana.app.data.datalayer.DataLayerConstants.KEY_CONTACT_NAME
import com.roxana.app.data.datalayer.DataLayerConstants.KEY_CONTACT_PHONE
import com.roxana.app.data.datalayer.DataLayerConstants.KEY_MONITOR_MODE
import com.roxana.app.data.datalayer.DataLayerConstants.KEY_SENSITIVITY
import com.roxana.app.data.datalayer.DataLayerConstants.PATH_ALERT_ACKNOWLEDGED
import com.roxana.app.data.datalayer.DataLayerConstants.PATH_EMERGENCY_CONTACT
import com.roxana.app.data.datalayer.DataLayerConstants.PATH_MEDICAL_DATA
import com.roxana.app.data.datalayer.DataLayerConstants.PATH_START_MONITORING
import com.roxana.app.data.datalayer.DataLayerConstants.PATH_STOP_MONITORING
import com.roxana.app.data.datalayer.DataLayerConstants.PATH_USER_SETTINGS

/**
 * Servicio que escucha mensajes y datos enviados desde el teléfono al reloj.
 * Este servicio se ejecuta en segundo plano en el Galaxy Watch 6 y procesa
 * automáticamente todo lo que llega desde la app móvil. *
 * Piensa en esto como un receptor de radio siempre encendido esperando señales.
 */
class WearDataListenerService : WearableListenerService() {

    private val TAG = "WearDataListener"

    /**
     * Se llama cuando llega un MENSAJE (comunicación instantánea).
     * Los mensajes son útiles para comandos que necesitan respuesta inmediata
     * como "iniciar monitoreo" o "detener alerta".
     */
    override fun onMessageReceived(messageEvent: MessageEvent) {
        Log.d(TAG, "Mensaje recibido: ${messageEvent.path}")

        when (messageEvent.path) {
            PATH_START_MONITORING -> {
                // El teléfono ordenó iniciar el monitoreo de sensores
                Log.d(TAG, "Iniciando monitoreo de sensores...")
                handleStartMonitoring()
            }

            PATH_STOP_MONITORING -> {
                // El teléfono ordenó detener el monitoreo
                Log.d(TAG, "Deteniendo monitoreo...")
                handleStopMonitoring()
            }

            PATH_ALERT_ACKNOWLEDGED -> {
                // El teléfono confirmó que recibió nuestra alerta
                Log.d(TAG, "Alerta reconocida por el teléfono")
                handleAlertAcknowledged()
            }

            else -> {
                Log.w(TAG, "Ruta de mensaje no reconocida: ${messageEvent.path}")
            }
        }
    }

    /**
     * Se llama cuando llega un DATA ITEM (datos sincronizados).
     * Los Data Items persisten incluso si los dispositivos se desconectan
     * temporalmente. Son perfectos para configuraciones y datos que deben
     * mantenerse actualizados entre dispositivos.
     */
    override fun onDataChanged(dataEvents: DataEventBuffer) {
        Log.d(TAG, "Datos recibidos: ${dataEvents.count} items")

        dataEvents.forEach { event ->
            // Solo procesamos cuando los datos se agregan o cambian
            if (event.type == DataEvent.TYPE_CHANGED) {
                val item = event.dataItem

                when (item.uri.path) {
                    PATH_USER_SETTINGS -> {
                        // Llegó nueva configuración del usuario desde el teléfono
                        handleUserSettings(DataMapItem.fromDataItem(item).dataMap)
                    }

                    PATH_EMERGENCY_CONTACT -> {
                        // Llegó el contacto de emergencia principal actualizado
                        handleEmergencyContact(DataMapItem.fromDataItem(item).dataMap)
                    }

                    PATH_MEDICAL_DATA -> {
                        // Llegaron datos médicos actualizados del usuario
                        handleMedicalData(DataMapItem.fromDataItem(item).dataMap)
                    }

                    else -> {
                        Log.w(TAG, "Ruta de datos no reconocida: ${item.uri.path}")
                    }
                }
            }
        }
    }

    /**
     * Se llama cuando cambia el estado de la conexión con el teléfono.
     * Útil para saber si estamos conectados o desconectados.
     */
    override fun onPeerConnected(peer: Node) {
        Log.d(TAG, "Dispositivo conectado: ${peer.displayName} (${peer.id})")
        // Aquí podrías actualizar la UI para mostrar que hay conexión
    }

    override fun onPeerDisconnected(peer: Node) {
        Log.d(TAG, "Dispositivo desconectado: ${peer.displayName} (${peer.id})")
        // Aquí podrías mostrar una notificación de desconexión
    }


    // ========== MANEJADORES DE MENSAJES ==========

    /**
     * Inicia el monitoreo de sensores del Galaxy Watch 6.
     * Esto activa la lectura continua de HR y acelerómetro.
     */
    private fun handleStartMonitoring() {
        // Enviamos un broadcast interno para que la UI o el servicio
        // de sensores sepan que deben comenzar a recolectar datos
        val intent = Intent("com.roxana.app.ACTION_START_MONITORING")
        sendBroadcast(intent)
    }

    /**
     * Detiene el monitoreo de sensores.
     */
    private fun handleStopMonitoring() {
        val intent = Intent("com.roxana.app.ACTION_STOP_MONITORING")
        sendBroadcast(intent)
    }

    /**
     * El teléfono reconoció nuestra alerta de fatiga.
     * Podemos detener vibraciones o actualizar la UI.
     */
    private fun handleAlertAcknowledged() {
        val intent = Intent("com.roxana.app.ACTION_ALERT_ACKNOWLEDGED")
        sendBroadcast(intent)
    }


    // ========== MANEJADORES DE DATA ITEMS ==========

    /**
     * Procesa la configuración del usuario que llegó desde el teléfono.
     * Estos ajustes afectan cómo detectamos fatiga y qué alertas mostramos.
     */
    private fun handleUserSettings(dataMap: DataMap) {
        val sensitivity = dataMap.getInt(KEY_SENSITIVITY, 3)  // Default: nivel 3
        val alertType = dataMap.getString(KEY_ALERT_TYPE_CONFIG, "ambas")
        val monitorMode = dataMap.getString(KEY_MONITOR_MODE, "automatico")

        Log.d(TAG, "Configuración recibida - Sensibilidad: $sensitivity, Alertas: $alertType")

        // Guardamos en SharedPreferences locales del reloj
        val prefs = getSharedPreferences("wear_prefs", MODE_PRIVATE)
        prefs.edit().apply {
            putInt("sensitivity", sensitivity)
            putString("alert_type", alertType)
            putString("monitor_mode", monitorMode)
            apply()
        }

        // Notificamos a la app que hay nueva configuración
        val intent = Intent("com.roxana.app.ACTION_SETTINGS_UPDATED")
        intent.putExtra("sensitivity", sensitivity)
        intent.putExtra("alert_type", alertType)
        intent.putExtra("monitor_mode", monitorMode)
        sendBroadcast(intent)
    }

    /**
     * Procesa el contacto de emergencia principal.
     * Este es el contacto que recibirá la ubicación en caso de emergencia.
     */
    private fun handleEmergencyContact(dataMap: DataMap) {
        val name = dataMap.getString(KEY_CONTACT_NAME, "")
        val phone = dataMap.getString(KEY_CONTACT_PHONE, "")
        val relation = dataMap.getString("relation", "")

        Log.d(TAG, "Contacto de emergencia recibido: $name - $phone")

        // Guardamos en SharedPreferences
        val prefs = getSharedPreferences("wear_prefs", MODE_PRIVATE)
        prefs.edit().apply {
            putString("emergency_contact_name", name)
            putString("emergency_contact_phone", phone)
            putString("emergency_contact_relation", relation)
            apply()
        }

        // Notificamos a la UI
        val intent = Intent("com.roxana.app.ACTION_CONTACT_UPDATED")
        intent.putExtra("name", name)
        intent.putExtra("phone", phone)
        sendBroadcast(intent)
    }

    /**
     * Procesa los datos médicos del usuario.
     * Estos datos se mostrarán en la pantalla de emergencia del reloj.
     */
    private fun handleMedicalData(dataMap: DataMap) {
        val bloodType = dataMap.getString(KEY_BLOOD_TYPE, "")
        val allergies = dataMap.getString("allergies", "")
        val medications = dataMap.getString("medications", "")
        val conditions = dataMap.getString("conditions", "")
        val note = dataMap.getString("medical_note", "")

        Log.d(TAG, "Datos médicos recibidos - Tipo de sangre: $bloodType")

        // Guardamos en SharedPreferences
        val prefs = getSharedPreferences("wear_prefs", MODE_PRIVATE)
        prefs.edit().apply {
            putString("blood_type", bloodType)
            putString("allergies", allergies)
            putString("medications", medications)
            putString("conditions", conditions)
            putString("medical_note", note)
            apply()
        }

        // Notificamos a la UI
        val intent = Intent("com.roxana.app.ACTION_MEDICAL_DATA_UPDATED")
        sendBroadcast(intent)
    }
}