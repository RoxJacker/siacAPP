package com.roxana.app.ui.dashboard

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import com.roxana.app.ui.BaseActivity
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.roxana.app.R
import com.roxana.app.data.repository.SensorDataRepository
import com.roxana.app.databinding.ActivityDashboardBinding
import com.roxana.app.ui.animation.AnimationPreferences
import com.roxana.app.ui.animation.playScreenEnterAnimation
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
class DashboardActivity : BaseActivity() {

    private lateinit var binding: ActivityDashboardBinding
    private var currentFragment: Fragment? = null
    private var currentTabIndex = 0
    private lateinit var sensorDataRepository: SensorDataRepository
    private val smsPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            Toast.makeText(
                this,
                getString(R.string.dashboard_sms_permission_required),
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private val callPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            Toast.makeText(
                this,
                "Se requiere permiso de llamadas para emergencias.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Habilitar transiciones de contenido
        window.allowEnterTransitionOverlap = true
        window.allowReturnTransitionOverlap = true
        
        binding = ActivityDashboardBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.playScreenEnterAnimation()

        // Inicializar repositorio de datos de sensores
        sensorDataRepository = SensorDataRepository(this)
        
        // Iniciar monitoreo de datos del reloj
        sensorDataRepository.startMonitoring("user_watch", lifecycleScope)

        requestSmsPermissionIfNeeded()
        requestCallPermissionIfNeeded()

        // Cargar fragment inicial con animación
        if (savedInstanceState == null) {
            loadFragment(HomeFragment(), false)
        }

        setupBottomNavigation()
    }

    private fun setupBottomNavigation() {
        binding.bottomNavigation.setOnItemSelectedListener { item ->
            val pair: Pair<Fragment, Int> = when (item.itemId) {
                R.id.nav_home -> Pair(HomeFragment(), 0)
                R.id.nav_map -> Pair(MapFragment(), 1)
                R.id.nav_settings -> Pair(SettingsFragment(), 2)
                R.id.nav_profile -> Pair(ProfileFragment(), 3)
                R.id.nav_history -> Pair(HistoryFragment(), 4)
                else -> Pair(HomeFragment(), 0)
            }

            val fragment = pair.first
            val targetIndex = pair.second

            // Solo cargar si es diferente al fragment actual
            if (currentFragment?.javaClass != fragment.javaClass) {
                val isForward = targetIndex > currentTabIndex
                loadFragment(fragment, true, isForward)
                currentTabIndex = targetIndex
            }
            true
        }
    }

    private fun requestSmsPermissionIfNeeded() {
        if (checkSelfPermission(Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) {
            smsPermissionLauncher.launch(Manifest.permission.SEND_SMS)
        }
    }

    private fun requestCallPermissionIfNeeded() {
        if (checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) {
            callPermissionLauncher.launch(Manifest.permission.CALL_PHONE)
        }
    }

    /**
     * Carga un fragment con animaciones suaves
     * @param fragment Fragment a cargar
     * @param animate Si debe aplicar animaciones de transición
     */
    private fun loadFragment(fragment: Fragment, animate: Boolean, isForward: Boolean = true) {
        val transaction = supportFragmentManager.beginTransaction()

        // Aplicar animaciones personalizadas
        if (animate) {
            val transition = AnimationPreferences.fragmentTransition(this, isForward)
            transaction.setCustomAnimations(
                transition[0],
                transition[1],
                transition[2],
                transition[3]
            )
        }

        transaction
            .replace(R.id.fragmentContainer, fragment)
            .commit()

        currentFragment = fragment
    }

    // No cerrar sensorDataRepository aquí para evitar cierre de Realm inesperado
    // override fun onDestroy() {
    //     super.onDestroy()
    //     sensorDataRepository.close()
    // }
}