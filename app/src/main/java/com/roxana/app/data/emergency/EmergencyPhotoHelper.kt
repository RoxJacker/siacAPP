package com.roxana.app.data.emergency

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

object EmergencyPhotoHelper {
    fun getPhotoFile(context: Context): File {
        val dir = File(context.cacheDir, "profile")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "emergency_photo.jpg")
    }

    fun getPhotoUri(context: Context): Uri {
        val file = getPhotoFile(context)
        return FileProvider.getUriForFile(
            context,
            context.packageName + ".fileprovider",
            file
        )
    }

    fun getCameraIntent(context: Context): Intent {
        val intent = Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE)
        val photoUri = getPhotoUri(context)
        intent.putExtra(android.provider.MediaStore.EXTRA_OUTPUT, photoUri)
        intent.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        return intent
    }
}
