package com.roxana.app.data.emergency
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.core.app.ActivityCompat
import com.roxana.app.data.models.EmergencyContact
import java.io.File

/**
 * Activity invisible para tomar una foto automáticamente y enviar por email.
 * Se cierra sola después de tomar la foto y lanzar el intent de email.
 */
class EmergencyPhotoCaptureActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val email = intent.getStringExtra("contact_email") ?: run {
            finish()
            return
        }

        val photoUri = EmergencyPhotoHelper.getPhotoUri(this)
        val cameraIntent = EmergencyPhotoHelper.getCameraIntent(this)

        // Lanzar cámara y esperar resultado
        ActivityCompat.startActivityForResult(this, cameraIntent, 9001, null)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 9001 && resultCode == RESULT_OK) {
            // Foto tomada, enviar email
            val email = intent.getStringExtra("contact_email") ?: ""
            val photoFile = EmergencyPhotoHelper.getPhotoFile(this)
            val contact = EmergencyContact().apply { this.email = email }
            EmergencyEmailSender.sendEmailWithPhoto(this, contact, photoFile)
        }
        finish()
    }
}