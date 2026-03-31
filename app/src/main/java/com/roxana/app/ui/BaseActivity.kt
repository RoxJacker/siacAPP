package com.roxana.app.ui

import android.content.Intent
import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.appcompat.app.AppCompatActivity
import com.roxana.app.data.session.SessionManager
import com.roxana.app.ui.auth.LoginActivity

open class BaseActivity : AppCompatActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase)
    }

    private val inactivityHandler = Handler(Looper.getMainLooper())
    private val logoutRunnable = Runnable { performInactivityLogout() }

    override fun onResume() {
        super.onResume()
        scheduleInactivityTimeout()
    }

    override fun onPause() {
        super.onPause()
        cancelInactivityTimeout()
    }

    override fun onDestroy() {
        super.onDestroy()
        cancelInactivityTimeout()
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        scheduleInactivityTimeout()
    }

    protected open fun shouldTrackInactivity(): Boolean {
        return !SessionManager(this).getToken().isNullOrBlank()
    }

    private fun scheduleInactivityTimeout() {
        if (!shouldTrackInactivity()) return
        inactivityHandler.removeCallbacks(logoutRunnable)
        inactivityHandler.postDelayed(logoutRunnable, INACTIVITY_TIMEOUT_MS)
    }

    private fun cancelInactivityTimeout() {
        inactivityHandler.removeCallbacks(logoutRunnable)
    }

    private fun performInactivityLogout() {
        if (!shouldTrackInactivity()) return
        SessionManager(this).clearSession()
        val intent = Intent(this, LoginActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        startActivity(intent)
    }

    companion object {
        private const val INACTIVITY_TIMEOUT_MS = 5 * 60 * 1000L
    }
}
