package com.roxana.app.ui.auth

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.roxana.app.databinding.ActivityLoginBinding
import com.roxana.app.data.repository.UserRepository
import com.roxana.app.ui.dashboard.DashboardActivity
import kotlinx.coroutines.launch

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private val userRepository = UserRepository()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupListeners()
    }

    private fun setupListeners() {
        binding.btnLogin.setOnClickListener {
            val email = binding.etEmail.text.toString()
            val password = binding.etPassword.text.toString()

            if (validarCampos(email, password)) {
                iniciarSesion(email, password)
            }
        }

        binding.btnRegistro.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }
    }

    private fun validarCampos(email: String, password: String): Boolean {
        if (email.isBlank()) {
            binding.etEmail.error = "Ingresa tu correo"
            return false
        }
        if (password.isBlank()) {
            binding.etPassword.error = "Ingresa tu contraseña"
            return false
        }
        return true
    }

    private fun iniciarSesion(email: String, password: String) {
        binding.btnLogin.isEnabled = false
        binding.btnLogin.text = "Iniciando..."

        lifecycleScope.launch {
            val usuario = userRepository.iniciarSesion(email, password)

            if (usuario != null) {
                // Guardar sesión
                val prefs = getSharedPreferences("session", MODE_PRIVATE)
                prefs.edit().putString("user_id", usuario._id.toHexString()).apply()

                Toast.makeText(this@LoginActivity, "Bienvenido ${usuario.nombre}", Toast.LENGTH_SHORT).show()

                startActivity(Intent(this@LoginActivity, DashboardActivity::class.java))
                finish()
            } else {
                Toast.makeText(this@LoginActivity, "Correo o contraseña incorrectos", Toast.LENGTH_SHORT).show()
                binding.btnLogin.isEnabled = true
                binding.btnLogin.text = "Iniciar Sesión"
            }
        }
    }
}