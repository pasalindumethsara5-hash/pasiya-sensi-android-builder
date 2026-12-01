package com.pasiya.sensipro.ui

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import com.pasiya.sensipro.engine.AndroidNetworkEngine
import com.pasiya.sensipro.engine.AndroidSensiEngine
import com.pasiya.sensipro.engine.ServerNode
import com.pasiya.sensipro.model.AppLanguage
import com.pasiya.sensipro.model.ClawHudType
import com.pasiya.sensipro.security.AndroidSecurityShield
import kotlinx.coroutines.delay
import java.util.UUID
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt

// MARK: - TAB 3: LIVE THUMB AI CALIBRATOR & ONE-TAP AIM SIMULATOR
@Composable
fun TouchArenaScreen(
    sensi: AndroidSensiEngine,
    lang: AppLanguage
) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val swipeCount by sensi.swipeCount.collectAsState()
    val avgVel by sensi.avgThumbVelocityDpSec.collectAsState()
    val straightPct by sensi.angleStraightnessPct.collectAsState()

    var simulatorMode by remember { mutableStateOf(false) }

    // Calibrator gesture state
    var dragStart by remember { mutableStateOf<Offset?>(null) }
    var dragCur by remember { mutableStateOf<Offset?>(null) }
    var startNs by remember { mutableLongStateOf(0L) }
    var swipeBanner by remember { mutableStateOf("") }

    // Simulator state
    var enemyXNorm by remember { mutableFloatStateOf(0.5f) }
    var enemyDir by remember { mutableFloatStateOf(1f) }
    var shots by remember { mutableIntStateOf(0) }
    var headshots by remember { mutableIntStateOf(0) }
    var liftY by remember { mutableFloatStateOf(0f) }
    var combatMsg by remember { mutableStateOf("") }
    var combatRed by remember { mutableStateOf(true) }

    LaunchedEffect(simulatorMode) {
        while (simulatorMode) {
            var next = enemyXNorm + 0.008f * enemyDir
            if (next > 0.82f) {
                next = 0.82f; enemyDir = -1f
            } else if (next < 0.18f) {
                next = 0.18f; enemyDir = 1f
            }
            enemyXNorm = next
            delay(28L)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            listOf(false to "Thumb AI Calibrator", true to "One-Tap Aim Sim").forEach { (isSim, label) ->
                val sel = (simulatorMode == isSim)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(11.dp))
                        .background(if (sel) PasiyaColors.Crimson else PasiyaColors.BgCard)
                        .clickable {
                            hapticTick(context)
                            simulatorMode = isSim
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black)
                }
            }
        }

        if (!simulatorMode) {
            EsportsCard(borderColor = PasiyaColors.Gold.copy(alpha = 0.45f)) {
                Row {
                    Text("LIVE THUMB DRAG AI CALIBRATOR", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Black)
                    Spacer(Modifier.weight(1f))
                    Text("$swipeCount/5 Swipes", color = PasiyaColors.CyberCyan, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                }
                Text(
                    tr(
                        lang,
                        "පහළ රතු Fire Button එකේ ඉඳන් Free Fire One-Tap ගහනවා වගේ උඩට 3–5 පාරක් swipe කරන්න. ඔයාගේ ඇඟිල්ලේ speed එකටම Sensitivity එක auto හැදෙනවා!",
                        "Swipe upward 3–5 times from the crimson Fire Button. We measure your thumb velocity (dp/s) & angle to auto-generate your personal AI preset!"
                    ),
                    color = PasiyaColors.TextSecondary,
                    fontSize = 11.sp
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(295.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(PasiyaColors.BgElevated)
                    .border(1.5.dp, PasiyaColors.Crimson.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                dragStart = offset
                                dragCur = offset
                                startNs = System.nanoTime()
                                hapticTick(context)
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                dragCur = change.position
                            },
                            onDragEnd = {
                                val s = dragStart
                                val e = dragCur
                                if (s != null && e != null) {
                                    val dtSec = ((System.nanoTime() - startNs) / 1_000_000_000.0).coerceAtLeast(0.015)
                                    val dxDp = (e.x - s.x) / density
                                    val dyUpDp = (s.y - e.y) / density
                                    if (dyUpDp > 24f) {
                                        val distDp = sqrt((dxDp * dxDp + dyUpDp * dyUpDp).toDouble())
                                        val velDpSec = distDp / dtSec
                                        val angleErr = Math.toDegrees(atan2(abs(dxDp).toDouble(), dyUpDp.toDouble()))
                                        sensi.recordThumbSwipe(velDpSec, angleErr)
                                        hapticTick(context, strong = true)
                                        swipeBanner = String.format("%.0f dp/s • %.1f° Drift", velDpSec, angleErr)
                                    } else {
                                        swipeBanner = tr(lang, "උඩට Drag කරන්න!", "Swipe Upward!")
                                    }
                                }
                                dragStart = null
                                dragCur = null
                            }
                        )
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val fireCenter = Offset(size.width * 0.5f, size.height * 0.80f)
                    drawCircle(PasiyaColors.Gold.copy(alpha = 0.25f), radius = 28f, center = Offset(size.width * 0.5f, size.height * 0.16f))
                    drawCircle(PasiyaColors.Crimson.copy(alpha = 0.30f), radius = 92f, center = fireCenter)
                    drawCircle(PasiyaColors.Crimson, radius = 82f, center = fireCenter, style = Stroke(width = 6f))

                    val s = dragStart
                    val c = dragCur
                    if (s != null && c != null) {
                        drawLine(
                            brush = Brush.verticalGradient(listOf(PasiyaColors.Gold, PasiyaColors.Crimson)),
                            start = s,
                            end = c,
                            strokeWidth = 12f
                        )
                    }
                }
                Text(
                    "HEAD TARGET (90°)",
                    color = PasiyaColors.Gold,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 14.dp)
                )
                if (swipeBanner.isNotEmpty()) {
                    Text(
                        swipeBanner,
                        color = PasiyaColors.MatrixGreen,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                EsportsCard(modifier = Modifier.weight(1f), borderColor = PasiyaColors.Gold.copy(alpha = 0.35f)) {
                    Text("THUMB SPEED", color = PasiyaColors.TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Text(if (avgVel > 0) "$avgVel dp/s" else "--", color = PasiyaColors.Gold, fontSize = 15.sp, fontWeight = FontWeight.Black)
                }
                EsportsCard(modifier = Modifier.weight(1f), borderColor = PasiyaColors.MatrixGreen.copy(alpha = 0.35f)) {
                    Text("STRAIGHTNESS", color = PasiyaColors.TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Text(
                        if (straightPct > 0f) String.format("%.1f%%", straightPct) else "--",
                        color = PasiyaColors.MatrixGreen,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }
        } else {
            val profile = sensi.currentProfile()
            val hsRate = if (shots > 0) (headshots * 100) / shots else 0

            EsportsCard(borderColor = PasiyaColors.Crimson.copy(alpha = 0.45f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("ONE-TAP RED NUMBER SIM", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Black)
                        Text("General: ${profile.general200}/200 • Fire: ${profile.fireButtonPercent}%", color = PasiyaColors.Gold, fontSize = 11.sp)
                    }
                    Text("HS: $hsRate% ($headshots/$shots)", color = PasiyaColors.Crimson, fontSize = 13.sp, fontWeight = FontWeight.Black)
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(300.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(PasiyaColors.BgElevated)
                    .border(1.4.dp, PasiyaColors.Gold.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
                    .pointerInput(profile.general200) {
                        var startY = 0f
                        detectDragGestures(
                            onDragStart = { startY = it.y },
                            onDrag = { change, _ ->
                                change.consume()
                                val dyDp = (change.position.y - startY) / density
                                liftY = (dyDp * (profile.general200 / 155f)).coerceIn(-160f, 20f)
                            },
                            onDragEnd = {
                                val upLift = -liftY
                                shots++
                                if (upLift in 72f..145f) {
                                    headshots++
                                    combatRed = true
                                    combatMsg = "💀 495 ONE-TAP RED!"
                                    hapticTick(context, strong = true)
                                } else if (upLift > 145f) {
                                    combatRed = false
                                    combatMsg = "OVER-DRAG! (Drag Lighter)"
                                } else {
                                    combatRed = false
                                    combatMsg = "38 BODY (Drag Faster!)"
                                }
                                liftY = 0f
                            }
                        )
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val ex = size.width * enemyXNorm
                    val headY = size.height * 0.24f
                    // Enemy Torso & Head
                    drawRect(Color.White.copy(alpha = 0.26f), topLeft = Offset(ex - 36f, headY + 34f), size = androidx.compose.ui.geometry.Size(72f, 105f))
                    drawCircle(PasiyaColors.Crimson, radius = 32f, center = Offset(ex, headY))
                    drawCircle(PasiyaColors.Gold, radius = 32f, center = Offset(ex, headY), style = Stroke(width = 4f))

                    // Crosshair
                    val cy = size.height * 0.48f + (liftY * density)
                    drawCircle(Color.White, radius = 16f, center = Offset(ex, cy), style = Stroke(width = 4f))

                    // Fire button
                    val fireCenter = Offset(size.width * 0.78f, size.height * 0.80f)
                    drawCircle(PasiyaColors.Crimson.copy(alpha = 0.35f), radius = 84f, center = fireCenter)
                    drawCircle(PasiyaColors.Gold, radius = 76f, center = fireCenter, style = Stroke(width = 5f))
                }
                if (combatMsg.isNotEmpty()) {
                    Text(
                        combatMsg,
                        color = if (combatRed) PasiyaColors.Crimson else PasiyaColors.Gold,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.align(Alignment.TopCenter).padding(top = 14.dp)
                    )
                }
            }
        }
    }
}

// MARK: - TAB 4: SPEED/BITRATE TESTER, CLAW HUD & WEAPON RECOIL
@Composable
fun NetworkAndHudScreen(
    network: AndroidNetworkEngine,
    sensi: AndroidSensiEngine,
    lang: AppLanguage
) {
    val context = LocalContext.current
    val server by network.selectedServer.collectAsState()
    val pingMs by network.pingMs.collectAsState()
    val bestPing by network.bestPingMs.collectAsState()
    val jitter by network.jitterMs.collectAsState()
    val dlMbps by network.downloadMbps.collectAsState()
    val bitrateKbps by network.sustainedBitrateKbps.collectAsState()
    val stability by network.bitrateStabilityPct.collectAsState()
    val testing by network.isTestingSpeed.collectAsState()
    val grade by network.netGrade.collectAsState()

    var hudType by remember { mutableStateOf(ClawHudType.THREE_FINGER) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Speed & Bitrate Card
        EsportsCard(borderColor = PasiyaColors.CyberCyan.copy(alpha = 0.45f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Speed, contentDescription = null, tint = PasiyaColors.CyberCyan)
                Spacer(Modifier.width(6.dp))
                Text("GAMING SPEED & BITRATE TEST", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Black)
                Spacer(Modifier.weight(1f))
                Text("GRADE $grade", color = PasiyaColors.MatrixGreen, fontSize = 11.sp, fontWeight = FontWeight.Black)
            }

            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ServerNode.entries.forEach { node ->
                    val sel = (server == node)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (sel) PasiyaColors.CyberCyan.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.06f))
                            .clickable { network.selectServer(node) }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(node.label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                NetTile("LIVE PING", "$pingMs ms", "Best: $bestPing ms", PasiyaColors.MatrixGreen, Modifier.weight(1f))
                NetTile("JITTER", String.format("%.1f ms", jitter), "No-Delay TCP", PasiyaColors.CyberCyan, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                NetTile(
                    "DOWNLOAD",
                    if (dlMbps > 0f) String.format("%.1f Mbps", dlMbps) else "-- Mbps",
                    "Real Payload",
                    PasiyaColors.Gold,
                    Modifier.weight(1f)
                )
                NetTile(
                    "BITRATE",
                    if (bitrateKbps > 0) "$bitrateKbps Kbps" else "Ready",
                    "Stability: $stability%",
                    PasiyaColors.NeonOrange,
                    Modifier.weight(1f)
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(PasiyaColors.CyanGreenGradient)
                    .clickable(enabled = !testing) {
                        hapticTick(context)
                        network.runGamingSpeedAndBitrateTest()
                    }
                    .padding(vertical = 13.dp),
                contentAlignment = Alignment.Center
            ) {
                if (testing) {
                    CircularProgressIndicator(color = Color.Black, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                } else {
                    Text("START REAL SPEED & BITRATE TEST", color = Color.Black, fontSize = 13.sp, fontWeight = FontWeight.Black)
                }
            }
        }

        // 2. Claw HUD Studio
        EsportsCard(borderColor = PasiyaColors.Gold.copy(alpha = 0.4f)) {
            Text("PRO CLAW HUD BLUEPRINT", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Black)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                ClawHudType.entries.forEach { t ->
                    val sel = (hudType == t)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (sel) PasiyaColors.Crimson else Color.White.copy(alpha = 0.06f))
                            .clickable { hudType = t }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(t.label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            val nodes = AndroidSensiEngine.hudNodes(hudType, sensi.currentProfile().fireButtonPercent)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(185.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Black.copy(alpha = 0.55f))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    nodes.forEach { n ->
                        val c = Color(n.colorHex)
                        val center = Offset(size.width * n.xPct, size.height * n.yPct)
                        val r = (n.sizePct * 0.72f).coerceIn(28f, 60f)
                        drawCircle(c.copy(alpha = 0.28f), radius = r, center = center)
                        drawCircle(c, radius = r, center = center, style = Stroke(width = 4f))
                    }
                }
            }
        }

        // 3. Weapon Recoil Matrix
        EsportsCard(borderColor = PasiyaColors.Crimson.copy(alpha = 0.4f)) {
            Text("WEAPON RECOIL & ONE-TAP DRAG GUIDE", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Black)
            AndroidSensiEngine.weapons.forEach { w ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(11.dp))
                        .background(Color.White.copy(alpha = 0.05f))
                        .padding(11.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row {
                        Text(w.weaponName, color = PasiyaColors.Gold, fontSize = 13.sp, fontWeight = FontWeight.Black)
                        Spacer(Modifier.weight(1f))
                        Text("Fire: ${w.optimalFireButton}%", color = PasiyaColors.MatrixGreen, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                    }
                    Text(w.dragPattern, color = PasiyaColors.CyberCyan, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Text(tr(lang, w.tipSi, w.tipEn), color = PasiyaColors.TextSecondary, fontSize = 11.sp)
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun NetTile(title: String, value: String, sub: String, color: Color, modifier: Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .padding(11.dp)
    ) {
        Text(title, color = PasiyaColors.TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        Text(value, color = color, fontSize = 17.sp, fontWeight = FontWeight.Black)
        Text(sub, color = PasiyaColors.TextSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
    }
}

// MARK: - TAB 5: ANDROID KEYSTORE AES-256 & BIOMETRIC SECURITY VAULT
@Composable
fun SecurityVaultScreen(
    activity: FragmentActivity,
    security: AndroidSecurityShield,
    sensi: AndroidSensiEngine,
    lang: AppLanguage
) {
    val context = LocalContext.current
    val score by security.securityScore.collectAsState()
    val bioEnabled by security.biometricEnabled.collectAsState()
    val checks by security.auditChecks.collectAsState()
    val vaults by sensi.vaultPresets.collectAsState()

    var presetName by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        EsportsCard(borderColor = PasiyaColors.MatrixGreen.copy(alpha = 0.5f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularNeonGauge(
                    progress = score / 100f,
                    title = "SHIELD",
                    valueText = "$score%",
                    subtitle = "AES-256",
                    accentColor = PasiyaColors.MatrixGreen,
                    modifier = Modifier.size(100.dp)
                )
                Spacer(Modifier.width(14.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("MILITARY-GRADE SHIELD", color = PasiyaColors.MatrixGreen, fontSize = 12.sp, fontWeight = FontWeight.Black)
                    Text("AndroidKeyStore TEE + Anti-Frida + 0% Free Fire Ban Risk", color = Color.White, fontSize = 12.sp)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(PasiyaColors.Gold)
                            .clickable {
                                hapticTick(context)
                                security.runFullSecurityAudit()
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.Black, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Re-Scan Integrity", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
        }

        EsportsCard(borderColor = PasiyaColors.CyberCyan.copy(alpha = 0.4f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Lock, contentDescription = null, tint = PasiyaColors.CyberCyan)
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Fingerprint / Face / PIN Lock", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(
                        tr(lang, "ඔයාගේ secret presets වෙන කාටවත් බලන්න බැරි වෙන්න Lock කරන්න", "Protect custom presets with Android Biometric Prompt"),
                        color = PasiyaColors.TextSecondary,
                        fontSize = 11.sp
                    )
                }
                Switch(
                    checked = bioEnabled,
                    onCheckedChange = { want ->
                        if (want) {
                            security.authenticateBiometric(activity) { ok ->
                                if (ok) security.setBiometricLockEnabled(true)
                            }
                        } else {
                            security.setBiometricLockEnabled(false)
                        }
                    },
                    colors = SwitchDefaults.colors(checkedThumbColor = PasiyaColors.MatrixGreen)
                )
            }
        }

        EsportsCard(borderColor = PasiyaColors.Gold.copy(alpha = 0.4f)) {
            Text("AES-256 ENCRYPTED PRESET VAULT", color = PasiyaColors.Gold, fontSize = 12.sp, fontWeight = FontWeight.Black)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = presetName,
                    onValueChange = { presetName = it },
                    placeholder = { Text("Preset Name (e.g. M1887 Pro)", fontSize = 12.sp, color = PasiyaColors.TextMuted) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = PasiyaColors.Crimson,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.2f)
                    ),
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(PasiyaColors.Crimson)
                        .clickable {
                            val clean = presetName.trim().ifEmpty { "Vault Pro #${vaults.size + 1}" }
                            val copy = sensi.currentProfile().copy(id = UUID.randomUUID().toString(), name = clean)
                            sensi.saveCustomPreset(copy)
                            presetName = ""
                            hapticTick(context, strong = true)
                            Toast.makeText(context, "Encrypted & Saved!", Toast.LENGTH_SHORT).show()
                        }
                        .padding(horizontal = 13.dp, vertical = 14.dp)
                ) {
                    Text("Save", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black)
                }
            }

            vaults.forEach { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White.copy(alpha = 0.05f))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("Gen: ${item.general200} • RedDot: ${item.redDot200} • DPI: ${item.proHeadshotDPI}", color = PasiyaColors.TextSecondary, fontSize = 10.sp)
                    }
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "Delete",
                        tint = PasiyaColors.Crimson,
                        modifier = Modifier.size(20.dp).clickable { sensi.deleteCustomPreset(item.id) }
                    )
                }
            }
        }

        EsportsCard(borderColor = PasiyaColors.MatrixGreen.copy(alpha = 0.4f)) {
            Text("LIVE RUNTIME INTEGRITY & ANTI-BAN CHECKS", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black)
            checks.forEach { ch ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White.copy(alpha = 0.04f))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        if (ch.passed) Icons.Default.CheckCircle else Icons.Default.Shield,
                        contentDescription = null,
                        tint = if (ch.passed) PasiyaColors.MatrixGreen else PasiyaColors.Crimson,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(ch.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(ch.detail, color = PasiyaColors.TextSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}
