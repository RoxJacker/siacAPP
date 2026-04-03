package com.roxana.app.data.remote

import android.util.Log
import com.roxana.app.data.session.SessionManager
import okhttp3.MultipartBody

class ProfileRemoteRepository(private val sessionManager: SessionManager) {

    private val api = ApiClient.create(sessionManager)
    private val tag = "ProfileRemoteRepository"

    suspend fun getProfile(): UserDto? {
        return try {
            api.getProfile()
        } catch (e: Exception) {
            Log.e(tag, "Error getProfile: ${e.message}", e)
            null
        }
    }

    suspend fun updateProfile(request: ProfileUpdateRequest): UserDto? {
        return try {
            api.updateProfile(request)
        } catch (e: Exception) {
            Log.e(tag, "Error updateProfile: ${e.message}", e)
            null
        }
    }

    suspend fun deleteProfile(): Boolean {
        return try {
            api.deleteProfile()
            true
        } catch (e: Exception) {
            Log.e(tag, "Error deleteProfile: ${e.message}", e)
            false
        }
    }

    suspend fun getMedical(): MedicalDataDto? {
        return try {
            api.getMedical()
        } catch (e: Exception) {
            Log.e(tag, "Error getMedical: ${e.message}", e)
            null
        }
    }

    suspend fun updateMedical(request: MedicalDataDto): MedicalDataDto? {
        return try {
            api.updateMedical(request)
        } catch (e: Exception) {
            Log.e(tag, "Error updateMedical: ${e.message}", e)
            null
        }
    }

    suspend fun uploadProfilePhoto(photo: MultipartBody.Part): PhotoResponse? {
        return try {
            api.uploadProfilePhoto(photo)
        } catch (e: Exception) {
            Log.e(tag, "Error uploadProfilePhoto: ${e.message}", e)
            null
        }
    }
}
