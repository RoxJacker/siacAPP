package com.roxana.app.ui.auth

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import com.roxana.app.ui.BaseActivity
import androidx.lifecycle.lifecycleScope
import com.roxana.app.databinding.ActivityLoginBinding
import com.roxana.app.data.remote.AuthRemoteRepository
import com.roxana.app.data.session.SessionManager
import com.roxana.app.R
import com.roxana.app.ui.animation.applyOpenTransition
import com.roxana.app.ui.animation.playScreenEnterAnimation
import com.roxana.app.ui.dashboard.DashboardActivity
import kotlinx.coroutines.launch

class LoginActivity : BaseActivity() {

    private lateinit var binding: ActivityLoginBinding
    private lateinit var authRepository: AuthRemoteRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.playScreenEnterAnimation()

        authRepository = AuthRemoteRepository(SessionManager(this))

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
            applyOpenTransition()
        }

        binding.tvForgotPassword.setOnClickListener {
            mostrarDialogoRecuperarContrasena()
        }
    }

    private fun mostrarDialogoRecuperarContrasena() {
        val dialogView = layoutInflater.inflate(R.layout.dialog_forgot_password, null)
        val etEmail = dialogView.findViewById<android.widget.EditText>(R.id.etForgotPasswordEmail)

        val dialog = androidx.appcompat.app.AlertDialog.Builder(this)
            .setView(dialogView)
            .setPositiveButton(R.string.forgot_password_send, null)
            .setNegativeButton(android.R.string.cancel, null)
            .create()

        dialog.setOnShowListener {
            val btn = dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE)
            btn.setOnClickListener {
                val email = etEmail.text.toString().trim()
                if (email.isBlank()) {
                    etEmail.error = getString(R.string.login_error_email_required)
                    return@setOnClickListener
                }
                lifecycleScope.launch {
                    btn.isEnabled = false
                    val ok = authRepository.forgotPassword(email)
                    btn.isEnabled = true
                    if (ok) {
                        Toast.makeText(this@LoginActivity, getString(R.string.forgot_password_success), Toast.LENGTH_LONG).show()
                        dialog.dismiss()
                    } else {
                        Toast.makeText(this@LoginActivity, getString(R.string.forgot_password_error), Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
        dialog.show()
    }

    private fun validarCampos(email: String, password: String): Boolean {
        if (email.isBlank()) {
            binding.etEmail.error = getString(R.string.login_error_email_required)
            return false
        }
        if (password.isBlank()) {
            binding.etPassword.error = getString(R.string.login_error_password_required)
            return false
        }
        return true
    }

    private fun iniciarSesion(email: String, password: String) {
        binding.btnLogin.isEnabled = false
        binding.btnLogin.text = getString(R.string.login_button_loading)

        lifecycleScope.launch {
            val usuario = authRepository.login(email, password)

            if (usuario != null) {
                Toast.makeText(this@LoginActivity, getString(R.string.login_welcome, usuario.name), Toast.LENGTH_SHORT).show()

                startActivity(Intent(this@LoginActivity, DashboardActivity::class.java))
                applyOpenTransition()
                finish()
            } else {
                Toast.makeText(this@LoginActivity, getString(R.string.login_error_invalid_credentials), Toast.LENGTH_SHORT).show()
                binding.btnLogin.isEnabled = true
                binding.btnLogin.text = getString(R.string.login_button)
            }
        }
    }
}