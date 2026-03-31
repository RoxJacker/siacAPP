package com.roxana.app.utils

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat

/**
 * Ayudante para solicitar permisos de sensores y ubicacion en Wear OS.
 */
class HealthPermissionsHelper(private val activity: ComponentActivity) {

    private val permissionsLauncher: ActivityResultLauncher<Array<String>> =
        activity.registerForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { permissions ->
            onPermissionsResult?.invoke(permissions.all { it.value })
        }

    private var onPermissionsResult: ((Boolean) -> Unit)? = null

    /**
     * Verifica si todos los permisos necesarios están otorgados.
     */
    fun hasPermissions(): Boolean {
        return REQUIRED_PERMISSIONS.all { permission ->
            ContextCompat.checkSelfPermission(
                activity,
                permission
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    /**
     * Solicita los permisos necesarios.
     */
    fun requestPermissions(onResult: (Boolean) -> Unit) {
        onPermissionsResult = onResult
        permissionsLauncher.launch(REQUIRED_PERMISSIONS)
    }

    companion object {
        private val REQUIRED_PERMISSIONS = arrayOf(
            Manifest.permission.BODY_SENSORS,
            Manifest.permission.ACTIVITY_RECOGNITION,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
    }
}