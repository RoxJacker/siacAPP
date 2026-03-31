package com.roxana.app.data.models

import io.realm.kotlin.types.RealmObject
import io.realm.kotlin.types.annotations.PrimaryKey
import org.mongodb.kbson.ObjectId

/**
 * Modelo de datos para la configuración personalizada de cada usuario.
 * Representa cómo quiere cada persona que funcione el sistema de detección de fatiga
 * y alertas en su dispositivo wearable.
 *
 * Esta clase mapea a la colección "settings" en MongoDB Atlas.
 * Cada usuario tiene exactamente un documento de configuración.
 */
class Settings : RealmObject {

    /**
     * Identificador único de este documento de configuración.
     */
    @PrimaryKey
    var _id: ObjectId = ObjectId()

    /**
     * ID del usuario al que pertenece esta configuración.
     * Este campo vincula la configuración con un usuario específico de la colección "users".
     * Es una especie de "llave foránea" que conecta ambas colecciones.
     */
    var id_usuario: String = ""

    /**
     * Nivel de sensibilidad para detectar fatiga.
     * Rango: 1 a 5
     * - 1: Menos sensible (solo detecta fatiga muy severa)
     * - 3: Sensibilidad media (valor por defecto recomendado)
     * - 5: Muy sensible (detecta cualquier indicio de cansancio)
     *
     * Este valor afecta los umbrales de HR y movimiento que se usan para
     * calcular si el usuario está experimentando fatiga. Usuarios diferentes
     * tienen niveles de condición física diferentes, así que algunos necesitan
     * ajustes más o menos sensibles.
     */
    var sensibilidad_fatiga: Int = 3

    /**
     * Tipo de alertas que el usuario quiere recibir.
     * Valores posibles:
     * - "visual": Solo mostrar alertas en pantalla sin sonido ni vibración
     * - "sonora": Alertas con sonido pero sin vibración
     * - "vibracion": Solo vibración del dispositivo
     * - "ambas": Sonido y vibración combinados (más intrusivo pero más efectivo)
     *
     * Esto le da al usuario control sobre qué tan disruptivas son las alertas
     * según su contexto. Por ejemplo, alguien en una oficina puede preferir
     * solo vibración para no molestar a otros.
     */
    var tipo_alertas: String = "ambas"

    /**
     * Modo de monitoreo del sistema.
     * Valores posibles:
     * - "automatico": El reloj inicia el monitoreo automáticamente cuando detecta
     *   que el usuario está activo y lo detiene cuando está en reposo.
     * - "manual": El usuario debe presionar explícitamente el botón de iniciar/detener
     *   monitoreo en el reloj. Le da más control pero requiere más intervención.
     * - "continuo": El monitoreo está siempre activo (consume más batería pero
     *   proporciona datos más completos).
     *
     * Para un prototipo, "manual" es más fácil de probar.
     */
    var modo_monitor: String = "manual"

    /**
     * Intervalo de tiempo en segundos entre cada lectura de sensores.
     * Valores típicos: 1, 2, 5, 10 segundos.
     *
     * Un intervalo más corto proporciona datos más precisos y detección más rápida
     * de cambios en el estado del usuario, pero consume más batería del reloj.
     * Un intervalo más largo ahorra batería pero puede tardar más en detectar fatiga.
     *
     * Para un prototipo universitario, 2-3 segundos es un buen balance.
     */
    var intervalo_monitoreo: Int = 2

    /**
     * Umbral superior de frecuencia cardíaca en latidos por minuto (bpm).
     * Si la HR supera este valor durante el monitoreo, se considera anormal
     * y contribuye a la detección de fatiga.
     *
     * Este valor debe personalizarse según la edad y condición física del usuario.
     * Valores típicos:
     * - Persona sedentaria: 140-150 bpm
     * - Persona con actividad moderada: 160-170 bpm
     * - Atleta: 180+ bpm
     *
     * Para un prototipo, 160 es un valor medio razonable.
     */
    // Adultos (18+): normal 60-100, alerta >100, crítica >120
    var umbral_hr_alto: Int = 100 // Alerta si HR > 100 BPM
    var umbral_hr_critico: Int = 120 // Crítica si HR > 120 BPM

    /**
     * Umbral inferior de frecuencia cardíaca en latidos por minuto (bpm).
     * Si la HR baja de este valor durante actividad física esperada,
     * podría indicar un problema o que el sensor no está leyendo correctamente.
     *
     * Valores típicos durante actividad: 80-100 bpm
     * Para un prototipo, 60 es seguro como límite inferior.
     */
    var umbral_hr_bajo: Int = 60 // Alerta si HR < 60 BPM

    /**
     * Umbral de movimiento para considerar que el usuario está activo.
     * Se mide en unidades de aceleración (m/s²).
     *
     * La magnitud del movimiento se calcula como sqrt(x² + y² + z²) del acelerómetro.
     * Valores típicos:
     * - Quieto/sentado: < 2.0
     * - Caminando: 2.0 - 8.0
     * - Corriendo: > 8.0
     *
     * Para detectar fatiga, buscamos situaciones donde hay HR alta pero movimiento bajo,
     * lo cual indica que el corazón está trabajando mucho sin actividad física correspondiente.
     */
    var umbral_movimiento: Float = 2.0f

    /**
     * Duración del contador regresivo de alerta en segundos.
     * Cuando se detecta fatiga crítica, se activa una cuenta regresiva.
     * Si el usuario no presiona "Estoy bien" antes de que termine,
     * se envía automáticamente la alerta de emergencia con ubicación.
     *
     * Valores típicos: 20-60 segundos
     * Debe ser suficiente para que el usuario reaccione pero no tan largo
     * que retrase la ayuda en caso de emergencia real.
     */
    var duracion_alerta: Int = 30

    /**
     * Indica si las notificaciones están habilitadas.
     * Si es false, el sistema sigue monitoreando pero no muestra alertas
     * ni envía notificaciones. Útil para pausar temporalmente el sistema
     * sin desactivar completamente el monitoreo.
     */
    var notificaciones_habilitadas: Boolean = true

    /**
     * Fecha y hora de la última actualización de esta configuración.
     * Se actualiza cada vez que el usuario modifica sus ajustes.
     * Útil para auditoría y para sincronizar cambios entre dispositivos.
     */
    var fecha_actualizacion: Long = System.currentTimeMillis()

    constructor() // Constructor vacío requerido por Realm

    /**
     * Constructor con valores por defecto recomendados para nuevos usuarios.
     * Estos valores proporcionan un buen balance entre detección efectiva
     * y consumo de batería para un prototipo.
     */
    constructor(idUsuario: String) : this() {
        this.id_usuario = idUsuario
        // Los demás campos ya tienen valores por defecto definidos arriba
    }

    /**
     * Función auxiliar para verificar si la configuración es válida.
     * Valida que los valores estén en rangos aceptables.
     */
    fun esValida(): Boolean {
        return sensibilidad_fatiga in 1..5 &&
                intervalo_monitoreo > 0 &&
                umbral_hr_alto > umbral_hr_bajo &&
                duracion_alerta > 0
    }

    /**
     * Actualiza el timestamp de modificación.
     * Debe llamarse cada vez que se modifica algún campo de configuración.
     */
    fun marcarActualizada() {
        fecha_actualizacion = System.currentTimeMillis()
    }
}