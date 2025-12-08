package com.roxana.app.ui.dashboard

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.roxana.app.R
import com.roxana.app.data.repository.SensorDataRepository
import com.roxana.app.databinding.ActivityDashboardBinding
import com.roxana.app.ui.dashboard.fragments.*

/**
 * DashboardActivity - Actividad principal con navegación mejorada
 * 
 * Mejoras implementadas:
 * - Transiciones suaves entre fragmentos con animaciones personalizadas
 * - Estado guardado del fragment actual
 * - Animaciones de entrada/salida fluidas
 * - Monitoreo de datos de sensores desde el reloj
 */
class DashboardActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDashboardBinding
    private var currentFragment: Fragment? = null
    private lateinit var sensorDataRepository: SensorDataRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Habilitar transiciones de contenido
        window.allowEnterTransitionOverlap = true
        window.allowReturnTransitionOverlap = true
        
        binding = ActivityDashboardBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Inicializar repositorio de datos de sensores
        sensorDataRepository = SensorDataRepository(this)
        
        // Iniciar monitoreo de datos del reloj
        sensorDataRepository.startMonitoring("user_watch", lifecycleScope)

        // Cargar fragment inicial con animación
        if (savedInstanceState == null) {
            loadFragment(HomeFragment(), false)
        }

        setupBottomNavigation()
    }

    private fun setupBottomNavigation() {
        binding.bottomNavigation.setOnItemSelectedListener { item ->
            val fragment = when (item.itemId) {
                R.id.nav_home -> HomeFragment()
                R.id.nav_map -> MapFragment()
                R.id.nav_settings -> SettingsFragment()
                R.id.nav_profile -> ProfileFragment()
                R.id.nav_history -> HistoryFragment()
                else -> HomeFragment()
            }
            
            // Solo cargar si es diferente al fragment actual
            if (currentFragment?.javaClass != fragment.javaClass) {
                loadFragment(fragment, true)
            }
            true
        }
    }

    /**
     * Carga un fragment con animaciones suaves
     * @param fragment Fragment a cargar
     * @param animate Si debe aplicar animaciones de transición
     */
    private fun loadFragment(fragment: Fragment, animate: Boolean) {
        val transaction = supportFragmentManager.beginTransaction()
        
        // Aplicar animaciones personalizadas
        if (animate) {
            transaction.setCustomAnimations(
                R.anim.fade_in,      // enter
                R.anim.fade_out,     // exit
                R.anim.fade_in,      // popEnter
                R.anim.fade_out      // popExit
            )
        }
        
        transaction
            .replace(R.id.fragmentContainer, fragment)
            .commit()
        
        currentFragment = fragment
    }
    
    override fun onDestroy() {
        super.onDestroy()
        sensorDataRepository.close()
    }
}