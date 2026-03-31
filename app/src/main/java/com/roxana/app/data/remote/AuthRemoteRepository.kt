

package com.roxana.app.data.remote

import android.util.Log
import com.roxana.app.data.session.SessionManager

data class ForgotPasswordRequest(val email: String)
data class ForgotPasswordResponse(val message: String)
data class ResetPasswordRequest(val token: String, val password: String)
data class ResetPasswordResponse(val message: String)

class AuthRemoteRepository(private val sessionManager: SessionManager) {
    private val api: ApiService = ApiClient.create(sessionManager)
    private val tag = "AuthRemoteRepository"

    suspend fun forgotPassword(email: String): Boolean {
        return try {
            val response = api.forgotPassword(ForgotPasswordRequest(email))
            Log.d(tag, "Forgot password response: ${response.message}")
            true
        } catch (e: Exception) {
            Log.e(tag, "Error forgotPassword: ${e.message}", e)
            false
        }
    }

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
