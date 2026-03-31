package com.roxana.app.data.repository

import com.roxana.app.BuildConfig
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.GET
import retrofit2.http.Query

class EmergencyNotificationRepository {

    private interface CallMeBotApi {
        @GET("whatsapp.php")
        suspend fun sendWhatsappMessage(
            @Query("phone") phone: String,
            @Query("text") text: String,
            @Query("apikey") apiKey: String
        ): Response<ResponseBody>
    }

    suspend fun notificarContactoAgregado(nombre: String, telefono: String): NotificationResult {
        val apiKey = BuildConfig.CALLMEBOT_API_KEY.trim()
        if (apiKey.isBlank()) {
            return NotificationResult(
                success = false,
                message = "Contacto guardado, pero falta configurar CALLMEBOT_API_KEY"
            )
        }

        val phoneNumber = telefono.filter { it.isDigit() }
        if (phoneNumber.length < 10) {
            return NotificationResult(
                success = false,
                message = "Teléfono inválido para enviar notificación"
            )
        }

        return try {
            val message = "Hola $nombre, fuiste agregado como contacto de emergencia en SIAC."
            val api = Retrofit.Builder()
                .baseUrl("https://api.callmebot.com/")
                .build()
                .create(CallMeBotApi::class.java)

            val response = api.sendWhatsappMessage(
                phone = phoneNumber,
                text = message,
                apiKey = apiKey
            )

            if (response.isSuccessful) {
                NotificationResult(true, "Notificación enviada por API")
            } else {
                NotificationResult(false, "Contacto guardado, pero API respondió ${response.code()}")
            }
        } catch (e: Exception) {
            NotificationResult(false, "Contacto guardado, pero falló notificación API: ${e.message}")
        }
    }
}

data class NotificationResult(
    val success: Boolean,
    val message: String
)

