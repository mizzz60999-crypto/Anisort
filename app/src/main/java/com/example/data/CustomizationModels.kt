package com.example.data

import org.json.JSONArray
import org.json.JSONObject

enum class AccentPreset(
    val label: String,
    val primaryHex: Long,
    val secondaryHex: Long,
    val tertiaryHex: Long
) {
    SAKURA("Sakura", 0xFFFF6B8B, 0xFF5CE1E6, 0xFF8BE2A8),
    OCEAN("Ocean", 0xFF4FC3F7, 0xFF4DD0E1, 0xFF81C784),
    AMETHYST("Amethyst", 0xFFB388FF, 0xFFF48FB1, 0xFF80DEEA),
    MATCHA("Matcha", 0xFF69F0AE, 0xFF4FC3F7, 0xFFDCE775),
    AMBER("Amber", 0xFFFFCA28, 0xFFFF8A65, 0xFFA5D6A7),
    CRIMSON("Crimson", 0xFFFF5252, 0xFFFF8A80, 0xFFFFD54F)
}

enum class UiFontStyle(val label: String, val description: String) {
    DEFAULT("Clean", "Plus Jakarta Sans"),
    ROUNDED("Rounded", "Nunito"),
    TECH("Tech", "Space Grotesk")
}

enum class LibraryDensity(val label: String) {
    COZY("Cozy"),
    COMPACT("Compact")
}

enum class LibraryViewMode(val label: String) {
    LIST("List"),
    GRID("Grid")
}

enum class StartupTab(val label: String, val route: String) {
    SORT("Sort", "sort"),
    AUTO("Auto", "auto"),
    PARSER("Parser", "parser"),
    LIBRARY("Library", "library"),
    HISTORY("History", "history")
}

enum class WallpaperRotationMode(val label: String) {
    OFF("Off"),
    ON_LAUNCH("On launch"),
    DAILY("Daily")
}

enum class AppIconStyle(
    val label: String,
    val aliasClassName: String,
    val bgTopHex: Long,
    val bgBottomHex: Long,
    val accentHex: Long,
    val motif: String
) {
    DEFAULT("Coral", "com.example.LauncherDefault", 0xFF272D47, 0xFF0F111B, 0xFFFF5F6D, "Origami"),
    OCEAN("Ocean", "com.example.LauncherOcean", 0xFF071730, 0xFF071730, 0xFF29B6F6, "Wave"),
    SAKURA("Sakura", "com.example.LauncherSakura", 0xFF20091B, 0xFF20091B, 0xFFFF80AB, "Petal"),
    VIOLET("Violet", "com.example.LauncherViolet", 0xFF110A2C, 0xFF110A2C, 0xFFB388FF, "Crescent"),
    EMERALD("Emerald", "com.example.LauncherEmerald", 0xFF0A2016, 0xFF0A2016, 0xFF69F0AE, "Jade Core"),
    GOLD("Gold", "com.example.LauncherGold", 0xFF201303, 0xFF201303, 0xFFFFC400, "Sun Crest"),
    CRIMSON("Crimson", "com.example.LauncherCrimson", 0xFF1C0709, 0xFF1C0709, 0xFFFF5252, "Eclipse"),
    OBSIDIAN("Obsidian", "com.example.LauncherObsidian", 0xFF0B0E13, 0xFF0B0E13, 0xFFB0BEC5, "Stealth");

    companion object {
        fun fromName(name: String?): AppIconStyle =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: DEFAULT
    }
}

data class WallpaperSlot(
    val id: String,
    val path: String,
    val addedAt: Long
) {
    companion object {
        const val MAX_SLOTS = 6

        fun parseList(json: String?): List<WallpaperSlot> {
            if (json.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(json)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val id = obj.optString("id").trim()
                        val path = obj.optString("path").trim()
                        if (id.isNotEmpty() && path.isNotEmpty()) {
                            add(
                                WallpaperSlot(
                                    id = id,
                                    path = path,
                                    addedAt = obj.optLong("addedAt", 0L)
                                )
                            )
                        }
                    }
                }.take(MAX_SLOTS)
            }.getOrDefault(emptyList())
        }

        fun serializeList(slots: List<WallpaperSlot>): String {
            val arr = JSONArray()
            slots.take(MAX_SLOTS).forEach { slot ->
                arr.put(
                    JSONObject().apply {
                        put("id", slot.id)
                        put("path", slot.path)
                        put("addedAt", slot.addedAt)
                    }
                )
            }
            return arr.toString()
        }
    }
}
