package com.roxana.app.data.datalayer

/**
 * Constantes compartidas entre la app móvil y el módulo Wear OS.
 * Estas rutas funcionan como "direcciones" para enviar mensajes específicos
 * entre dispositivos. Ambos módulos deben tener este archivo exactamente igual.
 */
object DataLayerConstants {

    // ========== RUTAS DE MENSAJES (MessageClient) ==========
    // Estas son para comunicación instantánea que no necesita persistir

    // Reloj → Teléfono: Datos de sensores en tiempo real
    const val PATH_HR_DATA = "/heart_rate_data"
    const val PATH_MOVEMENT_DATA = "/movement_data"
    const val PATH_SENSOR_COMBINED = "/sensor_combined"  // HR + movimiento juntos

    // Reloj → Teléfono: Alertas y señales críticas
    const val PATH_FATIGUE_ALERT = "/fatigue_alert"
    const val PATH_EMERGENCY_SIGNAL = "/emergency_signal"
    const val PATH_ALERT_CANCELLED = "/alert_cancelled"
    const val PATH_USER_OK = "/user_ok"  // Usuario presiona "Estoy bien"

    // Reloj → Teléfono: Ubicación
    const val PATH_LOCATION_UPDATE = "/location_update"
    const val PATH_EMERGENCY_LOCATION = "/emergency_location"

    // Teléfono → Reloj: Confirmaciones y comandos
    const val PATH_START_MONITORING = "/start_monitoring"
    const val PATH_STOP_MONITORING = "/stop_monitoring"
    const val PATH_ALERT_ACKNOWLEDGED = "/alert_acknowledged"


    // ========== RUTAS DE DATOS (DataClient) ==========
    // Estas son para datos que deben sincronizarse y persistir

    // Teléfono → Reloj: Configuración del usuario
    const val PATH_USER_SETTINGS = "/user_settings"

    // Teléfono → Reloj: Contacto de emergencia principal
    const val PATH_EMERGENCY_CONTACT = "/emergency_contact"

    // Teléfono → Reloj: Datos médicos del usuario
    const val PATH_MEDICAL_DATA = "/medical_data"

    // Estado de conexión
    const val PATH_CONNECTION_STATUS = "/connection_status"


    // ========== KEYS PARA DATA ITEMS ==========
    // Estas claves se usan para extraer valores de los DataItem

    // Heart Rate
    const val KEY_HEART_RATE = "heart_rate"
    const val KEY_HR_TIMESTAMP = "hr_timestamp"


    // Movimiento (acelerómetro)
    const val KEY_MOVEMENT_X = "movement_x"
    const val KEY_MOVEMENT_Y = "movement_y"
    const val KEY_MOVEMENT_Z = "movement_z"
    const val KEY_MOVEMENT_MAGNITUDE = "movement_magnitude"
    const val KEY_MOVEMENT_TIMESTAMP = "movement_timestamp"

    // Datos combinados de sensores
    const val KEY_HR = "hr"
    const val KEY_MOVEMENT = "movement"
    const val KEY_FATIGUE_LEVEL = "fatigue_level"  // "normal", "leve", "critica"
    const val KEY_TIMESTAMP = "timestamp"

    // Ubicación
    const val KEY_LATITUDE = "latitude"
    const val KEY_LONGITUDE = "longitude"
    const val KEY_ACCURACY = "accuracy"
    const val KEY_LOCATION_TIMESTAMP = "location_timestamp"

    // Alertas
    const val KEY_ALERT_TYPE = "alert_type"  // "fatigue", "emergency", "user_ok"
    const val KEY_ALERT_LEVEL = "alert_level"  // "leve", "moderada", "critica"
    const val KEY_ALERT_MESSAGE = "alert_message"

    // Configuración del usuario
    const val KEY_SENSITIVITY = "sensitivity"  // Sensibilidad: 1-5
    const val KEY_ALERT_TYPE_CONFIG = "alert_type_config"  // "visual", "sonora", "ambas"
    const val KEY_MONITOR_MODE = "monitor_mode"  // "automatico", "manual"
    const val KEY_HR_HIGH = "hr_high"
    const val KEY_HR_LOW = "hr_low"
    const val KEY_MOVEMENT_THRESHOLD = "movement_threshold"
    const val KEY_MONITOR_INTERVAL = "monitor_interval"
    const val KEY_ALERT_DURATION = "alert_duration"
    const val KEY_NOTIFICATIONS_ENABLED = "notifications_enabled"
    const val KEY_HIGH_HR_ENABLED = "high_hr_enabled"
    const val KEY_LOW_HR_ENABLED = "low_hr_enabled"
    const val KEY_FALL_DETECTION_ENABLED = "fall_detection_enabled"
    const val KEY_VIBRATION_ENABLED = "vibration_enabled"

    // Contacto de emergencia
    const val KEY_CONTACT_NAME = "contact_name"
    const val KEY_CONTACT_PHONE = "contact_phone"
    const val KEY_CONTACT_RELATION = "contact_relation"

    // Datos médicos
    const val KEY_BLOOD_TYPE = "blood_type"
    const val KEY_ALLERGIES = "allergies"
    const val KEY_MEDICATIONS = "medications"
    const val KEY_CONDITIONS = "conditions"
    const val KEY_MEDICAL_NOTE = "medical_note"


    // ========== CAPABILITIES ==========
    // Capacidades que los dispositivos anuncian para ser descubiertos
    const val CAPABILITY_PHONE_APP = "siac_phone_app"
    const val CAPABILITY_WEAR_APP = "siac_wear_app"


    // ========== TIPOS DE EVENTOS ==========
    // Para clasificar eventos en MongoDB
    object EventType {
        const val FATIGUE = "fatiga"
        const val ALERT = "alerta"
        const val EMERGENCY = "emergencia"
        const val LOCATION = "ubicacion"
        const val USER_OK = "usuario_ok"
    }


    // ========== NIVELES DE FATIGA ==========
    object FatigueLevel {
        const val NORMAL = "normal"
        const val LEVE = "leve"
        const val CRITICA = "critica"
    }


    // ========== TIMEOUT Y CONFIGURACIONES ==========
    const val MESSAGE_TIMEOUT_MS = 5000L  // 5 segundos para recibir respuesta
    const val LOCATION_UPDATE_INTERVAL_MS = 5000L  // Actualizar ubicación cada 5 segundos
    const val SENSOR_UPDATE_INTERVAL_MS = 1000L  // Leer sensores cada 1 segundo
    const val ALERT_COUNTDOWN_SECONDS = 30  // 30 segundos antes de enviar emergencia
}