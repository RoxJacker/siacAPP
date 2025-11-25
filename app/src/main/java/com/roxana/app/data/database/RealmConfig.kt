package com.roxana.app.data.database

import android.content.Context
import android.util.Log
import io.realm.kotlin.Realm
import io.realm.kotlin.RealmConfiguration
import com.roxana.app.data.models.*

/**
 * Configuración centralizada de Realm para la aplicación SIAC.
 *
 * Esta clase es un singleton (solo existe una instancia) que se encarga de
 * inicializar y proporcionar acceso a la base de datos Realm local.
 *
 * Realm trabaja con dos capas:
 * 1. Base de datos local en el dispositivo (funciona sin internet)
 * 2. Sincronización con MongoDB Atlas (cuando hay conexión)
 *
 * Para un prototipo universitario, vamos a usar solo la capa local de Realm
 * sin sincronización automática. Esto simplifica la configuración y es más
 * que suficiente para demostrar todas las funcionalidades. Los datos se guardan
 * localmente y puedes implementar manualmente la sincronización con Atlas
 * mediante llamadas HTTP cuando sea necesario.
 */
object RealmConfig {

    private const val TAG = "RealmConfig"

    /**
     * Instancia única de Realm que se comparte en toda la aplicación.
     * Esta variable se inicializa la primera vez que se llama a initialize()
     * y luego se reutiliza en todas las operaciones de base de datos.
     */
    private var realmInstance: Realm? = null

    /**
     * Nombre del archivo de base de datos local.
     * Realm guarda los datos en un archivo en el almacenamiento interno
     * del dispositivo. Este archivo está encriptado por defecto para seguridad.
     */
    private const val REALM_DB_NAME = "siac.realm"

    /**
     * Versión del esquema de la base de datos.
     * Si cambias la estructura de tus modelos (agregas o quitas campos),
     * debes incrementar este número. Realm detectará el cambio y manejará
     * la migración automáticamente para esquemas simples.
     *
     * Para un prototipo, probablemente no necesitarás cambiar esto.
     */
    private const val SCHEMA_VERSION = 1L

    /**
     * Inicializa Realm con la configuración necesaria.
     *
     * Esta función debe llamarse UNA SOLA VEZ al inicio de tu aplicación,
     * típicamente en el método onCreate() de tu clase Application o en
     * la primera Activity que se ejecuta (probablemente LoginActivity).
     *
     * @param context Contexto de la aplicación para acceder a recursos del sistema
     * @return true si se inicializó correctamente, false si hubo algún error
     */
    fun initialize(context: Context): Boolean {
        return try {
            // Si ya está inicializado, no hacemos nada
            if (realmInstance != null) {
                Log.d(TAG, "Realm ya estaba inicializado")
                return true
            }

            Log.d(TAG, "Inicializando Realm...")

            // Configuramos Realm especificando qué modelos de datos vamos a usar
            val config = RealmConfiguration.Builder(
                schema = setOf(
                    User::class,
                    Settings::class,
                    EmergencyContact::class,
                    MedicalData::class,
                    Event::class
                )
            )
                .name(REALM_DB_NAME) // Nombre del archivo de base de datos
                .schemaVersion(SCHEMA_VERSION) // Versión del esquema
                .deleteRealmIfMigrationNeeded() // Para desarrollo: si hay conflicto, borra y recrea
                // IMPORTANTE: En producción quitarías deleteRealmIfMigrationNeeded() y
                // escribirías lógica de migración apropiada para no perder datos de usuarios
                .build()

            // Abrimos Realm con esta configuración
            realmInstance = Realm.open(config)

            Log.d(TAG, "Realm inicializado exitosamente")
            Log.d(TAG, "Ruta de la base de datos: ${realmInstance?.configuration?.path}")

            true

        } catch (e: Exception) {
            Log.e(TAG, "Error al inicializar Realm: ${e.message}", e)
            false
        }
    }

    /**
     * Obtiene la instancia de Realm para realizar operaciones de base de datos.
     *
     * Esta función debe usarse cada vez que necesites leer o escribir datos.
     * Ejemplo de uso:
     *
     * val realm = RealmConfig.getRealm()
     * realm.write {
     *     // Operaciones de escritura aquí
     * }
     *
     * @return La instancia de Realm, o null si no se ha inicializado
     * @throws IllegalStateException si intentas usarlo sin inicializar primero
     */
    fun getRealm(): Realm {
        return realmInstance ?: throw IllegalStateException(
            "Realm no está inicializado. Debes llamar a RealmConfig.initialize() " +
                    "primero, típicamente en onCreate() de tu Application o primera Activity."
        )
    }

    /**
     * Verifica si Realm está inicializado y listo para usar.
     *
     * Es una buena práctica verificar esto antes de intentar operaciones
     * de base de datos, especialmente en Activities que pueden iniciarse
     * de formas inesperadas.
     *
     * @return true si Realm está listo, false si necesita inicializarse
     */
    fun isInitialized(): Boolean {
        return realmInstance != null && !realmInstance!!.isClosed()
    }

    /**
     * Cierra la conexión a Realm.
     *
     * Típicamente NO necesitas llamar a esta función en una aplicación móvil normal
     * porque Realm debe permanecer abierto durante toda la vida de la app.
     *
     * Solo úsala en situaciones especiales como:
     * - Tests unitarios que necesitan limpiar el estado
     * - Cuando el usuario cierra sesión y quieres limpiar completamente los datos
     *
     * IMPORTANTE: Después de llamar a close(), necesitarás llamar a initialize()
     * nuevamente antes de poder usar Realm otra vez.
     */
    fun close() {
        try {
            realmInstance?.close()
            realmInstance = null
            Log.d(TAG, "Realm cerrado correctamente")
        } catch (e: Exception) {
            Log.e(TAG, "Error al cerrar Realm: ${e.message}", e)
        }
    }

    /**
     * Borra completamente la base de datos local.
     *
     * CUIDADO: Esta función elimina TODOS los datos locales sin posibilidad
     * de recuperación. Solo úsala cuando realmente quieras hacer una limpieza
     * total, como cuando un usuario elimina su cuenta o durante desarrollo
     * cuando quieres empezar desde cero.
     *
     * Después de llamar a esta función, necesitarás llamar a initialize()
     * nuevamente para crear una base de datos fresca.
     */
    fun deleteDatabase(context: Context) {
        try {
            Log.w(TAG, "Eliminando base de datos Realm...")

            // Primero cerramos Realm si está abierto
            close()

            // Luego eliminamos el archivo de base de datos
            Realm.deleteRealm(
                RealmConfiguration.Builder(
                    schema = setOf(
                        User::class,
                        Settings::class,
                        EmergencyContact::class,
                        MedicalData::class,
                        Event::class
                    )
                )
                    .name(REALM_DB_NAME)
                    .build()
            )

            Log.d(TAG, "Base de datos eliminada correctamente")

        } catch (e: Exception) {
            Log.e(TAG, "Error al eliminar base de datos: ${e.message}", e)
        }
    }

    /**
     * Obtiene información útil sobre el estado de la base de datos.
     * Útil para debugging y para mostrar estadísticas al usuario.
     *
     * @return Map con información como número de usuarios, eventos, etc.
     */
    fun getDatabaseStats(): Map<String, Any> {
        return try {
            val realm = getRealm()

            mapOf(
                "inicializado" to isInitialized(),
                "ruta" to (realm.configuration.path ?: "desconocida"),
                "version_esquema" to realm.configuration.schemaVersion,
                "usuarios" to realm.query(User::class).count().find(),
                "eventos" to realm.query(Event::class).count().find(),
                "contactos" to realm.query(EmergencyContact::class).count().find()
            )

        } catch (e: Exception) {
            Log.e(TAG, "Error obteniendo estadísticas: ${e.message}", e)
            mapOf("error" to e.message.toString())
        }
    }
}