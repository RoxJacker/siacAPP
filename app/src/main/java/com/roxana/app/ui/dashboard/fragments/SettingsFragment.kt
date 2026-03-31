package com.roxana.app.ui.dashboard.fragments

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatDelegate
import androidx.fragment.app.Fragment
import com.roxana.app.R
import com.roxana.app.ui.animation.AnimationPreferences
import com.roxana.app.ui.animation.AnimationProfile
import com.roxana.app.ui.animation.applyCloseTransition
import com.roxana.app.databinding.FragmentSettingsBinding
import com.roxana.app.ui.animation.playScreenEnterAnimation

class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.root.playScreenEnterAnimation()
        
        setupDarkModeSwitch()
        setupAnimationProfileSelector()
        setupLogoutButton()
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
    
    private fun setupLogoutButton() {
        binding.btnLogout.setOnClickListener {
            // Cerrar sesión
            val prefs = requireActivity().getSharedPreferences("session", Context.MODE_PRIVATE)
            prefs.edit().clear().apply()
            
            // Volver a login
            requireActivity().finish()
            requireActivity().applyCloseTransition()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}