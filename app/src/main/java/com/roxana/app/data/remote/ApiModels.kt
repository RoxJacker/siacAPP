package com.roxana.app.data.remote

data class RegisterRequest(
    val name: String,
    val last_name: String,
    val email: String,
    val password: String,
    val phone: String,
    val birth_date: String,
    val terms_accepted: Boolean
)

data class LoginRequest(
    val email: String,
    val password: String
)

data class UserDto(
    val id: String,
    val name: String,
    val last_name: String,
    val email: String,
    val photo_url: String?
)

data class AuthResponse(
    val token: String,
    val user: UserDto
)

data class ProfileUpdateRequest(
    val name: String? = null,
    val last_name: String? = null,
    val photo_url: String? = null
)

data class MedicalDataDto(
    val tipo_sangre: String = "",
    val alergias: String = "",
    val medicamentos: String = "",
    val padecimientos: String = "",
    val nota: String = "",
    val contacto_medico: String = "",
    val telefono_medico: String = "",
    val fecha_actualizacion: Long = 0L
)

data class PhotoResponse(
    val photo_url: String
)

data class CriticalAlertEmailRequest(
    val heart_rate: Int,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val timestamp: Long = System.currentTimeMillis()
)

data class CriticalAlertEmailResponse(
    val message: String
)
