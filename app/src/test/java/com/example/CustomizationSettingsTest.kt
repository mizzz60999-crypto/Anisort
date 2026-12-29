package com.example

import androidx.compose.ui.graphics.Color
import com.example.data.AppIconStyle
import com.example.data.StartupTab
import com.example.data.WallpaperSlot
import com.example.ui.theme.AppIconManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CustomizationSettingsTest {

    @Test
    fun `matchIconForColor maps hue bands accurately`() {
        assertEquals(AppIconStyle.CRIMSON, AppIconManager.matchIconForColor(Color(0xFFE53935)))
        assertEquals(AppIconStyle.GOLD, AppIconManager.matchIconForColor(Color(0xFFFFB300)))
        assertEquals(AppIconStyle.EMERALD, AppIconManager.matchIconForColor(Color(0xFF00C853)))
        assertEquals(AppIconStyle.OCEAN, AppIconManager.matchIconForColor(Color(0xFF039BE5)))
        assertEquals(AppIconStyle.VIOLET, AppIconManager.matchIconForColor(Color(0xFF7C4DFF)))
        assertEquals(AppIconStyle.SAKURA, AppIconManager.matchIconForColor(Color(0xFFFF4081)))
        assertEquals(AppIconStyle.OBSIDIAN, AppIconManager.matchIconForColor(Color(0xFF1A1C20)))
    }

    @Test
    fun `appIconStyle fromName handles unknown gracefully`() {
        assertEquals(AppIconStyle.OCEAN, AppIconStyle.fromName("ocean"))
        assertEquals(AppIconStyle.DEFAULT, AppIconStyle.fromName("UNKNOWN_VALUE"))
        assertEquals(AppIconStyle.DEFAULT, AppIconStyle.fromName(null))
    }

    @Test
    fun `wallpaperSlot json round trip and caps at MAX_SLOTS`() {
        val slots = (1..8).map { idx ->
            WallpaperSlot(
                id = "slot_$idx",
                path = "/data/wallpapers/slot_$idx.jpg",
                addedAt = idx * 1000L
            )
        }
        val json = WallpaperSlot.serializeList(slots)
        val parsed = WallpaperSlot.parseList(json)
        assertEquals(WallpaperSlot.MAX_SLOTS, parsed.size)
        assertEquals("slot_1", parsed.first().id)
        assertEquals("/data/wallpapers/slot_6.jpg", parsed.last().path)
    }

    @Test
    fun `wallpaperSlot parseList returns empty on invalid json`() {
        assertTrue(WallpaperSlot.parseList("{broken").isEmpty())
        assertTrue(WallpaperSlot.parseList("").isEmpty())
        assertTrue(WallpaperSlot.parseList(null).isEmpty())
    }

    @Test
    fun `startupTab routes match navigation destinations`() {
        assertEquals("sort", StartupTab.SORT.route)
        assertEquals("auto", StartupTab.AUTO.route)
        assertEquals("parser", StartupTab.PARSER.route)
        assertEquals("library", StartupTab.LIBRARY.route)
        assertEquals("history", StartupTab.HISTORY.route)
    }
}
