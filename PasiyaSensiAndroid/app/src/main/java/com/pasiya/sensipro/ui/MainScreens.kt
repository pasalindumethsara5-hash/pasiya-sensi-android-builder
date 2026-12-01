package com.pasiya.sensipro.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pasiya.sensipro.engine.AndroidNetworkEngine
import com.pasiya.sensipro.engine.AndroidSensiEngine
import com.pasiya.sensipro.engine.AndroidTelemetryEngine
import com.pasiya.sensipro.model.AppLanguage
import com.pasiya.sensipro.model.GameVariant
import com.pasiya.sensipro.model.PlaystylePreset
import com.pasiya.sensipro.model.SensiScaleMode

// MARK: - TAB 1: BOOSTER, FPS, THERMAL & BITRATE FIXER
@Composable
fun BoosterDashboardScreen(
    telemetry: AndroidTelemetryEngine,
    network: AndroidNetworkEngine,
    sensi: AndroidSensiEngine,
    lang: AppLanguage
) {
    val context = LocalContext.current
    val fps by telemetry.currentFps.collectAsState()
    val lowFps by telemetry.onePercentLowFps.collectAsState()
    val fpsHist by telemetry.fpsHistory.collectAsState()
    val ramPct by telemetry.ramUsedPercent.collectAsState()
    val ramFreeMb by telemetry.ramAvailMb.collectAsState()
    val tempC by telemetry.realTempCelsius.collectAsState()
    val tempHist by telemetry.tempHistory.collectAsState()
    val isCharging by telemetry.isCharging.collectAsState()
    val isPowerSave by telemetry.isPowerSaveMode.collectAsState()
    val freeDiskGb by telemetry.freeStorageGb.collectAsState()
    val bitrateHealth by telemetry.bitrateHealthScore.collectAsState()
    val isBoosting by telemetry.isBoosting.collectAsState()
    val lastReport by telemetry.lastBoostReport.collectAsState()

    val pingMs by network.pingMs.collectAsState()
    val jitterMs by network.jitterMs.collectAsState()
    val pingHist by network.pingHistory.collectAsState()
    val connLabel by network.connectionType.collectAsState()
    val netGrade by network.netGrade.collectAsState()
    val variant by sensi.selectedVariant.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Device Hardware Spec Hero Card
        EsportsCard(borderColor = PasiyaColors.Gold.copy(alpha = 0.5f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Whatshot, contentDescription = null, tint = PasiyaColors.Gold, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            telemetry.hardwareSpec.brandAndModel.uppercase(),
                            color = PasiyaColors.Gold,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                    Text(
                        "${telemetry.hardwareSpec.socName} • Stock DPI: ${telemetry.hardwareSpec.stockSmallestWidthDp} dp",
                        color = PasiyaColors.TextSecondary,
                        fontSize = 11.sp
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        "${telemetry.hardwareSpec.maxRefreshHz}Hz PANEL",
                        color = PasiyaColors.CyberCyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        String.format("%.1f GB RAM", telemetry.hardwareSpec.totalRamGb),
                        color = PasiyaColors.TextMuted,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                GameVariant.entries.forEach { item ->
                    val sel = (variant == item)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (sel) PasiyaColors.Crimson else Color.White.copy(alpha = 0.06f))
                            .clickable {
                                hapticTick(context)
                                sensi.setVariant(item)
                            }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(item.displayName, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 2. 3-Column Live Telemetry (Real °C + Circular RAM + Live FPS)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            EsportsCard(modifier = Modifier.weight(1f), borderColor = PasiyaColors.CyberCyan.copy(alpha = 0.4f)) {
                Text("PHONE TEMP", color = PasiyaColors.TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Text(
                    String.format("%.1f°C", tempC),
                    color = if (tempC >= 41.5f) PasiyaColors.Crimson else PasiyaColors.CyberCyan,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black
                )
                NeonWaveChart(
                    samples = tempHist,
                    minVal = 25f,
                    maxVal = 50f,
                    lineColor = PasiyaColors.CyberCyan,
                    secondaryColor = PasiyaColors.MatrixGreen,
                    modifier = Modifier.fillMaxWidth().height(36.dp)
                )
                Text(
                    if (isCharging) "Charging ⚡" else "Sensor Live",
                    color = PasiyaColors.TextSecondary,
                    fontSize = 9.sp
                )
            }

            EsportsCard(modifier = Modifier.weight(1.08f), borderColor = PasiyaColors.NeonOrange.copy(alpha = 0.45f)) {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularNeonGauge(
                        progress = ramPct / 100f,
                        title = "RAM",
                        valueText = "${ramPct.toInt()}%",
                        subtitle = "${ramFreeMb}MB FREE",
                        accentColor = PasiyaColors.CyberCyan,
                        modifier = Modifier.size(96.dp)
                    )
                }
            }

            EsportsCard(modifier = Modifier.weight(1f), borderColor = PasiyaColors.Gold.copy(alpha = 0.45f)) {
                Text("LIVE FPS", color = PasiyaColors.TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Text("$fps FPS", color = PasiyaColors.Gold, fontSize = 18.sp, fontWeight = FontWeight.Black)
                NeonWaveChart(
                    samples = fpsHist,
                    minVal = 20f,
                    maxVal = telemetry.hardwareSpec.maxRefreshHz.toFloat(),
                    lineColor = PasiyaColors.Gold,
                    secondaryColor = PasiyaColors.NeonOrange,
                    modifier = Modifier.fillMaxWidth().height(36.dp)
                )
                Text("1% Low: $lowFps", color = PasiyaColors.MatrixGreen, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
            }
        }

        // 3. Network Ping & Bitrate Stability Wave
        EsportsCard(borderColor = PasiyaColors.CyberCyan.copy(alpha = 0.4f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(PasiyaColors.MatrixGreen))
                Spacer(Modifier.width(6.dp))
                Text(
                    "NETWORK PING: $pingMs ms",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace
                )
                Spacer(Modifier.weight(1f))
                Text(
                    "Bitrate: $bitrateHealth%",
                    color = if (bitrateHealth >= 85) PasiyaColors.MatrixGreen else PasiyaColors.Gold,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            NeonWaveChart(
                samples = pingHist,
                minVal = 5f,
                maxVal = 140f,
                lineColor = PasiyaColors.CyberCyan,
                secondaryColor = PasiyaColors.NeonOrange,
                modifier = Modifier.fillMaxWidth().height(50.dp)
            )
            Row {
                Icon(Icons.Default.Wifi, contentDescription = null, tint = PasiyaColors.TextSecondary, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(5.dp))
                Text(connLabel, color = PasiyaColors.TextSecondary, fontSize = 11.sp)
                Spacer(Modifier.weight(1f))
                Text(
                    String.format("Jitter: %.1f ms • Grade %s", jitterMs, netGrade),
                    color = PasiyaColors.CyberCyan,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }

        // 4. BOOST NOW + LAUNCH FREE FIRE
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(15.dp))
                .background(PasiyaColors.BoostGradient)
                .clickable(enabled = !isBoosting) {
                    hapticTick(context, strong = true)
                    telemetry.executeRealAndroidBoost { rep ->
                        Toast.makeText(
                            context,
                            "RAM +${rep.freedMb}MB Freed (${rep.killedBgPackages} BG Apps Closed)!",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
                .padding(vertical = 15.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isBoosting) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                } else {
                    Icon(Icons.Default.Bolt, contentDescription = null, tint = Color.White)
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    if (isBoosting) "KILLING BG APPS & CLEANING RAM..."
                    else tr(lang, "BOOST NOW (LAG & BG RAM CLEANSE)", "BOOST NOW (LAG & BG RAM CLEANSE)"),
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }

        lastReport?.let { rep ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(PasiyaColors.MatrixGreen.copy(alpha = 0.12f))
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = PasiyaColors.MatrixGreen, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    "Verified Cleanse: +${rep.freedMb}MB Freed • ${rep.killedBgPackages} Cached Apps Stopped (${rep.availAfterMb}MB Free)",
                    color = PasiyaColors.MatrixGreen,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(PasiyaColors.Gold.copy(alpha = 0.10f))
                .border(1.3.dp, PasiyaColors.Gold.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                .clickable {
                    hapticTick(context, strong = true)
                    val ok = telemetry.launchFreeFire(variant)
                    if (!ok) {
                        Toast.makeText(
                            context,
                            "${variant.displayName} install කරලා නැත්නම් Play Store එකෙන් දාගන්න!",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
                .padding(vertical = 13.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.SportsEsports, contentDescription = null, tint = PasiyaColors.Gold)
                Spacer(Modifier.width(8.dp))
                Text(
                    "LAUNCH ${variant.displayName.uppercase()} DIRECTLY",
                    color = PasiyaColors.Gold,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }

        // 5. Thermal Overheat & Bitrate Drop Fixer Hub
        EsportsCard(borderColor = PasiyaColors.NeonOrange.copy(alpha = 0.45f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    tr(lang, "THERMAL HEAT & BITRATE DROP FIXER", "THERMAL HEAT & BITRATE DROP FIXER"),
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Black
                )
                Spacer(Modifier.weight(1f))
                Text(
                    String.format("Free: %.1fGB", freeDiskGb),
                    color = PasiyaColors.TextMuted,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
            Text(
                tr(
                    lang,
                    "Phone එක රත් වෙද්දි (${String.format("%.1f°C", tempC)}) FPS සහ Wi-Fi/Data Bitrate අඩු වෙන එක නවත්තන්න පහත Real Android Fixes පාවිච්චි කරන්න:",
                    "Prevent Android thermal CPU/GPU throttling & network bitrate drops using native system controls:"
                ),
                color = PasiyaColors.TextSecondary,
                fontSize = 11.sp
            )

            if (isPowerSave) {
                FixRow(
                    title = "Battery Saver Active (-35% CPU & 60Hz Cap!)",
                    sub = tr(lang, "Battery Saver එක OFF කරන්න — නැත්නම් FPS හොඳටම බහිනවා!", "Disable Battery Saver before entering Free Fire!"),
                    btn = "Fix",
                    onClick = { telemetry.openDisplaySettings() }
                )
            }

            FixRow(
                title = "Gaming Private DNS (1dot1dot1dot1.cloudflare-dns.com)",
                sub = tr(
                    lang,
                    "Click කළාම DNS address එක auto copy වෙනවා -> Network Settings ▸ Private DNS වලට paste කරලා Save කරන්න (Bitrate & Ping Spikes Fix!).",
                    "Copies Cloudflare Gaming DoT hostname & opens Network Settings -> Paste into Private DNS."
                ),
                btn = "Copy & Open",
                onClick = {
                    hapticTick(context)
                    telemetry.copyGamingPrivateDnsAndOpenSettings()
                    Toast.makeText(context, "Copied: 1dot1dot1dot1.cloudflare-dns.com", Toast.LENGTH_LONG).show()
                }
            )

            FixRow(
                title = "Unlock Peak Refresh Rate (${telemetry.hardwareSpec.maxRefreshHz}Hz) & Brightness",
                sub = tr(
                    lang,
                    "Display Settings වලින් 90Hz/120Hz ON කරලා Phone එක රත් වෙන වෙලාවට Brightness 60% තියාගන්න.",
                    "Open Display Settings to lock 90Hz/120Hz Smooth Display and 60% thermal brightness."
                ),
                btn = "Display",
                onClick = { telemetry.openDisplaySettings() }
            )
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun FixRow(title: String, sub: String, btn: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .padding(11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(sub, color = PasiyaColors.TextSecondary, fontSize = 10.sp)
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(PasiyaColors.Gold)
                .clickable(onClick = onClick)
                .padding(horizontal = 11.dp, vertical = 6.dp)
        ) {
            Text(btn, color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Black)
        }
    }
}

// MARK: - TAB 2: SENSI PRO & SAFE ANDROID DEVELOPER DPI
@Composable
fun SensiProScreen(
    sensi: AndroidSensiEngine,
    telemetry: AndroidTelemetryEngine,
    lang: AppLanguage
) {
    val context = LocalContext.current
    val playstyle by sensi.selectedPlaystyle.collectAsState()
    val builtIns by sensi.builtInPresets.collectAsState()
    val vaults by sensi.vaultPresets.collectAsState()
    val activeIdx by sensi.activeIndex.collectAsState()

    var scaleMode by remember { mutableStateOf(SensiScaleMode.SCALE_200) }
    var copied by remember { mutableStateOf(false) }

    val allPresets = builtIns + vaults
    val profile = allPresets.getOrElse(activeIdx) { sensi.currentProfile() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Header Card
        EsportsCard(borderColor = PasiyaColors.Crimson.copy(alpha = 0.6f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("PERFECT HEADSHOT SENSI", color = PasiyaColors.Crimson, fontSize = 10.sp, fontWeight = FontWeight.Black)
                    Text(profile.deviceModel.uppercase(), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black)
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(PasiyaColors.MatrixGreen)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text("+${profile.estimatedGainPercent}% GAIN", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Black)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SensiScaleMode.entries.forEach { m ->
                    val sel = (scaleMode == m)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (sel) PasiyaColors.Crimson else Color.White.copy(alpha = 0.06f))
                            .clickable {
                                hapticTick(context)
                                scaleMode = m
                            }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Scale: ${m.label}", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 2. Playstyle Picker (2x2)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PlaystylePreset.entries.chunked(2).forEach { rowItems ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    rowItems.forEach { item ->
                        val active = (playstyle == item)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) PasiyaColors.Crimson.copy(alpha = 0.3f) else PasiyaColors.BgCard)
                                .border(
                                    1.2.dp,
                                    if (active) PasiyaColors.Gold else Color.White.copy(alpha = 0.08f),
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    hapticTick(context)
                                    sensi.setPlaystyle(item)
                                }
                                .padding(11.dp)
                        ) {
                            Text(item.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            Text(playstyle.subtitle, color = PasiyaColors.Gold, fontSize = 11.sp)
        }

        // 3. Preset Strip
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            allPresets.forEachIndexed { idx, p ->
                val sel = (idx == activeIdx)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (sel) PasiyaColors.Crimson else PasiyaColors.BgCard)
                        .border(1.dp, if (sel) PasiyaColors.Gold else Color.White.copy(alpha = 0.1f), RoundedCornerShape(20.dp))
                        .clickable {
                            hapticTick(context)
                            sensi.setActivePreset(idx)
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(p.name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // 4. 8-Tile Sensi Grid
        val tiles = listOf(
            Triple("GENERAL", "${profile.scaled(profile.general200, scaleMode)}", PasiyaColors.Crimson),
            Triple("RED DOT", "${profile.scaled(profile.redDot200, scaleMode)}", PasiyaColors.Crimson),
            Triple("2X SCOPE", "${profile.scaled(profile.scope2x200, scaleMode)}", PasiyaColors.NeonOrange),
            Triple("4X SCOPE", "${profile.scaled(profile.scope4x200, scaleMode)}", PasiyaColors.NeonOrange),
            Triple("SNIPER / AWM", "${profile.scaled(profile.sniper200, scaleMode)}", PasiyaColors.Gold),
            Triple("FREE LOOK", "${profile.scaled(profile.freeLook200, scaleMode)}", PasiyaColors.CyberCyan),
            Triple("FIRE BUTTON", "${profile.fireButtonPercent}%", PasiyaColors.MatrixGreen),
            Triple("SAFE PRO DPI", "${profile.proHeadshotDPI} dp", PasiyaColors.Gold)
        )

        tiles.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                pair.forEach { t ->
                    EsportsCard(modifier = Modifier.weight(1f), borderColor = t.third.copy(alpha = 0.45f)) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(t.first, color = t.third, fontSize = 10.sp, fontWeight = FontWeight.Black)
                            Spacer(Modifier.height(4.dp))
                            Text(t.second, color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
        }

        // 5. COPY ALL SETTINGS Button
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(15.dp))
                .background(if (copied) PasiyaColors.CyanGreenGradient else PasiyaColors.BoostGradient)
                .clickable {
                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cb.setPrimaryClip(ClipData.newPlainText("PASIYA SENSI", profile.formatCopyText(scaleMode)))
                    hapticTick(context, strong = true)
                    copied = true
                    Toast.makeText(context, "All Settings Copied!", Toast.LENGTH_SHORT).show()
                }
                .padding(vertical = 15.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (copied) Icons.Default.CheckCircle else Icons.Default.ContentCopy,
                    contentDescription = null,
                    tint = if (copied) Color.Black else Color.White
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    if (copied) "COPIED TO CLIPBOARD!" else "COPY ALL SETTINGS",
                    color = if (copied) Color.Black else Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }

        // 6. Real Android Developer DPI & Touch Delay Booster Card
        EsportsCard(borderColor = PasiyaColors.Gold.copy(alpha = 0.5f)) {
            Text(
                tr(lang, "ANDROID NATIVE DPI & TOUCH SPEED (+20% REAL)", "ANDROID NATIVE DPI & TOUCH SPEED (+20% REAL)"),
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Black
            )
            Text(
                tr(
                    lang,
                    "ඔයාගේ Phone එකේ Stock DPI එක ${telemetry.hardwareSpec.stockSmallestWidthDp} dp. Screen එකට කිසිම හානියක් නොවී 100% Safe ව හදාගත්ත Headshot DPI දෙක:",
                    "Calculated from your exact stock Smallest Width (${telemetry.hardwareSpec.stockSmallestWidthDp} dp) with safe SystemUI guard:"
                ),
                color = PasiyaColors.TextSecondary,
                fontSize = 11.sp
            )
            Text(
                "• Daily Safe DPI: ${profile.recommendedSafeDPI} dp  |  • Pro One-Tap DPI: ${profile.proHeadshotDPI} dp",
                color = PasiyaColors.Gold,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                tr(
                    lang,
                    "• Accessibility ▸ Touch & Hold Delay = Short (0.15s) සහ Pointer Speed = 100% දාගන්න!",
                    "• Set Touch & Hold Delay = Short (0.15s) and Pointer Speed = Max (100%)."
                ),
                color = PasiyaColors.CyberCyan,
                fontSize = 11.sp
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(PasiyaColors.Gold)
                        .clickable { telemetry.openDeveloperOptions() }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Settings, contentDescription = null, tint = Color.Black, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Developer DPI", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Black)
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(PasiyaColors.CyberCyan)
                        .clickable { telemetry.openAccessibilitySettings() }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Touch Delay", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Black)
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}
