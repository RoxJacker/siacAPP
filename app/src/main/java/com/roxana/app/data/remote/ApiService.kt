
package com.roxana.app.data.remote

import okhttp3.MultipartBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part

interface ApiService {
    // Recuperación de contraseña
    @POST("api/auth/forgot-password")
    suspend fun forgotPassword(@Body request: ForgotPasswordRequest): ForgotPasswordResponse

    @POST("api/auth/reset-password")
    suspend fun resetPassword(@Body request: ResetPasswordRequest): ResetPasswordResponse

    @POST("api/auth/register")
    suspend fun register(@Body request: RegisterRequest): Unit

    @POST("api/auth/login")
    suspend fun login(@Body request: LoginRequest): AuthResponse

    @POST("api/alerts/critical-email")
    suspend fun sendCriticalAlertEmail(@Body request: CriticalAlertEmailRequest): CriticalAlertEmailResponse

    @GET("api/profile")
    suspend fun getProfile(): UserDto

    @PUT("api/profile")
    suspend fun updateProfile(@Body request: ProfileUpdateRequest): UserDto

    @DELETE("api/profile")
    suspend fun deleteProfile()

    @GET("api/medical")
    suspend fun getMedical(): MedicalDataDto

    @PUT("api/medical")
    suspend fun updateMedical(@Body request: MedicalDataDto): MedicalDataDto

    @Multipart
    @POST("api/upload/profile-photo")
    suspend fun uploadProfilePhoto(@Part photo: MultipartBody.Part): PhotoResponse
}
