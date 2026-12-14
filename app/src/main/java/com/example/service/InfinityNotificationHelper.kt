package com.example.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object InfinityNotificationHelper {
    const val CHANNEL_FOREGROUND = "infinity_foreground_channel"
    const val CHANNEL_BACKGROUND = "infinity_background_channel"
    const val NOTIFICATION_FOREGROUND_ID = 1001
    const val NOTIFICATION_BACKGROUND_ID = 1002

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val fgChannel = NotificationChannel(
                CHANNEL_FOREGROUND,
                "Orquestador en Primer Plano",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Mantiene activo el monitoreo de Infinity AOS en primer plano"
            }
            val bgChannel = NotificationChannel(
                CHANNEL_BACKGROUND,
                "Tareas en Segundo Plano",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Avisos de WorkManager, indexación RAG y conectores MCP"
            }
            manager.createNotificationChannel(fgChannel)
            manager.createNotificationChannel(bgChannel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun buildForegroundNotification(context: Context, statusText: String): Notification {
        ensureChannels(context)
        val launchIntent = Intent(context, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(context, CHANNEL_FOREGROUND)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle("Infinity AOS · Primer plano")
            .setContentText(statusText)
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .build()
    }

    fun showBackgroundNotification(context: Context, title: String, message: String) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        val launchIntent = Intent(context, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            context,
            1,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_BACKGROUND)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_BACKGROUND_ID, notification)
        } catch (_: SecurityException) {
            // Permission revoked concurrently
        }
    }
}
