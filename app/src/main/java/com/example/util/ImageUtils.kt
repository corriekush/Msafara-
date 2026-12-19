package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Downscales, EXIF-rotates, and JPEG-compresses a Photo Picker Uri into a compact Base64 string
 * safe for Firestore document storage without requiring any storage or camera permissions.
 */
suspend fun compressUriToBase64(
    context: Context,
    uri: Uri,
    maxDimension: Int = 480,
    initialQuality: Int = 70,
    maxBase64Chars: Int = 140_000
): Result<String> = withContext(Dispatchers.IO) {
    try {
        val resolver = context.contentResolver

        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOptions)
        } ?: return@withContext Result.failure(IllegalStateException("Unable to read selected image."))

        val rawW = boundsOptions.outWidth
        val rawH = boundsOptions.outHeight
        if (rawW <= 0 || rawH <= 0) {
            return@withContext Result.failure(IllegalStateException("Selected file is not a valid image."))
        }

        var sampleSize = 1
        while (max(rawW / sampleSize, rawH / sampleSize) > maxDimension * 2) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: return@withContext Result.failure(IllegalStateException("Could not decode image."))

        val rotated = rotateByExifIfNeeded(context, uri, decoded)
        val scaled = scaleDownIfNeeded(rotated, maxDimension)

        var quality = initialQuality
        var encoded = ""
        val baos = ByteArrayOutputStream()
        while (quality >= 25) {
            baos.reset()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            encoded = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            if (encoded.length <= maxBase64Chars) {
                break
            }
            quality -= 10
        }

        if (scaled !== rotated) scaled.recycle()
        if (rotated !== decoded) rotated.recycle()
        decoded.recycle()

        if (encoded.length > maxBase64Chars || encoded.length < 64) {
            return@withContext Result.failure(
                IllegalStateException("Image is still too large after compression. Choose a clearer, smaller photo.")
            )
        }

        Result.success(encoded)
    } catch (e: Exception) {
        Result.failure(IllegalStateException(e.message ?: "Failed to process selected photo."))
    }
}

fun decodeBase64ToImageBitmap(base64: String): ImageBitmap? {
    if (base64.length < 64) return null
    return try {
        val bytes = Base64.decode(base64, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    } catch (_: Exception) {
        null
    }
}

private fun rotateByExifIfNeeded(context: Context, uri: Uri, bitmap: Bitmap): Bitmap {
    return try {
        val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
            ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        } ?: ExifInterface.ORIENTATION_NORMAL

        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees == 0f) return bitmap

        val matrix = Matrix().apply { postRotate(degrees) }
        Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    } catch (_: Exception) {
        bitmap
    }
}

private fun scaleDownIfNeeded(bitmap: Bitmap, maxDimension: Int): Bitmap {
    val maxSide = max(bitmap.width, bitmap.height)
    if (maxSide <= maxDimension) return bitmap
    val ratio = maxDimension.toFloat() / maxSide.toFloat()
    val targetW = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
    val targetH = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
}

data class VideoClipPreview(
    val thumbnailBase64: String,
    val durationSec: Int
)

/**
 * Extracts a compressed JPEG poster frame and duration from a Photo Picker video Uri
 * using Android MediaMetadataRetriever with zero storage permissions.
 */
suspend fun extractVideoThumbnailAndDuration(
    context: Context,
    uri: Uri,
    maxDimension: Int = 640,
    initialQuality: Int = 70,
    maxBase64Chars: Int = 220_000
): Result<VideoClipPreview> = withContext(Dispatchers.IO) {
    val retriever = android.media.MediaMetadataRetriever()
    try {
        retriever.setDataSource(context, uri)
        val durationMs = retriever
            .extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)
            ?.toLongOrNull() ?: 0L
        val durationSec = (durationMs / 1000L).toInt().coerceIn(0, 3600)

        val frameTimeUs = if (durationMs > 1000L) 500_000L else 0L
        val rawFrame = retriever.getFrameAtTime(
            frameTimeUs,
            android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC
        ) ?: return@withContext Result.failure(
            IllegalStateException("Could not extract a preview frame from that video.")
        )

        val scaled = scaleDownIfNeeded(rawFrame, maxDimension)
        var quality = initialQuality
        var encoded = ""
        val baos = ByteArrayOutputStream()
        while (quality >= 25) {
            baos.reset()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            encoded = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            if (encoded.length <= maxBase64Chars) break
            quality -= 10
        }
        if (scaled !== rawFrame) scaled.recycle()
        rawFrame.recycle()

        if (encoded.length < 64 || encoded.length > maxBase64Chars) {
            return@withContext Result.failure(
                IllegalStateException("Preview image is too large. Pick a shorter or simpler clip.")
            )
        }
        Result.success(VideoClipPreview(thumbnailBase64 = encoded, durationSec = durationSec))
    } catch (e: Exception) {
        Result.failure(IllegalStateException(e.message ?: "Unable to read selected video."))
    } finally {
        try {
            retriever.release()
        } catch (_: Exception) {
        }
    }
}
