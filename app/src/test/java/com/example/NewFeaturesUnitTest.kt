package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.data.AniSkipService
import com.example.data.TrashManager
import com.example.data.VaultCryptoManager
import com.example.data.VaultItemEntity
import com.example.ui.player.WatchedGuard
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NewFeaturesUnitTest {

    @Test
    fun watchedGuard_preventsPrematureTicksAndAcceptsValidProgress() {
        assertFalse(WatchedGuard.shouldAutoMarkWatched(positionMs = 80_000L, durationMs = 100_000L, isReadyOrPlaying = true, isSeeking = false))
        assertFalse(WatchedGuard.shouldAutoMarkWatched(positionMs = 95_000L, durationMs = 100_000L, isReadyOrPlaying = true, isSeeking = true))
        assertFalse(WatchedGuard.shouldAutoMarkWatched(positionMs = 95_000L, durationMs = 100_000L, isReadyOrPlaying = false, isSeeking = false))
        assertFalse(WatchedGuard.shouldAutoMarkWatched(positionMs = 5_000L, durationMs = 5_000L, isReadyOrPlaying = true, isSeeking = false))
        assertTrue(WatchedGuard.shouldAutoMarkWatched(positionMs = 85_000L, durationMs = 100_000L, isReadyOrPlaying = true, isSeeking = false))
        assertTrue(WatchedGuard.shouldAutoMarkWatched(positionMs = 99_000L, durationMs = 100_000L, isReadyOrPlaying = true, isSeeking = false))
        assertFalse(WatchedGuard.shouldMarkWatchedOnEnd(durationMs = 4_000L))
        assertTrue(WatchedGuard.shouldMarkWatchedOnEnd(durationMs = 120_000L))
    }

    @Test
    fun trashCountdown_formatsHoursMinutesSecondsAndExpiry() {
        val now = 1_000_000L
        assertEquals("23h 59m left", TrashManager.formatCountdown(now + (23L * 3600L + 59L * 60L) * 1000L, now))
        assertEquals("14m 22s left", TrashManager.formatCountdown(now + (14L * 60L + 22L) * 1000L, now))
        assertEquals("45s left", TrashManager.formatCountdown(now + 45_000L, now))
        assertEquals("Expiring…", TrashManager.formatCountdown(now - 500L, now))
    }

    @Test
    fun aniSkipParser_parsesOpEdAndHandlesMisses() {
        val validJson = """
            {
              "found": true,
              "results": [
                { "skipType": "op", "interval": { "startTime": 12.5, "endTime": 102.0 } },
                { "skipType": "ed", "interval": { "startTime": 1310.0, "endTime": 1400.0 } }
              ]
            }
        """.trimIndent()
        val parsed = AniSkipService.parseAniSkipJson(validJson)
        assertNotNull(parsed)
        assertTrue(parsed!!.hasOp)
        assertTrue(parsed.hasEd)
        assertEquals(12.5, parsed.opStartSec!!, 0.01)
        assertEquals(102.0, parsed.opEndSec!!, 0.01)
        assertEquals(1310.0, parsed.edStartSec!!, 0.01)
        assertEquals(1400.0, parsed.edEndSec!!, 0.01)

        assertNull(AniSkipService.parseAniSkipJson("""{"found": false, "results": []}"""))
        assertNull(AniSkipService.parseAniSkipJson("""not-json-at-all"""))
    }

    @Test
    fun vaultCrypto_verifierAndAesGcmRoundTrip() = runTest {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val crypto = VaultCryptoManager(context)
        val salt = crypto.generateSaltBase64()
        val hash = crypto.computeVerifierHash("2580", salt)

        assertTrue(crypto.verifySecret("2580", salt, hash))
        assertFalse(crypto.verifySecret("1234", salt, hash))
        assertFalse(crypto.verifySecret("", salt, hash))

        val payloadBytes = "secret-anime-episode-bytes-1234567890".encodeToByteArray()
        val encrypted = crypto.encryptStreamToVault(ByteArrayInputStream(payloadBytes), "2580").getOrThrow()
        assertTrue(File(encrypted.encryptedPath).exists())

        val item = VaultItemEntity(
            id = 1L,
            seriesName = "Frieren",
            fileName = "Frieren - 01.mkv",
            mimeType = "video/x-matroska",
            sizeBytes = encrypted.sizeBytes,
            encryptedPath = encrypted.encryptedPath,
            saltBase64 = encrypted.saltBase64,
            ivBase64 = encrypted.ivBase64,
            originalRelativeFolder = "Frieren"
        )

        val tempOut = crypto.decryptToTempFile(item, "2580").getOrThrow()
        assertArrayEquals(payloadBytes, tempOut.readBytes())

        val wrongDecrypt = crypto.decryptToTempFile(item, "9999")
        assertTrue(wrongDecrypt.isFailure)

        crypto.wipeTempFile(tempOut)
        assertFalse(tempOut.exists())
        crypto.deleteEncryptedFile(encrypted.encryptedPath)
        assertFalse(File(encrypted.encryptedPath).exists())
    }
}
