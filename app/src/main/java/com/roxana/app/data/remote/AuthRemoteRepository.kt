

package com.roxana.app.data.remote

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.UserProfileChangeRequest
import com.roxana.app.data.session.SessionManager
import kotlinx.coroutines.tasks.await

data class ForgotPasswordRequest(val email: String)
data class ForgotPasswordResponse(val message: String)
data class ResetPasswordRequest(val token: String, val password: String)
data class ResetPasswordResponse(val message: String)

enum class ResetPasswordResult {
    SUCCESS,
    INVALID_TOKEN,
    ERROR
}

class AuthRemoteRepository(private val sessionManager: SessionManager) {
    private val api: ApiService = ApiClient.create(sessionManager)
    private val tag = "AuthRemoteRepository"
    private val firebaseAuth = FirebaseAuth.getInstance()

    suspend fun forgotPassword(email: String): Boolean {
        return try {
            firebaseAuth.sendPasswordResetEmail(email).await()
            Log.d(tag, "Forgot password email sent (Firebase)")
            true
        } catch (e: Exception) {
            Log.e(tag, "Error forgotPassword: ${e.message}", e)
            false
        }
    }

    suspend fun resetPassword(token: String, newPassword: String): ResetPasswordResult {
        return try {
            firebaseAuth.confirmPasswordReset(token, newPassword).await()
            Log.d(tag, "Reset password success (Firebase)")
            ResetPasswordResult.SUCCESS
        } catch (e: Exception) {
            Log.e(tag, "Error resetPassword: ${e.message}", e)
            ResetPasswordResult.ERROR
        }
    }

    suspend fun register(request: RegisterRequest): Boolean {
        return try {
            val authResult = firebaseAuth
                .createUserWithEmailAndPassword(request.email, request.password)
                .await()
            val user = authResult.user
            if (user == null) {
                Log.e(tag, "Firebase register failed: missing user")
                return false
            }

            val displayName = listOf(request.name.trim(), request.last_name.trim())
                .filter { it.isNotBlank() }
                .joinToString(" ")
                .ifBlank { request.email.substringBefore("@").ifBlank { "Usuario" } }

            runCatching {
                user.updateProfile(
                    UserProfileChangeRequest.Builder()
                        .setDisplayName(displayName)
                        .build()
                ).await()
            }.onFailure { updateErr ->
                Log.w(tag, "Firebase displayName update failed: ${updateErr.message}")
            }

            return try {
                api.register(request)
                firebaseAuth.signOut()
                sessionManager.clearSession()
                true
            } catch (e: Exception) {
                Log.e(tag, "Error register (API): ${e.message}", e)
                try {
                    user.delete().await()
                } catch (deleteErr: Exception) {
                    Log.w(tag, "Failed to delete Firebase user after API error: ${deleteErr.message}")
                }
                firebaseAuth.signOut()
                sessionManager.clearSession()
                false
            }
        } catch (e: Exception) {
            Log.e(tag, "Error register: ${e.message}", e)
            false
        }
    }

    suspend fun login(email: String, password: String): UserDto? {
        return try {
            val authResult = firebaseAuth
                .signInWithEmailAndPassword(email, password)
                .await()
            val user = authResult.user
            if (user == null) {
                Log.e(tag, "Firebase login failed: missing user")
                return null
            }

            val token = user.getIdToken(true).await().token
            if (token.isNullOrBlank()) {
                Log.e(tag, "Firebase login failed: missing token")
                return null
            }

            sessionManager.saveSession(user.uid, token)
            val savedUserId = sessionManager.getUserId()
            val savedToken = sessionManager.getToken()
            Log.d(tag, "Session guardada: userId=$savedUserId, token=$savedToken")

            val profile = try {
                api.getProfile()
            } catch (profileErr: Exception) {
                Log.w(tag, "Profile fetch failed: ${profileErr.message}")
                null
            }

            val displayName = profile?.name
                ?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: user.displayName?.trim()?.takeIf { it.isNotBlank() }
                ?: "Usuario"
            val displayLastName = profile?.last_name?.trim().orEmpty()
            val displayEmail = profile?.email?.trim()?.takeIf { it.isNotBlank() }
                ?: user.email?.trim().orEmpty()

            sessionManager.saveUserProfile(displayName, displayLastName, displayEmail)

            profile ?: UserDto(
                id = user.uid,
                name = displayName,
                last_name = "",
                email = displayEmail.ifBlank { email },
                photo_url = null
            )
        } catch (e: Exception) {
            Log.e(tag, "Error login: ${e.message}", e)
            null
        }
    }
}
