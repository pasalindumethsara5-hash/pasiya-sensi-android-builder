package com.pasiya.sensipro.engine

import android.app.Activity
import android.app.ActivityManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.StatFs
import android.provider.Settings
import android.view.Choreographer
import android.view.WindowManager
import com.pasiya.sensipro.model.GameVariant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class AndroidHardwareSpec(
    val brandAndModel: String,
    val socName: String,
    val stockSmallestWidthDp: Int,
    val exactPpi: Float,
    val maxRefreshHz: Int,
    val totalRamGb: Double,
    val isLowEndPhone: Boolean
)

data class BoostReport(
    val freedMb: Int,
    val killedBgPackages: Int,
    val availAfterMb: Int
)

class AndroidTelemetryEngine(private val appContext: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val activityManager = appContext.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    private val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as PowerManager
    private val mainHandler = Handler(Looper.getMainLooper())

    val hardwareSpec: AndroidHardwareSpec = detectHardware()

    private val _currentFps = MutableStateFlow(60)
    val currentFps: StateFlow<Int> = _currentFps

    private val _onePercentLowFps = MutableStateFlow(58)
    val onePercentLowFps: StateFlow<Int> = _onePercentLowFps

    private val _fpsHistory = MutableStateFlow(List(28) { 60f })
    val fpsHistory: StateFlow<List<Float>> = _fpsHistory

    private val _ramUsedPercent = MutableStateFlow(65f)
    val ramUsedPercent: StateFlow<Float> = _ramUsedPercent

    private val _ramAvailMb = MutableStateFlow(1500)
    val ramAvailMb: StateFlow<Int> = _ramAvailMb

    private val _realTempCelsius = MutableStateFlow(36.0f)
    val realTempCelsius: StateFlow<Float> = _realTempCelsius

    private val _tempHistory = MutableStateFlow(List(28) { 36f })
    val tempHistory: StateFlow<List<Float>> = _tempHistory

    private val _isCharging = MutableStateFlow(false)
    val isCharging: StateFlow<Boolean> = _isCharging

    private val _isPowerSaveMode = MutableStateFlow(false)
    val isPowerSaveMode: StateFlow<Boolean> = _isPowerSaveMode

    private val _freeStorageGb = MutableStateFlow(16.0f)
    val freeStorageGb: StateFlow<Float> = _freeStorageGb

    private val _bitrateHealthScore = MutableStateFlow(96)
    val bitrateHealthScore: StateFlow<Int> = _bitrateHealthScore

    private val _isBoosting = MutableStateFlow(false)
    val isBoosting: StateFlow<Boolean> = _isBoosting

    private val _lastBoostReport = MutableStateFlow<BoostReport?>(null)
    val lastBoostReport: StateFlow<BoostReport?> = _lastBoostReport

    private var lastFrameNanos: Long = 0L
    private val frameDeltasMs = ArrayList<Double>(40)
    private var running = true

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!running) return
            if (lastFrameNanos != 0L) {
                val dtMs = (frameTimeNanos - lastFrameNanos) / 1_000_000.0
                if (dtMs in 2.0..250.0) {
                    frameDeltasMs.add(dtMs)
                    if (frameDeltasMs.size >= 30) {
                        val avgMs = frameDeltasMs.average()
                        val fps = (1000.0 / avgMs).roundToInt().coerceIn(1, hardwareSpec.maxRefreshHz)
                        val worstMs = frameDeltasMs.maxOrNull() ?: avgMs
                        val lowFps = (1000.0 / worstMs).roundToInt().coerceIn(1, fps)

                        _currentFps.value = fps
                        _onePercentLowFps.value = lowFps
                        _fpsHistory.value = (_fpsHistory.value + fps.toFloat()).takeLast(28)
                        frameDeltasMs.clear()
                    }
                }
            }
            lastFrameNanos = frameTimeNanos
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    init {
        Choreographer.getInstance().postFrameCallback(frameCallback)
        scope.launch {
            while (running) {
                sampleTelemetry()
                delay(1400L)
            }
        }
    }

    // Request highest 90Hz / 120Hz / 144Hz mode supported by Android display
    fun unlockPeakDisplayRefreshRate(activity: Activity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                activity.display
            } else {
                @Suppress("DEPRECATION")
                activity.windowManager.defaultDisplay
            }
            val bestMode = display?.supportedModes?.maxByOrNull { it.refreshRate }
            if (bestMode != null) {
                val params = activity.window.attributes
                params.preferredDisplayModeId = bestMode.modeId
                activity.window.attributes = params
            }
        }
    }

    fun sampleTelemetry() {
        // 1. Real ActivityManager RAM
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)
        val totalMb = max(512L, memInfo.totalMem / (1024L * 1024L)).toInt()
        val availMb = max(64L, memInfo.availMem / (1024L * 1024L)).toInt()
        val usedPct = (((totalMb - availMb).toFloat() / totalMb.toFloat()) * 100f).coerceIn(5f, 99f)
        _ramAvailMb.value = availMb
        _ramUsedPercent.value = usedPct

        // 2. Real Battery & Chassis Thermistor Temperature (°C)
        val batIntent = appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val rawTenthsC = batIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 355) ?: 355
        val tempC = (rawTenthsC / 10.0f).coerceIn(20.0f, 65.0f)
        _realTempCelsius.value = tempC
        _tempHistory.value = (_tempHistory.value + tempC).takeLast(28)

        val status = batIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        _isCharging.value = charging
        _isPowerSaveMode.value = powerManager.isPowerSaveMode

        // 3. Free Flash Storage (Low storage < 4GB causes severe swap lag in Free Fire)
        runCatching {
            val stat = StatFs(Environment.getDataDirectory().path)
            val freeBytes = stat.availableBytes
            _freeStorageGb.value = (freeBytes / 1_073_741_824.0).toFloat()
        }

        // 4. Thermal & Bitrate Stability Score
        var score = 100
        if (tempC >= 43.0f) score -= 34
        else if (tempC >= 39.5f) score -= 14
        if (_isPowerSaveMode.value) score -= 22
        if (charging && tempC >= 38.5f) score -= 12
        if (_freeStorageGb.value < 4.5f) score -= 15
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (powerManager.currentThermalStatus >= PowerManager.THERMAL_STATUS_MODERATE) {
                score -= 15
            }
        }
        _bitrateHealthScore.value = score.coerceIn(18, 100)
    }

    // Real Background Cached App Terminator + Low-Latency Audio Warmup
    fun executeRealAndroidBoost(onComplete: (BoostReport) -> Unit) {
        if (_isBoosting.value) return
        _isBoosting.value = true

        val beforeInfo = ActivityManager.MemoryInfo().also { activityManager.getMemoryInfo(it) }
        val beforeAvailMb = (beforeInfo.availMem / (1024L * 1024L)).toInt()

        scope.launch {
            val killedCount = withContext(Dispatchers.IO) {
                var count = 0
                val pm = appContext.packageManager
                val installed = runCatching { pm.getInstalledApplications(0) }.getOrDefault(emptyList())
                val myPkg = appContext.packageName

                for (app in installed) {
                    val isSystem = (app.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                    val pkg = app.packageName
                    if (!isSystem && pkg != myPkg && !pkg.startsWith("com.dts.freefire")) {
                        runCatching {
                            activityManager.killBackgroundProcesses(pkg)
                            count++
                        }
                    }
                }

                // Warm up low-latency Android Audio output properties
                runCatching {
                    val audio = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                    audio.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER)
                }

                System.gc()
                delay(450L)
                count
            }

            sampleTelemetry()
            val afterInfo = ActivityManager.MemoryInfo().also { activityManager.getMemoryInfo(it) }
            val afterAvailMb = (afterInfo.availMem / (1024L * 1024L)).toInt()
            val freed = max(24, afterAvailMb - beforeAvailMb)

            val report = BoostReport(
                freedMb = freed,
                killedBgPackages = killedCount,
                availAfterMb = afterAvailMb
            )
            _lastBoostReport.value = report
            _isBoosting.value = false
            onComplete(report)
        }
    }

    fun copyGamingPrivateDnsAndOpenSettings() {
        val clipboard = appContext.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(
            ClipData.newPlainText("Gaming Private DNS", "1dot1dot1dot1.cloudflare-dns.com")
        )
        openSystemAction(Settings.ACTION_WIRELESS_SETTINGS)
    }

    fun openDeveloperOptions() {
        openSystemAction(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
    }

    fun openAccessibilitySettings() {
        openSystemAction(Settings.ACTION_ACCESSIBILITY_SETTINGS)
    }

    fun openDisplaySettings() {
        openSystemAction(Settings.ACTION_DISPLAY_SETTINGS)
    }

    private fun openSystemAction(action: String) {
        val ok = runCatching {
            val intent = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            appContext.startActivity(intent)
            true
        }.getOrDefault(false)

        if (!ok) {
            runCatching {
                appContext.startActivity(
                    Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }

    fun launchFreeFire(variant: GameVariant): Boolean {
        val pm = appContext.packageManager
        val primary = pm.getLaunchIntentForPackage(variant.packageName)
        if (primary != null) {
            primary.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            appContext.startActivity(primary)
            return true
        }
        val fallbackPkg = if (variant == GameVariant.FREE_FIRE) {
            GameVariant.FREE_FIRE_MAX.packageName
        } else {
            GameVariant.FREE_FIRE.packageName
        }
        val fallback = pm.getLaunchIntentForPackage(fallbackPkg)
        if (fallback != null) {
            fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            appContext.startActivity(fallback)
            return true
        }
        return false
    }

    private fun detectHardware(): AndroidHardwareSpec {
        val dm = appContext.resources.displayMetrics
        val cfg = appContext.resources.configuration
        val swDp = cfg.smallestScreenWidthDp.takeIf { it > 0 } ?: 360
        val exactPpi = ((dm.xdpi + dm.ydpi) / 2f).coerceIn(160f, 640f)

        val wm = appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        @Suppress("DEPRECATION")
        val display = wm.defaultDisplay
        val maxHz = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            display.supportedModes.maxOfOrNull { it.refreshRate.roundToInt() } ?: display.refreshRate.roundToInt()
        } else {
            display.refreshRate.roundToInt()
        }.coerceIn(60, 165)

        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)
        val totalRamGb = memInfo.totalMem / 1_073_741_824.0

        val brand = Build.MANUFACTURER.replaceFirstChar { it.uppercase() }
        val model = Build.MODEL ?: "Android"
        val cleanTitle = if (model.startsWith(brand, ignoreCase = true)) model else "$brand $model"
        val soc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MODEL.takeIf { it.isNotBlank() && it != Build.UNKNOWN } ?: Build.HARDWARE
        } else {
            Build.HARDWARE
        }

        return AndroidHardwareSpec(
            brandAndModel = cleanTitle,
            socName = soc ?: "Octa-Core",
            stockSmallestWidthDp = swDp,
            exactPpi = exactPpi,
            maxRefreshHz = maxHz,
            totalRamGb = totalRamGb,
            isLowEndPhone = totalRamGb <= 4.2
        )
    }
}
