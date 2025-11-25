package com.roxana.app.data.repository

import android.util.Log
import com.roxana.app.data.database.RealmConfig
import com.roxana.app.data.models.*
import io.realm.kotlin.ext.query
import org.mongodb.kbson.ObjectId
import java.security.MessageDigest

/**
 * Repositorio para operaciones relacionadas con usuarios.
 *
 * Esta clase actúa como intermediario entre tus Activities/ViewModels y la
 * base de datos Realm local. Proporciona funciones simples y claras para todas las
 * operaciones relacionadas con usuarios: registro, login, actualización, etc.
 *
 * Todos los datos se guardan de forma local en el dispositivo usando Realm,
 * lo cual proporciona una base de datos rápida, segura y confiable sin necesidad
 * de conexión a internet. Esto es perfecto para un prototipo universitario porque
 * elimina dependencias externas y garantiza que tu demostración funcionará
 * independientemente de la conectividad de red.
 *
 * Beneficios de usar Realm local:
 * - Funciona completamente offline
 * - Datos encriptados y seguros en el dispositivo
 * - Acceso extremadamente rápido (sin latencia de red)
 * - No requiere configuración de servicios en la nube
 * - Más fácil de debuggear y entender
 */
class UserRepository {

    private val TAG = "UserRepository"
    private val realm = RealmConfig.getRealm()

    /**
     * Registra un nuevo usuario en el sistema.
     *
     * Esta función crea un usuario nuevo con todos sus documentos relacionados:
     * - El usuario en la colección users
     * - Su configuración inicial en settings con valores por defecto razonables
     * - Su documento vacío de datos médicos que el usuario llenará después
     *
     * El proceso de registro verifica primero que el correo electrónico no esté
     * ya registrado, lo cual previene duplicados. Luego hashea la contraseña usando
     * SHA-256 para nunca guardar contraseñas en texto plano, que es una práctica
     * fundamental de seguridad. Finalmente crea todos los documentos relacionados
     * en una sola transacción atómica, lo cual garantiza consistencia de datos.
     *
     * @param nombre Nombre de pila del usuario
     * @param apellido Apellido(s) del usuario
     * @param correo Email del usuario que será usado para iniciar sesión
     * @param password Contraseña en texto plano que será hasheada antes de guardar
     * @param zonaHoraria Zona horaria del usuario (por defecto Ciudad de México)
     * @return El usuario recién creado si tuvo éxito, null si el correo ya existe
     */
    suspend fun registrarUsuario(
        nombre: String,
        apellido: String,
        correo: String,
        password: String,
        zonaHoraria: String = "America/Mexico_City"
    ): User? {
        return try {
            // Normalizamos el correo a minúsculas para garantizar unicidad
            // independientemente de cómo el usuario lo escriba
            val correoNormalizado = correo.lowercase().trim()

            // Verificamos que el correo no esté ya registrado
            val usuarioExistente = obtenerUsuarioPorCorreo(correoNormalizado)
            if (usuarioExistente != null) {
                Log.w(TAG, "El correo $correoNormalizado ya está registrado")
                return null
            }

            // Hasheamos la contraseña para nunca guardarla en texto plano
            // Esto protege al usuario incluso si alguien accede a la base de datos
            val passwordHash = hashPassword(password)

            // Creamos el nuevo usuario con todos sus datos
            val nuevoUsuario = User(
                nombre = nombre.trim(),
                apellido = apellido.trim(),
                correo = correoNormalizado,
                passwordHash = passwordHash,
                zonaHoraria = zonaHoraria
            )

            // Guardamos el usuario en Realm dentro de una transacción
            // Las transacciones garantizan que todo se guarda correctamente o nada se guarda
            realm.write {
                // Guardamos el usuario en la base de datos
                val usuarioGuardado = copyToRealm(nuevoUsuario)

                // Creamos también la configuración inicial del usuario
                // con valores por defecto razonables para el sistema de detección
                val settings = Settings(usuarioGuardado._id.toHexString())
                copyToRealm(settings)

                // Creamos el documento vacío de datos médicos
                // El usuario lo llenará después desde la pantalla correspondiente
                val medicalData = MedicalData(usuarioGuardado._id.toHexString())
                copyToRealm(medicalData)

                Log.d(TAG, "Usuario registrado exitosamente: ${usuarioGuardado.correo}")
            }

            // Retornamos el usuario recién creado para que la Activity
            // pueda usarlo inmediatamente si es necesario
            nuevoUsuario

        } catch (e: Exception) {
            Log.e(TAG, "Error al registrar usuario: ${e.message}", e)
            null
        }
    }

    /**
     * Inicia sesión verificando el correo y contraseña del usuario.
     *
     * Esta función implementa el flujo completo de autenticación. Primero busca
     * el usuario en la base de datos local por su correo electrónico. Si el usuario
     * no existe, retorna null inmediatamente. Si existe, verifica que la contraseña
     * sea correcta comparando el hash de la contraseña ingresada con el hash guardado.
     * También verifica que la cuenta esté en estado activo y no suspendida o eliminada.
     * Finalmente, si todo es correcto, actualiza la fecha de última sesión para
     * llevar registro de la actividad del usuario.
     *
     * @param correo Email del usuario
     * @param password Contraseña en texto plano
     * @return El usuario si las credenciales son correctas, null si son incorrectas o la cuenta no está activa
     */
    suspend fun iniciarSesion(correo: String, password: String): User? {
        return try {
            val correoNormalizado = correo.lowercase().trim()

            // Buscamos el usuario por correo en la base de datos local
            val usuario = obtenerUsuarioPorCorreo(correoNormalizado)

            if (usuario == null) {
                Log.w(TAG, "Usuario no encontrado: $correoNormalizado")
                return null
            }

            // Verificamos que la contraseña sea correcta
            // Hasheamos la contraseña ingresada y la comparamos con el hash guardado
            val passwordHash = hashPassword(password)
            if (usuario.password_hash != passwordHash) {
                Log.w(TAG, "Contraseña incorrecta para: $correoNormalizado")
                return null
            }

            // Verificamos que la cuenta esté activa
            // Si la cuenta está suspendida o eliminada, no permitimos el acceso
            if (!usuario.estaActiva()) {
                Log.w(TAG, "La cuenta está ${usuario.estado_cuenta}: $correoNormalizado")
                return null
            }

            // Actualizamos la fecha de última sesión
            // Esto nos permite llevar registro de cuándo fue la última vez
            // que cada usuario usó la aplicación
            realm.write {
                val usuarioActualizable = query<User>("_id == $0", usuario._id)
                    .first()
                    .find()

                usuarioActualizable?.ultima_sesion = System.currentTimeMillis()
            }

            Log.d(TAG, "Inicio de sesión exitoso: $correoNormalizado")
            usuario

        } catch (e: Exception) {
            Log.e(TAG, "Error al iniciar sesión: ${e.message}", e)
            null
        }
    }

    /**
     * Obtiene un usuario por su correo electrónico.
     *
     * Esta es una función de lectura simple que busca en Realm local un usuario
     * que tenga exactamente el correo especificado. El correo se normaliza a
     * minúsculas antes de buscar para garantizar que la búsqueda funcione
     * independientemente de cómo el usuario escriba su email.
     *
     * @param correo Email del usuario (será normalizado a minúsculas automáticamente)
     * @return El usuario si existe, null si no se encuentra
     */
    fun obtenerUsuarioPorCorreo(correo: String): User? {
        return try {
            val correoNormalizado = correo.lowercase().trim()

            // Usamos la sintaxis de query de Realm que es muy similar a SQL
            // "correo == $0" significa buscar donde el campo correo sea igual
            // al primer parámetro que pasamos (correoNormalizado)
            realm.query<User>("correo == $0", correoNormalizado)
                .first()
                .find()

        } catch (e: Exception) {
            Log.e(TAG, "Error al obtener usuario por correo: ${e.message}", e)
            null
        }
    }

    /**
     * Obtiene un usuario por su ID único.
     *
     * Esta función es útil cuando ya tienes el ID de un usuario guardado
     * localmente (por ejemplo en SharedPreferences después de un login exitoso)
     * y necesitas recuperar todos los datos del usuario.
     *
     * @param userId ID del usuario en formato String hexadecimal
     * @return El usuario si existe, null si no se encuentra
     */
    fun obtenerUsuarioPorId(userId: String): User? {
        return try {
            // Convertimos el String ID a un ObjectId que es el tipo que usa MongoDB/Realm
            val objectId = ObjectId(userId)

            realm.query<User>("_id == $0", objectId)
                .first()
                .find()

        } catch (e: Exception) {
            Log.e(TAG, "Error al obtener usuario por ID: ${e.message}", e)
            null
        }
    }

    /**
     * Vincula un dispositivo Wear OS a la cuenta del usuario.
     *
     * Esta función se llama cuando el usuario inicia sesión desde el Galaxy Watch 6.
     * Guarda el identificador único del dispositivo wearable para que podamos
     * enviarle datos específicamente a ese reloj mediante el Data Layer API que
     * ya configuramos anteriormente.
     *
     * El ID del dispositivo Wear se obtiene del Data Layer cuando los dispositivos
     * se emparejan y establecen comunicación por primera vez.
     *
     * @param userId ID del usuario que está vinculando el dispositivo
     * @param wearDeviceId ID único del dispositivo Wear OS obtenido del Data Layer
     * @return true si se vinculó exitosamente, false si hubo error
     */
    suspend fun vincularDispositivoWear(userId: String, wearDeviceId: String): Boolean {
        return try {
            val objectId = ObjectId(userId)

            realm.write {
                val usuario = query<User>("_id == $0", objectId)
                    .first()
                    .find()

                if (usuario != null) {
                    usuario.wear_device_id = wearDeviceId
                    Log.d(TAG, "Dispositivo Wear vinculado: $wearDeviceId")
                    true
                } else {
                    Log.w(TAG, "Usuario no encontrado para vincular dispositivo")
                    false
                }
            }

        } catch (e: Exception) {
            Log.e(TAG, "Error al vincular dispositivo: ${e.message}", e)
            false
        }
    }

    /**
     * Actualiza información básica del perfil del usuario.
     *
     * Esta función permite modificar el nombre, apellido o zona horaria del usuario
     * sin necesidad de actualizar todos los campos. Los parámetros son opcionales,
     * si pasas null en alguno significa que no quieres cambiar ese campo.
     *
     * @param userId ID del usuario a actualizar
     * @param nombre Nuevo nombre (null para no cambiar)
     * @param apellido Nuevo apellido (null para no cambiar)
     * @param zonaHoraria Nueva zona horaria (null para no cambiar)
     * @return true si se actualizó exitosamente
     */
    suspend fun actualizarPerfil(
        userId: String,
        nombre: String? = null,
        apellido: String? = null,
        zonaHoraria: String? = null
    ): Boolean {
        return try {
            val objectId = ObjectId(userId)

            realm.write {
                val usuario = query<User>("_id == $0", objectId)
                    .first()
                    .find()

                if (usuario != null) {
                    // Solo actualizamos los campos que no sean null
                    // El operador ?. (safe call) de Kotlin nos permite hacer esto elegantemente
                    nombre?.let { usuario.nombre = it.trim() }
                    apellido?.let { usuario.apellido = it.trim() }
                    zonaHoraria?.let { usuario.zona_horaria = it }

                    Log.d(TAG, "Perfil actualizado para: ${usuario.correo}")
                    true
                } else {
                    false
                }
            }

        } catch (e: Exception) {
            Log.e(TAG, "Error al actualizar perfil: ${e.message}", e)
            false
        }
    }

    /**
     * Cambia la contraseña del usuario.
     *
     * Por razones de seguridad, esta función requiere que el usuario proporcione
     * su contraseña actual antes de permitir establecer una nueva. Esto previene
     * que alguien que tenga acceso temporal al dispositivo desbloqueado pueda
     * cambiar la contraseña sin conocer la actual.
     *
     * @param userId ID del usuario
     * @param passwordActual Contraseña actual para verificación de identidad
     * @param passwordNueva Nueva contraseña que reemplazará a la actual
     * @return true si se cambió exitosamente, false si la contraseña actual es incorrecta
     */
    suspend fun cambiarPassword(
        userId: String,
        passwordActual: String,
        passwordNueva: String
    ): Boolean {
        return try {
            val objectId = ObjectId(userId)
            val usuario = obtenerUsuarioPorId(userId) ?: return false

            // Verificamos que la contraseña actual sea correcta
            // Esto es una medida de seguridad importante
            val hashActual = hashPassword(passwordActual)
            if (usuario.password_hash != hashActual) {
                Log.w(TAG, "Contraseña actual incorrecta")
                return false
            }

            // Hasheamos la nueva contraseña
            val hashNuevo = hashPassword(passwordNueva)

            realm.write {
                val usuarioActualizable = query<User>("_id == $0", objectId)
                    .first()
                    .find()

                if (usuarioActualizable != null) {
                    usuarioActualizable.password_hash = hashNuevo
                    Log.d(TAG, "Contraseña cambiada exitosamente")
                    true
                } else {
                    false
                }
            }

        } catch (e: Exception) {
            Log.e(TAG, "Error al cambiar contraseña: ${e.message}", e)
            false
        }
    }

    /**
     * Obtiene todos los usuarios registrados en el sistema.
     *
     * Esta función es útil principalmente para pantallas de administración
     * o para generar estadísticas sobre cuántos usuarios tiene tu aplicación.
     * Para un prototipo probablemente no la uses mucho, pero es bueno tenerla
     * disponible por si acaso necesitas debuggear algo.
     *
     * @return Lista de todos los usuarios registrados
     */
    fun obtenerTodosLosUsuarios(): List<User> {
        return try {
            // Query sin filtros retorna todos los documentos de ese tipo
            realm.query<User>().find()
        } catch (e: Exception) {
            Log.e(TAG, "Error al obtener todos los usuarios: ${e.message}", e)
            emptyList()
        }
    }

    /**
     * Hashea una contraseña usando SHA-256.
     *
     * Esta función toma una contraseña en texto plano y la convierte en un hash
     * irreversible. Un hash es como una huella digital de la contraseña: siempre
     * es la misma para la misma contraseña, pero no puedes reconstruir la contraseña
     * original a partir del hash.
     *
     * NOTA SOBRE SEGURIDAD:
     * Para un prototipo universitario, SHA-256 es suficiente y es simple de implementar.
     * En una aplicación de producción real que fueras a publicar, deberías usar
     * algoritmos especializados en contraseñas como BCrypt, Scrypt o Argon2 que son
     * mucho más seguros porque están diseñados específicamente para hacer que sea
     * extremadamente costoso computacionalmente intentar adivinar contraseñas mediante
     * fuerza bruta. Pero para efectos educativos y de demostración, SHA-256 cumple
     * perfectamente el propósito de mostrar buenas prácticas de no guardar contraseñas
     * en texto plano.
     *
     * @param password Contraseña en texto plano
     * @return Hash hexadecimal de la contraseña
     */
    private fun hashPassword(password: String): String {
        val bytes = password.toByteArray()
        val md = MessageDigest.getInstance("SHA-256")
        val digest = md.digest(bytes)
        return digest.fold("") { str, it -> str + "%02x".format(it) }
    }
}