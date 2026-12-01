package com.pasiya.sensipro

import android.content.Context
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import com.pasiya.sensipro.engine.AndroidNetworkEngine
import com.pasiya.sensipro.engine.AndroidSensiEngine
import com.pasiya.sensipro.engine.AndroidTelemetryEngine
import com.pasiya.sensipro.model.AppLanguage
import com.pasiya.sensipro.security.AndroidSecurityShield
import com.pasiya.sensipro.ui.BoosterDashboardScreen
import com.pasiya.sensipro.ui.NetworkAndHudScreen
import com.pasiya.sensipro.ui.PasiyaColors
import com.pasiya.sensipro.ui.SecurityVaultScreen
import com.pasiya.sensipro.ui.SensiProScreen
import com.pasiya.sensipro.ui.TouchArenaScreen
import com.pasiya.sensipro.ui.hapticTick

class MainActivity : FragmentActivity() {

    private lateinit var securityShield: AndroidSecurityShield
    private lateinit var telemetryEngine: AndroidTelemetryEngine
    private lateinit var sensiEngine: AndroidSensiEngine
    private lateinit var networkEngine: AndroidNetworkEngine

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        securityShield = AndroidSecurityShield(applicationContext)
        telemetryEngine = AndroidTelemetryEngine(applicationContext)
        telemetryEngine.unlockPeakDisplayRefreshRate(this)
        sensiEngine = AndroidSensiEngine(telemetryEngine.hardwareSpec, securityShield)
        networkEngine = AndroidNetworkEngine(applicationContext)

        val prefs = getSharedPreferences("ps_ui_prefs", Context.MODE_PRIVATE)

        setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = PasiyaColors.BgPrimary)) {
                var lang by remember {
                    val saved = prefs.getString("lang", AppLanguage.SINHALA.code)
                    mutableStateOf(
                        if (saved == AppLanguage.ENGLISH.code) AppLanguage.ENGLISH else AppLanguage.SINHALA
                    )
                }
                var selectedTab by remember { mutableIntStateOf(0) }
                val locked by securityShield.isVaultLocked.collectAsState()

                Surface(modifier = Modifier.fillMaxSize(), color = PasiyaColors.BgPrimary) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            TopEsportsHeader(
                                lang = lang,
                                onToggleLang = {
                                    hapticTick(this@MainActivity)
                                    val next = if (lang == AppLanguage.SINHALA) AppLanguage.ENGLISH else AppLanguage.SINHALA
                                    lang = next
                                    prefs.edit().putString("lang", next.code).apply()
                                }
                            )

                            Box(modifier = Modifier.weight(1f)) {
                                when (selectedTab) {
                                    0 -> BoosterDashboardScreen(telemetryEngine, networkEngine, sensiEngine, lang)
                                    1 -> SensiProScreen(sensiEngine, telemetryEngine, lang)
                                    2 -> TouchArenaScreen(sensiEngine, lang)
                                    3 -> NetworkAndHudScreen(networkEngine, sensiEngine, lang)
                                    else -> SecurityVaultScreen(this@MainActivity, securityShield, sensiEngine, lang)
                                }
                            }

                            BottomEsportsBar(
                                selectedTab = selectedTab,
                                onSelect = {
                                    hapticTick(this@MainActivity)
                                    selectedTab = it
                                }
                            )
                        }

                        if (locked) {
                            BiometricCurtain(
                                onUnlock = {
                                    securityShield.authenticateBiometric(this@MainActivity) {}
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TopEsportsHeader(lang: AppLanguage, onToggleLang: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(PasiyaColors.BgPrimary)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(PasiyaColors.BoostGradient),
            contentAlignment = Alignment.Center
        ) {
            Text("PS", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Black)
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("PASIYA SENSI", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Black)
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(PasiyaColors.Gold)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text("ANDROID PRO", color = Color.Black, fontSize = 8.sp, fontWeight = FontWeight.Black)
                }
            }
            Text("100% Native APK • Zero-Ban Shield", color = PasiyaColors.MatrixGreen, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        }

        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(Color.White.copy(alpha = 0.08f))
                .border(1.dp, PasiyaColors.Gold.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                .clickable(onClick = onToggleLang)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Language, contentDescription = null, tint = PasiyaColors.Gold, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text(lang.label, color = PasiyaColors.Gold, fontSize = 11.sp, fontWeight = FontWeight.Black)
        }
    }
}

@Composable
private fun BottomEsportsBar(selectedTab: Int, onSelect: (Int) -> Unit) {
    val items: List<Triple<Int, ImageVector, String>> = listOf(
        Triple(0, Icons.Default.Bolt, "BOOST"),
        Triple(1, Icons.Default.GpsFixed, "SENSI"),
        Triple(2, Icons.Default.TouchApp, "AIM PAD"),
        Triple(3, Icons.Default.Speed, "NET/HUD"),
        Triple(4, Icons.Default.Shield, "VAULT")
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(PasiyaColors.BgCard)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        items.forEach { (idx, icon, label) ->
            val active = (selectedTab == idx)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (active) PasiyaColors.Crimson.copy(alpha = 0.18f) else Color.Transparent)
                    .clickable { onSelect(idx) }
                    .padding(vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(icon, contentDescription = label, tint = if (active) PasiyaColors.Crimson else PasiyaColors.TextMuted, modifier = Modifier.size(19.dp))
                Spacer(Modifier.height(2.dp))
                Text(label, color = if (active) Color.White else PasiyaColors.TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Black)
            }
        }
    }
}

@Composable
private fun BiometricCurtain(onUnlock: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PasiyaColors.BgPrimary.copy(alpha = 0.98f)),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
            Icon(Icons.Default.Lock, contentDescription = null, tint = PasiyaColors.Crimson, modifier = Modifier.size(60.dp))
            Spacer(Modifier.height(16.dp))
            Text("PASIYA SENSI VAULT LOCKED", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.height(6.dp))
            Text("Protected by AndroidKeyStore AES-256-GCM", color = PasiyaColors.TextSecondary, fontSize = 12.sp)
            Spacer(Modifier.height(20.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(PasiyaColors.BoostGradient)
                    .clickable(onClick = onUnlock)
                    .padding(horizontal = 24.dp, vertical = 14.dp)
            ) {
                Text("UNLOCK VAULT", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Black)
            }
        }
    }
}
