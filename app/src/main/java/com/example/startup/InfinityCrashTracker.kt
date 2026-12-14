package com.example.startup

import android.content.Context
import android.os.Build
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object InfinityCrashTracker {

    private const val CRASH_FILE_NAME = "last_crash.txt"
    private var installed = false

    fun install(context: Context) {
        if (installed) return
        installed = true
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                val ts = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
                val payload = buildString {
                    appendLine("TIMESTAMP: $ts")
                    appendLine("THREAD: ${thread.name} (id=${thread.id})")
                    appendLine("APP: ${appContext.packageName}")
                    appendLine("DEVICE: ${Build.MANUFACTURER} ${Build.MODEL} | Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
                    appendLine("EXCEPTION:")
                    append(sw.toString())
                }
                File(appContext.filesDir, CRASH_FILE_NAME).writeText(payload)
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    fun readLastCrash(context: Context): String? {
        val file = File(context.applicationContext.filesDir, CRASH_FILE_NAME)
        if (!file.exists() || file.length() == 0L) return null
        return runCatching { file.readText() }.getOrNull()
    }

    fun clearLastCrash(context: Context): Boolean {
        val file = File(context.applicationContext.filesDir, CRASH_FILE_NAME)
        return !file.exists() || file.delete()
    }
}
