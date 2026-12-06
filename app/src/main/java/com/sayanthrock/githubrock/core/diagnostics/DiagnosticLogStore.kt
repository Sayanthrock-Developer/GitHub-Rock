package com.sayanthrock.githubrock.core.diagnostics

import android.content.Context
import android.os.Build
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Small, bounded, app-owned diagnostic journal. It deliberately records lifecycle and
 * uncaught-crash metadata only; it never records GitHub responses, credentials, or user content.
 */
object DiagnosticLogStore {
    private const val FILE_NAME = "session.log"
    private const val MAX_BYTES = 256 * 1024
    private val lock = Any()
    @Volatile private var initialized = false

    fun initialize(context: Context) {
        if (initialized) return
        synchronized(lock) {
            if (initialized) return
            record(context, "Application process started")
            val previous = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, error ->
                record(context, "Uncaught exception on thread ${thread.name}:\n${error.stackTraceToString()}")
                previous?.uncaughtException(thread, error)
            }
            initialized = true
        }
    }

    fun record(context: Context, message: String) {
        synchronized(lock) {
            runCatching {
                val file = File(context.filesDir, FILE_NAME)
                val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date())
                val entry = "[$timestamp] $message\n"
                if (file.exists() && file.length() + entry.toByteArray().size > MAX_BYTES) {
                    val previous = file.readText().takeLast(MAX_BYTES / 2)
                    file.writeText(previous)
                }
                file.appendText(entry)
            }
        }
    }

    fun createReport(context: Context): File {
        val report = File(context.cacheDir, "diagnostics/github-rock-diagnostics.txt")
        report.parentFile?.mkdirs()
        val session = File(context.filesDir, FILE_NAME).takeIf(File::exists)?.readText().orEmpty()
        report.writeText(buildString {
            appendLine("GitHub Rock diagnostic report")
            appendLine("Generated: ${Date()}")
            appendLine("App version: ${runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "unknown"}")
            appendLine("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine()
            appendLine("Recent app session events and crash details")
            appendLine("Note: this report contains app lifecycle/crash metadata only. It excludes GitHub tokens, API responses, and user content. Crash traces and device metadata may still contain app-related details; review before sharing.")
            appendLine()
            append(session.ifBlank { "No session events have been recorded yet." })
        })
        return report
    }

    fun preview(context: Context): String = runCatching {
        val text = createReport(context).readText()
        text.takeLast(1800)
    }.getOrDefault("Unable to prepare diagnostic preview.")
}
