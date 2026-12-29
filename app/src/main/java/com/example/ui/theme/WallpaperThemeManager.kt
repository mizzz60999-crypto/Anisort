package com.example.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import android.graphics.Color as AndroidColor

data class WallpaperPalette(
    val primarySeed: Color,
    val secondarySeed: Color,
    val tertiarySeed: Color,
    val surfaceTintSeed: Color
)

object WallpaperThemeManager {

    private const val WALLPAPER_FILENAME = "custom_wallpaper.jpg"
    private const val WALLPAPER_DIR_NAME = "wallpapers"
    private const val MAX_DIMENSION_PX = 1600

    fun getWallpaperFile(context: Context): File =
        File(context.filesDir, WALLPAPER_FILENAME)

    fun getWallpapersDir(context: Context): File =
        File(context.filesDir, WALLPAPER_DIR_NAME).apply { if (!exists()) mkdirs() }

    suspend fun saveWallpaperSlotFromUri(context: Context, sourceUri: Uri, slotId: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val savedPath = saveWallpaperFromUri(context, sourceUri).getOrThrow()
            val slotFile = File(getWallpapersDir(context), "slot_${slotId}.jpg")
            File(savedPath).copyTo(slotFile, overwrite = true)
            slotFile.absolutePath
        }
    }

    suspend fun deleteWallpaperSlot(path: String?) = withContext(Dispatchers.IO) {
        if (path.isNullOrBlank()) return@withContext
        runCatching {
            val file = File(path)
            if (file.exists()) file.delete()
        }
    }

    suspend fun copySlotToActiveWallpaper(context: Context, slotPath: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val src = File(slotPath)
            if (!src.exists()) error("Wallpaper image not found")
            val dest = getWallpaperFile(context)
            src.copyTo(dest, overwrite = true)
            dest.absolutePath
        }
    }

    suspend fun saveWallpaperFromUri(context: Context, sourceUri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            // Method 1: ImageDecoder on Android 9+ (handles HEIC, AVIF, WebP, PNG, JPEG & flaky streams)
            val decodedBitmap: Bitmap? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                runCatching {
                    val source = ImageDecoder.createSource(context.contentResolver, sourceUri)
                    ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                        decoder.isMutableRequired = false
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                        val w = info.size.width
                        val h = info.size.height
                        val longest = max(w, h)
                        if (longest > MAX_DIMENSION_PX) {
                            val scale = MAX_DIMENSION_PX.toFloat() / longest.toFloat()
                            decoder.setTargetSize(
                                (w * scale).roundToInt().coerceAtLeast(1),
                                (h * scale).roundToInt().coerceAtLeast(1)
                            )
                        }
                    }
                }.getOrNull()
            } else {
                null
            }

            // Method 2: Single-read byte array fallback with BitmapFactory (never opens stream twice)
            val bitmap = decodedBitmap ?: run {
                val bytes = context.contentResolver.openInputStream(sourceUri)?.use { it.readBytes() }
                    ?: error("Could not read selected image")
                if (bytes.isEmpty()) error("Selected image file is empty")

                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                var sample = 1
                val maxSrc = max(bounds.outWidth, bounds.outHeight)
                if (maxSrc > 0) {
                    while (maxSrc / sample > MAX_DIMENSION_PX) sample *= 2
                }
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                    ?: error("Unsupported image format")
            }

            val finalBitmap = if (max(bitmap.width, bitmap.height) > MAX_DIMENSION_PX) {
                val scale = MAX_DIMENSION_PX.toFloat() / max(bitmap.width, bitmap.height).toFloat()
                val scaled = Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * scale).roundToInt().coerceAtLeast(1),
                    (bitmap.height * scale).roundToInt().coerceAtLeast(1),
                    true
                )
                if (scaled !== bitmap) bitmap.recycle()
                scaled
            } else {
                bitmap
            }

            val destFile = getWallpaperFile(context)
            FileOutputStream(destFile).use { out ->
                finalBitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
                out.flush()
            }
            if (!finalBitmap.isRecycled) finalBitmap.recycle()
            destFile.absolutePath
        }
    }

    suspend fun deleteWallpaper(context: Context) = withContext(Dispatchers.IO) {
        runCatching {
            val file = getWallpaperFile(context)
            if (file.exists()) file.delete()
        }
    }

    /**
     * Fast pure-Kotlin HSV bucket color extractor on a downscaled 64x64 bitmap.
     * Picks distinct vibrant hues for primary, secondary, and tertiary accents.
     */
    suspend fun extractPalette(wallpaperPath: String?): WallpaperPalette? = withContext(Dispatchers.IO) {
        if (wallpaperPath.isNullOrBlank()) return@withContext null
        val file = File(wallpaperPath)
        if (!file.exists()) return@withContext null

        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            val maxDim = max(bounds.outWidth, bounds.outHeight)
            var sample = 1
            while (maxDim / sample > 128) sample *= 2

            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val raw = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return@runCatching null
            val small = Bitmap.createScaledBitmap(raw, 48, 48, true)
            if (small !== raw) raw.recycle()

            val hueBuckets = FloatArray(36) // 10-degree hue bins
            val bucketR = FloatArray(36)
            val bucketG = FloatArray(36)
            val bucketB = FloatArray(36)
            val bucketCount = IntArray(36)

            var totalR = 0L
            var totalG = 0L
            var totalB = 0L
            var totalCount = 0
            val hsv = FloatArray(3)

            for (y in 0 until small.height) {
                for (x in 0 until small.width) {
                    val px = small.getPixel(x, y)
                    val r = AndroidColor.red(px)
                    val g = AndroidColor.green(px)
                    val b = AndroidColor.blue(px)
                    totalR += r
                    totalG += g
                    totalB += b
                    totalCount++

                    AndroidColor.RGBToHSV(r, g, b, hsv)
                    val sat = hsv[1]
                    val value = hsv[2]
                    if (sat >= 0.16f && value >= 0.18f && value <= 0.96f) {
                        val bin = ((hsv[0] / 10f).toInt()).coerceIn(0, 35)
                        val weight = sat * (0.5f + value)
                        hueBuckets[bin] += weight
                        bucketR[bin] += r * weight
                        bucketG[bin] += g * weight
                        bucketB[bin] += b * weight
                        bucketCount[bin]++
                    }
                }
            }
            small.recycle()

            val avgColor = if (totalCount > 0) {
                Color(
                    red = (totalR / totalCount) / 255f,
                    green = (totalG / totalCount) / 255f,
                    blue = (totalB / totalCount) / 255f
                )
            } else {
                SakuraCoral
            }

            fun colorFromBin(bin: Int): Color {
                val w = hueBuckets[bin].coerceAtLeast(0.001f)
                return Color(
                    red = (bucketR[bin] / w / 255f).coerceIn(0f, 1f),
                    green = (bucketG[bin] / w / 255f).coerceIn(0f, 1f),
                    blue = (bucketB[bin] / w / 255f).coerceIn(0f, 1f)
                )
            }

            val rankedBins = (0 until 36)
                .filter { bucketCount[it] > 0 }
                .sortedByDescending { hueBuckets[it] }

            val primaryBin = rankedBins.firstOrNull()
            val primaryColor = primaryBin?.let { colorFromBin(it) } ?: avgColor

            val secondaryBin = rankedBins.firstOrNull { bin ->
                primaryBin != null && circularBinDistance(bin, primaryBin) >= 4
            }
            val secondaryColor = secondaryBin?.let { colorFromBin(it) } ?: shiftHue(primaryColor, 48f)

            val tertiaryBin = rankedBins.firstOrNull { bin ->
                primaryBin != null && circularBinDistance(bin, primaryBin) >= 7 &&
                    (secondaryBin == null || circularBinDistance(bin, secondaryBin) >= 4)
            }
            val tertiaryColor = tertiaryBin?.let { colorFromBin(it) } ?: shiftHue(primaryColor, 150f)

            WallpaperPalette(
                primarySeed = primaryColor,
                secondarySeed = secondaryColor,
                tertiarySeed = tertiaryColor,
                surfaceTintSeed = avgColor
            )
        }.getOrNull()
    }

    private fun circularBinDistance(a: Int, b: Int): Int {
        val diff = abs(a - b)
        return minOf(diff, 36 - diff)
    }

    private fun shiftHue(color: Color, degrees: Float): Color {
        val hsv = FloatArray(3)
        AndroidColor.colorToHSV(color.toArgb(), hsv)
        hsv[0] = (hsv[0] + degrees) % 360f
        hsv[1] = hsv[1].coerceAtLeast(0.45f)
        return Color(AndroidColor.HSVToColor(hsv))
    }

    private fun tuneAccent(color: Color, targetSatMin: Float, targetSatMax: Float, targetVal: Float): Color {
        val hsv = FloatArray(3)
        AndroidColor.colorToHSV(color.toArgb(), hsv)
        hsv[1] = hsv[1].coerceIn(targetSatMin, targetSatMax)
        hsv[2] = targetVal
        return Color(AndroidColor.HSVToColor(hsv))
    }

    private fun tuneSurface(tint: Color, sat: Float, value: Float, alpha: Float = 1f): Color {
        val hsv = FloatArray(3)
        AndroidColor.colorToHSV(tint.toArgb(), hsv)
        hsv[1] = (hsv[1] * 0.45f).coerceIn(0.06f, sat)
        hsv[2] = value
        return Color(AndroidColor.HSVToColor(hsv)).copy(alpha = alpha)
    }

    fun buildWallpaperColorScheme(
        useDark: Boolean,
        palette: WallpaperPalette,
        surfaceOpacity: Float = 0.80f
    ): ColorScheme {
        val op = surfaceOpacity.coerceIn(0.68f, 1f)
        val lowOp = (op - 0.03f).coerceIn(0.64f, 1f)
        val lowestOp = (op - 0.06f).coerceIn(0.60f, 1f)
        val highOp = (op + 0.08f).coerceIn(0.76f, 1f)
        val highestOp = (op + 0.12f).coerceIn(0.80f, 1f)
        return if (useDark) {
            val primary = tuneAccent(palette.primarySeed, 0.48f, 0.80f, 0.96f)
            val secondary = tuneAccent(palette.secondarySeed, 0.42f, 0.78f, 0.92f)
            val tertiary = tuneAccent(palette.tertiarySeed, 0.36f, 0.70f, 0.90f)
            darkColorScheme(
                primary = primary,
                onPrimary = tuneSurface(palette.primarySeed, 0.35f, 0.14f),
                primaryContainer = tuneSurface(palette.primarySeed, 0.45f, 0.28f, (op + 0.12f).coerceAtMost(0.98f)),
                onPrimaryContainer = tuneAccent(palette.primarySeed, 0.15f, 0.32f, 0.98f),
                secondary = secondary,
                onSecondary = tuneSurface(palette.secondarySeed, 0.35f, 0.14f),
                secondaryContainer = tuneSurface(palette.secondarySeed, 0.42f, 0.26f, (op + 0.12f).coerceAtMost(0.98f)),
                onSecondaryContainer = tuneAccent(palette.secondarySeed, 0.14f, 0.30f, 0.97f),
                tertiary = tertiary,
                onTertiary = tuneSurface(palette.tertiarySeed, 0.35f, 0.14f),
                tertiaryContainer = tuneSurface(palette.tertiarySeed, 0.40f, 0.25f, (op + 0.12f).coerceAtMost(0.98f)),
                onTertiaryContainer = tuneAccent(palette.tertiarySeed, 0.14f, 0.28f, 0.96f),
                error = ErrorCoral,
                onError = Color(0xFF420606),
                errorContainer = ErrorCoralContainer.copy(alpha = 0.92f),
                onErrorContainer = Color(0xFFFFD8D8),
                background = Color.Transparent,
                onBackground = Color(0xFFF1F4FA),
                surface = tuneSurface(palette.surfaceTintSeed, 0.22f, 0.10f, op),
                onSurface = Color(0xFFF1F4FA),
                surfaceVariant = tuneSurface(palette.surfaceTintSeed, 0.22f, 0.18f, op),
                onSurfaceVariant = Color(0xFFC2CAE0),
                surfaceContainerLowest = tuneSurface(palette.surfaceTintSeed, 0.20f, 0.08f, lowestOp),
                surfaceContainerLow = tuneSurface(palette.surfaceTintSeed, 0.20f, 0.11f, lowOp),
                surfaceContainer = tuneSurface(palette.surfaceTintSeed, 0.20f, 0.14f, op),
                surfaceContainerHigh = tuneSurface(palette.surfaceTintSeed, 0.22f, 0.18f, highOp),
                surfaceContainerHighest = tuneSurface(palette.surfaceTintSeed, 0.22f, 0.22f, highestOp),
                outline = tuneSurface(palette.surfaceTintSeed, 0.20f, 0.40f, 0.75f),
                outlineVariant = tuneSurface(palette.surfaceTintSeed, 0.20f, 0.28f, 0.60f)
            )
        } else {
            val primary = tuneAccent(palette.primarySeed, 0.55f, 0.85f, 0.62f)
            val secondary = tuneAccent(palette.secondarySeed, 0.50f, 0.82f, 0.56f)
            val tertiary = tuneAccent(palette.tertiarySeed, 0.42f, 0.75f, 0.52f)
            lightColorScheme(
                primary = primary,
                onPrimary = Color.White,
                primaryContainer = tuneAccent(palette.primarySeed, 0.16f, 0.30f, 0.94f).copy(alpha = 0.94f),
                onPrimaryContainer = tuneSurface(palette.primarySeed, 0.45f, 0.22f),
                secondary = secondary,
                onSecondary = Color.White,
                secondaryContainer = tuneAccent(palette.secondarySeed, 0.15f, 0.28f, 0.93f).copy(alpha = 0.94f),
                onSecondaryContainer = tuneSurface(palette.secondarySeed, 0.45f, 0.20f),
                tertiary = tertiary,
                onTertiary = Color.White,
                tertiaryContainer = tuneAccent(palette.tertiarySeed, 0.15f, 0.28f, 0.93f).copy(alpha = 0.94f),
                onTertiaryContainer = tuneSurface(palette.tertiarySeed, 0.42f, 0.20f),
                error = Color(0xFFBA1A1A),
                onError = Color.White,
                errorContainer = Color(0xFFFFDAD6).copy(alpha = 0.94f),
                onErrorContainer = Color(0xFF410002),
                background = Color.Transparent,
                onBackground = Color(0xFF121622),
                surface = tuneSurface(palette.surfaceTintSeed, 0.12f, 0.97f, op),
                onSurface = Color(0xFF121622),
                surfaceVariant = tuneSurface(palette.surfaceTintSeed, 0.14f, 0.92f, op),
                onSurfaceVariant = Color(0xFF434A5E),
                surfaceContainerLowest = Color.White.copy(alpha = highOp),
                surfaceContainerLow = tuneSurface(palette.surfaceTintSeed, 0.10f, 0.98f, lowOp),
                surfaceContainer = tuneSurface(palette.surfaceTintSeed, 0.10f, 0.96f, op),
                surfaceContainerHigh = tuneSurface(palette.surfaceTintSeed, 0.12f, 0.93f, highOp),
                surfaceContainerHighest = tuneSurface(palette.surfaceTintSeed, 0.12f, 0.90f, highestOp),
                outline = tuneSurface(palette.surfaceTintSeed, 0.16f, 0.65f, 0.75f),
                outlineVariant = tuneSurface(palette.surfaceTintSeed, 0.14f, 0.82f, 0.65f)
            )
        }
    }

    /** Applies translucent glass-like surface alphas when a wallpaper is shown behind the default theme. */
    fun withTranslucentSurfaces(base: ColorScheme, surfaceOpacity: Float = 0.86f): ColorScheme {
        val op = surfaceOpacity.coerceIn(0.68f, 1f)
        return base.copy(
            background = Color.Transparent,
            surface = base.surface.copy(alpha = op),
            surfaceContainerLowest = base.surfaceContainerLowest.copy(alpha = (op - 0.06f).coerceIn(0.60f, 1f)),
            surfaceContainerLow = base.surfaceContainerLow.copy(alpha = (op - 0.03f).coerceIn(0.64f, 1f)),
            surfaceContainer = base.surfaceContainer.copy(alpha = op),
            surfaceContainerHigh = base.surfaceContainerHigh.copy(alpha = (op + 0.08f).coerceIn(0.76f, 1f)),
            surfaceContainerHighest = base.surfaceContainerHighest.copy(alpha = (op + 0.12f).coerceIn(0.80f, 1f))
        )
    }
}
