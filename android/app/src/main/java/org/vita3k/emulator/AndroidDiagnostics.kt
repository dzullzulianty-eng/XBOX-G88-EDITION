package org.vita3k.emulator

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.BatteryManager
import android.os.Debug
import android.os.Process
import android.os.PowerManager
import android.os.SystemClock
import android.util.Base64
import android.util.Log
import org.vita3k.emulator.data.AppStorage
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.system.exitProcess

/**
 * Persists Android frontend events and uncaught Java/Kotlin exceptions.
 * Native renderer diagnostics are written by Vita3K to vita3k.log.
 */
object AndroidDiagnostics {
    private const val TAG = "Vita3K-Diagnostics"
    private const val MAX_EVENT_LOG_BYTES = 512 * 1024L
    private const val MAX_EVENT_TAIL_BYTES = 48 * 1024
    private const val MAX_NATIVE_TAIL_BYTES = 180 * 1024
    private const val MAX_CRASH_TAIL_BYTES = 64 * 1024
    private const val MAX_NATIVE_TOMBSTONE_BYTES = 48 * 1024
    private const val MAX_GAME_SESSION_LOG_BYTES = 1024 * 1024L
    private const val MAX_GAME_SESSION_TAIL_BYTES = 96 * 1024
    private const val KEY_OPEN_SESSION_ID = "open_game_session_id"
    private const val KEY_OPEN_SESSION_TITLE = "open_game_session_title"
    private const val KEY_OPEN_SESSION_STARTED_WALL = "open_game_session_started_wall"
    private const val KEY_OPEN_SESSION_STARTED_ELAPSED = "open_game_session_started_elapsed"
    private const val KEY_LAST_SAMPLE_CPU_MS = "last_sample_cpu_ms"
    private const val KEY_LAST_SAMPLE_ELAPSED_MS = "last_sample_elapsed_ms"
    private const val KEY_TOTAL_GAME_SESSION_COUNT = "total_game_session_count"
    private const val DIAGNOSTICS_PREFS = "vita3k_diagnostics"
    private const val KEY_LAST_ACTIVE_GAME_ID = "last_active_game_id"
    private val ioLock = Any()

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var activeGameId: String = ""

    @JvmStatic
    fun install(context: Context) {
        val app = context.applicationContext
        synchronized(ioLock) {
            if (appContext != null) return
            appContext = app
            activeGameId = app.getSharedPreferences(DIAGNOSTICS_PREFS, Context.MODE_PRIVATE)
                .getString(KEY_LAST_ACTIVE_GAME_ID, "").orEmpty()
            val previous = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, error ->
                writeCrashReport(app, thread, error)
                try {
                    if (previous != null) {
                        previous.uncaughtException(thread, error)
                    } else {
                        Process.killProcess(Process.myPid())
                        exitProcess(10)
                    }
                } catch (handlerError: Throwable) {
                    Log.e(TAG, "Platform uncaught-exception handler failed after report was saved.", handlerError)
                    Process.killProcess(Process.myPid())
                    exitProcess(10)
                }
            }
        }
        record("PROCESS_START android=" + Build.VERSION.RELEASE +
            " api=" + Build.VERSION.SDK_INT +
            " device=" + Build.MANUFACTURER + " " + Build.MODEL)
        recoverInterruptedGameSession(app)
    }

    @JvmStatic
    fun setActiveGameId(gameId: String?) {
        val normalized = gameId.orEmpty()
        activeGameId = normalized
        appContext?.getSharedPreferences(DIAGNOSTICS_PREFS, Context.MODE_PRIVATE)?.edit()?.let { preferences ->
            if (normalized.isBlank()) {
                preferences.remove(KEY_LAST_ACTIVE_GAME_ID)
            } else {
                preferences.putString(KEY_LAST_ACTIVE_GAME_ID, normalized)
            }
            preferences.apply()
        }
        record(if (normalized.isBlank()) "GAME_ID_CLEARED" else "GAME_START titleId=" + normalized)
    }

    @JvmStatic
    fun record(message: String) {
        val line = timestamp() + " | " + message
        Log.i(TAG, message)
        val app = appContext ?: return
        synchronized(ioLock) {
            runCatching {
                val directory = diagnosticsDirectory(app)
                val file = File(directory, "frontend-events.log")
                if (file.exists() && file.length() > MAX_EVENT_LOG_BYTES) {
                    val previous = File(directory, "frontend-events.previous.log")
                    previous.delete()
                    file.renameTo(previous)
                }
                file.appendText(line + "\n", Charsets.UTF_8)
            }.onFailure { Log.w(TAG, "Could not persist diagnostic event.", it) }
        }
    }

    @JvmStatic
    fun recordError(message: String, error: Throwable) {
        Log.e(TAG, message, error)
        val writer = StringWriter()
        error.printStackTrace(PrintWriter(writer))
        record(message + "\n" + writer.toString())
    }

    @JvmStatic
    fun buildReport(context: Context): String {
        val app = context.applicationContext
        val nativeLog = File(AppStorage.storageRootPath(app), "vita3k.log")
        val report = buildString {
            appendLine("Vita3K Android diagnostic report")
            appendLine("Generated: " + timestamp())
            appendLine("Android: " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")")
            appendLine("Device: " + Build.MANUFACTURER + " " + Build.MODEL)
            appendLine("Active / last known game: " + activeGameId.ifBlank { "none recorded" })
            appendLine("App package: " + app.packageName)
            appendLine()
            appendLine("===== Latest Java/Kotlin crash =====")
            appendLine(readTail(File(diagnosticsDirectory(app), "crash_latest.txt"), MAX_CRASH_TAIL_BYTES)
                .ifBlank { "No uncaught Java/Kotlin crash report has been recorded." })
            appendLine()
            appendLine("===== Android frontend events =====")
            appendLine(readTail(File(diagnosticsDirectory(app), "frontend-events.log"), MAX_EVENT_TAIL_BYTES)
                .ifBlank { "No frontend event log is available." })
            appendLine()
            appendLine("===== Automatic game-session log =====")
            appendLine(readTail(File(diagnosticsDirectory(app), "game-sessions.log"), MAX_GAME_SESSION_TAIL_BYTES)
                .ifBlank { "No automatic game-session log is available yet. Launch a game to begin recording." })
            appendLine()
            appendLine("===== Vita3K native log (vita3k.log) =====")
            appendLine(readTail(nativeLog, MAX_NATIVE_TAIL_BYTES)
                .ifBlank { "vita3k.log is not available at: " + nativeLog.absolutePath })
            appendLine()
            appendLine("===== Android process exit history =====")
            appendLine(readHistoricalProcessExits(app))
            appendLine()
            appendLine("Note: Native tombstone protobuf is supplied by Android when available (Android 12+). The OS may return no trace or overwrite older traces.")
        }
        return report.takeLast(
            MAX_NATIVE_TAIL_BYTES + MAX_EVENT_TAIL_BYTES + MAX_CRASH_TAIL_BYTES +
                MAX_GAME_SESSION_TAIL_BYTES + 160 * 1024
        )
    }

    /**
     * Starts a persistent local record for one emulator run. An unclosed
     * previous session is kept as an interrupted session so crashes and
     * process kills remain visible in the next diagnostic report.
     */
    @JvmStatic
    fun startGameSession(context: Context, gameId: String?, gameTitle: String?) {
        val normalizedId = safeSessionField(gameId.orEmpty())
        if (normalizedId.isBlank()) return

        val app = context.applicationContext
        val prefs = app.getSharedPreferences(DIAGNOSTICS_PREFS, Context.MODE_PRIVATE)
        synchronized(ioLock) {
            val previousId = prefs.getString(KEY_OPEN_SESSION_ID, "").orEmpty()
            if (previousId.isNotBlank()) {
                val previousElapsed = prefs.getLong(KEY_OPEN_SESSION_STARTED_ELAPSED, 0L)
                val durationSeconds = if (previousElapsed > 0L) {
                    ((SystemClock.elapsedRealtime() - previousElapsed).coerceAtLeast(0L) / 1000L)
                } else {
                    -1L
                }
                appendGameSessionLineLocked(
                    app,
                    "SESSION_INTERRUPTED time=${timestamp()} gameId=${safeSessionField(previousId)} " +
                        "reason=replaced_before_close durationSec=$durationSeconds"
                )
            }

            val nowWall = System.currentTimeMillis()
            val nowElapsed = SystemClock.elapsedRealtime()
            val title = safeSessionField(gameTitle.orEmpty()).ifBlank { "unknown" }
            prefs.edit()
                .putString(KEY_OPEN_SESSION_ID, normalizedId)
                .putString(KEY_OPEN_SESSION_TITLE, title)
                .putLong(KEY_OPEN_SESSION_STARTED_WALL, nowWall)
                .putLong(KEY_OPEN_SESSION_STARTED_ELAPSED, nowElapsed)
                .putInt(KEY_TOTAL_GAME_SESSION_COUNT, prefs.getInt(KEY_TOTAL_GAME_SESSION_COUNT, 0) + 1)
                .remove(KEY_LAST_SAMPLE_CPU_MS)
                .remove(KEY_LAST_SAMPLE_ELAPSED_MS)
                .apply()

            appendGameSessionLineLocked(
                app,
                "SESSION_START time=${timestamp()} gameId=$normalizedId title=$title " +
                    "android=${Build.VERSION.RELEASE} api=${Build.VERSION.SDK_INT} " +
                    "device=${safeSessionField(Build.MANUFACTURER + "_" + Build.MODEL)} " +
                    "hardware=${safeSessionField(Build.HARDWARE)} " +
                    "abis=${safeSessionField(Build.SUPPORTED_ABIS.joinToString(","))}"
            )
        }
        setActiveGameId(normalizedId)
        record("GAME_SESSION_START titleId=$normalizedId")
    }

    @JvmStatic
    fun endGameSession(context: Context, reason: String) {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(DIAGNOSTICS_PREFS, Context.MODE_PRIVATE)
        var endedId = ""
        var durationSeconds = -1L
        synchronized(ioLock) {
            endedId = prefs.getString(KEY_OPEN_SESSION_ID, "").orEmpty()
            if (endedId.isBlank()) return
            val startedElapsed = prefs.getLong(KEY_OPEN_SESSION_STARTED_ELAPSED, 0L)
            if (startedElapsed > 0L) {
                durationSeconds = (SystemClock.elapsedRealtime() - startedElapsed).coerceAtLeast(0L) / 1000L
            }
            appendGameSessionLineLocked(
                app,
                "SESSION_END time=${timestamp()} gameId=${safeSessionField(endedId)} " +
                    "reason=${safeSessionField(reason)} durationSec=$durationSeconds"
            )
            prefs.edit()
                .remove(KEY_OPEN_SESSION_ID)
                .remove(KEY_OPEN_SESSION_TITLE)
                .remove(KEY_OPEN_SESSION_STARTED_WALL)
                .remove(KEY_OPEN_SESSION_STARTED_ELAPSED)
                .remove(KEY_LAST_SAMPLE_CPU_MS)
                .remove(KEY_LAST_SAMPLE_ELAPSED_MS)
                .apply()
        }
        record("GAME_SESSION_END titleId=${safeSessionField(endedId)} reason=${safeSessionField(reason)} durationSec=$durationSeconds")
    }

    /**
     * Records system pressure at a low frequency while the game is foregrounded.
     * This deliberately avoids per-frame work and does not change game timing.
     */
    @JvmStatic
    fun recordGameSessionSample(context: Context) {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(DIAGNOSTICS_PREFS, Context.MODE_PRIVATE)
        synchronized(ioLock) {
            val gameId = prefs.getString(KEY_OPEN_SESSION_ID, "").orEmpty()
            if (gameId.isBlank()) return

            val nowElapsed = SystemClock.elapsedRealtime()
            val cpuNow = Process.getElapsedCpuTime()
            val previousElapsed = prefs.getLong(KEY_LAST_SAMPLE_ELAPSED_MS, 0L)
            val previousCpu = prefs.getLong(KEY_LAST_SAMPLE_CPU_MS, 0L)
            val cpuPercent = if (previousElapsed > 0L && previousCpu >= 0L && nowElapsed > previousElapsed) {
                val wallDelta = (nowElapsed - previousElapsed).toDouble()
                val cpuDelta = (cpuNow - previousCpu).coerceAtLeast(0L).toDouble()
                (cpuDelta / (wallDelta * Runtime.getRuntime().availableProcessors().coerceAtLeast(1)) * 100.0)
                    .coerceIn(0.0, 100.0)
            } else {
                null
            }

            val activityManager = app.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val memoryInfo = ActivityManager.MemoryInfo()
            if (activityManager != null) activityManager.getMemoryInfo(memoryInfo)
            val debugMemoryInfo = Debug.MemoryInfo()
            Debug.getMemoryInfo(debugMemoryInfo)

            val runtime = Runtime.getRuntime()
            val javaHeapUsedMiB = (runtime.totalMemory() - runtime.freeMemory()).toDouble() / (1024.0 * 1024.0)
            val appPssMiB = debugMemoryInfo.totalPss.toDouble() / 1024.0
            val nativeHeapMiB = Debug.getNativeHeapAllocatedSize().toDouble() / (1024.0 * 1024.0)
            val availableRamMiB = memoryInfo.availMem.toDouble() / (1024.0 * 1024.0)
            val totalRamMiB = memoryInfo.totalMem.toDouble() / (1024.0 * 1024.0)
            val thresholdMiB = memoryInfo.threshold.toDouble() / (1024.0 * 1024.0)

            val powerManager = app.getSystemService(Context.POWER_SERVICE) as? PowerManager
            val thermalStatus = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && powerManager != null) {
                runCatching { thermalStatusName(powerManager.currentThermalStatus) }.getOrDefault("unavailable")
            } else {
                "unsupported"
            }

            val batteryTemperatureC = runCatching {
                app.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                    ?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1)
                    ?.takeIf { it > 0 }
                    ?.div(10.0)
            }.getOrNull()

            val cpuText = cpuPercent?.let { String.format(Locale.US, "%.1f", it) } ?: "warming_up"
            val batteryText = batteryTemperatureC?.let { String.format(Locale.US, "%.1f", it) } ?: "unavailable"
            val line = buildString {
                append("SAMPLE time=").append(timestamp())
                append(" gameId=").append(safeSessionField(gameId))
                append(" processCpuPercent=").append(cpuText)
                append(" appPssMiB=").append(String.format(Locale.US, "%.1f", appPssMiB))
                append(" nativeHeapMiB=").append(String.format(Locale.US, "%.1f", nativeHeapMiB))
                append(" javaHeapUsedMiB=").append(String.format(Locale.US, "%.1f", javaHeapUsedMiB))
                append(" availableRamMiB=").append(String.format(Locale.US, "%.1f", availableRamMiB))
                append(" totalRamMiB=").append(String.format(Locale.US, "%.1f", totalRamMiB))
                append(" lowMemory=").append(memoryInfo.lowMemory)
                append(" lowMemoryThresholdMiB=").append(String.format(Locale.US, "%.1f", thresholdMiB))
                append(" thermal=").append(thermalStatus)
                append(" batteryTempC=").append(batteryText)
            }
            appendGameSessionLineLocked(app, line)
            prefs.edit()
                .putLong(KEY_LAST_SAMPLE_CPU_MS, cpuNow)
                .putLong(KEY_LAST_SAMPLE_ELAPSED_MS, nowElapsed)
                .apply()
        }
    }

    @JvmStatic
    fun recordGameSessionLifecycle(context: Context, event: String) {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(DIAGNOSTICS_PREFS, Context.MODE_PRIVATE)
        synchronized(ioLock) {
            val gameId = prefs.getString(KEY_OPEN_SESSION_ID, "").orEmpty()
            if (gameId.isBlank()) return
            appendGameSessionLineLocked(
                app,
                "LIFECYCLE time=${timestamp()} gameId=${safeSessionField(gameId)} event=${safeSessionField(event)}"
            )
        }
    }

    @JvmStatic
    fun getGameSessionSummary(context: Context): String {
        val app = context.applicationContext
        val tail = synchronized(ioLock) {
            readTail(File(diagnosticsDirectory(app), "game-sessions.log"), 8 * 1024)
        }
        if (tail.isBlank()) {
            return "No game sessions have been recorded yet. Start the game to begin automatic local logging."
        }
        val prefs = app.getSharedPreferences(DIAGNOSTICS_PREFS, Context.MODE_PRIVATE)
        val sessionCount = prefs.getInt(KEY_TOTAL_GAME_SESSION_COUNT, 0)
        val activeGameId = prefs.getString(KEY_OPEN_SESSION_ID, "").orEmpty()
        val currentSession = if (activeGameId.isBlank()) {
            "Current session: none"
        } else {
            "Current session: $activeGameId (running)"
        }
        val latest = tail.lineSequence().filter { it.isNotBlank() }.toList().takeLast(4).joinToString("\n")
        return "Recorded sessions: $sessionCount\n$currentSession\nLatest activity:\n$latest"
    }

    private fun recoverInterruptedGameSession(context: Context) {
        val prefs = context.getSharedPreferences(DIAGNOSTICS_PREFS, Context.MODE_PRIVATE)
        val gameId = prefs.getString(KEY_OPEN_SESSION_ID, "").orEmpty()
        if (gameId.isBlank()) return
        val startedElapsed = prefs.getLong(KEY_OPEN_SESSION_STARTED_ELAPSED, 0L)
        val durationSeconds = if (startedElapsed > 0L) {
            (SystemClock.elapsedRealtime() - startedElapsed).coerceAtLeast(0L) / 1000L
        } else {
            -1L
        }
        synchronized(ioLock) {
            appendGameSessionLineLocked(
                context,
                "SESSION_INTERRUPTED time=${timestamp()} gameId=${safeSessionField(gameId)} " +
                    "reason=process_restarted durationSec=$durationSeconds"
            )
            prefs.edit()
                .remove(KEY_OPEN_SESSION_ID)
                .remove(KEY_OPEN_SESSION_TITLE)
                .remove(KEY_OPEN_SESSION_STARTED_WALL)
                .remove(KEY_OPEN_SESSION_STARTED_ELAPSED)
                .remove(KEY_LAST_SAMPLE_CPU_MS)
                .remove(KEY_LAST_SAMPLE_ELAPSED_MS)
                .apply()
        }
        record("GAME_SESSION_INTERRUPTED titleId=${safeSessionField(gameId)} durationSec=$durationSeconds")
    }

    private fun appendGameSessionLineLocked(context: Context, line: String) {
        runCatching {
            val directory = diagnosticsDirectory(context)
            val file = File(directory, "game-sessions.log")
            if (file.exists() && file.length() > MAX_GAME_SESSION_LOG_BYTES) {
                val previous = File(directory, "game-sessions.previous.log")
                previous.delete()
                file.renameTo(previous)
            }
            file.appendText(line + "\n", Charsets.UTF_8)
        }.onFailure { Log.w(TAG, "Could not persist game-session diagnostic.", it) }
    }

    private fun safeSessionField(value: String): String =
        value.replace(Regex("[\r\n\t|]"), "_").take(96)

    private fun thermalStatusName(status: Int): String = when (status) {
        PowerManager.THERMAL_STATUS_NONE -> "none"
        PowerManager.THERMAL_STATUS_LIGHT -> "light"
        PowerManager.THERMAL_STATUS_MODERATE -> "moderate"
        PowerManager.THERMAL_STATUS_SEVERE -> "severe"
        PowerManager.THERMAL_STATUS_CRITICAL -> "critical"
        PowerManager.THERMAL_STATUS_EMERGENCY -> "emergency"
        PowerManager.THERMAL_STATUS_SHUTDOWN -> "shutdown"
        else -> "unknown_$status"
    }

    private fun writeCrashReport(context: Context, thread: Thread, error: Throwable) {
        val writer = StringWriter()
        error.printStackTrace(PrintWriter(writer))
        val report = buildString {
            appendLine("Vita3K Android uncaught exception")
            appendLine("Timestamp: " + timestamp())
            appendLine("Thread: " + thread.name + " (id=" + thread.id + ")")
            appendLine("Android: " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")")
            appendLine("Device: " + Build.MANUFACTURER + " " + Build.MODEL)
            appendLine("Active game: " + activeGameId.ifBlank { "unknown" })
            appendLine()
            append(writer.toString())
        }
        synchronized(ioLock) {
            runCatching {
                val directory = diagnosticsDirectory(context)
                File(directory, "crash_latest.txt").writeText(report, Charsets.UTF_8)
                File(directory, "frontend-events.log").appendText(
                    timestamp() + " | FATAL_UNCAUGHT_EXCEPTION thread=" + thread.name +
                        " gameId=" + activeGameId + "\n",
                    Charsets.UTF_8
                )
            }.onFailure { Log.e(TAG, "Could not save the uncaught-exception report.", it) }
        }
        Log.e(TAG, "Uncaught exception report saved.", error)
    }

    private fun readHistoricalProcessExits(context: Context): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return "Historical process exit reasons require Android 11 (API 30) or newer."
        }

        val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            ?: return "ActivityManager is unavailable."

        val exits = runCatching {
            manager.getHistoricalProcessExitReasons(context.packageName, 0, 5)
        }.getOrElse {
            return "Could not read historical process exit reasons: " + it.message.orEmpty()
        }
        if (exits.isEmpty()) {
            return "Android has no historical process exit records for this app."
        }

        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS Z", Locale.US)
        return buildString {
            exits.forEachIndexed { index, exit ->
                appendLine("[$index] time=${dateFormat.format(Date(exit.timestamp))}")
                appendLine("  reason=${exitReasonName(exit.reason)} status=${exit.status}")
                appendLine("  process=${exit.processName} pid=${exit.pid}")
                appendLine("  pss=${exit.pss} KB rss=${exit.rss} KB")
                exit.description?.takeIf { it.isNotBlank() }?.let { appendLine("  description=$it") }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                    && exit.reason == ApplicationExitInfo.REASON_CRASH_NATIVE
                ) {
                    val trace = runCatching {
                        exit.traceInputStream?.use { input -> readLimitedBytes(input, MAX_NATIVE_TOMBSTONE_BYTES + 1) }
                    }.getOrNull()
                    if (trace == null || trace.isEmpty()) {
                        appendLine("  nativeTombstoneTrace=unavailable")
                    } else {
                        val truncated = trace.size > MAX_NATIVE_TOMBSTONE_BYTES
                        val payload = if (truncated) trace.copyOf(MAX_NATIVE_TOMBSTONE_BYTES) else trace
                        appendLine("  nativeTombstoneProtobufBase64Truncated=$truncated")
                        appendLine("  nativeTombstoneProtobufBase64=" + Base64.encodeToString(payload, Base64.NO_WRAP))
                    }
                }
            }
        }
    }

    private fun readLimitedBytes(input: InputStream, maxBytes: Int): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        while (output.size() < maxBytes) {
            val remaining = maxBytes - output.size()
            val count = input.read(buffer, 0, minOf(buffer.size, remaining))
            if (count <= 0) break
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }

    private fun exitReasonName(reason: Int): String = when (reason) {
        ApplicationExitInfo.REASON_ANR -> "ANR"
        ApplicationExitInfo.REASON_CRASH -> "CRASH_JAVA"
        ApplicationExitInfo.REASON_CRASH_NATIVE -> "CRASH_NATIVE"
        ApplicationExitInfo.REASON_LOW_MEMORY -> "LOW_MEMORY"
        ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "EXCESSIVE_RESOURCE_USAGE"
        ApplicationExitInfo.REASON_USER_REQUESTED -> "USER_REQUESTED"
        ApplicationExitInfo.REASON_EXIT_SELF -> "EXIT_SELF"
        ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "INITIALIZATION_FAILURE"
        ApplicationExitInfo.REASON_DEPENDENCY_DIED -> "DEPENDENCY_DIED"
        ApplicationExitInfo.REASON_FREEZER -> "FREEZER"
        ApplicationExitInfo.REASON_OTHER -> "OTHER"
        else -> "UNKNOWN($reason)"
    }

    private fun diagnosticsDirectory(context: Context): File =
        File(context.filesDir, "diagnostics").apply { mkdirs() }

    private fun readTail(file: File, maxBytes: Int): String {
        if (!file.isFile || !file.canRead()) return ""
        return runCatching {
            FileInputStream(file).use { input ->
                val omitted = file.length() > maxBytes
                var remaining = (file.length() - maxBytes).coerceAtLeast(0L)
                while (remaining > 0L) {
                    val skipped = input.skip(remaining)
                    if (skipped <= 0L) break
                    remaining -= skipped
                }
                val content = input.readBytes().toString(Charsets.UTF_8)
                if (omitted) "[...earlier log bytes omitted...]\n" + content else content
            }
        }.getOrDefault("")
    }

    private fun timestamp(): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date())
}
