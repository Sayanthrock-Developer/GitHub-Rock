package com.sayanthrock.githubrock.data.settings

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Sample size that keeps the longest decoded side near [maxDimension]. */
internal fun backgroundImageSampleSize(width: Int, height: Int, maxDimension: Int = 1440): Int {
    if (width <= 0 || height <= 0 || maxDimension <= 0) return 1
    var sample = 1
    while (maxOf(width, height) / (sample * 2) >= maxDimension) sample *= 2
    return sample
}

/**
 * Stores one gallery background as a private, downscaled JPEG copy.
 *
 * The system photo picker grants access to the chosen image only; no broad
 * storage permission is requested and the original gallery file is never
 * decoded at full size on the main thread.
 */
@Singleton
class BackgroundImageStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val directory: File
        get() = File(context.filesDir, "background").apply { mkdirs() }


    suspend fun copyFromGallery(uri: Uri): String = withContext(Dispatchers.IO) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val boundsStream = context.contentResolver.openInputStream(uri)
            ?: error("The selected image could not be opened.")
        boundsStream.use { input ->
            // inJustDecodeBounds returns null by design; bounds are filled.
            BitmapFactory.decodeStream(input, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            error("The selected file is not a readable image.")
        }

        val options = BitmapFactory.Options().apply {
            inSampleSize = backgroundImageSampleSize(bounds.outWidth, bounds.outHeight)
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        var bitmap = context.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, options)
        } ?: error("The selected image could not be decoded.")

        bitmap = rotateFromExif(uri, bitmap)
        bitmap = scaleToMaxDimension(bitmap, 1440)

        val temporary = File(directory, "background.tmp.jpg")
        FileOutputStream(temporary).use { output ->
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, 86, output)) {
                "The selected image could not be saved."
            }
        }
        val destination = File(directory, "background-${System.currentTimeMillis()}.jpg")
        check(temporary.renameTo(destination)) { "The selected image could not be saved." }
        directory.listFiles()
            ?.filter { it.name.startsWith("background") && it != destination }
            ?.forEach(File::delete)
        destination.absolutePath
    }

    suspend fun remove() = withContext(Dispatchers.IO) {
        directory.listFiles()
            ?.filter { it.name.startsWith("background") }
            ?.forEach(File::delete)
        Unit
    }

    private fun rotateFromExif(uri: Uri, bitmap: Bitmap): Bitmap {
        val orientation = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                ExifInterface(input).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees == 0f) return bitmap
        val rotated = Bitmap.createBitmap(
            bitmap,
            0,
            0,
            bitmap.width,
            bitmap.height,
            Matrix().apply { postRotate(degrees) },
            true
        )
        if (rotated !== bitmap) bitmap.recycle()
        return rotated
    }

    private fun scaleToMaxDimension(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val longest = maxOf(bitmap.width, bitmap.height)
        if (longest <= maxDimension) return bitmap
        val scale = maxDimension.toFloat() / longest.toFloat()
        val scaled = Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * scale).toInt().coerceAtLeast(1),
            (bitmap.height * scale).toInt().coerceAtLeast(1),
            true
        )
        if (scaled !== bitmap) bitmap.recycle()
        return scaled
    }
}
