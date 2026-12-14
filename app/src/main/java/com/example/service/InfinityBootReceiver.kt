package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.local.PreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class InfinityBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = PreferencesRepository(context).settingsFlow.first()
                val usbSessionFile = java.io.File(context.filesDir, "usb_ttech_session.json")
                val usbResumeSuffix = if (prefs.usbTtechPersistAcrossReboot && usbSessionFile.exists()) {
                    " · USB TTech listo para reconexión"
                } else ""
                if (prefs.bootAutoStartEnabled || (prefs.usbTtechPersistAcrossReboot && prefs.usbTtechAutoWatch)) {
                    if (prefs.foregroundNotificationsEnabled &&
                        InfinityNotificationHelper.hasNotificationPermission(context)
                    ) {
                        runCatching {
                            OrchestratorForegroundService.start(
                                context,
                                "Núcleo Studio reactivado al inicio · ${prefs.activeLocalModel}$usbResumeSuffix"
                            )
                        }
                    }
                    if (prefs.backgroundNotificationsEnabled &&
                        InfinityNotificationHelper.hasNotificationPermission(context)
                    ) {
                        BackgroundSyncWorker.enqueueDiagnosticNotification(context, delaySeconds = 5L)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
