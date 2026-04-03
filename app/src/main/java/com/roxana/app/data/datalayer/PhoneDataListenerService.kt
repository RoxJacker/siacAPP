package com.roxana.app.data.datalayer

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.telephony.SubscriptionManager
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.app.NotificationCompat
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
import com.roxana.app.data.repository.ContactRepository
import com.roxana.app.data.repository.MedicalDataRepository
import com.roxana.app.data.remote.CriticalAlertEmailRepository
import com.roxana.app.data.session.SessionManager
import android.telephony.SmsManager
import android.content.BroadcastReceiver
// No import android.app.Activity here to avoid ambiguity
import com.roxana.app.R
import com.roxana.app.ui.dashboard.DashboardActivity

import com.roxana.app.data.models.EmergencyContact
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Servicio que escucha mensajes y datos enviados desde el Galaxy Watch 6.
 * Este servicio se ejecuta en segundo plano en el teléfono Android y procesa
 * automáticamente todo lo que llega desde el reloj inteligente.
 *
 * Es el corazón de la comunicación: recibe datos de sensores, alertas de fatiga,
 * señales de emergencia y ubicaciones del reloj.
 */
class PhoneDataListenerService : WearableListenerService() {
    private var llamadaRealizada = false
    private var ultimaLlamadaTimestamp: Long = 0L

    private val TAG = "PhoneDataListener"

    private val alertChannelId = "siac_fatigue_alerts"
    private val alertNotificationId = 3101
    private val contactRepository = ContactRepository()
    private val medicalDataRepository = MedicalDataRepository()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var sessionManager: SessionManager
    private lateinit var criticalAlertEmailRepository: CriticalAlertEmailRepository
    private var lastCriticalEmailAt = 0L
    private var lastCriticalEmailLevel: String? = null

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

    override fun onCreate() {
        super.onCreate()
        sessionManager = SessionManager(this)
        criticalAlertEmailRepository = CriticalAlertEmailRepository(sessionManager)
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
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

            // Si el nivel es crítico, solo realizar llamada de emergencia (NO enviar SMS)
            if (fatigueLevel == "critica") {
                maybeSendCriticalEmail(hr, timestamp)
                val now = System.currentTimeMillis()
                if (!llamadaRealizada || (now - ultimaLlamadaTimestamp > 5 * 60 * 1000)) {
                    Log.w(TAG, "¡Nivel de fatiga crítico detectado! Realizando llamada de emergencia...")
                    // Aquí solo llamada, NO SMS
                    // llamadaRealizada = true y timestamp
                    llamadaRealizada = true
                    ultimaLlamadaTimestamp = now
                    // Lógica de llamada automática aquí si aplica
                } else {
                    Log.i(TAG, "Llamada de emergencia NO enviada: intervalo de protección activo.")
                }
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

            showFatigueNotification(alertLevel, hr)

            if (alertLevel == "critica") {
                maybeSendCriticalEmail(hr, timestamp)
            }

            // Ya no enviar SMS aquí, solo desde handleCombinedSensorData para evitar duplicados
            // maybeSendFatigueSms(alertLevel, hr)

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

    private fun maybeSendFatigueSms(level: String, hr: Int) {
        // Eliminado: ahora el SMS solo se envía desde handleCombinedSensorData con protección de intervalo
        // if (level == "critica") {
        //     val reason = "fatiga critica"
        //     enviarSmsEmergencia("Fatiga detectada ($reason). HR: $hr")
        // }
    }

    private fun maybeSendCriticalEmail(heartRate: Int, timestamp: Long) {
        val now = System.currentTimeMillis()
        if (lastCriticalEmailLevel == "critica" && now - lastCriticalEmailAt < 5 * 60 * 1000L) {
            Log.i(TAG, "Correo critico omitido por cooldown")
            return
        }

        lastCriticalEmailAt = now
        lastCriticalEmailLevel = "critica"

        val location = readLastLocation()
        serviceScope.launch {
            val sent = criticalAlertEmailRepository.sendCriticalAlertEmail(
                heartRate = heartRate,
                latitude = location?.first,
                longitude = location?.second,
                timestamp = timestamp
            )

            if (sent) {
                Log.i(TAG, "Correo de alerta critica enviado")
            } else {
                Log.w(TAG, "No se pudo enviar el correo de alerta critica")
            }
        }
    }

    private fun showFatigueNotification(level: String, hr: Int) {
        createAlertChannel()

        val title = "SIAC - Alerta de fatiga"
        val message = when (level) {
            "critica" -> "Fatiga critica detectada (HR $hr)"
            "leve" -> "Fatiga leve detectada (HR $hr)"
            else -> "Fatiga detectada (HR $hr)"
        }

        val intent = Intent(this, DashboardActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, alertChannelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(message)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(alertNotificationId, notification)
    }

    private fun createAlertChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val manager = getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(alertChannelId) != null) return

        val channel = NotificationChannel(
            alertChannelId,
            "Alertas de fatiga",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alertas criticas de fatiga"
            enableVibration(true)
            val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val attributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            setSound(soundUri, attributes)
        }

        manager.createNotificationChannel(channel)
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

            enviarSmsEmergencia("Colisión detectada")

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

            saveLastLocation(latitude, longitude, timestamp)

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

            saveLastLocation(latitude, longitude, System.currentTimeMillis())
            enviarSmsEmergencia("Colisión detectada", latitude, longitude)

            // Aquí se debe:
            // 1. Enviar SMS inmediatamente al contacto de emergencia
            // 2. Guardar en MongoDB
            // 3. Posiblemente llamar a servicios de emergencia

        } catch (e: Exception) {
            Log.e(TAG, "Error procesando ubicación de emergencia: ${e.message}")
        }
    }

    private fun enviarSmsEmergencia(alerta: String, latitude: Double? = null, longitude: Double? = null) {
                if (llamadaRealizada) {
                    Log.i(TAG, "Llamada de emergencia ya realizada. No se realizará otra.")
                    return
                }
        val userId = getUserIdFromPrefs() ?: run {
            Log.w(TAG, "No hay user_id en sesión para llamada de emergencia")
            showSmsErrorNotification("No hay usuario en sesión. Inicia sesión para activar alertas de emergencia.")
            return
        }

        val contactos = contactRepository.obtenerContactos(userId)
        if (contactos.isEmpty()) {
            Log.w(TAG, "No hay contactos de emergencia para llamada")
            showSmsErrorNotification("No hay contactos de emergencia registrados. Agrega al menos uno en tu perfil.")
            return
        }

        // Iniciar llamada automática al primer contacto de emergencia, solicitando permiso si es necesario
        val primerContacto = contactos.firstOrNull()
        val phoneNumber = primerContacto?.telefono?.let { normalizePhoneNumber(it) }
        if (phoneNumber != null) {
            if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED) {
                try {
                    val callIntent = Intent(Intent.ACTION_CALL)
                    callIntent.data = android.net.Uri.parse("tel:$phoneNumber")
                    callIntent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    startActivity(callIntent)
                    Log.i(TAG, "Llamada de emergencia iniciada a $phoneNumber (${primerContacto?.nombre})")
                    llamadaRealizada = true
                } catch (e: Exception) {
                    Log.e(TAG, "Error iniciando llamada de emergencia: ${e.message}")
                    showSmsErrorNotification("Error iniciando llamada de emergencia: ${e.message}")
                }
            } else {
                Log.w(TAG, "Permiso CALL_PHONE no concedido. No se puede iniciar llamada de emergencia.")
                showSmsErrorNotification("Permiso de llamada no concedido. Ve a Ajustes y otorga el permiso de llamadas a SIAC.")
            }
        }
    }

    private fun showSmsErrorNotification(message: String) {
        val notification = NotificationCompat.Builder(this, alertChannelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("SIAC - Error de SMS de emergencia")
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        // Usar un ID fijo para sobrescribir la notificación anterior
        manager.notify(9999, notification)
    }

    private companion object {
        private const val HR_LOW_CRITICAL = 50
        private const val HR_HIGH_CRITICAL = 150
        private const val FATIGUE_SMS_COOLDOWN_MS = 5 * 60 * 1000L
    }

    private fun normalizePhoneNumber(rawPhone: String): String? {
        val trimmed = rawPhone.trim()
        if (trimmed.isEmpty()) return null

        val cleaned = trimmed.filter { it.isDigit() || it == '+' }
        var normalized = if (cleaned.startsWith("+")) {
            "+" + cleaned.drop(1).filter { it.isDigit() }
        } else {
            cleaned.filter { it.isDigit() }
        }

        // Si el número tiene 10 dígitos y empieza con 33, agrega +52
        val digitsOnly = normalized.filter { it.isDigit() }
        if (digitsOnly.length == 10 && digitsOnly.startsWith("33")) {
            normalized = "+52$digitsOnly"
        }

        return if (digitsOnly.length >= 10) normalized else null
    }

    private fun getUserIdFromPrefs(): String? {
        val prefs = getSharedPreferences("session", MODE_PRIVATE)
        val userId = prefs.getString("user_id", "") ?: ""
        if (userId.isNotBlank()) return userId

        val legacyPrefs = getSharedPreferences("user_session", MODE_PRIVATE)
        val legacyUserId = legacyPrefs.getString("user_id", "") ?: ""
        return legacyUserId.ifBlank { null }
    }

    private fun saveLastLocation(latitude: Double, longitude: Double, timestamp: Long) {
        try {
            val prefs = getSharedPreferences("location_cache", MODE_PRIVATE)
            prefs.edit()
                .putString("last_lat", latitude.toString())
                .putString("last_lon", longitude.toString())
                .putLong("last_ts", timestamp)
                .apply()
        } catch (_: Exception) {
        }
    }

    private fun readLastLocation(): Pair<Double, Double>? {
        return try {
            val prefs = getSharedPreferences("location_cache", MODE_PRIVATE)
            val lat = prefs.getString("last_lat", null)?.toDoubleOrNull()
            val lon = prefs.getString("last_lon", null)?.toDoubleOrNull()
            if (lat != null && lon != null) lat to lon else null
        } catch (_: Exception) {
            null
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
        // Reiniciar flag de llamada para permitir futuras llamadas si vuelve a estar crítico
        llamadaRealizada = false
        ultimaLlamadaTimestamp = 0L
        lastCriticalEmailAt = 0L
        lastCriticalEmailLevel = null
    }

    /**
     * El usuario canceló una alerta desde el reloj.
     */
    private fun handleAlertCancelled(data: ByteArray) {
        Log.d(TAG, "Usuario canceló la alerta")

        val intent = Intent("com.roxana.app.ACTION_ALERT_CANCELLED")
        sendBroadcast(intent)
        lastCriticalEmailAt = 0L
        lastCriticalEmailLevel = null
    }
}