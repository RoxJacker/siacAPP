
package com.roxana.app.ui.dashboard.fragments

import com.google.android.material.textfield.TextInputEditText

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import android.location.Location
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.google.firebase.auth.FirebaseAuth
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.roxana.app.R
import com.roxana.app.data.datalayer.PhoneDataSender
import com.roxana.app.data.models.EmergencyContact
import com.roxana.app.data.remote.MedicalDataDto
import com.roxana.app.data.remote.ProfileRemoteRepository
import com.roxana.app.data.remote.ProfileUpdateRequest
import com.roxana.app.data.repository.ContactRepository
import com.roxana.app.data.repository.EmergencyNotificationRepository
import com.roxana.app.data.session.SessionManager
import com.roxana.app.databinding.FragmentProfileBinding
import com.roxana.app.ui.animation.playScreenEnterAnimation
import com.roxana.app.ui.auth.LoginActivity
import com.roxana.app.ui.animation.applyCloseTransition
import kotlinx.coroutines.launch
import android.content.pm.PackageManager
import android.telephony.SmsManager
import android.telephony.SubscriptionManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.io.File
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody.Companion.toRequestBody

class ProfileFragment : Fragment() {

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!
    private val contactRepository = ContactRepository()
    private val emergencyNotificationRepository = EmergencyNotificationRepository()
    private lateinit var sessionManager: SessionManager
    private lateinit var profileRepository: ProfileRemoteRepository
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var phoneDataSender: PhoneDataSender

    private var currentUserId: String = ""
    private var currentName: String = ""
    private var currentLastName: String = ""
    private var contactsCache: List<EmergencyContact> = emptyList()
    private var totalContactsCount: Int = 0
    private var pendingAddContactAfterPermission: Boolean = false
    private var pendingTestSmsAfterPermission: Boolean = false
    private var pendingTestSmsAfterLocationPermission: Boolean = false
    private var currentPhotoUri: Uri? = null
    private var lastMedicalData: MedicalDataDto? = null

    private val smsPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            Toast.makeText(requireContext(), getString(R.string.profile_sms_permission_granted), Toast.LENGTH_SHORT).show()
            if (pendingAddContactAfterPermission) {
                pendingAddContactAfterPermission = false
                mostrarDialogoAgregarContacto()
            }
            if (pendingTestSmsAfterPermission) {
                pendingTestSmsAfterPermission = false
                enviarSmsPrueba()
            }
        } else {
            Toast.makeText(requireContext(), getString(R.string.profile_sms_permission_denied), Toast.LENGTH_SHORT).show()
            pendingAddContactAfterPermission = false
            pendingTestSmsAfterPermission = false
        }
    }

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result[android.Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[android.Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted && pendingTestSmsAfterLocationPermission) {
            pendingTestSmsAfterLocationPermission = false
            requestCurrentLocationAndSendTestSms()
        } else if (pendingTestSmsAfterLocationPermission) {
            pendingTestSmsAfterLocationPermission = false
            Toast.makeText(requireContext(), getString(R.string.profile_location_permission_no_gps), Toast.LENGTH_SHORT).show()
            sendTestSms(null)
        }
    }

    private val pickPhotoLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            handleProfilePhotoSelected(uri)
        }
    }

    private val takePhotoLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) {
            currentPhotoUri?.let { handleProfilePhotoSelected(it) }
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.root.playScreenEnterAnimation()

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(requireContext())
        phoneDataSender = PhoneDataSender(requireContext())
        sessionManager = SessionManager(requireContext())
        profileRepository = ProfileRemoteRepository(sessionManager)

        cargarDatosPerfil()
        setupListeners()
    }

    private fun setupListeners() {
        binding.btnChangePhoto.setOnClickListener {
            mostrarDialogoCambiarFoto()
        }

        binding.btnEditProfile.setOnClickListener {
            mostrarDialogoEditarPerfil()
        }

        binding.btnLogout.setOnClickListener {
            cerrarSesion()
        }

        binding.btnEditMedical.setOnClickListener {
            mostrarDialogoEditarDatosMedicos()
        }

        binding.btnAddEmergencyContact.setOnClickListener {
            mostrarDialogoAgregarContacto()
        }

        binding.btnTestEmergencySms.setOnClickListener {
            enviarSmsPrueba()
        }

        binding.btnCallContact1.setOnClickListener {
            llamarContacto(0)
        }

        binding.btnCallContact2.setOnClickListener {
            llamarContacto(1)
        }

        binding.cardContact1.setOnClickListener {
            val contacto = contactsCache.getOrNull(0) ?: return@setOnClickListener
            mostrarDialogoGestionContacto(contacto)
        }

        binding.cardContact2.setOnClickListener {
            val contacto = contactsCache.getOrNull(1) ?: return@setOnClickListener
            mostrarDialogoGestionContacto(contacto)
        }
    }

    private fun cargarDatosPerfil() {
        viewLifecycleOwner.lifecycleScope.launch {
            val userId = sessionManager.getUserId().orEmpty()
            val fallbackEmail = sessionManager.getUserEmail().orEmpty()
            val fallbackName = sessionManager.getUserName().orEmpty()
            val fallbackLastName = sessionManager.getUserLastName().orEmpty()

            if (userId.isNotEmpty()) {
                currentUserId = userId

                val localFullName = listOf(fallbackName, fallbackLastName)
                    .filter { it.isNotBlank() }
                    .joinToString(" ")
                    .trim()

                if (localFullName.isNotBlank()) {
                    val binding = _binding ?: return@launch
                    binding.tvUserName.text = localFullName
                    binding.tvUserEmail.text = fallbackEmail.ifBlank { getString(R.string.profile_user_email_placeholder) }
                }

                val usuario = profileRepository.getProfile()
                if (usuario != null) {
                    val binding = _binding ?: return@launch
                    currentName = usuario.name.ifBlank { fallbackName }
                    currentLastName = usuario.last_name.ifBlank { fallbackLastName }

                    sessionManager.saveUserProfile(
                        currentName.ifBlank { getString(R.string.profile_user_name_placeholder) },
                        currentLastName,
                        usuario.email.ifBlank { fallbackEmail }
                    )

                    binding.tvUserName.text = "${currentName} ${currentLastName}".trim().ifBlank { fallbackName.ifBlank { getString(R.string.profile_user_name_placeholder) } }
                    binding.tvUserEmail.text = usuario.email.ifBlank { fallbackEmail.ifBlank { getString(R.string.profile_user_email_placeholder) } }
                    usuario.photo_url?.takeIf { it.isNotBlank() }?.let { renderProfilePhoto(it) }
                } else {
                    val binding = _binding ?: return@launch
                    val localName = listOf(fallbackName, fallbackLastName)
                        .filter { it.isNotBlank() }
                        .joinToString(" ")
                        .trim()
                    binding.tvUserName.text = localName.ifBlank { getString(R.string.profile_user_name_placeholder) }
                    binding.tvUserEmail.text = fallbackEmail.ifBlank { getString(R.string.profile_user_email_placeholder) }
                }

                cargarDatosMedicos()

                val contactos = contactRepository.obtenerContactos(userId)
                renderContactos(contactos)
            }
        }
    }

    private fun renderContactos(contactos: List<EmergencyContact>) {
        val binding = _binding ?: return
        totalContactsCount = contactos.size
        contactsCache = contactos
            .sortedWith(
                compareByDescending<EmergencyContact> { it.es_principal }
                    .thenByDescending { it.fecha_agregado }
            )
            .take(2)

        val maxReached = totalContactsCount >= 2
        binding.btnAddEmergencyContact.isEnabled = !maxReached
        binding.btnAddEmergencyContact.text = if (maxReached) {
            getString(R.string.profile_contacts_limit_reached)
        } else {
            getString(R.string.profile_add_emergency_contact)
        }

        val contacto1 = contactsCache.getOrNull(0)
        if (contacto1 != null) {
            binding.tvContact1Name.text = contacto1.nombre
            binding.tvContact1Info.text = "${contacto1.relacion} • ${contacto1.telefonoFormateado()}"
            binding.btnCallContact1.isEnabled = true
        } else {
            binding.tvContact1Name.text = getString(R.string.profile_no_primary_contact)
            binding.tvContact1Info.text = getString(R.string.profile_add_emergency_contact_hint)
            binding.btnCallContact1.isEnabled = false
        }

        val contacto2 = contactsCache.getOrNull(1)
        if (contacto2 != null) {
            binding.tvContact2Name.text = contacto2.nombre
            binding.tvContact2Info.text = "${contacto2.relacion} • ${contacto2.telefonoFormateado()}"
            binding.btnCallContact2.isEnabled = true
        } else {
            binding.tvContact2Name.text = getString(R.string.profile_no_secondary_contact)
            binding.tvContact2Info.text = getString(R.string.profile_add_secondary_contact_hint)
            binding.btnCallContact2.isEnabled = false
        }
    }

    private suspend fun cargarDatosMedicos() {
        val data = profileRepository.getMedical()
        lastMedicalData = data
        renderDatosMedicos(data)
    }

    private fun renderDatosMedicos(data: MedicalDataDto?) {
        val binding = _binding ?: return
        binding.tvBloodType.text = data?.tipo_sangre?.takeIf { it.isNotBlank() } ?: getString(R.string.profile_not_registered)
        binding.tvAllergies.text = data?.alergias?.takeIf { it.isNotBlank() } ?: getString(R.string.profile_not_registered)
        binding.tvMedications.text = data?.medicamentos?.takeIf { it.isNotBlank() } ?: getString(R.string.profile_not_registered)
        binding.tvConditions.text = data?.padecimientos?.takeIf { it.isNotBlank() } ?: getString(R.string.profile_not_registered)
        binding.tvMedicalNote.text = data?.nota?.takeIf { it.isNotBlank() } ?: getString(R.string.profile_no_note)
        binding.tvMedicalDoctor.text = data?.contacto_medico?.takeIf { it.isNotBlank() } ?: getString(R.string.profile_no_record)
        binding.tvMedicalPhone.text = data?.telefono_medico?.takeIf { it.isNotBlank() } ?: getString(R.string.profile_no_record)
        binding.tvHeight.text = getString(R.string.profile_not_registered)
        binding.tvWeight.text = getString(R.string.profile_not_registered)
    }

    private fun renderProfilePhoto(source: Any) {
        val binding = _binding ?: return
        Glide.with(this)
            .load(source)
            .placeholder(binding.ivProfilePhoto.drawable)
            .error(binding.ivProfilePhoto.drawable)
            .into(binding.ivProfilePhoto)
    }

    private fun mostrarDialogoEditarPerfil() {
        if (currentUserId.isBlank()) {
            Toast.makeText(requireContext(), getString(R.string.profile_no_active_session), Toast.LENGTH_SHORT).show()
            return
        }

        val container = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 8)
        }

        val nombreInput = EditText(requireContext()).apply {
            hint = getString(R.string.profile_edit_name_hint)
            setText(currentName)
        }

        val apellidoInput = EditText(requireContext()).apply {
            hint = getString(R.string.profile_edit_last_name_hint)
            setText(currentLastName)
        }

        container.addView(nombreInput)
        container.addView(apellidoInput)

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(getString(R.string.profile_edit_title))
            .setView(container)
            .setNegativeButton(getString(R.string.common_cancel), null)
            .setPositiveButton(getString(R.string.common_save), null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val nombre = nombreInput.text.toString().trim()
                val apellido = apellidoInput.text.toString().trim()

                if (nombre.isBlank() || apellido.isBlank()) {
                    Toast.makeText(requireContext(), getString(R.string.profile_edit_name_required), Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }

                lifecycleScope.launch {
                    val actualizado = profileRepository.updateProfile(
                        ProfileUpdateRequest(
                            name = nombre,
                            last_name = apellido
                        )
                    )

                    if (actualizado != null) {
                        Toast.makeText(requireContext(), getString(R.string.profile_edit_success), Toast.LENGTH_SHORT).show()
                        dialog.dismiss()
                        cargarDatosPerfil()
                    } else {
                        Toast.makeText(requireContext(), getString(R.string.profile_edit_error), Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        dialog.show()
    }

    private fun cerrarSesion() {
        FirebaseAuth.getInstance().signOut()
        sessionManager.clearSession()

        startActivity(Intent(requireContext(), LoginActivity::class.java))
        requireActivity().finish()
        requireActivity().applyCloseTransition()
    }

    private fun mostrarDialogoCambiarFoto() {
        if (currentUserId.isBlank()) {
            Toast.makeText(requireContext(), getString(R.string.profile_no_active_session), Toast.LENGTH_SHORT).show()
            return
        }

        val opciones = arrayOf(
            getString(R.string.profile_photo_option_camera),
            getString(R.string.profile_photo_option_gallery)
        )
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(getString(R.string.profile_photo_change_title))
            .setItems(opciones) { _, which ->
                when (which) {
                    0 -> lanzarCamara()
                    1 -> pickPhotoLauncher.launch("image/*")
                }
            }
            .show()
    }

    private fun lanzarCamara() {
        val file = createTempImageFile() ?: run {
            Toast.makeText(requireContext(), getString(R.string.profile_camera_open_error), Toast.LENGTH_SHORT).show()
            return
        }

        val uri = FileProvider.getUriForFile(
            requireContext(),
            "${requireContext().packageName}.fileprovider",
            file
        )
        currentPhotoUri = uri
        takePhotoLauncher.launch(uri)
    }

    private fun handleProfilePhotoSelected(uri: Uri) {
        renderProfilePhoto(uri)

        if (currentUserId.isBlank()) {
            Toast.makeText(requireContext(), getString(R.string.profile_no_active_session), Toast.LENGTH_SHORT).show()
            return
        }

        lifecycleScope.launch {
            val part = createPhotoPart(uri)
            if (part == null) {
                Toast.makeText(requireContext(), getString(R.string.profile_photo_prepare_error), Toast.LENGTH_SHORT).show()
                return@launch
            }

            val response = profileRepository.uploadProfilePhoto(part)
            val photoUrl = response?.photo_url
            if (photoUrl.isNullOrBlank()) {
                Toast.makeText(requireContext(), getString(R.string.profile_photo_upload_error), Toast.LENGTH_SHORT).show()
                return@launch
            }

            cacheProfilePhotoUrl(currentUserId, photoUrl)
            renderProfilePhoto(photoUrl)
            Toast.makeText(requireContext(), getString(R.string.profile_photo_updated), Toast.LENGTH_SHORT).show()
        }
    }

    private fun createTempImageFile(): File? {
        return try {
            val dir = File(requireContext().cacheDir, "profile").apply { mkdirs() }
            File.createTempFile("profile_", ".jpg", dir)
        } catch (_: Exception) {
            null
        }
    }

    private fun createPhotoPart(uri: Uri): okhttp3.MultipartBody.Part? {
        return try {
            val file = createTempImageFile() ?: return null
            requireContext().contentResolver.openInputStream(uri)?.use { input ->
                file.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return null

            val requestBody = file.readBytes().toRequestBody("image/*".toMediaTypeOrNull())
            okhttp3.MultipartBody.Part.createFormData("photo", file.name, requestBody)
        } catch (_: Exception) {
            null
        }
    }

    private fun mostrarDialogoEditarDatosMedicos() {
        if (currentUserId.isBlank()) {
            Toast.makeText(requireContext(), getString(R.string.profile_no_active_session), Toast.LENGTH_SHORT).show()
            return
        }

        val data = lastMedicalData ?: MedicalDataDto()

        val container = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 8)
        }

        val tipoInput = EditText(requireContext()).apply {
            hint = getString(R.string.profile_blood_type_hint)
            setText(data.tipo_sangre)
        }

        val alergiasInput = EditText(requireContext()).apply {
            hint = getString(R.string.profile_allergies_hint)
            setText(data.alergias)
        }

        val medicamentosInput = EditText(requireContext()).apply {
            hint = getString(R.string.profile_medications_hint)
            setText(data.medicamentos)
        }

        val padecimientosInput = EditText(requireContext()).apply {
            hint = getString(R.string.profile_conditions_hint)
            setText(data.padecimientos)
        }

        val notaInput = EditText(requireContext()).apply {
            hint = getString(R.string.profile_note_hint)
            setText(data.nota)
        }

        val medicoInput = EditText(requireContext()).apply {
            hint = getString(R.string.profile_doctor_hint)
            setText(data.contacto_medico)
        }

        val telefonoMedicoInput = EditText(requireContext()).apply {
            hint = getString(R.string.profile_doctor_phone_hint)
            inputType = InputType.TYPE_CLASS_PHONE
            setText(data.telefono_medico)
        }

        container.addView(tipoInput)
        container.addView(alergiasInput)
        container.addView(medicamentosInput)
        container.addView(padecimientosInput)
        container.addView(notaInput)
        container.addView(medicoInput)
        container.addView(telefonoMedicoInput)

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(getString(R.string.profile_edit_medical_title))
            .setView(container)
            .setNegativeButton(getString(R.string.common_cancel), null)
            .setPositiveButton(getString(R.string.common_save), null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val tipo = tipoInput.text.toString().trim().uppercase()
                if (!tipoSangreValido(tipo)) {
                    Toast.makeText(requireContext(), getString(R.string.profile_blood_type_invalid), Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }

                val alergias = alergiasInput.text.toString().trim()
                val medicamentos = medicamentosInput.text.toString().trim()
                val padecimientos = padecimientosInput.text.toString().trim()
                val nota = notaInput.text.toString().trim()
                val medico = medicoInput.text.toString().trim()
                val telefono = telefonoMedicoInput.text.toString().trim()

                lifecycleScope.launch {
                    val actualizado = profileRepository.updateMedical(
                        MedicalDataDto(
                            tipo_sangre = tipo,
                            alergias = alergias,
                            medicamentos = medicamentos,
                            padecimientos = padecimientos,
                            nota = nota,
                            contacto_medico = medico,
                            telefono_medico = telefono,
                            fecha_actualizacion = System.currentTimeMillis()
                        )
                    )

                    if (actualizado == null) {
                        Toast.makeText(requireContext(), getString(R.string.profile_update_error), Toast.LENGTH_SHORT).show()
                        return@launch
                    }

                    lastMedicalData = actualizado
                    renderDatosMedicos(actualizado)
                    phoneDataSender.syncMedicalData(
                        bloodType = actualizado.tipo_sangre,
                        allergies = actualizado.alergias,
                        medications = actualizado.medicamentos,
                        conditions = actualizado.padecimientos,
                        medicalNote = actualizado.nota
                    )

                    Toast.makeText(requireContext(), getString(R.string.profile_medical_updated), Toast.LENGTH_SHORT).show()
                    dialog.dismiss()
                }
            }
        }

        dialog.show()
    }

    private fun tipoSangreValido(tipo: String): Boolean {
        if (tipo.isBlank()) return true
        val validos = listOf("O+", "O-", "A+", "A-", "B+", "B-", "AB+", "AB-")
        return tipo in validos
    }

    private fun cacheProfilePhotoUrl(userId: String, url: String) {
        val prefs = requireContext().getSharedPreferences("profile_photo_cache", AppCompatActivity.MODE_PRIVATE)
        prefs.edit().putString("photo_url_$userId", url).apply()
    }

    private fun getCachedProfilePhotoUrl(userId: String): String? {
        val prefs = requireContext().getSharedPreferences("profile_photo_cache", AppCompatActivity.MODE_PRIVATE)
        return prefs.getString("photo_url_$userId", null)
    }

    private fun mostrarDialogoAgregarContacto() {
        if (currentUserId.isBlank()) {
            Toast.makeText(requireContext(), getString(R.string.profile_no_active_session), Toast.LENGTH_SHORT).show()
            return
        }

        if (totalContactsCount >= 2) {
            Toast.makeText(requireContext(), getString(R.string.profile_contacts_limit_toast), Toast.LENGTH_SHORT).show()
            return
        }

        if (!hasSmsPermission()) {
            pendingAddContactAfterPermission = true
            smsPermissionLauncher.launch(android.Manifest.permission.SEND_SMS)
            Toast.makeText(requireContext(), getString(R.string.profile_sms_permission_confirm_contact), Toast.LENGTH_SHORT).show()
            return
        }

        val container = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 8)
        }

        val nombreInput = EditText(requireContext()).apply {
            hint = getString(R.string.profile_contact_name_hint)
        }

        val telefonoInput = EditText(requireContext()).apply {
            hint = getString(R.string.profile_contact_phone_hint)
            inputType = InputType.TYPE_CLASS_PHONE
        }

        val relacionInput = EditText(requireContext()).apply {
            hint = getString(R.string.profile_contact_relation_hint)
        }

        val principalCheck = CheckBox(requireContext()).apply {
            text = getString(R.string.profile_contact_primary_label)
            isChecked = contactsCache.isEmpty()
        }

        container.addView(nombreInput)
        container.addView(telefonoInput)
        // Campo de email
        val emailInput = TextInputEditText(requireContext()).apply {
            hint = "Email de emergencia"
            inputType = android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
        }
        container.addView(emailInput)
        container.addView(relacionInput)
        container.addView(principalCheck)

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(getString(R.string.profile_contact_add_title))
            .setView(container)
            .setNegativeButton(getString(R.string.common_cancel), null)
            .setPositiveButton(getString(R.string.common_save), null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val nombre = nombreInput.text.toString().trim()
                val telefono = telefonoInput.text.toString().trim()
                val email = emailInput.text.toString().trim()
                val relacion = relacionInput.text.toString().trim()

                if (nombre.isBlank() || telefono.isBlank() || relacion.isBlank() || email.isBlank()) {
                    Toast.makeText(requireContext(), getString(R.string.profile_contact_fields_required), Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                    Toast.makeText(requireContext(), "Email inválido", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }

                lifecycleScope.launch {
                    val guardado = contactRepository.agregarContacto(
                        userId = currentUserId,
                        nombre = nombre,
                        telefono = telefono,
                        relacion = relacion,
                        email = email,
                        esPrincipal = principalCheck.isChecked
                    )

                    if (!guardado) {
                        Toast.makeText(requireContext(), getString(R.string.profile_contact_save_error), Toast.LENGTH_SHORT).show()
                        return@launch
                    }

                    enviarSmsConfirmacion(nombre, telefono)

                    val notificationResult = emergencyNotificationRepository
                        .notificarContactoAgregado(nombre, telefono)

                    Toast.makeText(requireContext(), notificationResult.message, Toast.LENGTH_LONG).show()
                    dialog.dismiss()
                    cargarDatosPerfil()
                }
            }
        }

        dialog.show()
    }

    private fun enviarSmsPrueba() {
        if (!hasSmsPermission()) {
            pendingTestSmsAfterPermission = true
            smsPermissionLauncher.launch(android.Manifest.permission.SEND_SMS)
            Toast.makeText(requireContext(), getString(R.string.profile_sms_permission_test), Toast.LENGTH_SHORT).show()
            return
        }

        if (!hasLocationPermission()) {
            pendingTestSmsAfterLocationPermission = true
            locationPermissionLauncher.launch(
                arrayOf(
                    android.Manifest.permission.ACCESS_FINE_LOCATION,
                    android.Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
            Toast.makeText(requireContext(), getString(R.string.profile_location_permission_gps), Toast.LENGTH_SHORT).show()
            return
        }

        requestCurrentLocationAndSendTestSms()
    }

    private fun requestCurrentLocationAndSendTestSms() {
        if (!isAdded || _binding == null) return

        val priority = if (ContextCompat.checkSelfPermission(
                requireContext(),
                android.Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            Priority.PRIORITY_HIGH_ACCURACY
        } else {
            Priority.PRIORITY_BALANCED_POWER_ACCURACY
        }

        fusedLocationClient.getCurrentLocation(priority, null)
            .addOnSuccessListener { location ->
                if (!isAdded || _binding == null) return@addOnSuccessListener
                if (location != null) {
                    saveLastLocation(location.latitude, location.longitude)
                    sendTestSms(location)
                } else {
                    fusedLocationClient.lastLocation
                        .addOnSuccessListener { lastLocation ->
                            if (!isAdded || _binding == null) return@addOnSuccessListener
                            if (lastLocation != null) {
                                saveLastLocation(lastLocation.latitude, lastLocation.longitude)
                            }
                            sendTestSms(lastLocation)
                        }
                        .addOnFailureListener {
                            if (!isAdded || _binding == null) return@addOnFailureListener
                            sendTestSms(null)
                        }
                }
            }
            .addOnFailureListener {
                if (!isAdded || _binding == null) return@addOnFailureListener
                sendTestSms(null)
            }
    }

    private fun sendTestSms(location: Location?) {
        val safeContext = context ?: return

        if (currentUserId.isBlank()) {
            Toast.makeText(safeContext, getString(R.string.profile_no_active_session), Toast.LENGTH_SHORT).show()
            return
        }

        val contactos = if (contactsCache.isNotEmpty()) {
            contactsCache
        } else {
            contactRepository.obtenerContactos(currentUserId)
        }

        if (contactos.isEmpty()) {
            Toast.makeText(safeContext, getString(R.string.profile_no_emergency_contacts), Toast.LENGTH_SHORT).show()
            return
        }

        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
        val ubicacion = when {
            location != null -> {
                val mapsLink = "https://maps.google.com/?q=${location.latitude},${location.longitude}"
                getString(
                    R.string.profile_location_format,
                    location.latitude,
                    location.longitude,
                    mapsLink
                )
            }
            else -> readLastLocation()?.let {
                val mapsLink = "https://maps.google.com/?q=${it.first},${it.second}"
                getString(
                    R.string.profile_location_format,
                    it.first,
                    it.second,
                    mapsLink
                )
            } ?: getString(R.string.profile_location_unavailable)
        }
        val mensaje = getString(
            R.string.profile_test_sms_message,
            currentName,
            currentLastName,
            ubicacion,
            timestamp
        )

        val smsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val subscriptionId = SubscriptionManager.getDefaultSmsSubscriptionId()
            SmsManager.getSmsManagerForSubscriptionId(subscriptionId)
        } else {
            @Suppress("DEPRECATION")
            SmsManager.getDefault()
        }
        var enviados = 0
        contactos.forEach { contacto ->
            val phoneNumber = normalizePhoneNumber(contacto.telefono)
            if (phoneNumber == null) return@forEach
            try {
                smsManager.sendTextMessage(phoneNumber, null, mensaje, null, null)
                enviados += 1
            } catch (_: Exception) {
            }
        }

        if (enviados > 0) {
            Toast.makeText(requireContext(), getString(R.string.profile_test_sms_sent), Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(requireContext(), getString(R.string.profile_test_sms_failed), Toast.LENGTH_SHORT).show()
        }
    }

    private fun llamarContacto(index: Int) {
        val contacto = contactsCache.getOrNull(index) ?: return
        val phoneUri = Uri.parse("tel:${contacto.telefono}")
        startActivity(Intent(Intent.ACTION_DIAL, phoneUri))
    }

    private fun enviarSmsConfirmacion(nombre: String, telefono: String) {
        if (!hasSmsPermission()) {
            Toast.makeText(requireContext(), getString(R.string.profile_contact_added_sms_permission_missing), Toast.LENGTH_SHORT).show()
            return
        }

        val phoneNumber = telefono.filter { it.isDigit() }
        if (phoneNumber.length < 10) {
            Toast.makeText(requireContext(), getString(R.string.profile_contact_added_phone_invalid), Toast.LENGTH_SHORT).show()
            return
        }

        val message = getString(R.string.profile_contact_added_message, nombre)
        try {
            @Suppress("DEPRECATION")
            val smsManager = SmsManager.getDefault()
            smsManager.sendTextMessage(phoneNumber, null, message, null, null)
        } catch (_: Exception) {
            Toast.makeText(requireContext(), getString(R.string.profile_contact_added_sms_failed), Toast.LENGTH_SHORT).show()
        }
    }

    private fun readLastLocation(): Pair<Double, Double>? {
        return try {
            val prefs = requireContext().getSharedPreferences("location_cache", AppCompatActivity.MODE_PRIVATE)
            val lat = prefs.getString("last_lat", null)?.toDoubleOrNull()
            val lon = prefs.getString("last_lon", null)?.toDoubleOrNull()
            if (lat != null && lon != null) lat to lon else null
        } catch (_: Exception) {
            null
        }
    }

    private fun saveLastLocation(latitude: Double, longitude: Double) {
        try {
            val prefs = requireContext().getSharedPreferences("location_cache", AppCompatActivity.MODE_PRIVATE)
            prefs.edit()
                .putString("last_lat", latitude.toString())
                .putString("last_lon", longitude.toString())
                .apply()
        } catch (_: Exception) {
        }
    }

    private fun normalizePhoneNumber(rawPhone: String): String? {
        val trimmed = rawPhone.trim()
        if (trimmed.isEmpty()) return null

        val cleaned = trimmed.filter { it.isDigit() || it == '+' }
        val normalized = if (cleaned.startsWith("+")) {
            "+" + cleaned.drop(1).filter { it.isDigit() }
        } else {
            cleaned.filter { it.isDigit() }
        }

        val digitsOnly = normalized.filter { it.isDigit() }
        return if (digitsOnly.length >= 10) normalized else null
    }

    private fun hasSmsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            requireContext(),
            android.Manifest.permission.SEND_SMS
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            requireContext(),
            android.Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            requireContext(),
            android.Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    private fun mostrarDialogoGestionContacto(contacto: EmergencyContact) {
        val container = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 8)
        }

        val nombreInput = EditText(requireContext()).apply {
            hint = getString(R.string.profile_contact_name_hint)
            setText(contacto.nombre)
        }

        val telefonoInput = EditText(requireContext()).apply {
            hint = getString(R.string.profile_contact_phone_hint)
            inputType = InputType.TYPE_CLASS_PHONE
            setText(contacto.telefono)
        }

        val relacionInput = EditText(requireContext()).apply {
            hint = getString(R.string.profile_contact_relation_hint)
            setText(contacto.relacion)
        }

        val principalCheck = CheckBox(requireContext()).apply {
            text = getString(R.string.profile_contact_primary_label)
            isChecked = contacto.es_principal
        }

        container.addView(nombreInput)
        container.addView(telefonoInput)
        container.addView(relacionInput)
        container.addView(principalCheck)

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(getString(R.string.profile_contact_edit_title))
            .setView(container)
            .setNegativeButton(getString(R.string.common_cancel), null)
            .setNeutralButton(getString(R.string.common_delete), null)
            .setPositiveButton(getString(R.string.common_save), null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val nombre = nombreInput.text.toString().trim()
                val telefono = telefonoInput.text.toString().trim()
                val relacion = relacionInput.text.toString().trim()

                if (nombre.isBlank() || telefono.isBlank() || relacion.isBlank()) {
                    Toast.makeText(requireContext(), getString(R.string.profile_contact_fields_required), Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }

                lifecycleScope.launch {
                    val actualizado = contactRepository.actualizarContacto(
                        contactId = contacto._id.toHexString(),
                        nombre = nombre,
                        telefono = telefono,
                        relacion = relacion,
                        esPrincipal = principalCheck.isChecked
                    )

                    if (actualizado) {
                        Toast.makeText(requireContext(), getString(R.string.profile_contact_updated), Toast.LENGTH_SHORT).show()
                        dialog.dismiss()
                        cargarDatosPerfil()
                    } else {
                        Toast.makeText(requireContext(), getString(R.string.profile_update_error), Toast.LENGTH_SHORT).show()
                    }
                }
            }

            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle(getString(R.string.profile_contact_delete_title))
                    .setMessage(getString(R.string.profile_contact_delete_message))
                    .setNegativeButton(getString(R.string.common_cancel), null)
                    .setPositiveButton(getString(R.string.common_delete)) { _, _ ->
                        lifecycleScope.launch {
                            val eliminado = contactRepository.eliminarContacto(contacto._id.toHexString())
                            if (eliminado) {
                                Toast.makeText(requireContext(), getString(R.string.profile_contact_deleted), Toast.LENGTH_SHORT).show()
                                dialog.dismiss()
                                cargarDatosPerfil()
                            } else {
                                Toast.makeText(requireContext(), getString(R.string.profile_delete_error), Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                    .show()
            }
        }

        dialog.show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}