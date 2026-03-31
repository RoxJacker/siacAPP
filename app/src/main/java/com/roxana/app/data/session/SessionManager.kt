package com.roxana.app.data.session

import android.content.Context
import androidx.appcompat.app.AppCompatActivity

class SessionManager(context: Context) {

    private val prefs = context.getSharedPreferences("session", AppCompatActivity.MODE_PRIVATE)

    fun saveSession(userId: String, token: String) {
        prefs.edit()
            .putString(KEY_USER_ID, userId)
            .putString(KEY_TOKEN, token)
            .apply()
    }

    fun clearSession() {
        prefs.edit()
            .remove(KEY_USER_ID)
            .remove(KEY_TOKEN)
            .apply()
    }

    fun getUserId(): String? = prefs.getString(KEY_USER_ID, null)

    fun getToken(): String? = prefs.getString(KEY_TOKEN, null)

    companion object {
        private const val KEY_USER_ID = "user_id"
        private const val KEY_TOKEN = "auth_token"
    }
}
