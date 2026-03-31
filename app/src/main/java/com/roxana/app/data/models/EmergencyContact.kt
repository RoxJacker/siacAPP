package com.roxana.app.data.models

import io.realm.kotlin.types.RealmObject
import io.realm.kotlin.types.annotations.PrimaryKey
import org.mongodb.kbson.ObjectId

/**
 * Modelo de datos para los contactos de emergencia de cada usuario.
 * Representa las personas que deben ser notificadas cuando ocurre
 * una alerta crítica o emergencia.
 *
 * Esta clase mapea a la colección "contacts" en MongoDB Atlas.
 * Cada usuario puede tener múltiples contactos de emergencia,
 * pero solo uno puede ser el contacto principal.
 */
class EmergencyContact : RealmObject {
    /**
     * Email del contacto de emergencia.
     * Se usará para enviar alertas por correo electrónico.
     */
    var email: String = ""

    /**
     * Identificador único de este contacto.
     */
    @PrimaryKey
    var _id: ObjectId = ObjectId()

    /**
     * ID del usuario al que pertenece este contacto.
     * Vincula el contacto con un usuario específico de la colección "users".
     */
    var id_usuario: String = ""

    /**
     * Nombre completo del contacto de emergencia.
     * Ejemplo: "María González López"
     * Se muestra en la interfaz y en las notificaciones del reloj.
     */
    var nombre: String = ""

    /**
     * Número de teléfono del contacto.
     * IMPORTANTE: Debe incluir el código de país para SMS internacionales.
     * Formato recomendado: +52XXXXXXXXXX para México
     * Ejemplo: "+524491234567"
     *
     * Este es el número al que se enviarán los mensajes SMS con la
     * ubicación del usuario en caso de emergencia.
     */
    var telefono: String = ""

    /**
     * Relación del contacto con el usuario.
     * Ejemplos: "Esposa", "Hermano", "Padre", "Amigo cercano", "Compañero de trabajo"
     *
     * Este campo ayuda al usuario a recordar quién es cada contacto
     * y también proporciona contexto útil en emergencias.
     */
    var relacion: String = ""

    /**
     * Indica si este es el contacto de emergencia principal.
     * Solo puede haber UN contacto principal por usuario.
     *
     * El contacto principal es:
     * - El que se sincroniza con el Galaxy Watch 6 para mostrarse en emergencias
     * - El primer número al que se envía la ubicación en alertas críticas
     * - El que aparece en la pantalla de emergencia del reloj
     *
     * IMPORTANTE: Tu lógica debe garantizar que solo un contacto por usuario
     * tenga este campo en true. Cuando se marca un contacto como principal,
     * el anterior contacto principal debe marcarse como false.
     */
    var es_principal: Boolean = false

    /**
     * Fecha y hora en que se agregó este contacto.
     * Útil para mostrar contactos ordenados por antigüedad o recencia.
     */
    var fecha_agregado: Long = System.currentTimeMillis()

    /**
     * Fecha y hora de la última vez que se notificó a este contacto.
     * Se actualiza cada vez que se envía un SMS de emergencia a este número.
     *
     * Este campo es útil para implementar lógica de control de spam.
     * Por ejemplo, podrías evitar enviar múltiples SMS al mismo contacto
     * si ya se le notificó hace menos de 5 minutos, a menos que sea
     * una emergencia explícita del usuario.
     */
    var ultima_notificacion: Long = 0L

    /**
     * Contador de cuántas veces se ha notificado a este contacto.
     * Útil para estadísticas y para identificar cuál es el contacto
     * más frecuentemente alertado.
     */
    var veces_notificado: Int = 0

    constructor() // Constructor vacío requerido por Realm

    /**
     * Constructor para crear contactos fácilmente.
     * El teléfono se formatea automáticamente para remover espacios y guiones.
     */
    constructor(
        idUsuario: String,
        nombre: String,
        telefono: String,
        relacion: String,
        email: String,
        esPrincipal: Boolean = false
    ) : this() {
        this.id_usuario = idUsuario
        this.nombre = nombre
        this.telefono = formatearTelefono(telefono)
        this.relacion = relacion
        this.email = email
        this.es_principal = esPrincipal
        this.fecha_agregado = System.currentTimeMillis()
    }

    /**
     * Formatea el número de teléfono removiendo espacios, guiones y paréntesis.
     * Esto garantiza que el número esté en un formato limpio para enviar SMS.
     *
     * Entrada: "+52 (449) 123-4567" o "+52 449 123 4567"
     * Salida: "+524491234567"
     */
    private fun formatearTelefono(telefono: String): String {
        return telefono.replace(Regex("[\\s\\-()]"), "")
    }

    /**
     * Registra que se envió una notificación a este contacto.
     * Actualiza el timestamp y el contador.
     */
    fun registrarNotificacion() {
        ultima_notificacion = System.currentTimeMillis()
        veces_notificado++
    }

    /**
     * Verifica si es seguro enviar otra notificación a este contacto.
     * Retorna false si se le notificó recientemente (menos de 5 minutos).
     * Esto previene spam de mensajes.
     *
     * @param intervaloMinimoMinutos Tiempo mínimo en minutos entre notificaciones
     * @return true si puede notificarse, false si debe esperar
     */
    fun puedeNotificarseNuevamente(intervaloMinimoMinutos: Int = 5): Boolean {
        if (ultima_notificacion == 0L) return true // Nunca se ha notificado

        val tiempoTranscurrido = System.currentTimeMillis() - ultima_notificacion
        val intervaloMinimo = intervaloMinimoMinutos * 60 * 1000L // Convertir a milisegundos

        return tiempoTranscurrido >= intervaloMinimo
    }

    /**
     * Valida que el contacto tenga la información mínima necesaria.
     * Un contacto válido debe tener nombre y teléfono.
     */
    fun esValido(): Boolean {
        return nombre.isNotBlank() &&
                telefono.isNotBlank() &&
                telefono.length >= 10 // Número mínimo de dígitos
    }

    /**
     * Obtiene el número de teléfono en formato legible para mostrar en la UI.
     * Ejemplo: "+524491234567" -> "+52 449 123 4567"
     */
    fun telefonoFormateado(): String {
        if (telefono.startsWith("+52") && telefono.length == 13) {
            // Formato mexicano: +52 XXX XXX XXXX
            return "${telefono.substring(0, 3)} ${telefono.substring(3, 6)} ${telefono.substring(6, 9)} ${telefono.substring(9)}"
        }
        return telefono // Si no es formato mexicano, retornar como está
    }
}