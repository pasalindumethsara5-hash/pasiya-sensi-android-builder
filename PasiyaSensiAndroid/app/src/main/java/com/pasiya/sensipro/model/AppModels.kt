package com.pasiya.sensipro.model

import org.json.JSONObject
import java.util.UUID
import kotlin.math.roundToInt

enum class AppLanguage(val code: String, val label: String) {
    SINHALA("SI", "සිංහල"),
    ENGLISH("EN", "EN")
}

enum class GameVariant(val displayName: String, val packageName: String) {
    FREE_FIRE("Free Fire", "com.dts.freefireth"),
    FREE_FIRE_MAX("Free Fire MAX", "com.dts.freefiremax")
}

enum class SensiScaleMode(val maxVal: Int, val label: String) {
    SCALE_200(200, "0 - 200 (Latest OB)"),
    SCALE_100(100, "0 - 100 (Classic)")
}

enum class PlaystylePreset(val title: String, val subtitle: String) {
    ONE_TAP("One-Tap God", "M1887 / Desert Eagle / Woodpecker Red Numbers (+19% Drag)"),
    SMG_RUSH("SMG Rush Pro", "MP40 / UMP Close-Range Recoil Lock (+15% Tracking)"),
    TOURNAMENT("Tournament Pro", "All-Round Ranked & Esports Scrim Stability (+13% Precision)"),
    SNIPER_FAST("AWM / Sniper", "Double AWM / M82B Quick-Switch Flick (+16% Scope)")
}

data class SensiProfile(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val deviceModel: String,
    val playstyle: PlaystylePreset,
    val gameVariant: GameVariant,
    val general200: Int,
    val redDot200: Int,
    val scope2x200: Int,
    val scope4x200: Int,
    val sniper200: Int,
    val freeLook200: Int,
    val fireButtonPercent: Int,
    val fireButtonYOffset: Int,
    val recommendedSafeDPI: Int,
    val proHeadshotDPI: Int,
    val estimatedGainPercent: Int
) {
    fun scaled(raw200: Int, mode: SensiScaleMode): Int {
        return if (mode == SensiScaleMode.SCALE_200) {
            raw200.coerceIn(1, 200)
        } else {
            (raw200 / 2.0).roundToInt().coerceIn(1, 100)
        }
    }

    fun formatCopyText(mode: SensiScaleMode): String = buildString {
        appendLine("🔥 PASIYA SENSI PRO (ANDROID) — ${name.uppercase()} 🔥")
        appendLine("📱 Device: $deviceModel | Game: ${gameVariant.displayName}")
        appendLine("🎯 Mode: ${playstyle.title} (+$estimatedGainPercent% Real Response Gain)")
        appendLine("──────────────────────────")
        appendLine("• General: ${scaled(general200, mode)} / ${mode.maxVal}")
        appendLine("• Red Dot: ${scaled(redDot200, mode)} / ${mode.maxVal}")
        appendLine("• 2x Scope: ${scaled(scope2x200, mode)} / ${mode.maxVal}")
        appendLine("• 4x Scope: ${scaled(scope4x200, mode)} / ${mode.maxVal}")
        appendLine("• Sniper Scope: ${scaled(sniper200, mode)} / ${mode.maxVal}")
        appendLine("• Free Look: ${scaled(freeLook200, mode)} / ${mode.maxVal}")
        appendLine("──────────────────────────")
        appendLine("🔘 Fire Button Size: $fireButtonPercent% (Bottom Offset: $fireButtonYOffset%)")
        appendLine("📐 Safe Developer Smallest Width (DPI): $proHeadshotDPI dp (Daily Safe: $recommendedSafeDPI dp)")
        appendLine("⚡️ Pointer Speed: Max (100%) | Touch & Hold Delay: Short (0.15s)")
        appendLine("🛡️ Security: PASIYA SENSI Zero-Ban Native Engine")
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("deviceModel", deviceModel)
        put("playstyle", playstyle.name)
        put("gameVariant", gameVariant.name)
        put("general200", general200)
        put("redDot200", redDot200)
        put("scope2x200", scope2x200)
        put("scope4x200", scope4x200)
        put("sniper200", sniper200)
        put("freeLook200", freeLook200)
        put("fireButtonPercent", fireButtonPercent)
        put("fireButtonYOffset", fireButtonYOffset)
        put("recommendedSafeDPI", recommendedSafeDPI)
        put("proHeadshotDPI", proHeadshotDPI)
        put("estimatedGainPercent", estimatedGainPercent)
    }

    companion object {
        fun fromJson(obj: JSONObject): SensiProfile = SensiProfile(
            id = obj.optString("id", UUID.randomUUID().toString()),
            name = obj.optString("name", "Custom Vault"),
            deviceModel = obj.optString("deviceModel", "Android"),
            playstyle = runCatching { PlaystylePreset.valueOf(obj.optString("playstyle")) }.getOrDefault(PlaystylePreset.ONE_TAP),
            gameVariant = runCatching { GameVariant.valueOf(obj.optString("gameVariant")) }.getOrDefault(GameVariant.FREE_FIRE),
            general200 = obj.optInt("general200", 190),
            redDot200 = obj.optInt("redDot200", 184),
            scope2x200 = obj.optInt("scope2x200", 174),
            scope4x200 = obj.optInt("scope4x200", 160),
            sniper200 = obj.optInt("sniper200", 118),
            freeLook200 = obj.optInt("freeLook200", 168),
            fireButtonPercent = obj.optInt("fireButtonPercent", 48),
            fireButtonYOffset = obj.optInt("fireButtonYOffset", 22),
            recommendedSafeDPI = obj.optInt("recommendedSafeDPI", 412),
            proHeadshotDPI = obj.optInt("proHeadshotDPI", 445),
            estimatedGainPercent = obj.optInt("estimatedGainPercent", 18)
        )
    }
}

data class SecurityCheckItem(
    val title: String,
    val detail: String,
    val passed: Boolean
)

data class WeaponDragSpec(
    val weaponName: String,
    val optimalFireButton: Int,
    val dragPattern: String,
    val tipSi: String,
    val tipEn: String
)

enum class ClawHudType(val label: String) {
    TWO_FINGER("2-Finger"),
    THREE_FINGER("3-Finger"),
    FOUR_FINGER("4-Finger")
}

data class HudNode(
    val shortCode: String,
    val xPct: Float,
    val yPct: Float,
    val sizePct: Int,
    val colorHex: Long
)
