package com.roxana.app.data.remote

import android.util.Log
import com.roxana.app.data.session.SessionManager

class AuthRemoteRepository(private val sessionManager: SessionManager) {

    private val api = ApiClient.create(sessionManager)
    private val tag = "AuthRemoteRepository"

    suspend fun register(request: RegisterRequest): Boolean {
        return try {
            api.register(request)
            true
        } catch (e: Exception) {
            Log.e(tag, "Error register: ${e.message}", e)
            false
        }
    }

    suspend fun login(email: String, password: String): UserDto? {
        return try {
            val response = api.login(LoginRequest(email = email, password = password))
            Log.d(tag, "Token recibido: ${response.token}")
            sessionManager.saveSession(response.user.id, response.token)
            // DEBUG: Verificar que la sesión se guardó correctamente
            val savedUserId = sessionManager.getUserId()
            val savedToken = sessionManager.getToken()
            Log.d(tag, "Session guardada: userId=$savedUserId, token=$savedToken")
            response.user
        } catch (e: Exception) {
            Log.e(tag, "Error login: ${e.message}", e)
            null
        }
    }
}
