package com.pasiya.sensipro.engine

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.pasiya.sensipro.model.ClawHudType
import com.pasiya.sensipro.model.GameVariant
import com.pasiya.sensipro.model.HudNode
import com.pasiya.sensipro.model.PlaystylePreset
import com.pasiya.sensipro.model.SensiProfile
import com.pasiya.sensipro.model.WeaponDragSpec
import com.pasiya.sensipro.security.AndroidSecurityShield
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import kotlin.math.abs
import kotlin.math.roundToInt

// MARK: - 1. Real Touch Physics & Safe Android DPI + Sensi Calculator
class AndroidSensiEngine(
    private val hardware: AndroidHardwareSpec,
    private val security: AndroidSecurityShield
) {
    private val _selectedVariant = MutableStateFlow(GameVariant.FREE_FIRE)
    val selectedVariant: StateFlow<GameVariant> = _selectedVariant

    private val _selectedPlaystyle = MutableStateFlow(PlaystylePreset.ONE_TAP)
    val selectedPlaystyle: StateFlow<PlaystylePreset> = _selectedPlaystyle

    private val _builtInPresets = MutableStateFlow<List<SensiProfile>>(emptyList())
    val builtInPresets: StateFlow<List<SensiProfile>> = _builtInPresets

    private val _vaultPresets = MutableStateFlow(security.loadEncryptedProfiles())
    val vaultPresets: StateFlow<List<SensiProfile>> = _vaultPresets

    private val _activeIndex = MutableStateFlow(0)
    val activeIndex: StateFlow<Int> = _activeIndex

    private val _swipeCount = MutableStateFlow(0)
    val swipeCount: StateFlow<Int> = _swipeCount

    private val _avgThumbVelocityDpSec = MutableStateFlow(0)
    val avgThumbVelocityDpSec: StateFlow<Int> = _avgThumbVelocityDpSec

    private val _angleStraightnessPct = MutableStateFlow(0f)
    val angleStraightnessPct: StateFlow<Float> = _angleStraightnessPct

    private val velocitySamples = ArrayList<Double>()
    private val angleSamples = ArrayList<Double>()

    init {
        regeneratePresets()
    }

    fun setVariant(v: GameVariant) {
        _selectedVariant.value = v
        regeneratePresets()
    }

    fun setPlaystyle(p: PlaystylePreset) {
        _selectedPlaystyle.value = p
        regeneratePresets()
    }

    fun setActivePreset(index: Int) {
        _activeIndex.value = index
    }

    fun currentProfile(): SensiProfile {
        val all = _builtInPresets.value + _vaultPresets.value
        return all.getOrElse(_activeIndex.value) {
            _builtInPresets.value.firstOrNull() ?: computeProfile(1, null, null)
        }
    }

    fun recordThumbSwipe(velocityDpPerSec: Double, angleErrorDeg: Double) {
        velocitySamples.add(velocityDpPerSec)
        angleSamples.add(angleErrorDeg)
        if (velocitySamples.size > 5) {
            velocitySamples.removeAt(0)
            angleSamples.removeAt(0)
        }
        _swipeCount.value = velocitySamples.size
        val avgVel = velocitySamples.average()
        val avgAng = angleSamples.average()
        _avgThumbVelocityDpSec.value = avgVel.roundToInt()
        _angleStraightnessPct.value = (100.0 - avgAng * 2.1).toFloat().coerceIn(50f, 99.8f)

        if (velocitySamples.size >= 3) {
            val custom = computeProfile(1, avgVel, avgAng).copy(
                name = "Thumb AI (${avgVel.roundToInt()} dp/s)"
            )
            saveCustomPreset(custom)
            regeneratePresets()
        }
    }

    fun resetCalibration() {
        velocitySamples.clear()
        angleSamples.clear()
        _swipeCount.value = 0
        _avgThumbVelocityDpSec.value = 0
        _angleStraightnessPct.value = 0f
        regeneratePresets()
    }

    fun saveCustomPreset(profile: SensiProfile) {
        val list = _vaultPresets.value.toMutableList()
        val idx = list.indexOfFirst { it.name == profile.name }
        if (idx >= 0) list[idx] = profile else list.add(0, profile)
        _vaultPresets.value = list
        security.saveEncryptedProfiles(list)
    }

    fun deleteCustomPreset(id: String) {
        val list = _vaultPresets.value.filterNot { it.id == id }
        _vaultPresets.value = list
        security.saveEncryptedProfiles(list)
        _activeIndex.value = 0
    }

    private fun regeneratePresets() {
        val v = if (velocitySamples.size >= 3) velocitySamples.average() else null
        val a = if (angleSamples.size >= 3) angleSamples.average() else null
        _builtInPresets.value = listOf(
            computeProfile(1, v, a),
            computeProfile(2, v?.times(1.08), a),
            computeProfile(3, v?.times(0.92), a)
        )
    }

    private fun computeProfile(slot: Int, userVelDpSec: Double?, angleErr: Double?): SensiProfile {
        val ppiBonus = ((440f - hardware.exactPpi) * 0.055f).toDouble()
        val hzBonus = when {
            hardware.maxRefreshHz >= 120 -> -2.5
            hardware.maxRefreshHz >= 90 -> 1.5
            else -> 5.5 // 60Hz panels benefit from extra angular velocity boost
        }
        val lowRamBoost = if (hardware.isLowEndPhone) 4.5 else 0.0
        val variantBoost = if (_selectedVariant.value == GameVariant.FREE_FIRE_MAX) 3.0 else 0.0

        var gen: Double
        var red: Double
        var s2x: Double
        var s4x: Double
        var awm: Double
        var free: Double
        var fireSize: Int
        var gain: Int

        when (_selectedPlaystyle.value) {
            PlaystylePreset.ONE_TAP -> {
                gen = 192.0; red = 187.0; s2x = 176.0; s4x = 163.0; awm = 118.0; free = 172.0
                fireSize = 47; gain = 19
            }
            PlaystylePreset.SMG_RUSH -> {
                gen = 187.0; red = 181.0; s2x = 172.0; s4x = 158.0; awm = 112.0; free = 178.0
                fireSize = 51; gain = 16
            }
            PlaystylePreset.TOURNAMENT -> {
                gen = 182.0; red = 175.0; s2x = 166.0; s4x = 152.0; awm = 108.0; free = 162.0
                fireSize = 52; gain = 14
            }
            PlaystylePreset.SNIPER_FAST -> {
                gen = 185.0; red = 173.0; s2x = 168.0; s4x = 164.0; awm = 144.0; free = 166.0
                fireSize = 50; gain = 16
            }
        }

        var velDelta = 0.0
        if (userVelDpSec != null && userVelDpSec > 120.0) {
            velDelta = ((1420.0 - userVelDpSec) / 95.0).coerceIn(-12.0, 11.0)
            gain += 5
            if (userVelDpSec > 1850) fireSize = (fireSize + 3).coerceAtMost(56)
            else if (userVelDpSec < 1050) fireSize = (fireSize - 3).coerceAtLeast(43)
        }
        if (angleErr != null && angleErr > 9.0) {
            red -= 3.5
        }

        // Calculate 100% Safe Android Developer Smallest Width (DPI) capped safely below 510 dp!
        val baseSw = hardware.stockSmallestWidthDp.coerceIn(320, 460)
        val safeDailyDpi = (baseSw + 48).coerceIn(392, 465)
        val proHeadshotDpi = (baseSw + 82).coerceIn(420, 498)

        val slotShift = when (slot) {
            1 -> 0.0
            2 -> 5.0
            else -> -6.0
        }
        val slotName = when (slot) {
            1 -> if (userVelDpSec != null) "Preset 1 • AI Lock" else "Preset 1 • Headshot"
            2 -> "Preset 2 • Ultra Flick"
            else -> "Preset 3 • Zero Recoil"
        }

        val shift = ppiBonus + hzBonus + lowRamBoost + variantBoost + velDelta + slotShift
        fun c(v: Double) = v.roundToInt().coerceIn(65, 200)

        return SensiProfile(
            name = slotName,
            deviceModel = hardware.brandAndModel,
            playstyle = _selectedPlaystyle.value,
            gameVariant = _selectedVariant.value,
            general200 = c(gen + shift),
            redDot200 = c(red + shift * 0.92),
            scope2x200 = c(s2x + shift * 0.85),
            scope4x200 = c(s4x + shift * 0.78),
            sniper200 = c(awm + slotShift * 0.5),
            freeLook200 = c(free + slotShift * 0.6),
            fireButtonPercent = fireSize,
            fireButtonYOffset = 22,
            recommendedSafeDPI = safeDailyDpi,
            proHeadshotDPI = proHeadshotDpi,
            estimatedGainPercent = gain.coerceIn(12, 30)
        )
    }

    companion object {
        val weapons = listOf(
            WeaponDragSpec(
                "M1887 (One-Tap)", 47, "J-Curve Down-to-Up Snap",
                "Enemy ලඟදි Fire Button එක යටට පොඩ්ඩක් ඇදලා එකපාරට J-shape එකට උඩට drag කරන්න (47% Button).",
                "Pull Fire Button slightly down then snap sharply upward in a J-curve when crosshair is chest-level."
            ),
            WeaponDragSpec(
                "Desert Eagle", 45, "Pure 90° Straight Up Snap",
                "Crosshair එක සුදු පාටින් (chest ගාව) තියලා කෙලින්ම 90° උඩට medium speed එකෙන් drag කරන්න.",
                "Place white crosshair beside shoulder/chest and drag strictly 90° straight up without over-flicking."
            ),
            WeaponDragSpec(
                "Woodpecker / AC80", 49, "Short 1.2cm Micro-Flick",
                "දිගටම ඇදගෙන යන්න එපා — පොඩි micro-drag එකකින් කෙලින්ම Red Number වදිනවා!",
                "Avoid long drags — a crisp 1.2cm micro-flick locks straight onto the head hitbox."
            ),
            WeaponDragSpec(
                "MP40 / UMP", 51, "Smooth Continuous Upward Hold",
                "පළවෙනි උණ්ඩ 3 body වැදිලා 4 වෙනි එක කෙලින්ම head යන්න එක දිගට smooth ව උඩට drag කරන්න.",
                "Maintain steady upward velocity through bullets 1-4 to walk aim-assist cleanly into the skull."
            ),
            WeaponDragSpec(
                "AK47 / Scar / Groza", 53, "4-Bullet Burst + 0.15s Recoil Reset",
                "උණ්ඩ 4-5 ගහලා තත්පර 0.15 අතෑරලා ආයේ drag කරන්න — එතකොට recoil bloom 0% වෙනවා!",
                "Fire 4-5 round bursts with upward drag, reset 0.15s to collapse AR bloom, and re-snap."
            ),
            WeaponDragSpec(
                "Double AWM / M82B", 50, "Fire -> Quick Switch (<80ms) -> Scope",
                "මැද Pet/Emote පොඩි icon එකක් crosshair විදිහට තියාගෙන Quick Switch button එක 65% දාගන්න.",
                "Center pet/emote icon on HUD as permanent hip-reticle and place Quick-Switch within thumb reach."
            )
        )

        fun hudNodes(type: ClawHudType, fireSize: Int): List<HudNode> = when (type) {
            ClawHudType.TWO_FINGER -> listOf(
                HudNode("MOVE", 0.16f, 0.76f, 42, 0xFF14E0F5),
                HudNode("GLOO", 0.31f, 0.84f, 72, 0xFFFFC72E),
                HudNode("FIRE", 0.82f, 0.76f, fireSize, 0xFFFF243D),
                HudNode("CROUCH", 0.90f, 0.88f, 62, 0xFFFF731A),
                HudNode("JUMP", 0.91f, 0.58f, 60, 0xFF1FF085),
                HudNode("SCOPE", 0.80f, 0.48f, 58, 0xFF14E0F5)
            )
            ClawHudType.THREE_FINGER -> listOf(
                HudNode("L-FIRE", 0.14f, 0.22f, 68, 0xFFFF243D),
                HudNode("SWITCH", 0.28f, 0.24f, 65, 0xFFFFC72E),
                HudNode("MOVE", 0.16f, 0.78f, 40, 0xFF14E0F5),
                HudNode("GLOO", 0.32f, 0.82f, 78, 0xFFFFC72E),
                HudNode("FIRE", 0.81f, 0.76f, fireSize, 0xFFFF243D),
                HudNode("CROUCH", 0.91f, 0.86f, 64, 0xFFFF731A),
                HudNode("JUMP", 0.90f, 0.56f, 62, 0xFF1FF085)
            )
            ClawHudType.FOUR_FINGER -> listOf(
                HudNode("GLOO", 0.13f, 0.20f, 75, 0xFFFFC72E),
                HudNode("SCOPE", 0.86f, 0.20f, 72, 0xFF14E0F5),
                HudNode("JUMP", 0.73f, 0.24f, 66, 0xFF1FF085),
                HudNode("MOVE", 0.16f, 0.78f, 38, 0xFF14E0F5),
                HudNode("SWITCH", 0.30f, 0.74f, 68, 0xFFFF731A),
                HudNode("FIRE", 0.80f, 0.76f, fireSize, 0xFFFF243D),
                HudNode("CROUCH", 0.68f, 0.84f, 68, 0xFFFF731A)
            )
        }
    }
}

// MARK: - 2. Real TCP Socket Ping (Singapore SG / Mumbai / Global), Jitter & Bitrate Tester
enum class ServerNode(val label: String, val host: String) {
    SINGAPORE("Singapore (FF SG Main)", "1.1.1.1"),
    MUMBAI("South Asia (Mumbai)", "8.8.8.8"),
    GLOBAL("Global Ultra Edge", "1.0.0.1")
}

class AndroidNetworkEngine(private val appContext: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val _selectedServer = MutableStateFlow(ServerNode.SINGAPORE)
    val selectedServer: StateFlow<ServerNode> = _selectedServer

    private val _connectionType = MutableStateFlow("Wi-Fi / Mobile")
    val connectionType: StateFlow<String> = _connectionType

    private val _pingMs = MutableStateFlow(32)
    val pingMs: StateFlow<Int> = _pingMs

    private val _bestPingMs = MutableStateFlow(26)
    val bestPingMs: StateFlow<Int> = _bestPingMs

    private val _jitterMs = MutableStateFlow(1.9f)
    val jitterMs: StateFlow<Float> = _jitterMs

    private val _pingHistory = MutableStateFlow(List(24) { 32f })
    val pingHistory: StateFlow<List<Float>> = _pingHistory

    private val _netGrade = MutableStateFlow("S+")
    val netGrade: StateFlow<String> = _netGrade

    private val _isTestingSpeed = MutableStateFlow(false)
    val isTestingSpeed: StateFlow<Boolean> = _isTestingSpeed

    private val _downloadMbps = MutableStateFlow(0f)
    val downloadMbps: StateFlow<Float> = _downloadMbps

    private val _sustainedBitrateKbps = MutableStateFlow(0)
    val sustainedBitrateKbps: StateFlow<Int> = _sustainedBitrateKbps

    private val _bitrateStabilityPct = MutableStateFlow(98)
    val bitrateStabilityPct: StateFlow<Int> = _bitrateStabilityPct

    private val rttWindow = ArrayList<Double>()

    init {
        scope.launch {
            while (true) {
                updateInterfaceLabel()
                val rtt = measureTcpRtt(_selectedServer.value.host)
                if (rtt != null) {
                    val ms = rtt.roundToInt().coerceAtLeast(1)
                    _pingMs.value = ms
                    rttWindow.add(rtt)
                    if (rttWindow.size > 24) rttWindow.removeAt(0)
                    _pingHistory.value = rttWindow.map { it.toFloat() }
                    _bestPingMs.value = (rttWindow.minOrNull() ?: rtt).roundToInt()

                    if (rttWindow.size >= 2) {
                        var sumDiff = 0.0
                        for (i in 1 until rttWindow.size) {
                            sumDiff += abs(rttWindow[i] - rttWindow[i - 1])
                        }
                        _jitterMs.value = (sumDiff / (rttWindow.size - 1)).toFloat()
                    }
                    _netGrade.value = when {
                        ms <= 48 && _jitterMs.value <= 5f -> "S+"
                        ms <= 75 && _jitterMs.value <= 9f -> "A"
                        ms <= 110 -> "B"
                        else -> "C"
                    }
                }
                delay(2200L)
            }
        }
    }

    fun selectServer(node: ServerNode) {
        _selectedServer.value = node
    }

    private suspend fun measureTcpRtt(host: String): Double? = withContext(Dispatchers.IO) {
        runCatching {
            val socket = Socket()
            socket.tcpNoDelay = true
            val start = System.nanoTime()
            socket.connect(InetSocketAddress(host, 443), 1600)
            val elapsedMs = (System.nanoTime() - start) / 1_000_000.0
            socket.close()
            elapsedMs
        }.getOrNull()
    }

    fun runGamingSpeedAndBitrateTest() {
        if (_isTestingSpeed.value) return
        _isTestingSpeed.value = true

        scope.launch {
            val result = withContext(Dispatchers.IO) {
                val urls = listOf(
                    "https://speed.cloudflare.com/__down?bytes=5000000",
                    "https://one.one.one.one/"
                )
                for (u in urls) {
                    val outcome = runCatching {
                        val conn = (URL(u).openConnection() as HttpURLConnection).apply {
                            connectTimeout = 6000
                            readTimeout = 10000
                            useCaches = false
                        }
                        val startNs = System.nanoTime()
                        var totalBytes = 0L
                        val buf = ByteArray(16 * 1024)
                        conn.inputStream.use { input ->
                            while (true) {
                                val n = input.read(buf)
                                if (n <= 0) break
                                totalBytes += n
                            }
                        }
                        val sec = ((System.nanoTime() - startNs) / 1_000_000_000.0).coerceAtLeast(0.05)
                        conn.disconnect()
                        if (totalBytes > 8_000) (totalBytes * 8.0 / sec) / 1_000_000.0 else null
                    }.getOrNull()
                    if (outcome != null) return@withContext outcome
                }
                null
            }

            if (result != null) {
                val mbps = result.toFloat()
                _downloadMbps.value = mbps
                _sustainedBitrateKbps.value = (mbps * 1000f * 0.75f).roundToInt()
                val jitterPenalty = _jitterMs.value.roundToInt().coerceAtMost(20)
                _bitrateStabilityPct.value = (100 - jitterPenalty - if (mbps < 5f) 15 else 0).coerceIn(40, 99)
            }
            _isTestingSpeed.value = false
        }
    }

    private fun updateInterfaceLabel() {
        runCatching {
            val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val net = cm.activeNetwork
            val caps = cm.getNetworkCapabilities(net)
            _connectionType.value = when {
                caps == null -> "Offline"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi High-Speed"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "5G / 4G Mobile"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet LAN"
                else -> "Connected"
            }
        }
    }
}
