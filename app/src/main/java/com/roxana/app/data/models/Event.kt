package com.roxana.app.data.models

import io.realm.kotlin.types.RealmObject
import io.realm.kotlin.types.annotations.PrimaryKey
import org.mongodb.kbson.ObjectId

/**
 * Modelo de datos para los eventos del sistema.
 * Representa cualquier suceso importante que ocurre durante el monitoreo:
 * detección de fatiga, alertas, emergencias, confirmaciones del usuario, etc.
 *
 * Esta clase mapea a la colección "events" en MongoDB Atlas.
 * Cada evento es un registro histórico que permite analizar patrones,
 * generar estadísticas y proporcionar evidencia en caso necesario.
 */
class Event : RealmObject {

    /**
     * Identificador único de este evento.
     */
    @PrimaryKey
    var _id: ObjectId = ObjectId()

    /**
     * ID del usuario al que pertenece este evento.
     * Vincula el evento con un usuario específico de la colección "users".
     */
    var id_usuario: String = ""

    /**
     * Tipo de evento que ocurrió.
     * Valores definidos en DataLayerConstants.EventType:
     * - "fatiga": Se detectó fatiga automáticamente por el algoritmo
     * - "alerta": Se activó una alerta que requiere respuesta del usuario
     * - "emergencia": Se activó el protocolo de emergencia (manual o por timeout)
     * - "ubicacion": Se registró una ubicación del usuario
     * - "usuario_ok": El usuario confirmó que está bien durante una alerta
     * - "monitoreo_iniciado": El usuario inició el monitoreo manual
     * - "monitoreo_detenido": El usuario detuvo el monitoreo
     *
     * Este campo permite filtrar y analizar eventos por categoría.
     */
    var tipo: String = ""

    /**
     * Nivel o severidad del evento.
     * Aplicable principalmente para eventos de tipo "fatiga" o "alerta".
     * Valores posibles:
     * - "normal": Estado sin fatiga detectada
     * - "leve": Fatiga ligera detectada (HR elevado moderado)
     * - "moderada": Fatiga considerable (HR alto sostenido)
     * - "critica": Fatiga severa que requiere atención inmediata
     *
     * Para otros tipos de eventos, este campo puede estar vacío o tener
     * valores específicos como "manual" para emergencias activadas por el usuario.
     */
    var nivel: String = ""

    /**
     * Frecuencia cardíaca del usuario en el momento del evento (en bpm).
     * Este dato es crucial para entender el contexto del evento.
     *
     * - Para eventos de fatiga/alerta: La HR que disparó la detección
     * - Para eventos de usuario_ok: La HR cuando el usuario confirmó estar bien
     * - Para otros eventos: La HR en ese momento para referencia
     *
     * Puede ser 0 si no hay lectura de HR disponible en ese momento.
     */
    var hr: Int = 0

    /**
     * Nivel de movimiento del usuario en el momento del evento.
     * Se mide como la magnitud del acelerómetro en m/s².
     *
     * Este dato complementa la HR para determinar el estado del usuario.
     * Combinaciones importantes:
     * - HR alta + movimiento alto = Actividad física normal
     * - HR alta + movimiento bajo = Posible fatiga o problema cardíaco
     * - HR normal + movimiento bajo = Reposo normal
     *
     * Puede ser 0.0 si no hay lectura de movimiento disponible.
     */
    var movimiento: Float = 0.0f

    /**
     * Latitud de la ubicación del usuario cuando ocurrió el evento.
     * Formato: coordenada decimal de -90.0 a 90.0
     * Ejemplo: 20.6736 (latitud de Guadalajara, México)
     *
     * Esta información es crítica para:
     * - Eventos de emergencia (enviar ubicación a contactos)
     * - Analizar patrones geográficos (¿hay lugares donde ocurren más alertas?)
     * - Proporcionar contexto sobre dónde estaba el usuario
     *
     * Puede ser 0.0 si no se pudo obtener la ubicación o no era relevante.
     */
    var latitud: Double = 0.0

    /**
     * Longitud de la ubicación del usuario cuando ocurrió el evento.
     * Formato: coordenada decimal de -180.0 a 180.0
     * Ejemplo: -103.3588 (longitud de Guadalajara, México)
     *
     * Se usa en conjunto con la latitud para determinar la ubicación exacta.
     */
    var longitud: Double = 0.0

    /**
     * Precisión de la ubicación en metros.
     * Indica qué tan exacta es la coordenada GPS.
     *
     * Valores típicos:
     * - 0-10m: Muy preciso (GPS con buena señal)
     * - 10-50m: Preciso (GPS normal)
     * - 50-100m: Aproximado (GPS con señal débil)
     * - >100m: Impreciso (ubicación por red celular)
     *
     * Este dato es importante para emergencias, porque una precisión de 5m
     * te lleva al lugar exacto, pero una de 100m puede significar varias calles.
     */
    var precision_ubicacion: Float = 0.0f

    /**
     * Marca de tiempo (timestamp) de cuando ocurrió el evento.
     * Formato: milisegundos desde epoch (1 de enero de 1970 00:00:00 UTC).
     *
     * Este campo es fundamental para:
     * - Ordenar eventos cronológicamente
     * - Analizar patrones temporales (¿a qué hora ocurren más alertas?)
     * - Calcular duraciones entre eventos
     * - Mostrar historial al usuario
     */
    var timestamp: Long = System.currentTimeMillis()

    /**
     * Duración del evento en segundos.
     * Aplicable para eventos que tienen un periodo de tiempo definido.
     *
     * Ejemplos:
     * - Evento "monitoreo_activo": Duración = cuántos segundos estuvo el monitoreo activo
     * - Evento "alerta": Duración = cuánto tiempo estuvo la alerta activa antes de ser resuelta
     * - Evento "fatiga": Duración = cuánto tiempo duró el episodio de fatiga
     *
     * Para eventos instantáneos (como "usuario_ok"), este campo puede ser 0.
     */
    var duracion: Int = 0

    /**
     * Indica si el evento fue resuelto o atendido.
     *
     * Para eventos de tipo "alerta" o "fatiga":
     * - true: El usuario respondió "Estoy bien" y canceló la alerta
     * - false: La alerta escaló a emergencia por no responder a tiempo
     *
     * Para eventos de tipo "emergencia":
     * - true: Se completó el protocolo (se envió ubicación, se notificó contactos)
     * - false: Emergencia aún en curso
     *
     * Este campo permite identificar falsos positivos y evaluar la efectividad
     * del sistema. Si el 90% de las alertas son resueltas con "Estoy bien",
     * quizás la sensibilidad está muy alta.
     */
    var resuelto: Boolean = false

    /**
     * Notas o comentarios adicionales sobre el evento.
     * Campo de texto libre que puede ser llenado por:
     * - El sistema automáticamente (ej: "Alerta cancelada por el usuario después de 12s")
     * - El usuario manualmente (ej: "Estaba subiendo escaleras rápido, no era fatiga real")
     *
     * Estas notas son valiosas para:
     * - Debugging y mejora del algoritmo de detección
     * - Proporcionar contexto en revisiones posteriores
     * - Documentación para profesionales de la salud si es necesario
     */
    var notas: String = ""

    /**
     * Indica si este evento resultó en el envío de notificaciones.
     * true si se enviaron SMS, notificaciones push o alertas al contacto de emergencia.
     * false si el evento solo se registró sin generar notificaciones externas.
     *
     * Útil para auditoría y para evitar re-enviar notificaciones del mismo evento.
     */
    var notificaciones_enviadas: Boolean = false

    /**
     * Lista de IDs de contactos que fueron notificados por este evento.
     * Se guardan como String con IDs separados por comas.
     * Ejemplo: "507f1f77bcf86cd799439011,507f191e810c19729de860ea"
     *
     * Permite rastrear exactamente qué contactos recibieron alertas
     * para cada evento específico.
     */
    var contactos_notificados: String = ""

    constructor() // Constructor vacío requerido por Realm

    /**
     * Constructor para crear eventos de forma conveniente.
     * Los campos opcionales como ubicación y movimiento pueden agregarse después.
     */
    constructor(
        idUsuario: String,
        tipo: String,
        nivel: String = "",
        hr: Int = 0
    ) : this() {
        this.id_usuario = idUsuario
        this.tipo = tipo
        this.nivel = nivel
        this.hr = hr
        this.timestamp = System.currentTimeMillis()
    }

    /**
     * Verifica si el evento tiene información de ubicación válida.
     * @return true si hay coordenadas de ubicación registradas
     */
    fun tieneUbicacion(): Boolean {
        return latitud != 0.0 && longitud != 0.0
    }

    /**
     * Verifica si el evento tiene datos de sensores válidos.
     * @return true si hay HR o movimiento registrados
     */
    fun tieneDatosSensores(): Boolean {
        return hr > 0 || movimiento > 0.0f
    }

    /**
     * Marca el evento como resuelto y agrega una nota.
     * Útil cuando el usuario cancela una alerta.
     */
    fun marcarResuelto(nota: String = "") {
        this.resuelto = true
        if (nota.isNotEmpty()) {
            this.notas = if (this.notas.isEmpty()) nota else "${this.notas}\n$nota"
        }
    }

    /**
     * Registra que se enviaron notificaciones para este evento.
     * @param idsContactos Lista de IDs de contactos que fueron notificados
     */
    fun registrarNotificaciones(idsContactos: List<String>) {
        this.notificaciones_enviadas = true
        this.contactos_notificados = idsContactos.joinToString(",")
    }

    /**
     * Genera un resumen legible del evento para mostrar en la interfaz.
     * Útil para pantallas de historial o logs.
     *
     * Ejemplo de salida:
     * "Alerta crítica - HR: 165 bpm - 14:30:25"
     */
    fun generarResumen(): String {
        val hora = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault())
            .format(java.util.Date(timestamp))

        val tipoTexto = when (tipo) {
            "fatiga" -> "Fatiga detectada"
            "alerta" -> "Alerta"
            "emergencia" -> "Emergencia"
            "usuario_ok" -> "Usuario OK"
            "ubicacion" -> "Ubicación registrada"
            else -> tipo.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        }

        val nivelTexto = if (nivel.isNotEmpty()) " ($nivel)" else ""
        val hrTexto = if (hr > 0) " - HR: $hr bpm" else ""

        return "$tipoTexto$nivelTexto$hrTexto - $hora"
    }

    /**
     * Calcula el tiempo transcurrido desde este evento hasta ahora.
     * @return String descriptivo como "hace 5 minutos" o "hace 2 horas"
     */
    fun tiempoTranscurrido(): String {
        val diferencia = System.currentTimeMillis() - timestamp
        val segundos = diferencia / 1000
        val minutos = segundos / 60
        val horas = minutos / 60
        val dias = horas / 24

        return when {
            segundos < 60 -> "hace $segundos segundos"
            minutos < 60 -> "hace $minutos minutos"
            horas < 24 -> "hace $horas horas"
            else -> "hace $dias días"
        }
    }
}