package com.example.ui.player

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build

/**
 * Acoustic compensation profiles tailored to the most common earbuds on the market.
 * Each profile defines a lightweight 3-band Biquad EQ (Low Shelf, Vocal Peak, High Shelf)
 * applied directly inside [AnimeAudioDspProcessor] on real-time 16-bit PCM audio.
 */
enum class EarbudProfile(
    val shortLabel: String,
    val displayName: String,
    val note: String,
    val lowShelfHz: Float,
    val lowShelfDb: Float,
    val midPeakHz: Float,
    val midPeakDb: Float,
    val midPeakQ: Float,
    val highShelfHz: Float,
    val highShelfDb: Float
) {
    AUTO(
        shortLabel = "Auto",
        displayName = "Auto Detect",
        note = "Automatically matches connected Bluetooth, USB-C, or wired earbuds.",
        lowShelfHz = 100f, lowShelfDb = 0f,
        midPeakHz = 2400f, midPeakDb = 0f, midPeakQ = 1.0f,
        highShelfHz = 9000f, highShelfDb = 0f
    ),
    STANDARD(
        shortLabel = "Neutral",
        displayName = "Neutral (Flat)",
        note = "Unmodified studio frequency response.",
        lowShelfHz = 100f, lowShelfDb = 0f,
        midPeakHz = 2400f, midPeakDb = 0f, midPeakQ = 1.0f,
        highShelfHz = 9000f, highShelfDb = 0f
    ),
    ORAIMO_SPACEBUDS_LITE(
        shortLabel = "SpaceBuds Lite",
        displayName = "oraimo SpaceBuds Lite",
        note = "Tightens warm bass & lifts anime vocals and crisp upper details.",
        lowShelfHz = 110f, lowShelfDb = -2.5f,
        midPeakHz = 2400f, midPeakDb = 3.2f, midPeakQ = 1.05f,
        highShelfHz = 8500f, highShelfDb = 2.0f
    ),
    ORAIMO_FREEPODS(
        shortLabel = "oraimo FreePods",
        displayName = "oraimo FreePods / SpaceBuds",
        note = "Balances punchy low-end with clearer dialogue & treble air.",
        lowShelfHz = 100f, lowShelfDb = -1.8f,
        midPeakHz = 2600f, midPeakDb = 2.4f, midPeakQ = 1.0f,
        highShelfHz = 9000f, highShelfDb = 1.8f
    ),
    APPLE_AIRPODS(
        shortLabel = "AirPods",
        displayName = "Apple AirPods / Pro",
        note = "Adds warm sub-bass body & smooths upper-mid glare for long sessions.",
        lowShelfHz = 75f, lowShelfDb = 2.2f,
        midPeakHz = 3200f, midPeakDb = -1.0f, midPeakQ = 1.2f,
        highShelfHz = 10000f, highShelfDb = 1.5f
    ),
    SAMSUNG_GALAXY_BUDS(
        shortLabel = "Galaxy Buds",
        displayName = "Samsung Galaxy Buds",
        note = "Adds gentle low punch & softens sharp 3.5 kHz vocal edges.",
        lowShelfHz = 80f, lowShelfDb = 1.6f,
        midPeakHz = 3500f, midPeakDb = -1.6f, midPeakQ = 1.25f,
        highShelfHz = 9500f, highShelfDb = 1.2f
    ),
    REDMI_BUDS(
        shortLabel = "Redmi Buds",
        displayName = "Xiaomi / Redmi Buds",
        note = "Clears mid-bass bloom & brings voice lines right to the front.",
        lowShelfHz = 125f, lowShelfDb = -2.2f,
        midPeakHz = 2200f, midPeakDb = 2.6f, midPeakQ = 1.0f,
        highShelfHz = 8800f, highShelfDb = 2.2f
    ),
    SOUNDCORE_ANKER(
        shortLabel = "Soundcore",
        displayName = "Anker Soundcore",
        note = "Calms V-shaped bass, boosts dialogue mids & tames sibilance.",
        lowShelfHz = 95f, lowShelfDb = -3.0f,
        midPeakHz = 2000f, midPeakDb = 3.0f, midPeakQ = 0.95f,
        highShelfHz = 7200f, highShelfDb = -1.2f
    ),
    JBL_TUNE(
        shortLabel = "JBL",
        displayName = "JBL Tune / Wave / Live",
        note = "Balances Pure Bass emphasis for cleaner OST & spoken dialogue.",
        lowShelfHz = 100f, lowShelfDb = -2.4f,
        midPeakHz = 2500f, midPeakDb = 2.4f, midPeakQ = 1.0f,
        highShelfHz = 9000f, highShelfDb = 1.6f
    ),
    SONY_WF(
        shortLabel = "Sony WF",
        displayName = "Sony WF / LinkBuds",
        note = "Opens up treble sparkle while cleaning subtle 200 Hz warmth.",
        lowShelfHz = 200f, lowShelfDb = -1.4f,
        midPeakHz = 3000f, midPeakDb = 1.6f, midPeakQ = 1.1f,
        highShelfHz = 9200f, highShelfDb = 2.8f
    ),
    ONEPLUS_REALME_OPPO(
        shortLabel = "OnePlus/Realme",
        displayName = "OnePlus / Realme / OPPO",
        note = "Controls heavy sub-bass & restores crisp consonant clarity.",
        lowShelfHz = 110f, lowShelfDb = -1.8f,
        midPeakHz = 2300f, midPeakDb = 2.5f, midPeakQ = 1.0f,
        highShelfHz = 8500f, highShelfDb = 1.8f
    ),
    WIRED_GENERIC(
        shortLabel = "Wired",
        displayName = "Wired 3.5mm / USB-C",
        note = "Gentle bass warmth & presence lift for everyday wired earphones.",
        lowShelfHz = 70f, lowShelfDb = 1.5f,
        midPeakHz = 2800f, midPeakDb = 1.8f, midPeakQ = 1.1f,
        highShelfHz = 9500f, highShelfDb = 1.4f
    );

    val hasEqAdjustment: Boolean
        get() = lowShelfDb != 0f || midPeakDb != 0f || highShelfDb != 0f

    fun eqSummary(): String {
        if (this == STANDARD || this == AUTO) return note
        fun fmtDb(v: Float): String = if (v >= 0f) "+${"%.1f".format(v)}dB" else "${"%.1f".format(v)}dB"
        return "Bass ${fmtDb(lowShelfDb)} • Vocal ${fmtDb(midPeakDb)} • Air ${fmtDb(highShelfDb)}"
    }

    companion object {
        /**
         * Resolves a user-chosen [EarbudProfile] to the concrete EQ profile used by the DSP.
         * Never returns [AUTO].
         */
        fun resolveActive(selected: EarbudProfile, detected: EarbudProfile): EarbudProfile {
            return if (selected == AUTO) {
                if (detected == AUTO) STANDARD else detected
            } else {
                selected
            }
        }

        /**
         * Matches a real-world Bluetooth/USB/wired device name against supported earbud brands
         * and models without requiring any Bluetooth runtime permissions.
         */
        fun matchDeviceName(rawName: String?, isWired: Boolean = false): EarbudProfile {
            val name = rawName?.trim()?.lowercase().orEmpty()
            if (name.isEmpty()) return if (isWired) WIRED_GENERIC else STANDARD

            return when {
                // oraimo family (SpaceBuds Lite, OTW-323/324/325/330, FreePods, Riff, Shark)
                ("oraimo" in name && "spacebuds" in name && "lite" in name) ||
                    ("spacebuds lite" in name) ||
                    ("space buds lite" in name) ||
                    ("otw-323" in name) ||
                    ("otw-324" in name) ||
                    ("otw-325" in name) ||
                    ("otw-330" in name) -> ORAIMO_SPACEBUDS_LITE

                ("oraimo" in name) ||
                    ("freepods" in name) ||
                    ("spacebuds" in name) ||
                    ("space buds" in name) ||
                    ("otw-" in name) -> ORAIMO_FREEPODS

                // Apple AirPods
                ("airpod" in name) || ("beats" in name && "studio buds" in name) -> APPLE_AIRPODS

                // Samsung Galaxy Buds
                ("galaxy buds" in name) || ("buds2" in name) || ("buds3" in name) ||
                    ("buds fe" in name) || ("buds pro" in name && "samsung" in name) ||
                    ("buds live" in name) -> SAMSUNG_GALAXY_BUDS

                // Xiaomi / Redmi / POCO Buds
                ("redmi buds" in name) || ("redmi airdots" in name) ||
                    ("xiaomi buds" in name) || ("poco pods" in name) ||
                    ("mi true wireless" in name) -> REDMI_BUDS

                // Anker Soundcore
                ("soundcore" in name) || ("liberty" in name && ("anker" in name || "4" in name || "3" in name)) ||
                    ("r50i" in name) || ("p20i" in name) || ("a20i" in name) ||
                    ("p30i" in name) || ("p40i" in name) -> SOUNDCORE_ANKER

                // JBL
                ("jbl" in name) || ("tune 230" in name) || ("tune beam" in name) ||
                    ("wave buds" in name) || ("wave beam" in name) -> JBL_TUNE

                // Sony
                ("wf-1000" in name) || ("wf-c500" in name) || ("wf-c700" in name) ||
                    ("wf-c510" in name) || ("linkbuds" in name) ||
                    ("sony" in name && ("wf" in name || "wh-" in name || "earbud" in name)) -> SONY_WF

                // OnePlus / Realme / OPPO
                ("oneplus" in name && "buds" in name) || ("nord buds" in name) ||
                    ("realme buds" in name) || ("oppo enco" in name) ||
                    ("enco air" in name) || ("enco buds" in name) -> ONEPLUS_REALME_OPPO

                isWired -> WIRED_GENERIC
                else -> STANDARD
            }
        }
    }
}

data class DetectedAudioDevice(
    val deviceName: String,
    val matchedProfile: EarbudProfile,
    val isHeadphoneOrEarbud: Boolean
) {
    companion object {
        val PHONE_SPEAKER = DetectedAudioDevice(
            deviceName = "Phone Speaker",
            matchedProfile = EarbudProfile.STANDARD,
            isHeadphoneOrEarbud = false
        )
    }
}

/**
 * Permission-free audio output detector using [AudioManager.getDevices].
 * Reads connected Bluetooth A2DP, BLE Audio, USB-C, and wired headset `productName`
 * on API 24+ without requesting `BLUETOOTH_CONNECT`.
 */
object EarbudDeviceDetector {

    fun detectCurrentOutput(context: Context): DetectedAudioDevice {
        return runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                ?: return DetectedAudioDevice.PHONE_SPEAKER
            detectFromDevices(am.getDevices(AudioManager.GET_DEVICES_OUTPUTS))
        }.getOrDefault(DetectedAudioDevice.PHONE_SPEAKER)
    }

    fun detectFromDevices(devices: Array<AudioDeviceInfo>): DetectedAudioDevice {
        val bluetoothMatch = devices.firstOrNull { dev ->
            dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && (
                    dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                        dev.type == AudioDeviceInfo.TYPE_BLE_SPEAKER
                    ))
        }
        if (bluetoothMatch != null) {
            val rawName = bluetoothMatch.productName?.toString()?.trim().orEmpty()
            val label = rawName.ifBlank { "Bluetooth Earbuds" }
            val matched = EarbudProfile.matchDeviceName(rawName, isWired = false)
            return DetectedAudioDevice(
                deviceName = label,
                matchedProfile = matched,
                isHeadphoneOrEarbud = true
            )
        }

        val wiredOrUsbMatch = devices.firstOrNull { dev ->
            dev.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                dev.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && dev.type == AudioDeviceInfo.TYPE_USB_HEADSET)
        }
        if (wiredOrUsbMatch != null) {
            val rawName = wiredOrUsbMatch.productName?.toString()?.trim().orEmpty()
            val label = rawName.ifBlank { "Wired Earbuds" }
            val matched = EarbudProfile.matchDeviceName(rawName, isWired = true)
            return DetectedAudioDevice(
                deviceName = label,
                matchedProfile = matched,
                isHeadphoneOrEarbud = true
            )
        }

        return DetectedAudioDevice.PHONE_SPEAKER
    }
}
