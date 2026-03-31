package com.roxana.app.data.database

import android.content.Context
import android.util.Log
import io.realm.kotlin.Realm
import io.realm.kotlin.RealmConfiguration
import com.roxana.app.data.models.*

/**
 * Configuración centralizada de Realm para la aplicación SIAC.
 * Conecta con MongoDB Atlas para sincronización en la nube.
 */
object RealmConfig {

    private const val TAG = "RealmConfig"

    /**
     * Conexión string de MongoDB Atlas
     */
    const val MONGODB_URI = "mongodb+srv://Cesar2004:Omar2004@sensordht11.c6kijxx.mongodb.net/?appName=SensorDHT11"
    const val DATABASE_NAME = "siac2"
    const val COLLECTION_NAME = "user"

    /**
     * Instancia única de Realm que se comparte en toda la aplicación.
     */
    private var realmInstance: Realm? = null

    /**
     * Nombre del archivo de base de datos local.
     */
    private const val REALM_DB_NAME = "siac.realm"

    /**
     * Versión del esquema de la base de datos.
     */
    private const val SCHEMA_VERSION = 2L

    /**
     * Inicializa Realm con conexión a MongoDB Atlas.
     *
     * Usa modo local (offline-first) para funcionar sin conexión.
     *
     * @param context Contexto de la aplicación
     * @return true si se inicializó correctamente, false si hubo algún error
     */
    fun initialize(context: Context): Boolean {
        return try {
            // Si ya está inicializado, no hacemos nada
            if (realmInstance != null) {
                Log.d(TAG, "Realm ya estaba inicializado")
                return true
            }

            Log.d(TAG, "Inicializando Realm en modo local...")

            // Configuramos Realm en modo LOCAL (sin sincronización por ahora)
            val config = RealmConfiguration.Builder(
                schema = setOf(
                    User::class,
                    Settings::class,
                    EmergencyContact::class,
                    MedicalData::class,
                    Event::class
                )
            )
                .name(REALM_DB_NAME)
                .schemaVersion(SCHEMA_VERSION)
                .deleteRealmIfMigrationNeeded() // Para desarrollo
                .build()

            // Abrimos Realm con esta configuración
            realmInstance = Realm.open(config)

            Log.d(TAG, "Realm inicializado exitosamente en modo local")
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