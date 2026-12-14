package com.example.service

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.local.InfinityDatabase
import com.example.data.local.InfinityRepository
import com.example.data.local.StudioEventHistoryEntity
import java.util.UUID
import java.util.concurrent.TimeUnit

class BackgroundSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val db = InfinityDatabase.getInstance(applicationContext)
        val dao = db.infinityDao()
        val repo = InfinityRepository(applicationContext, dao)
        val diag = repo.getDiagnostics()

        dao.insertEventHistory(
            StudioEventHistoryEntity(
                id = UUID.randomUUID().toString(),
                category = "Autónomo",
                title = "Auditoría silenciosa WorkManager",
                detail = "${diag.motorCentralDirsCount} carpetas en motor_central/ · ${diag.availableRamMb} MB RAM libre.",
                createdAt = System.currentTimeMillis()
            )
        )

        InfinityNotificationHelper.showBackgroundNotification(
            context = applicationContext,
            title = "Infinity AOS · Segundo plano",
            message = "Auditoría silenciosa: ${diag.motorCentralDirsCount} carpetas en motor_central/, ${diag.availableRamMb} MB RAM libre."
        )
        return Result.success()
    }

    companion object {
        private const val PERIODIC_AUDIT_WORK = "infinity_periodic_studio_audit"

        fun enqueueDiagnosticNotification(context: Context, delaySeconds: Long = 2L) {
            val request = OneTimeWorkRequestBuilder<BackgroundSyncWorker>()
                .setInitialDelay(delaySeconds, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context).enqueue(request)
        }

        fun schedulePeriodicAudit(context: Context, repeatHours: Int) {
            val hours = repeatHours.coerceIn(1, 24).toLong()
            val request = PeriodicWorkRequestBuilder<BackgroundSyncWorker>(hours, TimeUnit.HOURS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_AUDIT_WORK,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }
    }
}
