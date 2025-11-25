package com.roxana.app.data.models

import io.realm.kotlin.types.RealmObject
import io.realm.kotlin.types.annotations.PrimaryKey
import org.mongodb.kbson.ObjectId

/**
 * Modelo de datos para los usuarios del sistema SIAC.
 * Representa la información de cuenta de cada persona que usa la aplicación.
 *
 * Esta clase mapea directamente a la colección "users" en MongoDB Atlas.
 * Cada instancia de esta clase representa un documento (usuario) en la base de datos.
 *
 * Nota sobre Realm: Todas las propiedades deben ser var (mutables) y tener
 * valores por defecto para que Realm pueda crear instancias vacías internamente.
 */
class User : RealmObject {

    /**
     * Identificador único del usuario generado automáticamente por MongoDB.
     * Este campo es la llave primaria y MongoDB garantiza que sea único globalmente.
     * No necesitas asignar este valor manualmente, se genera automáticamente al crear el usuario.
     */
    @PrimaryKey
    var _id: ObjectId = ObjectId()

    /**
     * Nombre de pila del usuario.
     * Se muestra en la interfaz y en las notificaciones.
     * Ejemplo: "Juan"
     */
    var nombre: String = ""

    /**
     * Apellido(s) del usuario.
     * Se combina con el nombre para mostrar el nombre completo cuando sea necesario.
     * Ejemplo: "García López"
     */
    var apellido: String = ""

    /**
     * Correo electrónico del usuario.
     * Se usa como identificador único para el login.
     * IMPORTANTE: Debe guardarse en minúsculas para evitar problemas de duplicados.
     * Debe tener un índice único en MongoDB para garantizar que no haya duplicados.
     * Ejemplo: "juan.garcia@email.com"
     */
    var correo: String = ""

    /**
     * Hash de la contraseña del usuario.
     * NUNCA guardamos la contraseña en texto plano por seguridad.
     * Este campo contiene la contraseña encriptada usando BCrypt.
     * Cuando el usuario intenta iniciar sesión, encriptamos la contraseña que ingresó
     * y la comparamos con este hash para verificar si es correcta.
     */
    var password_hash: String = ""

    /**
     * Fecha y hora en que el usuario se registró en el sistema.
     * Se establece automáticamente al crear la cuenta.
     * Formato: timestamp en milisegundos desde epoch (1 de enero de 1970).
     */
    var fecha_registro: Long = System.currentTimeMillis()

    /**
     * Fecha y hora del último inicio de sesión exitoso.
     * Se actualiza cada vez que el usuario hace login desde cualquier dispositivo
     * (teléfono o reloj). Útil para auditoría y para detectar cuentas inactivas.
     */
    var ultima_sesion: Long = System.currentTimeMillis()

    /**
     * Identificador único del dispositivo Wear OS vinculado a esta cuenta.
     * Se obtiene del Data Layer API cuando el usuario inicia sesión desde el Galaxy Watch 6.
     * Puede estar vacío si el usuario solo se ha registrado desde el teléfono
     * y aún no ha vinculado su reloj.
     * Este campo nos permite saber a qué reloj específico debemos enviar datos.
     */
    var wear_device_id: String = ""

    /**
     * Estado de la cuenta del usuario.
     * Valores posibles:
     * - "activo": Cuenta normal funcionando correctamente
     * - "suspendido": Cuenta temporalmente desactivada
     * - "eliminado": Cuenta marcada para eliminación (soft delete)
     *
     * Para un prototipo universitario, probablemente solo uses "activo",
     * pero tener estos estados hace el modelo más profesional y escalable.
     */
    var estado_cuenta: String = "activo"

    /**
     * Zona horaria del usuario en formato IANA.
     * Ejemplo: "America/Mexico_City" o "America/Los_Angeles"
     * Esto ayuda a mostrar correctamente las fechas y horas en la interfaz
     * y a manejar eventos cuando el usuario viaja a diferentes zonas horarias.
     */
    var zona_horaria: String = "America/Mexico_City"

    /**
     * Constructor secundario para facilitar la creación de usuarios.
     * Realm requiere un constructor sin parámetros, pero podemos agregar
     * constructores adicionales para conveniencia.
     */
    constructor() // Constructor vacío requerido por Realm

    /**
     * Constructor con parámetros para crear usuarios fácilmente durante el registro.
     * Nota: La contraseña debe venir ya hasheada, nunca pases contraseñas en texto plano.
     */
    constructor(
        nombre: String,
        apellido: String,
        correo: String,
        passwordHash: String,
        zonaHoraria: String = "America/Mexico_City"
    ) : this() {
        this.nombre = nombre
        this.apellido = apellido
        this.correo = correo.lowercase() // Convertimos a minúsculas para consistencia
        this.password_hash = passwordHash
        this.zona_horaria = zonaHoraria
        this.fecha_registro = System.currentTimeMillis()
        this.ultima_sesion = System.currentTimeMillis()
        this.estado_cuenta = "activo"
    }

    /**
     * Función auxiliar para obtener el nombre completo del usuario.
     * Útil para mostrar en la interfaz sin tener que concatenar manualmente.
     */
    fun nombreCompleto(): String {
        return "$nombre $apellido".trim()
    }

    /**
     * Función auxiliar para verificar si el usuario tiene un reloj vinculado.
     * Retorna true si hay un dispositivo Wear OS registrado para este usuario.
     */
    fun tieneRelojVinculado(): Boolean {
        return wear_device_id.isNotEmpty()
    }

    /**
     * Función auxiliar para verificar si la cuenta está activa.
     * Retorna true solo si el estado es "activo".
     */
    fun estaActiva(): Boolean {
        return estado_cuenta == "activo"
    }
}