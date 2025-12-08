package com.roxana.app.ui.dashboard.fragments

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.AnimationUtils
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.roxana.app.R
import java.text.SimpleDateFormat
import java.util.*

/**
 * HomeFragment - Pantalla principal del dashboard con UI moderna y animada
 *
 * Esta pantalla muestra en tiempo real los datos que llegan desde el Galaxy Watch 6:
 * - Frecuencia cardíaca actual (HR en BPM) con animaciones suaves
 * - Nivel de fatiga detectado con cambios de color y gradientes
 * - Estado de la conexión con el reloj con indicador visual
 * - Movimiento y tiempo activo
 *
 * MEJORAS VISUALES:
 * - Transiciones suaves de valores con ValueAnimator
 * - Efecto de pulso en el icono de corazón
 * - Cambio de colores gradual según estado
 * - Animaciones de entrada para los cards
 */
class HomeFragment : Fragment() {

    private val TAG = "HomeFragment"

    // Referencias a las vistas del layout
    private lateinit var tvHeartRate: TextView
    private lateinit var tvHeartIcon: TextView
    private lateinit var tvFatigueLevel: TextView
    private lateinit var tvConnectionStatus: TextView
    private lateinit var tvMovement: TextView
    private lateinit var tvActiveTime: TextView
    private lateinit var tvLastUpdate: TextView
    private lateinit var viewConnectionIndicator: View
    private lateinit var layoutFatigueBackground: LinearLayout

    // Variables para animaciones
    private var currentHeartRate = 0
    private var startTime: Long = 0
    private val dateFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    /**
     * BroadcastReceiver que escucha los datos que llegan del smartwatch.
     */
    private val sensorDataReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            intent?.let { i ->
                when (i.action) {
                    "com.roxana.app.ACTION_SENSOR_UPDATE" -> {
                        val hr = i.getIntExtra("hr", 0)
                        val movement = i.getFloatExtra("movement", 0f)
                        val fatigueLevel = i.getStringExtra("fatigue_level") ?: "normal"
                        val timestamp = i.getLongExtra("timestamp", System.currentTimeMillis())
                        android.util.Log.d(TAG, "Receiver SENSOR_UPDATE hr=$hr movement=$movement fatigue=$fatigueLevel")
                        // Asignación directa para asegurar visibilidad inmediata
                        if (hr > 0) tvHeartRate.text = hr.toString()
                        updateHeartRateAnimated(hr)
                        updateFatigueStatus(fatigueLevel)
                        updateMovement(movement)
                        updateLastUpdate(timestamp)
                        updateConnectionStatus(true)
                    }
                    "com.roxana.app.ACTION_HR_UPDATE" -> {
                        val hr = i.getIntExtra("heart_rate", 0)
                        val timestamp = i.getLongExtra("timestamp", System.currentTimeMillis())
                        android.util.Log.d(TAG, "Receiver HR_UPDATE heart_rate=$hr")
                        if (hr > 0) tvHeartRate.text = hr.toString()
                        updateHeartRateAnimated(hr)
                        updateLastUpdate(timestamp)
                        updateConnectionStatus(true)
                    }
                }
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val view = inflater.inflate(R.layout.fragment_home, container, false)

        // Obtenemos referencias a las vistas
        tvHeartRate = view.findViewById(R.id.tvHeartRate)
        tvHeartIcon = view.findViewById(R.id.tvHeartIcon)
        tvFatigueLevel = view.findViewById(R.id.tvFatigueLevel)
        tvConnectionStatus = view.findViewById(R.id.tvConnectionStatus)
        tvMovement = view.findViewById(R.id.tvMovement)
        tvActiveTime = view.findViewById(R.id.tvActiveTime)
        tvLastUpdate = view.findViewById(R.id.tvLastUpdate)
        viewConnectionIndicator = view.findViewById(R.id.viewConnectionIndicator)
        layoutFatigueBackground = view.findViewById(R.id.layoutFatigueBackground)

        // Configuramos valores iniciales
        setupInitialState()

        // Animación de entrada para los cards
        animateCardsEntrance(view)

        // Iniciar contador de tiempo activo
        startTime = System.currentTimeMillis()
        startActiveTimeCounter()

        return view
    }

    private fun setupInitialState() {
        tvHeartRate.text = "--"
        tvFatigueLevel.text = "Esperando datos..."
        tvConnectionStatus.text = "Conectando..."
        tvMovement.text = "--"
        tvActiveTime.text = "0m"
        tvLastUpdate.text = "Esperando datos del reloj..."

        // Configurar indicador de conexión
        updateConnectionStatus(false)
    }

    /**
     * Anima la entrada de los cards cuando el fragment se carga
     */
    private fun animateCardsEntrance(view: View) {
        val cardHeartRate = view.findViewById<View>(R.id.cardHeartRate)
        val cardFatigue = view.findViewById<View>(R.id.cardFatigueStatus)
        val layoutStats = view.findViewById<View>(R.id.layoutStats)

        // Animación de escala y fade in
        val cards = listOf(cardHeartRate, cardFatigue, layoutStats)
        cards.forEachIndexed { index, card ->
            card.alpha = 0f
            card.scaleX = 0.8f
            card.scaleY = 0.8f

            card.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(400)
                .setStartDelay((index * 100).toLong())
                .setInterpolator(AccelerateDecelerateInterpolator())
                .start()
        }
    }

    /**
     * Actualiza el valor de frecuencia cardíaca con animación suave
     */
    private fun updateHeartRateAnimated(newHeartRate: Int) {
        if (newHeartRate <= 0) {
            tvHeartRate.text = "--"
            return
        }

        // Animación de cambio de valor
        val animator = ValueAnimator.ofInt(currentHeartRate, newHeartRate)
        animator.duration = 800
        animator.interpolator = AccelerateDecelerateInterpolator()
        animator.addUpdateListener { animation ->
            val value = animation.animatedValue as Int
            tvHeartRate.text = value.toString()
        }
        animator.start()

        currentHeartRate = newHeartRate

        // Animar el icono de corazón (efecto de pulso)
        animateHeartPulse()

        // Cambiar color según rango de HR
        updateHeartRateColor(newHeartRate)
    }

    /**
     * Efecto de pulso en el icono de corazón
     */
    private fun animateHeartPulse() {
        val scaleUpX = ObjectAnimator.ofFloat(tvHeartIcon, "scaleX", 1f, 1.2f)
        val scaleUpY = ObjectAnimator.ofFloat(tvHeartIcon, "scaleY", 1f, 1.2f)
        val scaleDownX = ObjectAnimator.ofFloat(tvHeartIcon, "scaleX", 1.2f, 1f)
        val scaleDownY = ObjectAnimator.ofFloat(tvHeartIcon, "scaleY", 1.2f, 1f)

        val pulseSet = AnimatorSet()
        pulseSet.play(scaleUpX).with(scaleUpY)
        pulseSet.play(scaleDownX).with(scaleDownY).after(scaleUpX)
        pulseSet.duration = 300
        pulseSet.start()
    }

    /**
     * Actualiza el color del HR según el rango
     */
    private fun updateHeartRateColor(hr: Int) {
        val colorRes = when {
            hr > 160 -> R.color.hr_high
            hr > 140 -> R.color.hr_elevated
            hr > 0 -> R.color.hr_normal
            else -> R.color.hr_inactive
        }

        val color = ContextCompat.getColor(requireContext(), colorRes)
        
        // Animar transición de color
        val colorAnimator = ValueAnimator.ofArgb(tvHeartRate.currentTextColor, color)
        colorAnimator.duration = 500
        colorAnimator.addUpdateListener { animator ->
            tvHeartRate.setTextColor(animator.animatedValue as Int)
        }
        colorAnimator.start()
    }

    /**
     * Actualiza el estado de fatiga con animación y cambio de gradiente
     */
    private fun updateFatigueStatus(fatigueLevel: String) {
        val (text, backgroundRes) = when (fatigueLevel) {
            "normal" -> Pair("✓ Estado Normal", R.drawable.bg_status_normal)
            "leve" -> Pair("⚠ Fatiga Leve", R.drawable.bg_status_leve)
            "critica" -> Pair("🚨 ¡FATIGA CRÍTICA!", R.drawable.bg_status_critica)
            else -> Pair("Esperando datos...", R.drawable.bg_status_normal)
        }

        // Animar el cambio de texto
        tvFatigueLevel.animate()
            .alpha(0f)
            .setDuration(150)
            .withEndAction {
                tvFatigueLevel.text = text
                tvFatigueLevel.animate()
                    .alpha(1f)
                    .setDuration(150)
                    .start()
            }
            .start()

        // Cambiar el fondo con animación
        layoutFatigueBackground.setBackgroundResource(backgroundRes)

        // Si es crítico, animar pulsación
        if (fatigueLevel == "critica") {
            animateCriticalAlert()
        }
    }

    /**
     * Animación especial para alerta crítica
     */
    private fun animateCriticalAlert() {
        val pulse = AnimationUtils.loadAnimation(requireContext(), R.anim.pulse)
        layoutFatigueBackground.startAnimation(pulse)
    }

    /**
     * Actualiza el valor de movimiento
     */
    private fun updateMovement(movement: Float) {
        val formatted = String.format("%.1f", movement)
        tvMovement.text = formatted
    }

    /**
     * Actualiza el tiempo de última actualización
     */
    private fun updateLastUpdate(timestamp: Long) {
        val currentTime = System.currentTimeMillis()
        val diffSeconds = (currentTime - timestamp) / 1000

        val timeText = when {
            diffSeconds < 5 -> "ahora"
            diffSeconds < 60 -> "hace ${diffSeconds}s"
            else -> "hace ${diffSeconds / 60}m"
        }

        tvLastUpdate.text = "Última actualización: $timeText"
    }

    /**
     * Actualiza el estado de conexión
     */
    private fun updateConnectionStatus(isConnected: Boolean) {
        if (isConnected) {
            tvConnectionStatus.text = "✓ Reloj conectado"
            tvConnectionStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.connected))
            viewConnectionIndicator.setBackgroundResource(R.drawable.bg_status_normal)
        } else {
            tvConnectionStatus.text = "Conectando..."
            tvConnectionStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.connecting))
            viewConnectionIndicator.setBackgroundResource(R.drawable.bg_status_leve)
        }
    }

    /**
     * Inicia el contador de tiempo activo
     */
    private fun startActiveTimeCounter() {
        tvActiveTime.postDelayed(object : Runnable {
            override fun run() {
                val elapsedMinutes = (System.currentTimeMillis() - startTime) / 1000 / 60
                tvActiveTime.text = "${elapsedMinutes}m"
                tvActiveTime.postDelayed(this, 60000) // Actualizar cada minuto
            }
        }, 1000)
    }

    override fun onResume() {
        super.onResume()

        val filter = IntentFilter().apply {
            addAction("com.roxana.app.ACTION_SENSOR_UPDATE")
            addAction("com.roxana.app.ACTION_HR_UPDATE")
        }

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            requireActivity().registerReceiver(
                sensorDataReceiver,
                filter,
                Context.RECEIVER_NOT_EXPORTED
            )
        } else {
            // Para versiones anteriores a Android 13
            @Suppress("UnspecifiedRegisterReceiverFlag")
            requireActivity().registerReceiver(sensorDataReceiver, filter)
        }
    }

    override fun onPause() {
        super.onPause()

        try {
            requireActivity().unregisterReceiver(sensorDataReceiver)
        } catch (e: IllegalArgumentException) {
            // El receiver ya fue desregistrado
        }
    }
}