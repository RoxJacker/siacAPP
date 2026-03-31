package com.roxana.app.utils

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.core.app.NotificationCompat
import com.roxana.app.R
import com.roxana.app.presentation.MainActivity

object WatchAlertNotifier {

    private const val CHANNEL_SILENT = "siac_fatigue_silent"
    private const val CHANNEL_SOUND = "siac_fatigue_sound"
    private const val NOTIFICATION_ID = 2201

    fun showFatigueAlert(
        context: Context,
        level: String,
        alertType: String,
        notificationsEnabled: Boolean,
        vibrationEnabled: Boolean
    ) {
        val shouldSound = alertType == "sonora" || alertType == "ambas"
        val shouldNotify = notificationsEnabled || shouldSound
        val shouldVibrate = vibrationEnabled && shouldSound

        if (!shouldNotify && !shouldVibrate) return

        val channelId = if (shouldSound) CHANNEL_SOUND else CHANNEL_SILENT
        ensureChannel(context, channelId, shouldSound)

        if (shouldVibrate) {
            vibrate(context)
        }

        if (!shouldNotify) return

        val intent = Intent(context, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE
        )

        val title = "SIAC - Alerta de fatiga"
        val message = when (level) {
            "critica" -> "Fatiga critica detectada"
            "leve" -> "Fatiga leve detectada"
            else -> "Fatiga detectada"
        }

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(message)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID, notification)
    }

    private fun ensureChannel(context: Context, channelId: String, withSound: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(channelId) != null) return

        val channelName = if (withSound) {
            "Alertas de fatiga (sonido)"
        } else {
            "Alertas de fatiga"
        }

        val importance = NotificationManager.IMPORTANCE_HIGH
        val channel = NotificationChannel(channelId, channelName, importance).apply {
            enableVibration(withSound)
            setShowBadge(false)
            if (withSound) {
                val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                val attributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                setSound(soundUri, attributes)
            }
        }

        manager.createNotificationChannel(channel)
    }

    private fun vibrate(context: Context) {
        val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
        val pattern = longArrayOf(0, 300, 150, 300, 150, 600)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(pattern, -1)
        }
    }
}
