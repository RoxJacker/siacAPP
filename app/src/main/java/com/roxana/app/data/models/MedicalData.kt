package com.roxana.app.data.models

import io.realm.kotlin.types.RealmObject
import io.realm.kotlin.types.annotations.PrimaryKey
import org.mongodb.kbson.ObjectId

/**
 * Modelo de datos para la información médica del usuario.
 * Esta información es crítica en situaciones de emergencia y se sincroniza
 * con el Galaxy Watch 6 para estar disponible incluso sin conexión.
 *
 * Esta clase mapea a la colección "medical_data" en MongoDB Atlas.
 * Cada usuario tiene exactamente un documento de datos médicos.
 */
class MedicalData : RealmObject {

    /**
     * Identificador único de este documento médico.
     */
    @PrimaryKey
    var _id: ObjectId = ObjectId()

    /**
     * ID del usuario al que pertenecen estos datos médicos.
     * Vincula la información con un usuario específico de la colección "users".
     */
    var id_usuario: String = ""

    /**
     * Tipo de sangre del usuario.
     * Valores posibles: "O+", "O-", "A+", "A-", "B+", "B-", "AB+", "AB-"
     *
     * Esta información es crítica para servicios de emergencia en caso de
     * que el usuario necesite una transfusión sanguínea. Se muestra en
     * la pantalla de emergencia del Galaxy Watch 6.
     */
    var tipo_sangre: String = ""

    /**
     * Alergias conocidas del usuario.
     * Se guardan como texto libre separado por comas o saltos de línea.
     * Ejemplos: "Penicilina, Mariscos, Polen"
     *
     * Esta información previene que personal médico administre sustancias
     * a las que el usuario es alérgico. Es especialmente importante si
     * el usuario está inconsciente y no puede comunicarse.
     */
    var alergias: String = ""

    /**
     * Medicamentos que el usuario toma regularmente.
     * Se guardan como texto libre, idealmente con nombre y dosis.
     * Ejemplo: "Metformina 850mg (2 veces al día), Losartán 50mg (1 vez al día)"
     *
     * Esta información ayuda al personal médico a:
     * 1. Evitar interacciones medicamentosas peligrosas
     * 2. Entender condiciones de salud subyacentes
     * 3. Continuar tratamientos esenciales si el usuario es hospitalizado
     */
    var medicamentos: String = ""

    /**
     * Condiciones médicas o enfermedades crónicas del usuario.
     * Se guardan como texto libre.
     * Ejemplos: "Diabetes tipo 2, Hipertensión arterial, Asma"
     *
     * Esta información proporciona contexto crucial sobre la salud general
     * del usuario. Por ejemplo, si alguien con diabetes tiene una alerta de
     * fatiga, podría ser una crisis hipoglucémica que requiere atención inmediata.
     */
    var padecimientos: String = ""

    /**
     * Nota médica adicional importante.
     * Espacio libre para cualquier información relevante que no encaje
     * en las categorías anteriores.
     *
     * Ejemplos:
     * - "Portador de marcapasos"
     * - "Hemofílico"
     * - "Embarazada (8 meses)"
     * - "En tratamiento de quimioterapia"
     *
     * Esta nota aparece destacada en la pantalla de emergencia del reloj.
     */
    var nota: String = ""

    /**
     * Nombre del médico de cabecera o médico familiar del usuario.
     * Ejemplo: "Dr. Roberto Martínez"
     *
     * En situaciones de emergencia, los paramédicos o el hospital pueden
     * contactar al médico del usuario para obtener historial médico completo.
     */
    var contacto_medico: String = ""

    /**
     * Número de teléfono del médico de cabecera.
     * Formato recomendado con código de país: "+524491234567"
     *
     * Permite contacto directo con el médico en emergencias.
     */
    var telefono_medico: String = ""

    /**
     * Fecha y hora de la última actualización de esta información médica.
     * Se actualiza cada vez que el usuario modifica sus datos médicos.
     *
     * Es importante mantener esta información actualizada porque los
     * medicamentos, condiciones y alergias pueden cambiar con el tiempo.
     * Podrías implementar una notificación que recuerde al usuario
     * revisar su información médica cada 3-6 meses.
     */
    var fecha_actualizacion: Long = System.currentTimeMillis()

    constructor() // Constructor vacío requerido por Realm

    /**
     * Constructor para crear datos médicos vacíos vinculados a un usuario.
     * Los campos se llenan posteriormente cuando el usuario edita su información.
     */
    constructor(idUsuario: String) : this() {
        this.id_usuario = idUsuario
    }

    /**
     * Verifica si el usuario ha completado su información médica básica.
     * La información mínima crítica es el tipo de sangre.
     *
     * @return true si al menos el tipo de sangre está registrado
     */
    fun tieneInformacionBasica(): Boolean {
        return tipo_sangre.isNotBlank()
    }

    /**
     * Verifica si el usuario ha completado toda la información médica recomendada.
     * Para un prototipo, consideramos completo si tiene tipo de sangre y
     * al menos uno de los otros campos importantes.
     *
     * @return true si la información está razonablemente completa
     */
    fun estaCompleta(): Boolean {
        return tipo_sangre.isNotBlank() &&
                (alergias.isNotBlank() ||
                        medicamentos.isNotBlank() ||
                        padecimientos.isNotBlank())
    }

    /**
     * Genera un resumen corto de la información médica crítica.
     * Este resumen se muestra en la pantalla de emergencia del Galaxy Watch 6
     * donde el espacio es limitado.
     *
     * Ejemplo de salida:
     * "Tipo: O+
     * Alergias: Penicilina
     * Diabetes tipo 2"
     *
     * @return String con la información más importante en formato compacto
     */
    fun generarResumenEmergencia(): String {
        val lineas = mutableListOf<String>()

        if (tipo_sangre.isNotBlank()) {
            lineas.add("Tipo: $tipo_sangre")
        }

        if (alergias.isNotBlank()) {
            // Limitar a primeras 2 alergias si hay muchas
            val primerasAlergias = alergias.split(",")
                .take(2)
                .joinToString(", ") { it.trim() }
            lineas.add("Alergias: $primerasAlergias")
        }

        if (padecimientos.isNotBlank()) {
            // Mostrar primer padecimiento
            val primerPadecimiento = padecimientos.split(",")
                .firstOrNull()
                ?.trim() ?: ""
            if (primerPadecimiento.isNotEmpty()) {
                lineas.add(primerPadecimiento)
            }
        }

        if (nota.isNotBlank() && nota.length <= 30) {
            // Solo incluir nota si es corta
            lineas.add(nota)
        }

        return if (lineas.isEmpty()) {
            "Sin información médica registrada"
        } else {
            lineas.joinToString("\n")
        }
    }

    /**
     * Actualiza el timestamp de modificación.
     * Debe llamarse cada vez que se modifica cualquier campo médico.
     */
    fun marcarActualizada() {
        fecha_actualizacion = System.currentTimeMillis()
    }

    /**
     * Valida que el tipo de sangre esté en el formato correcto.
     * @return true si el tipo de sangre es válido o está vacío
     */
    fun tipoSangreValido(): Boolean {
        if (tipo_sangre.isBlank()) return true

        val tiposValidos = listOf("O+", "O-", "A+", "A-", "B+", "B-", "AB+", "AB-")
        return tipo_sangre.uppercase() in tiposValidos
    }
}