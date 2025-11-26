package com.roxana.app.ui.auth

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.roxana.app.databinding.ActivityRegisterBinding
import com.roxana.app.data.repository.UserRepository
import kotlinx.coroutines.launch

class RegisterActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRegisterBinding
    private val userRepository = UserRepository()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRegisterBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupListeners()
    }

    private fun setupListeners() {
        binding.btnRegistrar.setOnClickListener {
            val nombre = binding.etNombre.text.toString()
            val apellido = binding.etApellido.text.toString()
            val email = binding.etEmail.text.toString()
            val password = binding.etPassword.text.toString()
            val passwordConfirm = binding.etPasswordConfirm.text.toString()

            if (validarCampos(nombre, apellido, email, password, passwordConfirm)) {
                registrarUsuario(nombre, apellido, email, password)
            }
        }

        binding.btnVolver.setOnClickListener {
            finish()
        }
    }

    private fun validarCampos(
        nombre: String,
        apellido: String,
        email: String,
        password: String,
        passwordConfirm: String
    ): Boolean {
        if (nombre.isBlank()) {
            binding.etNombre.error = "Ingresa tu nombre"
            return false
        }
        if (apellido.isBlank()) {
            binding.etApellido.error = "Ingresa tu apellido"
            return false
        }
        if (email.isBlank()) {
            binding.etEmail.error = "Ingresa tu correo"
            return false
        }
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.etEmail.error = "Correo inválido"
            return false
        }
        if (password.length < 6) {
            binding.etPassword.error = "Mínimo 6 caracteres"
            return false
        }
        if (password != passwordConfirm) {
            binding.etPasswordConfirm.error = "Las contraseñas no coinciden"
            return false
        }
        return true
    }

    private fun registrarUsuario(nombre: String, apellido: String, email: String, password: String) {
        binding.btnRegistrar.isEnabled = false
        binding.btnRegistrar.text = "Registrando..."

        lifecycleScope.launch {
            val usuario = userRepository.registrarUsuario(nombre, apellido, email, password)

            if (usuario != null) {
                Toast.makeText(this@RegisterActivity, "Cuenta creada exitosamente", Toast.LENGTH_SHORT).show()
                finish()
            } else {
                Toast.makeText(this@RegisterActivity, "El correo ya está registrado", Toast.LENGTH_SHORT).show()
                binding.btnRegistrar.isEnabled = true
                binding.btnRegistrar.text = "Registrar"
            }
        }
    }
}