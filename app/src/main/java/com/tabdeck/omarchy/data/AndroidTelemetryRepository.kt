package com.tabdeck.omarchy.data

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Process
import android.os.StatFs
import android.os.SystemClock
import com.tabdeck.omarchy.domain.TelemetryRepository
import com.tabdeck.omarchy.model.SystemTelemetry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Real device telemetry. Never invents numbers:
 * - RAM: ActivityManager.MemoryInfo
 * - Storage: StatFs on app-private storage
 * - Battery: BatteryManager + ACTION_BATTERY_CHANGED
 * - CPU: /proc/stat when readable; otherwise app-process CPU from Process.getElapsedCpuTime();
 *        if neither is available yet the value stays null ("N/A").
 */
class AndroidTelemetryRepository(context: Context) : TelemetryRepository {

    private val appContext = context.applicationContext
    private val activityManager =
        appContext.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    private val batteryManager =
        appContext.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
    private val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)

    private var lastProcTotal = -1L
    private var lastProcIdle = -1L
    private var lastAppCpuMs = -1L
    private var lastAppWallMs = -1L
    private var procBlocked = false

    override suspend fun sample(): SystemTelemetry = withContext(Dispatchers.IO) {
        val mem = ActivityManager.MemoryInfo().also { activityManager.getMemoryInfo(it) }
        val stat = StatFs(appContext.filesDir.absolutePath)
        val battery = readBattery()
        val cpu = readCpu()

        SystemTelemetry(
            cpuPercent = cpu.first,
            cpuSource = cpu.second,
            ramUsedBytes = (mem.totalMem - mem.availMem).coerceAtLeast(0L),
            ramTotalBytes = mem.totalMem,
            storageFreeBytes = stat.availableBytes,
            storageTotalBytes = stat.totalBytes,
            batteryPercent = battery.first,
            batteryTemperatureC = battery.second,
            isCharging = battery.third,
        )
    }

    private fun readBattery(): Triple<Int?, Float?, Boolean?> {
        var percent: Int? = null
        var temperature: Float? = null
        var charging: Boolean? = null
        try {
            val capacity = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            if (capacity in 0..100) percent = capacity
        } catch (_: Exception) {
            // Fall back to the sticky broadcast below.
        }
        try {
            val intent: Intent? = appContext.registerReceiver(
                null,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            )
            if (intent != null) {
                if (percent == null) {
                    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                    if (level >= 0 && scale > 0) {
                        percent = (level * 100f / scale).toInt().coerceIn(0, 100)
                    }
                }
                val temp = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
                if (temp != Int.MIN_VALUE && temp > 0) temperature = temp / 10f
                val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
                charging = plugged != 0 ||
                    status == BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == BatteryManager.BATTERY_STATUS_FULL
            }
        } catch (_: Exception) {
            // Leave values null; the UI shows N/A.
        }
        return Triple(percent, temperature, charging)
    }

    /** Returns (percent or null, source label). */
    private fun readCpu(): Pair<Float?, String> {
        if (!procBlocked) {
            try {
                val line = File("/proc/stat").bufferedReader().use { it.readLine() }
                if (line != null && line.startsWith("cpu ")) {
                    val parts = line.trim().split(Regex("\\s+")).drop(1)
                    val values = parts.mapNotNull { it.toLongOrNull() }
                    if (values.size >= 4) {
                        val total = values.take(8).sum()
                        val idle = values[3] + (values.getOrNull(4) ?: 0L)
                        var percent: Float? = null
                        if (lastProcTotal >= 0 && total > lastProcTotal) {
                            val dTotal = total - lastProcTotal
                            val dIdle = idle - lastProcIdle
                            percent = ((dTotal - dIdle) * 100f / dTotal).coerceIn(0f, 100f)
                        }
                        lastProcTotal = total
                        lastProcIdle = idle
                        return percent to "SYSTEM"
                    }
                }
            } catch (_: Exception) {
                procBlocked = true
            }
        }
        // App-process CPU as a fallback. This is real data for this app only.
        return try {
            val nowCpu = Process.getElapsedCpuTime()
            val nowWall = SystemClock.elapsedRealtime()
            var percent: Float? = null
            if (lastAppCpuMs >= 0 && nowWall > lastAppWallMs) {
                val dCpu = (nowCpu - lastAppCpuMs).coerceAtLeast(0L)
                val dWall = nowWall - lastAppWallMs
                percent = (dCpu * 100f / (dWall.toFloat() * cores)).coerceIn(0f, 100f)
            }
            lastAppCpuMs = nowCpu
            lastAppWallMs = nowWall
            percent to "APP"
        } catch (_: Exception) {
            null to "N/A"
        }
    }
}
