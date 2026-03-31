package com.roxana.app.data.emergency

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.roxana.app.data.models.EmergencyContact
import java.io.File

object EmergencyEmailSender {
    fun sendEmailWithPhoto(context: Context, contact: EmergencyContact, photoFile: File) {
        val emailIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/image"
            putExtra(Intent.EXTRA_EMAIL, arrayOf(contact.email))
            putExtra(Intent.EXTRA_SUBJECT, "Alerta de emergencia SIAC")
            putExtra(Intent.EXTRA_TEXT, "Se ha detectado una emergencia. Se adjunta una foto tomada automáticamente.")
            val uri = Uri.fromFile(photoFile)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(emailIntent, "Enviar email de emergencia..."))
    }
}
