package com.roxana.app.ui.auth

import com.roxana.app.R
import android.app.DatePickerDialog
import android.os.Bundle
import android.os.Build
import android.Manifest
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Toast
import com.roxana.app.ui.BaseActivity
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import androidx.lifecycle.lifecycleScope
import com.roxana.app.databinding.ActivityRegisterBinding
import com.roxana.app.data.remote.AuthRemoteRepository
import com.roxana.app.data.remote.RegisterRequest
import com.roxana.app.data.session.SessionManager
import com.roxana.app.ui.animation.applyCloseTransition
import com.roxana.app.ui.animation.playScreenEnterAnimation
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class RegisterActivity : BaseActivity() {

    private lateinit var binding: ActivityRegisterBinding
    private lateinit var authRepository: AuthRemoteRepository
    private val birthDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        isLenient = false
    }
    private val minAgeYears = 18

    private val permissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result.values.all { it }
        if (!granted) {
            Toast.makeText(this, getString(R.string.register_permissions_required), Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRegisterBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.playScreenEnterAnimation()

        authRepository = AuthRemoteRepository(SessionManager(this))

        setupListeners()
    }

    private fun setupListeners() {
        setupBirthDatePicker()

        binding.btnRegistrar.setOnClickListener {
            val nombre = binding.etNombre.text.toString()
            val apellido = binding.etApellido.text.toString()
            val email = binding.etEmail.text.toString()
            val phone = binding.etPhone.text.toString()
            val birthDate = binding.etBirthDate.text.toString()
            val password = binding.etPassword.text.toString()
            val passwordConfirm = binding.etPasswordConfirm.text.toString()

            if (validarCampos(
                    nombre,
                    apellido,
                    email,
                    phone,
                    birthDate,
                    password,
                    passwordConfirm
                )
            ) {
                registrarUsuario(nombre, apellido, email, phone, birthDate, password)
            }
        }

        binding.tvLogin.setOnClickListener {
            finish()
            requireBackAnimation()
        }
    }

    private fun validarCampos(
        nombre: String,
        apellido: String,
        email: String,
        phone: String,
        birthDate: String,
        password: String,
        passwordConfirm: String
    ): Boolean {
        val nameRegex = Regex("^[\\p{L} .'-]+$")

        if (nombre.isBlank()) {
            binding.etNombre.error = getString(R.string.register_error_name_required)
            return false
        }
        if (!nameRegex.matches(nombre.trim())) {
            binding.etNombre.error = getString(R.string.register_error_name_no_numbers)
            return false
        }
        if (nombre.trim().length < 2 || nombre.trim().length > 25) {
            binding.etNombre.error = getString(R.string.register_error_name_length, 2, 25)
            return false
        }
        if (apellido.isBlank()) {
            binding.etApellido.error = getString(R.string.register_error_last_name_required)
            return false
        }
        if (!nameRegex.matches(apellido.trim())) {
            binding.etApellido.error = getString(R.string.register_error_last_name_no_numbers)
            return false
        }
        if (apellido.trim().length < 2 || apellido.trim().length > 25) {
            binding.etApellido.error = getString(R.string.register_error_last_name_length, 2, 25)
            return false
        }
        if (email.isBlank()) {
            binding.etEmail.error = getString(R.string.register_error_email_required)
            return false
        }
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.etEmail.error = getString(R.string.register_error_email_invalid)
            return false
        }
        if (phone.isBlank()) {
            binding.etPhone.error = getString(R.string.register_error_phone_required)
            return false
        }
        val normalizedPhone = phone.filter { it.isDigit() }
        if (normalizedPhone.length !in 10..15) {
            binding.etPhone.error = getString(R.string.register_error_phone_invalid)
            return false
        }
        if (birthDate.isBlank()) {
            binding.etBirthDate.error = getString(R.string.register_error_birthdate_required)
            return false
        }
        if (!isValidAge(birthDate)) {
            binding.etBirthDate.error = getString(R.string.register_error_min_age, minAgeYears)
            return false
        }
        if (!ensureRequiredPermissions()) {
            return false
        }
        if (password.length < 6) {
            binding.etPassword.error = getString(R.string.register_error_password_min)
            return false
        }
        if (password != passwordConfirm) {
            binding.etPasswordConfirm.error = getString(R.string.register_error_password_mismatch)
            return false
        }
        if (!binding.cbTerms.isChecked) {
            Toast.makeText(this, getString(R.string.register_error_terms_required), Toast.LENGTH_SHORT).show()
            return false
        }
        return true
    }

    private fun registrarUsuario(
        nombre: String,
        apellido: String,
        email: String,
        phone: String,
        birthDate: String,
        password: String
    ) {
        binding.btnRegistrar.isEnabled = false
        binding.btnRegistrar.text = getString(R.string.register_button_loading)

        lifecycleScope.launch {
            val registrado = authRepository.register(
                RegisterRequest(
                    name = nombre,
                    last_name = apellido,
                    email = email,
                    password = password,
                    phone = phone,
                    birth_date = birthDate,
                    terms_accepted = true
                )
            )

            if (registrado) {
                Toast.makeText(this@RegisterActivity, getString(R.string.register_success), Toast.LENGTH_SHORT).show()
                finish()
                requireBackAnimation()
            } else {
                Toast.makeText(this@RegisterActivity, getString(R.string.register_error_email_taken), Toast.LENGTH_SHORT).show()
                binding.btnRegistrar.isEnabled = true
                binding.btnRegistrar.text = getString(R.string.register_button_retry)
            }
        }
    }

    private fun setupBirthDatePicker() {
        binding.etBirthDate.setOnClickListener {
            val calendar = Calendar.getInstance()
            val picker = DatePickerDialog(
                this,
                { _, year, month, dayOfMonth ->
                    val picked = Calendar.getInstance().apply {
                        set(Calendar.YEAR, year)
                        set(Calendar.MONTH, month)
                        set(Calendar.DAY_OF_MONTH, dayOfMonth)
                    }
                    binding.etBirthDate.setText(birthDateFormat.format(picked.time))
                },
                calendar.get(Calendar.YEAR) - 18,
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
            )
            picker.show()
        }
    }

    private fun isValidAge(dateText: String): Boolean {
        val parsed = try {
            birthDateFormat.parse(dateText)
        } catch (_: Exception) {
            null
        } ?: return false

        val birth = Calendar.getInstance().apply { time = parsed }
        val today = Calendar.getInstance()

        var age = today.get(Calendar.YEAR) - birth.get(Calendar.YEAR)
        if (today.get(Calendar.DAY_OF_YEAR) < birth.get(Calendar.DAY_OF_YEAR)) {
            age -= 1
        }
        return age >= minAgeYears
    }

    private fun ensureRequiredPermissions(): Boolean {
        val missing = getRequiredPermissions().filter { permission ->
            ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED
        }

        if (missing.isEmpty()) return true

        permissionsLauncher.launch(missing.toTypedArray())
        Toast.makeText(this, getString(R.string.register_permissions_prompt), Toast.LENGTH_SHORT).show()
        return false
    }

    private fun getRequiredPermissions(): List<String> {
        val permissions = mutableListOf(
            Manifest.permission.SEND_SMS,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.CAMERA
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        return permissions
    }

    private fun requireBackAnimation() {
        applyCloseTransition()
    }
}