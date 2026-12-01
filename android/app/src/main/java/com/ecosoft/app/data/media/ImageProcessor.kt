package com.ecosoft.app.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Actionable failures of the capture pipeline (D4-T2). */
sealed class CaptureError(message: String, cause: Throwable? = null) : Exception(message, cause) {
    data object StorageFull : CaptureError("No hay espacio suficiente en el dispositivo")
    data object TooLarge : CaptureError("La foto supera los 8 MB permitidos")
    data object InvalidImage : CaptureError("El archivo no es una imagen válida")
    data object OutOfMemory : CaptureError("La foto es demasiado grande para procesarla")
    class Io(cause: Throwable) : CaptureError("No pudimos leer la foto", cause)
}

/** Pure sizing rules, unit tested on the JVM. */
object ImageSizing {
    const val MAX_LONG_SIDE = 1600
    const val THUMB_LONG_SIDE = 480
    const val JPEG_QUALITY = 85
    const val MAX_BYTES = 8L * 1024 * 1024

    /** Power-of-two sample size that keeps the decoded bitmap under 2× the target. */
    fun inSampleSize(width: Int, height: Int, maxLongSide: Int = MAX_LONG_SIDE): Int {
        if (width <= 0 || height <= 0) return 1
        var sample = 1
        while (width / (sample * 2) >= maxLongSide || height / (sample * 2) >= maxLongSide) {
            sample *= 2
        }
        return sample
    }

    /** Final dimensions preserving aspect ratio, long side capped. */
    fun targetDimensions(width: Int, height: Int, maxLongSide: Int = MAX_LONG_SIDE): Pair<Int, Int> {
        if (width <= 0 || height <= 0) return 1 to 1
        val longSide = maxOf(width, height)
        if (longSide <= maxLongSide) return width to height
        val ratio = maxLongSide.toFloat() / longSide
        return (width * ratio).toInt().coerceAtLeast(1) to (height * ratio).toInt().coerceAtLeast(1)
    }
}

/**
 * Re-encodes every capture as a clean JPEG: EXIF orientation applied, long side
 * ≤1600, quality 85, metadata dropped, plus a 480 px thumbnail. The output is
 * persisted under `filesDir/reports/` so drafts survive process death.
 */
@Singleton
class ImageProcessor @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    suspend fun process(sourcePath: String, clientUuid: String): com.ecosoft.app.domain.model.CapturedImage =
        withContext(Dispatchers.IO) {
            val source = File(sourcePath)
            if (!source.exists()) throw CaptureError.InvalidImage
            if (source.length() > ImageSizing.MAX_BYTES) throw CaptureError.TooLarge
            if (!hasValidMagicBytes(source)) throw CaptureError.InvalidImage

            try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(source.absolutePath, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw CaptureError.InvalidImage

                val sample = ImageSizing.inSampleSize(bounds.outWidth, bounds.outHeight)
                val decoded = BitmapFactory.decodeFile(
                    source.absolutePath,
                    BitmapFactory.Options().apply {
                        inSampleSize = sample
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    },
                ) ?: throw CaptureError.InvalidImage

                val rotated = applyExifOrientation(decoded, source)
                val (targetW, targetH) = ImageSizing.targetDimensions(rotated.width, rotated.height)
                val scaled = if (rotated.width != targetW || rotated.height != targetH) {
                    Bitmap.createScaledBitmap(rotated, targetW, targetH, true)
                } else {
                    rotated
                }

                val dir = File(context.filesDir, "reports").apply { mkdirs() }
                if (!dir.exists()) throw CaptureError.StorageFull
                val outFile = File(dir, "$clientUuid.jpg")
                val thumbFile = File(dir, "${clientUuid}_thumb.jpg")

                writeJpeg(scaled, outFile)
                val (thumbW, thumbH) = ImageSizing.targetDimensions(
                    scaled.width,
                    scaled.height,
                    ImageSizing.THUMB_LONG_SIDE,
                )
                val thumb = Bitmap.createScaledBitmap(scaled, thumbW, thumbH, true)
                writeJpeg(thumb, thumbFile)
                if (thumb !== scaled) thumb.recycle()
                if (scaled !== rotated) scaled.recycle()
                if (rotated !== decoded) rotated.recycle()
                decoded.recycle()
                source.delete()

                com.ecosoft.app.domain.model.CapturedImage(
                    filePath = outFile.absolutePath,
                    thumbPath = thumbFile.absolutePath,
                    width = targetW,
                    height = targetH,
                    sizeBytes = outFile.length(),
                )
            } catch (error: OutOfMemoryError) {
                throw CaptureError.OutOfMemory
            } catch (error: IOException) {
                throw CaptureError.StorageFull
            }
        }

    private fun writeJpeg(bitmap: Bitmap, file: File) {
        FileOutputStream(file).use { stream ->
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, ImageSizing.JPEG_QUALITY, stream)) {
                throw CaptureError.InvalidImage
            }
        }
    }

    private fun applyExifOrientation(bitmap: Bitmap, file: File): Bitmap {
        val orientation = runCatching {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun hasValidMagicBytes(file: File): Boolean {
        val header = ByteArray(12)
        val read = file.inputStream().use { it.read(header) }
        if (read < 12) return false
        val jpeg = header[0] == 0xFF.toByte() && header[1] == 0xD8.toByte() && header[2] == 0xFF.toByte()
        val png = header[0] == 0x89.toByte() && header[1] == 'P'.code.toByte() &&
            header[2] == 'N'.code.toByte() && header[3] == 'G'.code.toByte()
        val webp = header[0] == 'R'.code.toByte() && header[1] == 'I'.code.toByte() &&
            header[2] == 'F'.code.toByte() && header[3] == 'F'.code.toByte() &&
            header[8] == 'W'.code.toByte() && header[9] == 'E'.code.toByte() &&
            header[10] == 'B'.code.toByte() && header[11] == 'P'.code.toByte()
        return jpeg || png || webp
    }
}
