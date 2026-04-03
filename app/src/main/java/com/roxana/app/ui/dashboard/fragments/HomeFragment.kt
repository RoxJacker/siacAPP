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
import com.roxana.app.ui.animation.AnimationPreferences
import com.roxana.app.ui.animation.MotionSpec
import com.roxana.app.ui.animation.playScreenEnterAnimation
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
    private var activeTimeRunnable: Runnable? = null
    private lateinit var motionSpec: MotionSpec
    private val dateFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    /**
     * BroadcastReceiver que escucha los datos que llegan del smartwatch.
     */
    private val sensorDataReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (!isAdded) return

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
        view.playScreenEnterAnimation()
        motionSpec = AnimationPreferences.motionSpec(requireContext())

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
        tvHeartRate.text = getString(R.string.placeholder_dash)
        tvFatigueLevel.text = getString(R.string.home_waiting_data)
        tvConnectionStatus.text = getString(R.string.home_connecting)
        tvMovement.text = getString(R.string.placeholder_dash)
        tvActiveTime.text = getString(R.string.home_active_time_initial)
        tvLastUpdate.text = getString(R.string.home_waiting_watch_data)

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
                .setDuration(motionSpec.cardEnterDuration)
                .setStartDelay(index * motionSpec.cardStagger)
                .setInterpolator(AccelerateDecelerateInterpolator())
                .start()
        }
    }

    /**
     * Actualiza el valor de frecuencia cardíaca con animación suave
     */
    private fun updateHeartRateAnimated(newHeartRate: Int) {
        if (newHeartRate <= 0) {
            tvHeartRate.text = getString(R.string.placeholder_dash)
            return
        }

        // Animación de cambio de valor
        val animator = ValueAnimator.ofInt(currentHeartRate, newHeartRate)
        animator.duration = motionSpec.heartRateValueDuration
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
     * Efecto de pulso premium en el icono y valor de HR
     */
    private fun animateHeartPulse() {
        val pulse = AnimationUtils.loadAnimation(requireContext(), R.anim.pulse)
        tvHeartIcon.startAnimation(pulse)
        tvHeartRate.startAnimation(pulse)
    }

    /**
     * Actualiza el color del HR según el rango
     */
    private fun updateHeartRateColor(hr: Int) {
        val colorRes = when {
            hr > 150 -> R.color.hr_high
            hr > 130 -> R.color.hr_elevated
            hr > 0 -> R.color.hr_normal
            else -> R.color.hr_inactive
        }

        val color = ContextCompat.getColor(requireContext(), colorRes)
        
        // Animar transición de color
        val colorAnimator = ValueAnimator.ofArgb(tvHeartRate.currentTextColor, color)
        colorAnimator.duration = motionSpec.heartColorDuration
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
            "normal" -> Pair(getString(R.string.home_fatigue_normal), R.drawable.bg_status_normal)
            "leve" -> Pair(getString(R.string.home_fatigue_mild), R.drawable.bg_status_leve)
            "critica" -> Pair(getString(R.string.home_fatigue_critical), R.drawable.bg_status_critica)
            else -> Pair(getString(R.string.home_waiting_data), R.drawable.bg_status_normal)
        }

        // Animar el cambio de texto
        tvFatigueLevel.animate()
            .alpha(0f)
            .setDuration(motionSpec.textSwapDuration)
            .withEndAction {
                tvFatigueLevel.text = text
                tvFatigueLevel.animate()
                    .alpha(1f)
                    .setDuration(motionSpec.textSwapDuration)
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
            diffSeconds < 5 -> getString(R.string.time_now)
            diffSeconds < 60 -> getString(R.string.time_seconds_ago, diffSeconds)
            else -> getString(R.string.time_minutes_ago, diffSeconds / 60)
        }

        tvLastUpdate.text = getString(R.string.home_last_update_format, timeText)
    }

    /**
     * Actualiza el estado de conexión
     */
    private fun updateConnectionStatus(isConnected: Boolean) {
        if (isConnected) {
            tvConnectionStatus.text = getString(R.string.home_watch_connected)
            tvConnectionStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.connected))
            viewConnectionIndicator.setBackgroundResource(R.drawable.bg_status_normal)
        } else {
            tvConnectionStatus.text = getString(R.string.home_connecting)
            tvConnectionStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.connecting))
            viewConnectionIndicator.setBackgroundResource(R.drawable.bg_status_leve)
        }
    }

    /**
     * Inicia el contador de tiempo activo
     */
    private fun startActiveTimeCounter() {
        val runnable = object : Runnable {
            override fun run() {
                if (!isAdded) return
                val elapsedMinutes = (System.currentTimeMillis() - startTime) / 1000 / 60
                tvActiveTime.text = getString(R.string.home_active_time_format, elapsedMinutes)
                tvActiveTime.postDelayed(this, 60000) // Actualizar cada minuto
            }
        }

        activeTimeRunnable = runnable
        tvActiveTime.postDelayed(runnable, 1000)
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

        activeTimeRunnable?.let { tvActiveTime.removeCallbacks(it) }
        try {
            requireActivity().unregisterReceiver(sensorDataReceiver)
        } catch (e: IllegalArgumentException) {
            // El receiver ya fue desregistrado
        }
    }

    override fun onDestroyView() {
        activeTimeRunnable?.let { tvActiveTime.removeCallbacks(it) }
        activeTimeRunnable = null
        super.onDestroyView()
    }
}