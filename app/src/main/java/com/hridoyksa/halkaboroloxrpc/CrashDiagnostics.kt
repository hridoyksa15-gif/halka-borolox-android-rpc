package com.hridoyksa.halkaboroloxrpc

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Base64
import android.util.Log
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.PrintWriter
import java.io.StringWriter
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal object CrashDiagnostics {
    private const val TAG = "HalkaBoroloxRPC"
    private const val LOG_FILE = "discord-diagnostics.log"
    private const val REPORT_FILE = "discord-diagnostic-report.txt"
    private const val MAX_LOG_BYTES = 384 * 1024L
    private const val MAX_TRACE_BYTES = 48 * 1024
    private const val MAX_RECORD_CHARACTERS = 96 * 1024
    private const val PREFS = "crash_diagnostics"
    private const val LAST_EXIT_TIMESTAMP = "last_exit_timestamp"

    private val lock = Any()
    private var exceptionHandlerInstalled = false

    fun install(context: Context) {
        synchronized(lock) {
            if (exceptionHandlerInstalled) return

            val appContext = context.applicationContext
            val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, error ->
                record(
                    appContext,
                    "uncaught_exception thread=${thread.name}\n${stackTrace(error)}"
                )
                if (previousHandler != null) {
                    previousHandler.uncaughtException(thread, error)
                } else {
                    android.os.Process.killProcess(android.os.Process.myPid())
                }
            }
            exceptionHandlerInstalled = true
        }
    }

    fun record(context: Context, message: String) {
        val timestamp = SimpleDateFormat(
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            Locale.US
        ).format(Date())
        val line = "$timestamp ${sanitize(message).take(MAX_RECORD_CHARACTERS)}\n"

        try {
            synchronized(lock) {
                val file = File(context.filesDir, LOG_FILE)
                if (file.length() > MAX_LOG_BYTES) {
                    FileOutputStream(file, false).use { output ->
                        output.write("Older diagnostics were rotated.\n".toByteArray(StandardCharsets.UTF_8))
                        output.fd.sync()
                    }
                }
                FileOutputStream(file, true).use { output ->
                    output.write(line.toByteArray(StandardCharsets.UTF_8))
                    output.fd.sync()
                }
            }
        } catch (error: IOException) {
            Log.e(TAG, "Could not save diagnostic data.", error)
        } catch (error: SecurityException) {
            Log.e(TAG, "The app cannot write its diagnostic file.", error)
        }
    }

    fun capturePreviousExit(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            record(context, "previous_process_exit unavailable: Android API below 30")
            return
        }

        try {
            val activityManager =
                context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            if (activityManager == null) {
                record(context, "previous_process_exit unavailable: ActivityManager missing")
                return
            }

            val fatalReasons = setOf(
                ApplicationExitInfo.REASON_CRASH,
                ApplicationExitInfo.REASON_CRASH_NATIVE,
                ApplicationExitInfo.REASON_ANR,
                ApplicationExitInfo.REASON_SIGNALED
            )
            val exits = activityManager
                .getHistoricalProcessExitReasons(context.packageName, 0, 10)
            val exit = exits.firstOrNull {
                it.processName == context.packageName &&
                    it.reason in fatalReasons
            }
            if (exit == null) {
                record(context, "previous_process_exit: Android returned no recent fatal exit record")
                return
            }

            val preferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            if (exit.timestamp <= preferences.getLong(LAST_EXIT_TIMESTAMP, 0L)) return

            record(
                context,
                buildString {
                    appendLine("previous_process_exit")
                    appendLine("reason=${reasonName(exit.reason)} (${exit.reason})")
                    appendLine("process=${exit.processName}")
                    appendLine("timestamp=${Date(exit.timestamp)}")
                    appendLine("status=${exit.status}")
                    appendLine("importance=${exit.importance}")
                    appendLine("pss_kb=${exit.pss}")
                    appendLine("rss_kb=${exit.rss}")
                    appendLine("description=${exit.description.orEmpty()}")
                }
            )
            captureNativeTrace(context, exit)
            preferences.edit().putLong(LAST_EXIT_TIMESTAMP, exit.timestamp).commit()
        } catch (error: SecurityException) {
            record(context, "previous_process_exit unavailable: ${error.message}")
        } catch (error: RuntimeException) {
            record(context, "previous_process_exit read failed: ${error.message}")
        }
    }

    fun createReport(context: Context): File {
        val log = File(context.filesDir, LOG_FILE)
        val contents = if (log.exists()) {
            log.readText(StandardCharsets.UTF_8)
        } else {
            "No diagnostic events have been recorded yet.\n"
        }
        val version = try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "unknown"
        } catch (_: PackageManager.NameNotFoundException) {
            "unknown"
        } catch (_: RuntimeException) {
            "unknown"
        }
        val report = buildString {
            appendLine("Halka Borolox RPC diagnostic report")
            appendLine("App version: $version")
            appendLine("Android version: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Generated: ${Date()}")
            appendLine()
            appendLine("This report stays on this device unless you choose an app to share it with.")
            appendLine("Text logs redact OAuth tokens, authorization codes, and client secrets.")
            appendLine("An Android native tombstone, if included, is binary diagnostic data.")
            appendLine()
            append(contents)
        }
        val reportFile = File(context.filesDir, REPORT_FILE)
        FileOutputStream(reportFile, false).use { output ->
            output.write(report.toByteArray(StandardCharsets.UTF_8))
            output.fd.sync()
        }
        return reportFile
    }

    private fun captureNativeTrace(context: Context, exit: ApplicationExitInfo) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            record(context, "native_trace unavailable: Android API below 31")
            return
        }

        try {
            val trace = exit.traceInputStream?.use { input ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(4096)
                while (output.size() <= MAX_TRACE_BYTES) {
                    val remaining = MAX_TRACE_BYTES + 1 - output.size()
                    val count = input.read(buffer, 0, minOf(buffer.size, remaining))
                    if (count < 0) break
                    output.write(buffer, 0, count)
                }
                output.toByteArray()
            }

            if (trace == null || trace.isEmpty()) {
                record(context, "native_trace not provided by Android")
                return
            }

            val truncated = trace.size > MAX_TRACE_BYTES
            if (exit.reason == ApplicationExitInfo.REASON_CRASH_NATIVE) {
                record(
                    context,
                    "native_trace_protobuf_base64 bytes=${trace.size} truncated=$truncated\n" +
                        Base64.encodeToString(trace, Base64.NO_WRAP)
                )
            } else {
                val text =
                    String(trace.copyOf(minOf(trace.size, MAX_TRACE_BYTES)), StandardCharsets.UTF_8)
                val printable = text.count {
                    it == '\n' || it == '\r' || it == '\t' || !it.isISOControl()
                }
                if (printable * 100 / text.length.coerceAtLeast(1) >= 90) {
                    record(
                        context,
                        "process_trace_text${if (truncated) " (truncated)" else ""}\n$text"
                    )
                } else {
                    record(
                        context,
                        "process_trace captured by Android but omitted from the shareable text report " +
                            "because it is binary."
                    )
                }
            }
        } catch (error: IOException) {
            record(context, "native_trace read failed: ${error.message}")
        } catch (error: SecurityException) {
            record(context, "native_trace unavailable: ${error.message}")
        }
    }

    private fun reasonName(reason: Int): String = when (reason) {
        ApplicationExitInfo.REASON_CRASH -> "Java crash"
        ApplicationExitInfo.REASON_CRASH_NATIVE -> "Native crash"
        ApplicationExitInfo.REASON_ANR -> "App not responding"
        ApplicationExitInfo.REASON_SIGNALED -> "Process terminated by signal"
        else -> "Other"
    }

    private fun stackTrace(error: Throwable): String {
        val output = StringWriter()
        error.printStackTrace(PrintWriter(output))
        return output.toString()
    }

    private fun sanitize(value: String): String {
        val querySecret = Regex(
            "(?i)([?&](?:code|access_token|refresh_token|client_secret)=)[^&\\s\"']+"
        )
        val namedSecret = Regex(
            "(?i)(\\b(?:code|access_token|refresh_token|client_secret|authorization_code)\\b\\s*[:=]\\s*[\"']?)[^\\s,\"'}&]+"
        )
        val bearer = Regex("(?i)(Bearer\\s+)[A-Za-z0-9._~+/-]+=*")
        var preservingNativeTrace = false
        return value.lineSequence().joinToString("\n") { line ->
            if (preservingNativeTrace) {
                preservingNativeTrace = false
                line
            } else {
                preservingNativeTrace = line.startsWith("native_trace_protobuf_base64 ")
                line
                    .replace(querySecret, "$1[REDACTED]")
                    .replace(namedSecret, "$1[REDACTED]")
                    .replace(bearer, "$1[REDACTED]")
            }
        }
    }
}
