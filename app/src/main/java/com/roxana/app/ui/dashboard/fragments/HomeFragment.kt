package com.roxana.app.ui.dashboard.fragments

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.roxana.app.R

/**
 * HomeFragment - Pantalla principal del dashboard
 *
 * Esta pantalla muestra en tiempo real los datos que llegan desde el Galaxy Watch 6:
 * - Frecuencia cardíaca actual (HR en BPM)
 * - Nivel de fatiga detectado
 * - Estado de la conexión con el reloj
 *
 * FUNCIONAMIENTO:
 * 1. El Galaxy Watch 6 lee los sensores y envía datos vía Data Layer API
 * 2. El PhoneDataListenerService recibe esos datos en segundo plano
 * 3. El servicio envía un broadcast local con los datos procesados
 * 4. Este fragment escucha ese broadcast y actualiza la UI inmediatamente
 */
class HomeFragment : Fragment() {

    private val TAG = "HomeFragment"

    // Referencias a las vistas del layout
    private lateinit var tvHeartRate: TextView
    private lateinit var tvFatigueLevel: TextView
    private lateinit var tvConnectionStatus: TextView

    /**
     * BroadcastReceiver que escucha los datos que llegan del smartwatch.
     *
     * Este receiver se activa cada vez que el PhoneDataListenerService
     * procesa nuevos datos del reloj y envía el broadcast interno.
     * Cuando esto sucede, extraemos los datos del Intent y actualizamos
     * los TextViews de la interfaz de usuario.
     */
    private val sensorDataReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            intent?.let {
                // Extraemos los datos que vienen en el Intent
                val hr = it.getIntExtra("hr", 0)
                val movement = it.getFloatExtra("movement", 0f)
                val fatigueLevel = it.getStringExtra("fatigue_level") ?: "normal"
                val timestamp = it.getLongExtra("timestamp", System.currentTimeMillis())

                // Actualizamos la UI en el hilo principal
                updateUI(hr, fatigueLevel)
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        // Inflamos el layout XML
        val view = inflater.inflate(R.layout.fragment_home, container, false)

        // Obtenemos referencias a las vistas
        tvHeartRate = view.findViewById(R.id.tvHeartRate)
        tvFatigueLevel = view.findViewById(R.id.tvFatigueLevel)
        tvConnectionStatus = view.findViewById(R.id.tvConnectionStatus)

        // Configuramos valores iniciales
        tvHeartRate.text = "-- BPM"
        tvFatigueLevel.text = "Esperando datos..."
        tvConnectionStatus.text = "Conectando con reloj..."

        return view
    }

    override fun onResume() {
        super.onResume()

        // Registramos el BroadcastReceiver cuando el fragment está visible
        // Esto es CRÍTICO: sin este registro, nunca recibiremos los datos
        val filter = IntentFilter("com.roxana.app.ACTION_SENSOR_UPDATE")

        // A partir de Android 13 (API 33), debemos especificar si el receiver
        // debe ser exportado (visible a otras apps) o no exportado (solo interno).
        // Como este broadcast es completamente interno a nuestra app SIAC,
        // usamos RECEIVER_NOT_EXPORTED para mayor seguridad.
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            // Android 13+ requiere el flag explícito
            requireActivity().registerReceiver(
                sensorDataReceiver,
                filter,
                Context.RECEIVER_NOT_EXPORTED
            )
        } else {
            // Android 12 y anteriores usan el método tradicional
            requireActivity().registerReceiver(sensorDataReceiver, filter)
        }
    }

    override fun onPause() {
        super.onPause()

        // Desregistramos el BroadcastReceiver cuando el fragment no está visible
        // Esto ahorra batería y previene memory leaks
        try {
            requireActivity().unregisterReceiver(sensorDataReceiver)
        } catch (e: IllegalArgumentException) {
            // El receiver ya fue desregistrado, ignoramos el error
        }
    }

    /**
     * Actualiza la interfaz de usuario con los nuevos datos del smartwatch.
     *
     * Esta función se llama cada vez que llegan datos nuevos del reloj.
     * Formatea los valores apropiadamente y cambia los colores según
     * el nivel de fatiga detectado.
     */
    private fun updateUI(heartRate: Int, fatigueLevel: String) {
        // Actualizamos la frecuencia cardíaca
        tvHeartRate.text = if (heartRate > 0) {
            "$heartRate BPM"
        } else {
            "-- BPM"
        }

        // Actualizamos el nivel de fatiga y su color
        when (fatigueLevel) {
            "normal" -> {
                tvFatigueLevel.text = "Estado: Normal"
                tvFatigueLevel.setTextColor(resources.getColor(android.R.color.holo_green_dark, null))
            }
            "leve" -> {
                tvFatigueLevel.text = "Estado: Fatiga Leve"
                tvFatigueLevel.setTextColor(resources.getColor(android.R.color.holo_orange_dark, null))
            }
            "critica" -> {
                tvFatigueLevel.text = "Estado: ¡FATIGA CRÍTICA!"
                tvFatigueLevel.setTextColor(resources.getColor(android.R.color.holo_red_dark, null))
            }
        }

        // Actualizamos el estado de conexión
        tvConnectionStatus.text = "✓ Reloj conectado"
        tvConnectionStatus.setTextColor(resources.getColor(android.R.color.holo_green_dark, null))
    }
}