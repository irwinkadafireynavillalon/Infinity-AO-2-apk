package com.example.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder

class OrchestratorForegroundService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val status = intent?.getStringExtra(EXTRA_STATUS)
            ?: "Orquestador activo · Memoria local y conectores listos"
        val notification = InfinityNotificationHelper.buildForegroundNotification(this, status)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                InfinityNotificationHelper.NOTIFICATION_FOREGROUND_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(InfinityNotificationHelper.NOTIFICATION_FOREGROUND_ID, notification)
        }
        return START_STICKY
    }

    companion object {
        private const val ACTION_STOP = "com.example.service.ACTION_STOP_FOREGROUND"
        private const val EXTRA_STATUS = "extra_status"

        fun start(context: Context, status: String = "Orquestador Infinity en ejecución") {
            val intent = Intent(context, OrchestratorForegroundService::class.java).apply {
                putExtra(EXTRA_STATUS, status)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, OrchestratorForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
