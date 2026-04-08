package com.roxana.app.ui.dashboard.fragments

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatDelegate
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.roxana.app.R
import com.roxana.app.data.datalayer.PhoneDataSender
import com.roxana.app.data.models.Settings
import com.roxana.app.data.remote.ProfileRemoteRepository
import com.roxana.app.data.remote.SettingsRemoteRepository
import com.roxana.app.data.repository.SettingsRepository
import com.roxana.app.data.session.SessionManager
import com.roxana.app.ui.animation.AnimationPreferences
import com.roxana.app.ui.animation.AnimationProfile
import com.roxana.app.ui.animation.applyCloseTransition
import com.roxana.app.databinding.FragmentSettingsBinding
import com.roxana.app.ui.animation.playScreenEnterAnimation
import com.roxana.app.ui.auth.LoginActivity
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!
    private lateinit var sessionManager: SessionManager
    private lateinit var profileRepository: ProfileRemoteRepository
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var settingsRemoteRepository: SettingsRemoteRepository
    private var lastLoadedSettings: Settings? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.root.playScreenEnterAnimation()

        sessionManager = SessionManager(requireContext())
        profileRepository = ProfileRemoteRepository(sessionManager)
        settingsRepository = SettingsRepository()
        settingsRemoteRepository = SettingsRemoteRepository(sessionManager)
        
        setupWearSettingsSection()
        setupDarkModeSwitch()
        setupAnimationProfileSelector()
        setupLogoutButton()
        setupDeleteAccountButton()
        loadWearSettings()
    }

    private fun setupDeleteAccountButton() {
        binding.btnDeleteAccount.setOnClickListener {
            AlertDialog.Builder(requireContext())
                .setTitle(R.string.settings_delete_account_title)
                .setMessage(R.string.settings_delete_account_message)
                .setPositiveButton(R.string.settings_delete_account) { dialog, _ ->
                    dialog.dismiss()
                    deleteAccount()
                }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
        }
    }

    private fun deleteAccount() {
        viewLifecycleOwner.lifecycleScope.launch {
            binding.btnDeleteAccount.isEnabled = false
            try {
                // 1. Obtener el ID token actualizado de Firebase
                val firebaseUser = FirebaseAuth.getInstance().currentUser
                val tokenResult = firebaseUser?.getIdToken(true)?.await()
                val idToken = tokenResult?.token
                if (firebaseUser == null || idToken.isNullOrBlank()) {
                    Toast.makeText(requireContext(), getString(R.string.settings_delete_account_error), Toast.LENGTH_LONG).show()
                    binding.btnDeleteAccount.isEnabled = true
                    return@launch
                }
                // 2. Guardar el token actualizado en SessionManager
                sessionManager.saveSession(firebaseUser.uid, idToken)
                // 3. Eliminar perfil en MongoDB vía API (con token actualizado)
                val remoteDeleted = withContext(Dispatchers.IO) {
                    profileRepository.deleteProfile()
                }
                // 4. Eliminar usuario de Firebase
                val firebaseDeleted = try {
                    firebaseUser.delete()?.await()
                    true
                } catch (e: Exception) {
                    false
                }
                // 5. Limpiar sesión local
                sessionManager.clearSession()
                // 6. Mostrar resultado y cerrar sesión
                if (remoteDeleted && firebaseDeleted) {
                    Toast.makeText(requireContext(), getString(R.string.settings_delete_account_success), Toast.LENGTH_LONG).show()
                    goToLogin()
                } else {
                    Toast.makeText(requireContext(), getString(R.string.settings_delete_account_error), Toast.LENGTH_LONG).show()
                    binding.btnDeleteAccount.isEnabled = true
                }
            } catch (e: Exception) {
                Toast.makeText(requireContext(), getString(R.string.settings_delete_account_error), Toast.LENGTH_LONG).show()
                binding.btnDeleteAccount.isEnabled = true
            }
        }
    }
    
    private fun setupDarkModeSwitch() {
        // Cargar preferencia guardada
        val prefs = requireActivity().getSharedPreferences("settings", Context.MODE_PRIVATE)
        val isDarkMode = prefs.getBoolean("dark_mode", false)
        binding.switchDarkMode.isChecked = isDarkMode
        
        // Listener para cambio de modo
        binding.switchDarkMode.setOnCheckedChangeListener { _, isChecked ->
            // Guardar preferencia
            prefs.edit().putBoolean("dark_mode", isChecked).apply()
            
            // Aplicar tema
            if (isChecked) {
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
            } else {
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
            }

            requireActivity().recreate()
        }
    }

    private fun setupAnimationProfileSelector() {
        val currentProfile = AnimationPreferences.getProfile(requireContext())
        val checkedButton = when (currentProfile) {
            AnimationProfile.SOFT -> R.id.btnAnimSoft
            AnimationProfile.ULTRA -> R.id.btnAnimUltra
            AnimationProfile.CINEMATIC -> R.id.btnAnimCinematic
        }
        binding.toggleAnimationProfile.check(checkedButton)

        binding.toggleAnimationProfile.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener

            val selectedProfile = when (checkedId) {
                R.id.btnAnimSoft -> AnimationProfile.SOFT
                R.id.btnAnimCinematic -> AnimationProfile.CINEMATIC
                else -> AnimationProfile.ULTRA
            }

            AnimationPreferences.setProfile(requireContext(), selectedProfile)
            Toast.makeText(
                requireContext(),
                getString(R.string.settings_animation_profile_toast, selectedProfile.name),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun setupWearSettingsSection() {
        binding.radioAlertType.check(R.id.rbAlertBoth)
        binding.switchNotifications.isChecked = true

        binding.btnSaveWearSettings.setOnClickListener {
            saveWearSettings()
        }
    }

    private fun loadWearSettings() {
        val userId = sessionManager.getUserId()
        if (userId.isNullOrBlank()) {
            return
        }

        viewLifecycleOwner.lifecycleScope.launch {
            val settings = withContext(Dispatchers.IO) {
                settingsRepository.obtenerSettings(userId)
            } ?: Settings(userId)

            lastLoadedSettings = settings
            bindWearSettings(settings)
        }
    }

    private fun bindWearSettings(settings: Settings) {
        binding.etSensitivity.setText(settings.sensibilidad_fatiga.toString())
        binding.etHrHigh.setText(settings.umbral_hr_alto.toString())
        binding.etHrCritical.setText(settings.umbral_hr_critico.toString())
        binding.etHrLow.setText(settings.umbral_hr_bajo.toString())

        binding.switchNotifications.isChecked = settings.notificaciones_habilitadas

        val alertRadioId = when (settings.tipo_alertas.lowercase()) {
            "visual" -> R.id.rbAlertVisual
            "sonora" -> R.id.rbAlertSound
            "vibracion" -> R.id.rbAlertVibration
            else -> R.id.rbAlertBoth
        }
        binding.radioAlertType.check(alertRadioId)
    }

    private fun saveWearSettings() {
        val userId = sessionManager.getUserId()
        if (userId.isNullOrBlank()) {
            Toast.makeText(requireContext(), getString(R.string.settings_wear_requires_user), Toast.LENGTH_SHORT).show()
            return
        }

        val settings = collectWearSettings() ?: return

        viewLifecycleOwner.lifecycleScope.launch {
            binding.btnSaveWearSettings.isEnabled = false
            try {
                val saved = withContext(Dispatchers.IO) {
                    settingsRepository.actualizarSettings(
                        userId = userId,
                        sensibilidad = settings.sensitivity,
                        tipoAlertas = settings.alertType,
                        modoMonitor = settings.monitorMode,
                        intervalo = settings.monitorInterval,
                        umbralHrAlto = settings.hrHigh,
                        umbralHrCritico = settings.hrCritical,
                        umbralHrBajo = settings.hrLow,
                        umbralMovimiento = settings.movementThreshold,
                        duracionAlerta = settings.alertDuration,
                        notificacionesHabilitadas = settings.notificationsEnabled,
                        alertaHrAltaHabilitada = settings.highHrEnabled,
                        alertaHrBajaHabilitada = settings.lowHrEnabled,
                        deteccionCaidasHabilitada = settings.fallDetectionEnabled,
                        vibracionHabilitada = settings.vibrationEnabled
                    )
                }

                if (!saved) {
                    Toast.makeText(requireContext(), getString(R.string.settings_wear_save_error), Toast.LENGTH_SHORT).show()
                    return@launch
                }

                val synced = PhoneDataSender(requireContext()).syncUserSettings(
                    sensitivity = settings.sensitivity,
                    alertType = settings.alertType,
                    monitorMode = settings.monitorMode,
                    hrHigh = settings.hrHigh,
                    hrCritical = settings.hrCritical,
                    hrLow = settings.hrLow,
                    movementThreshold = settings.movementThreshold,
                    monitorInterval = settings.monitorInterval,
                    alertDuration = settings.alertDuration,
                    notificationsEnabled = settings.notificationsEnabled,
                    highHrEnabled = settings.highHrEnabled,
                    lowHrEnabled = settings.lowHrEnabled,
                    fallDetectionEnabled = settings.fallDetectionEnabled,
                    vibrationEnabled = settings.vibrationEnabled
                )

                val messageRes = if (synced) {
                    R.string.settings_wear_saved
                } else {
                    R.string.settings_wear_saved_pending
                }
                Toast.makeText(requireContext(), getString(messageRes), Toast.LENGTH_SHORT).show()

                settingsRemoteRepository.updateSettings(
                    com.roxana.app.data.remote.SettingsDto(
                        sensibilidad_fatiga = settings.sensitivity,
                        tipo_alertas = settings.alertType,
                        modo_monitor = settings.monitorMode,
                        intervalo_monitoreo = settings.monitorInterval,
                        umbral_hr_alto = settings.hrHigh,
                        umbral_hr_critico = settings.hrCritical,
                        umbral_hr_bajo = settings.hrLow,
                        umbral_movimiento = settings.movementThreshold,
                        duracion_alerta = settings.alertDuration,
                        notificaciones_habilitadas = settings.notificationsEnabled,
                        alerta_hr_alta_habilitada = settings.highHrEnabled,
                        alerta_hr_baja_habilitada = settings.lowHrEnabled,
                        deteccion_caidas_habilitada = settings.fallDetectionEnabled,
                        vibracion_habilitada = settings.vibrationEnabled,
                        fecha_actualizacion = System.currentTimeMillis()
                    )
                )
            } catch (_: Exception) {
                Toast.makeText(requireContext(), getString(R.string.settings_wear_save_error), Toast.LENGTH_SHORT).show()
            } finally {
                if (_binding != null) {
                    binding.btnSaveWearSettings.isEnabled = true
                }
            }
        }
    }

    private fun collectWearSettings(): WearSettingsForm? {
        val sensitivity = binding.etSensitivity.text?.toString()?.trim()?.toIntOrNull()
        val hrHigh = binding.etHrHigh.text?.toString()?.trim()?.toIntOrNull()
        val hrCritical = binding.etHrCritical.text?.toString()?.trim()?.toIntOrNull()
        val hrLow = binding.etHrLow.text?.toString()?.trim()?.toIntOrNull()
        val fallbackSettings = lastLoadedSettings ?: Settings(sessionManager.getUserId() ?: "")
        val movementThreshold = fallbackSettings.umbral_movimiento
        val monitorInterval = fallbackSettings.intervalo_monitoreo
        val alertDuration = fallbackSettings.duracion_alerta

        val alertType = when (binding.radioAlertType.checkedRadioButtonId) {
            R.id.rbAlertVisual -> "visual"
            R.id.rbAlertSound -> "sonora"
            R.id.rbAlertVibration -> "vibracion"
            else -> "ambas"
        }

        val monitorMode = fallbackSettings.modo_monitor

        if (sensitivity == null || hrHigh == null || hrCritical == null || hrLow == null) {
            Toast.makeText(requireContext(), getString(R.string.settings_wear_invalid_values), Toast.LENGTH_SHORT).show()
            return null
        }

        if (sensitivity !in 1..5 || hrHigh <= hrLow || hrCritical <= hrHigh) {
            Toast.makeText(requireContext(), getString(R.string.settings_wear_invalid_values), Toast.LENGTH_SHORT).show()
            return null
        }

        return WearSettingsForm(
            sensitivity = sensitivity,
            alertType = alertType,
            monitorMode = monitorMode,
            hrHigh = hrHigh,
            hrCritical = hrCritical,
            hrLow = hrLow,
            movementThreshold = movementThreshold,
            monitorInterval = monitorInterval,
            alertDuration = alertDuration,
            notificationsEnabled = binding.switchNotifications.isChecked,
            highHrEnabled = fallbackSettings.alerta_hr_alta_habilitada,
            lowHrEnabled = fallbackSettings.alerta_hr_baja_habilitada,
            fallDetectionEnabled = fallbackSettings.deteccion_caidas_habilitada,
            vibrationEnabled = fallbackSettings.vibracion_habilitada
        )
    }
    
    private fun setupLogoutButton() {
        binding.btnLogout.setOnClickListener {
            FirebaseAuth.getInstance().signOut()
            sessionManager.clearSession()
            
            goToLogin()
        }
    }

    private fun goToLogin() {
        val activity = activity ?: return
        startActivity(Intent(activity, LoginActivity::class.java))
        activity.finish()
        activity.applyCloseTransition()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private data class WearSettingsForm(
        val sensitivity: Int,
        val alertType: String,
        val monitorMode: String,
        val hrHigh: Int,
        val hrCritical: Int,
        val hrLow: Int,
        val movementThreshold: Float,
        val monitorInterval: Int,
        val alertDuration: Int,
        val notificationsEnabled: Boolean,
        val highHrEnabled: Boolean,
        val lowHrEnabled: Boolean,
        val fallDetectionEnabled: Boolean,
        val vibrationEnabled: Boolean
    )
}