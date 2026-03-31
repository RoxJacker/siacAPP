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
    // Eliminado el cierre automático de sesión por inactividad
    // Ahora la sesión solo se cierra manualmente por el usuario
}
