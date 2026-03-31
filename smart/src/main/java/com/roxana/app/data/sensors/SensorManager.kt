package com.roxana.app.data.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager as AndroidSensorManager
import android.util.Log
import java.util.ArrayDeque
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Maneja la lectura de sensores del Galaxy Watch 6 usando la API nativa de Android.
 *
 * Esta implementación usa el SensorManager estándar de Android en lugar de Health Services.
 * Esto es más simple, más estable y funciona en cualquier versión de Wear OS sin problemas
 * de compatibilidad de bibliotecas.
 *
 * El Galaxy Watch 6 tiene los siguientes sensores que podemos usar:
 * - TYPE_HEART_RATE: Lee la frecuencia cardíaca del sensor óptico en la parte trasera
 * - TYPE_ACCELEROMETER: Lee el acelerómetro para detectar movimiento
 * - TYPE_GYROSCOPE: Lee el giroscopio para detectar rotación
 *
 * Para tu prototipo, nos enfocamos principalmente en la frecuencia cardíaca.
 */
class SensorManager(context: Context) {

    private val TAG = "SensorManager"
    // SensorManager nativo de Android que da acceso a todos los sensores del dispositivo
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as AndroidSensorManager
    private val prefs = context.getSharedPreferences("wear_prefs", Context.MODE_PRIVATE)

    // Referencia al sensor específico de frecuencia cardíaca
    // Si el dispositivo no tiene este sensor, esta variable será null
    private val heartRateSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_HEART_RATE)

    // Referencia al acelerómetro para detectar movimiento
    private val accelerometerSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    // StateFlows que publican los datos de los sensores
    // Estos pueden ser observados por el ViewModel para actualizar la UI
    private val _heartRate = MutableStateFlow(0)
    val heartRate: StateFlow<Int> = _heartRate.asStateFlow()

    private val _movement = MutableStateFlow(0f)
    val movement: StateFlow<Float> = _movement.asStateFlow()

    // Promedio móvil simple para suavizar lecturas de HR y reducir falsos positivos.
    private val hrWindow = ArrayDeque<Int>()
    private var hrSum = 0

    // Bandera para saber si el monitoreo está activo
    private var isMonitoring = false

    /**
     * Listener para el sensor de frecuencia cardíaca.
     *
     * Este objeto implementa SensorEventListener que es la interfaz estándar
     * de Android para recibir actualizaciones de sensores. Cuando el sensor
     * detecta un nuevo valor de frecuencia cardíaca, se llama a onSensorChanged().
     *
     * El sensor de frecuencia cardíaca típicamente actualiza cada 1-3 segundos
     * dependiendo de qué tan bueno sea el contacto con la piel del usuario.
     */
    private val heartRateListener = object : SensorEventListener {
        /**
         * Se llama cada vez que el sensor tiene un nuevo valor disponible.
         *
         * Para el sensor de frecuencia cardíaca, event.values[0] contiene
         * el valor de BPM (beats per minute). Este es el único valor que
         * este sensor proporciona, por eso solo leemos values[0].
         */
        override fun onSensorChanged(event: SensorEvent) {
            // Verificamos que el evento es del sensor correcto
            // Aunque registramos el listener específicamente para HR, es buena práctica verificar
            if (event.sensor.type == Sensor.TYPE_HEART_RATE) {
                // Extraemos el valor de BPM del array de valores
                // Para HR, siempre hay solo un valor en la posición 0
                val bpm = event.values[0].toInt()

                // Publicamos el nuevo valor en el StateFlow
                // Esto automáticamente notificará a todos los observadores (como el ViewModel)
                _heartRate.value = bpm

                Log.d(TAG, "Frecuencia cardíaca: $bpm bpm")
            }
        }

        /**
         * Se llama cuando cambia la precisión del sensor.
         *
         * Para frecuencia cardíaca, la precisión puede cambiar si el usuario
         * se mueve mucho o si el reloj no está bien ajustado a la muñeca.
         * Por ahora solo registramos este evento pero no tomamos ninguna acción.
         */
        override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) {
            when (accuracy) {
                android.hardware.SensorManager.SENSOR_STATUS_UNRELIABLE -> {
                    Log.w(TAG, "Sensor de HR poco confiable - ajustar reloj")
                }
                android.hardware.SensorManager.SENSOR_STATUS_ACCURACY_LOW -> {
                    Log.d(TAG, "Precisión de HR baja")
                }
                android.hardware.SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> {
                    Log.d(TAG, "Precisión de HR media")
                }
                android.hardware.SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> {
                    Log.d(TAG, "Precisión de HR alta")
                }
            }
        }
    }

    /**
     * Listener para el acelerómetro.
     *
     * El acelerómetro mide la aceleración en tres ejes (X, Y, Z).
     * Calculamos la magnitud total del movimiento combinando los tres ejes.
     * Esto nos da una idea de qué tan activo está el usuario.
     */
    private val accelerometerListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
                // El acelerómetro reporta aceleración en tres ejes
                val x = event.values[0]
                val y = event.values[1]
                val z = event.values[2]

                // Calculamos la magnitud total del vector de aceleración
                // Esto nos da un valor único que representa el nivel de movimiento
                // La fórmula es: magnitud = sqrt(x² + y² + z²)
                val magnitude = kotlin.math.sqrt(x * x + y * y + z * z)

                // Publicamos el valor en el StateFlow
                _movement.value = magnitude

                // Solo registramos en log cuando hay movimiento significativo para no saturar los logs
                if (magnitude > 2.0f) {
                    Log.d(TAG, "Movimiento detectado: ${String.format("%.2f", magnitude)} m/s²")
                }
            }
        }

        override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) {
            // El acelerómetro raramente cambia de precisión, pero registramos por si acaso
            Log.d(TAG, "Precisión del acelerómetro cambió: $accuracy")
        }
    }


    /**
     * Inicia el monitoreo de sensores.
     *
     * Esta función registra los listeners para empezar a recibir datos de los sensores.
     * A diferencia de Health Services API que requiere suspend functions y manejo
     * complejo de capacidades, aquí simplemente verificamos si el sensor existe
     * y lo registramos si está disponible.
     *
     * Los sensores nativos de Android son síncronos, así que no necesitamos
     * que esta función sea suspend. Esto simplifica mucho el código.
     */
    fun startMonitoring() {
        // Si ya estamos monitoreando, no hacer nada
        if (isMonitoring) {
            Log.d(TAG, "El monitoreo ya está activo")
            return
        }

        // Verificamos que el sensor de HR existe en este dispositivo
        // El Galaxy Watch 6 definitivamente lo tiene, pero es buena práctica verificar
        if (heartRateSensor == null) {
            Log.e(TAG, "Este dispositivo no tiene sensor de frecuencia cardíaca")
            return
        }

        try {
            // Registramos el listener para frecuencia cardíaca
            // SENSOR_DELAY_NORMAL es un intervalo razonable (aproximadamente 1 segundo)
            // que balancea precisión con consumo de batería
            val hrRegistered = sensorManager.registerListener(
                heartRateListener,
                heartRateSensor,
                android.hardware.SensorManager.SENSOR_DELAY_NORMAL
            )

            if (hrRegistered) {
                Log.d(TAG, "Sensor de frecuencia cardíaca registrado exitosamente")
            } else {
                Log.e(TAG, "No se pudo registrar el sensor de frecuencia cardíaca")
                return
            }

            // También registramos el acelerómetro si está disponible
            accelerometerSensor?.let { sensor ->
                val accelRegistered = sensorManager.registerListener(
                    accelerometerListener,
                    sensor,
                    android.hardware.SensorManager.SENSOR_DELAY_NORMAL
                )

                if (accelRegistered) {
                    Log.d(TAG, "Acelerómetro registrado exitosamente")
                } else {
                    Log.w(TAG, "No se pudo registrar el acelerómetro")
                }
            }

            // Marcamos el monitoreo como activo
            isMonitoring = true
            Log.d(TAG, "Monitoreo de sensores iniciado correctamente")

        } catch (e: Exception) {
            Log.e(TAG, "Error al iniciar monitoreo: ${e.message}", e)
            isMonitoring = false
        }
    }

    /**
     * Detiene el monitoreo de sensores.
     *
     * Desregistra todos los listeners para dejar de recibir datos.
     * Esto es importante para ahorrar batería cuando el usuario
     * no necesita el monitoreo activo.
     */
    fun stopMonitoring() {
        if (!isMonitoring) {
            Log.d(TAG, "El monitoreo ya está detenido")
            return
        }

        try {
            // Desregistramos ambos listeners
            // unregisterListener() es seguro de llamar incluso si el listener
            // no estaba registrado, así que no necesitamos verificaciones adicionales
            sensorManager.unregisterListener(heartRateListener)
            sensorManager.unregisterListener(accelerometerListener)
            // Reseteamos los valores a cero
            _heartRate.value = 0
            _movement.value = 0f
            isMonitoring = false

            Log.d(TAG, "Monitoreo de sensores detenido correctamente")

        } catch (e: Exception) {
            Log.e(TAG, "Error al detener monitoreo: ${e.message}", e)
        }
    }


    /**
     * Calcula el nivel de fatiga basado en HR y movimiento.
     *
     * Este algoritmo es el mismo que teníamos antes, solo que ahora
     * recibe datos de los sensores nativos de Android en lugar de Health Services.
     *
     * La lógica permanece igual:
     * - HR muy alta con movimiento bajo = fatiga crítica
     * - HR alta con movimiento bajo = fatiga leve
     * - Otros casos = normal
     */
    fun calcularNivelFatiga(hr: Int, movimiento: Float): String {
        val settings = readSettings()
        val avgHr = recordHrSample(hr)
        val sensitivityOffset = (settings.sensitivity - 3) * 5
        val hrHigh = (settings.hrHigh + sensitivityOffset).coerceAtLeast(110)
        val hrCritical = (hrHigh + 20).coerceAtMost(200)
        val hrLow = (settings.hrLow - sensitivityOffset).coerceAtLeast(35)
        val lowMovement = movimiento < settings.movementThreshold
        val leveMovement = movimiento < settings.movementThreshold + 0.5f

        return when {
            avgHr == 0 -> "normal"
            settings.lowHrEnabled && avgHr <= hrLow && lowMovement -> "critica"
            settings.highHrEnabled && avgHr >= hrCritical && lowMovement -> "critica"
            settings.highHrEnabled && avgHr >= hrHigh && leveMovement -> "leve"
            else -> "normal"
        }
    }

    private data class WearSettings(
        val sensitivity: Int,
        val hrHigh: Int,
        val hrLow: Int,
        val movementThreshold: Float,
        val highHrEnabled: Boolean,
        val lowHrEnabled: Boolean
    )

    private fun readSettings(): WearSettings {
        val sensitivity = prefs.getInt("sensitivity", 3)
        val hrHigh = prefs.getInt("hr_high", 130) // Conduccion: umbral base para fatiga leve
        val hrLow = prefs.getInt("hr_low", 50)
        val movementThreshold = prefs.getFloat("movement_threshold", 2.0f)
        val highHrEnabled = prefs.getBoolean("high_hr_enabled", true)
        val lowHrEnabled = prefs.getBoolean("low_hr_enabled", true)
        return WearSettings(
            sensitivity = sensitivity,
            hrHigh = hrHigh,
            hrLow = hrLow,
            movementThreshold = movementThreshold,
            highHrEnabled = highHrEnabled,
            lowHrEnabled = lowHrEnabled
        )
    }

    private fun recordHrSample(hr: Int): Int {
        if (hr <= 0) return 0
        if (hrWindow.size >= HR_WINDOW_SIZE) {
            hrSum -= hrWindow.removeFirst()
        }
        hrWindow.addLast(hr)
        hrSum += hr
        return hrSum / hrWindow.size
    }

    private companion object {
        private const val HR_WINDOW_SIZE = 10
    }
}