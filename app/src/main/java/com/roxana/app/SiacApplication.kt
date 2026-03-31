package com.roxana.app

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.appcompat.app.AppCompatDelegate
import com.roxana.app.data.database.RealmConfig

/**
 * Clase Application personalizada para SIAC.
 *
 * Esta clase se instancia automáticamente cuando tu aplicación arranca,
 * ANTES de cualquier Activity. Es el lugar perfecto para inicializar
 * recursos y bibliotecas que necesita toda la aplicación.
 *
 * En nuestro caso, la usamos principalmente para inicializar Realm
 * (la base de datos) una sola vez al inicio de la aplicación.
 *
 * IMPORTANTE: Para que Android use esta clase, debes declararla en el
 * AndroidManifest.xml con el atributo android:name en la etiqueta <application>
 */
class SiacApplication : Application() {

    private val TAG = "SiacApplication"

    /**
     * Este método se llama cuando la aplicación se crea por primera vez.
     * Es lo primero que se ejecuta cuando el usuario abre tu app.
     *
     * Aquí inicializamos todo lo que necesita estar listo antes de
     * que el usuario vea cualquier pantalla.
     */
    override fun onCreate() {
        super.onCreate()

        Log.d(TAG, "Iniciando aplicación SIAC...")

        // Inicializar Google Places SDK (evita crash en AutocompleteActivity)
        try {
            val apiKey = com.roxana.app.BuildConfig.MAPS_API_KEY
            val context = applicationContext
            val clazz = Class.forName("com.google.android.libraries.places.api.Places")
            val isInitializedMethod = clazz.getMethod("isInitialized")
            val initializeMethod = clazz.getMethod("initialize", Context::class.java, String::class.java)
            val initialized = isInitializedMethod.invoke(null) as Boolean
            if (!initialized) {
                initializeMethod.invoke(null, context, apiKey)
                Log.d(TAG, "Google Places inicializado correctamente")
            } else {
                Log.d(TAG, "Google Places ya estaba inicializado")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error inicializando Google Places: ${e.message}")
        }

        // Aplicar modo oscuro según preferencias guardadas
        applyDarkModePreference()

        // Inicializamos Realm (la base de datos)
        val realmInicializado = RealmConfig.initialize(this)

        if (realmInicializado) {
            Log.d(TAG, "Base de datos Realm inicializada correctamente")

            // Mostramos estadísticas de la base de datos (útil para debugging)
            val stats = RealmConfig.getDatabaseStats()
            Log.d(TAG, "Estadísticas de BD: $stats")

        } else {
            Log.e(TAG, "ERROR: No se pudo inicializar Realm")
            // En una app de producción, aquí podrías mostrar un mensaje de error
            // al usuario y cerrar la app gracefully, porque sin base de datos
            // la aplicación no puede funcionar.
        }

        // Aquí podrías inicializar otras cosas si las necesitas en el futuro:
        // - Analytics (Firebase Analytics, etc.)
        // - Crash reporting (Crashlytics)
        // - Servicios de notificaciones push
        // - Etc.

        Log.d(TAG, "Aplicación SIAC lista")
    }
    
    /**
     * Aplica el modo oscuro según las preferencias guardadas del usuario
     */
    private fun applyDarkModePreference() {
        val prefs = getSharedPreferences("settings", Context.MODE_PRIVATE)
        val isDarkMode = prefs.getBoolean("dark_mode", false)
        
        if (isDarkMode) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
        } else {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
        }
        
        Log.d(TAG, "Modo oscuro: ${if (isDarkMode) "Activado" else "Desactivado"}")
    }

    /**
     * Este método se llama cuando el sistema necesita liberar memoria
     * y tu aplicación está en segundo plano.
     *
     * Aquí no necesitas hacer nada especial para Realm porque maneja
     * automáticamente su memoria. Pero si en el futuro usas otros
     * recursos pesados (imágenes grandes, cachés, etc.), este sería
     * el lugar para liberarlos temporalmente.
     */
    override fun onLowMemory() {
        super.onLowMemory()
        Log.w(TAG, "Memoria baja detectada - Sistema solicitando liberar recursos")
    }

    /**
     * Este método se llama cuando la aplicación se está terminando completamente.
     *
     * Normalmente no necesitas cerrar Realm aquí porque Android maneja
     * automáticamente la limpieza de recursos al terminar la app.
     * Pero lo incluimos por completitud.
     */
    override fun onTerminate() {
        super.onTerminate()
        Log.d(TAG, "Aplicación terminando")

        // Nota: onTerminate() solo se llama en el emulador, no en dispositivos reales.
        // En dispositivos reales, Android puede matar el proceso sin avisar.
        // Por eso no debes depender de este método para guardar datos críticos.
    }
}