package com.roxana.app.data.services

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.location.*
import com.roxana.app.R
import com.roxana.app.ui.dashboard.DashboardActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.sqrt

/**
 * Servicio de detección automática de conducción.
 * 
 * Monitorea la ubicación GPS del usuario y detecta automáticamente
 * cuando está conduciendo basándose en:
 * - Velocidad del vehículo (> 20 km/h de forma sostenida)
 * - Movimiento continuo por carreteras
 * - Patrones de aceleración/desaceleración
 * 
 * Cuando detecta que el usuario está conduciendo:
 * 1. Inicia el monitoreo de frecuencia cardíaca automáticamente
 * 2. Activa todas las alertas de seguridad
 * 3. Comienza a registrar el viaje
 */
class DrivingDetectionService : Service() {

    companion object {
        private const val TAG = "DrivingDetection"
        private const val NOTIFICATION_ID = 1001
        private const val CHANNEL_ID = "driving_detection"
        private const val ALERT_CHANNEL_ID = "driving_alerts"
        private const val ALERT_NOTIFICATION_ID = 2001
        
        // Umbrales de detección
        private const val DRIVING_SPEED_THRESHOLD = 20f // km/h - velocidad mínima para considerar conducción
        private const val STOP_SPEED_THRESHOLD = 5f // km/h - velocidad para considerar detenido
        private const val MIN_CONSECUTIVE_READINGS = 3 // Lecturas consecutivas para confirmar estado
        private const val LOCATION_UPDATE_INTERVAL = 10000L // 10 segundos
        private const val LOCATION_FASTEST_INTERVAL = 5000L // 5 segundos

        // Umbrales de frenado/impacto (sensitivo). Ajustar segun pruebas reales.
        private const val BRAKE_THRESHOLD_MS2 = 4.0f
        private const val IMPACT_THRESHOLD_MS2 = 9.0f
        private const val EVENT_COOLDOWN_MS = 8000L
        private const val MIN_SPEED_FOR_EVENTS = 10f
        
        // Estado global del servicio
        private val _isDriving = MutableStateFlow(false)
        val isDriving: StateFlow<Boolean> = _isDriving
        
        private val _currentSpeed = MutableStateFlow(0f)
        val currentSpeed: StateFlow<Float> = _currentSpeed
        
        private val _tripStartTime = MutableStateFlow(0L)
        val tripStartTime: StateFlow<Long> = _tripStartTime
    }

    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var locationCallback: LocationCallback
    private lateinit var sensorManager: SensorManager
    private var linearAccelSensor: Sensor? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    
    private var consecutiveDrivingReadings = 0
    private var consecutiveStopReadings = 0
    private var lastLocation: Location? = null
    private var totalDistance = 0f
    private var lastEventAt = 0L
    
    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "Servicio de detección de conducción iniciado")
        
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        linearAccelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
        setupLocationCallback()
        createNotificationChannel()
        createAlertChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            Log.e(TAG, "No hay permisos de ubicación")
            stopSelf()
            return START_NOT_STICKY
        }

        startForeground(NOTIFICATION_ID, createNotification("Monitoreando..."))
        startLocationUpdates()
        startAccelerometerMonitoring()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun setupLocationCallback() {
        locationCallback = object : LocationCallback() {
            override fun onLocationResult(locationResult: LocationResult) {
                locationResult.lastLocation?.let { location ->
                    handleLocationUpdate(location)
                }
            }
        }
    }

    private fun handleLocationUpdate(location: Location) {
        val speed = location.speed * 3.6f // Convertir m/s a km/h
        _currentSpeed.value = speed
        
        // Calcular distancia recorrida
        lastLocation?.let { last ->
            val distance = last.distanceTo(location)
            totalDistance += distance
        }
        lastLocation = location
        
        Log.d(TAG, "Velocidad actual: ${speed.toInt()} km/h")
        
        // Detectar si está conduciendo
        if (speed >= DRIVING_SPEED_THRESHOLD) {
            consecutiveDrivingReadings++
            consecutiveStopReadings = 0
            
            if (consecutiveDrivingReadings >= MIN_CONSECUTIVE_READINGS && !_isDriving.value) {
                onDrivingStarted()
            }
        } else if (speed < STOP_SPEED_THRESHOLD) {
            consecutiveStopReadings++
            consecutiveDrivingReadings = 0
            
            if (consecutiveStopReadings >= MIN_CONSECUTIVE_READINGS && _isDriving.value) {
                onDrivingStopped()
            }
        }
        
        // Actualizar notificación
        if (_isDriving.value) {
            val elapsedTime = (System.currentTimeMillis() - _tripStartTime.value) / 1000 / 60
            val notification = createNotification(
                "Conduciendo - ${speed.toInt()} km/h | ${elapsedTime} min"
            )
            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.notify(NOTIFICATION_ID, notification)
        }
    }

    private fun onDrivingStarted() {
        Log.d(TAG, "🚗 CONDUCCIÓN DETECTADA - Iniciando monitoreo")
        _isDriving.value = true
        _tripStartTime.value = System.currentTimeMillis()
        totalDistance = 0f
        
        // Enviar broadcast para que la app active el monitoreo
        val intent = Intent("com.roxana.app.ACTION_DRIVING_STARTED")
        intent.putExtra("start_time", _tripStartTime.value)
        sendBroadcast(intent)
        
        // Actualizar notificación
        val notification = createNotification("🚗 Conducción detectada - Monitoreando")
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(NOTIFICATION_ID, notification)
    }

    private fun onDrivingStopped() {
        Log.d(TAG, "🛑 CONDUCCIÓN DETENIDA - Finalizando monitoreo")
        
        val tripDuration = System.currentTimeMillis() - _tripStartTime.value
        val distanceKm = totalDistance / 1000f
        
        _isDriving.value = false
        
        // Enviar broadcast para que la app guarde el viaje
        val intent = Intent("com.roxana.app.ACTION_DRIVING_STOPPED")
        intent.putExtra("start_time", _tripStartTime.value)
        intent.putExtra("end_time", System.currentTimeMillis())
        intent.putExtra("duration", tripDuration)
        intent.putExtra("distance", distanceKm)
        sendBroadcast(intent)
        
        // Resetear variables
        _tripStartTime.value = 0L
        totalDistance = 0f
        consecutiveDrivingReadings = 0
        consecutiveStopReadings = 0
        
        // Actualizar notificación
        val notification = createNotification("Detenido - Esperando conducción")
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(NOTIFICATION_ID, notification)
    }

    private fun startLocationUpdates() {
        if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            Log.e(TAG, "No hay permisos de ubicación")
            stopSelf()
            return
        }

        val locationRequest = LocationRequest.Builder(
            Priority.PRIORITY_HIGH_ACCURACY,
            LOCATION_UPDATE_INTERVAL
        ).apply {
            setMinUpdateIntervalMillis(LOCATION_FASTEST_INTERVAL)
            setWaitForAccurateLocation(false)
        }.build()

        fusedLocationClient.requestLocationUpdates(
            locationRequest,
            locationCallback,
            Looper.getMainLooper()
        )
        
        Log.d(TAG, "Actualizaciones de ubicación iniciadas")
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Detección de Conducción",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Detecta automáticamente cuando estás conduciendo"
                setShowBadge(false)
            }
            
            val notificationManager = getSystemService(NotificationManager::class.java)
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun createNotification(content: String): Notification {
        val intent = Intent(this, DashboardActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("SIAC - Asistencia en Conducción")
            .setContentText(content)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    override fun onDestroy() {
        super.onDestroy()
        fusedLocationClient.removeLocationUpdates(locationCallback)
        stopAccelerometerMonitoring()
        serviceScope.cancel()
        _isDriving.value = false
        Log.d(TAG, "Servicio de detección detenido")
    }

    private fun startAccelerometerMonitoring() {
        val sensor = linearAccelSensor
        if (sensor == null) {
            Log.w(TAG, "Sensor de aceleracion lineal no disponible")
            return
        }

        sensorManager.registerListener(
            accelListener,
            sensor,
            SensorManager.SENSOR_DELAY_NORMAL
        )
    }

    private fun stopAccelerometerMonitoring() {
        sensorManager.unregisterListener(accelListener)
    }

    private val accelListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            if (event.sensor.type != Sensor.TYPE_LINEAR_ACCELERATION) return
            if (!_isDriving.value || _currentSpeed.value < MIN_SPEED_FOR_EVENTS) return

            val x = event.values[0]
            val y = event.values[1]
            val z = event.values[2]
            val magnitude = sqrt(x * x + y * y + z * z)

            val now = System.currentTimeMillis()
            if (now - lastEventAt < EVENT_COOLDOWN_MS) return

            when {
                magnitude >= IMPACT_THRESHOLD_MS2 -> {
                    lastEventAt = now
                    handleImpactEvent(magnitude)
                }
                magnitude >= BRAKE_THRESHOLD_MS2 -> {
                    lastEventAt = now
                    handleHardBrakeEvent(magnitude)
                }
            }
        }

        override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) {
            // No action needed
        }
    }

    private fun handleHardBrakeEvent(magnitude: Float) {
        Log.w(TAG, "Frenado brusco detectado: ${String.format("%.2f", magnitude)} m/s²")
        val intent = Intent("com.roxana.app.ACTION_HARD_BRAKE")
        intent.putExtra("magnitude", magnitude)
        intent.putExtra("timestamp", System.currentTimeMillis())
        sendBroadcast(intent)
        showAlertNotification(
            title = "Frenado brusco detectado",
            message = "Se detecto una desaceleracion fuerte"
        )
    }

    private fun handleImpactEvent(magnitude: Float) {
        Log.w(TAG, "Impacto detectado: ${String.format("%.2f", magnitude)} m/s²")
        val intent = Intent("com.roxana.app.ACTION_IMPACT_DETECTED")
        intent.putExtra("magnitude", magnitude)
        intent.putExtra("timestamp", System.currentTimeMillis())
        sendBroadcast(intent)
        showAlertNotification(
            title = "Impacto detectado",
            message = "Se detecto un impacto fuerte"
        )
    }

    private fun showAlertNotification(title: String, message: String) {
        val intent = Intent(this, DashboardActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, ALERT_CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(message)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(ALERT_NOTIFICATION_ID, notification)
    }

    private fun createAlertChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val notificationManager = getSystemService(NotificationManager::class.java)
        if (notificationManager.getNotificationChannel(ALERT_CHANNEL_ID) != null) return

        val channel = NotificationChannel(
            ALERT_CHANNEL_ID,
            "Alertas de conduccion",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alertas por frenado brusco o impacto"
            enableVibration(true)
            val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val attributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            setSound(soundUri, attributes)
        }

        notificationManager.createNotificationChannel(channel)
    }
}
