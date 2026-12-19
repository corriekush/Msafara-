package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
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
    var decoded: Bitmap? = null
    var rotated: Bitmap? = null
    try {
        decoded = decodeBitmapWithFallback(context, uri, maxDimension)
            ?: return@withContext Result.failure(IllegalStateException("Could not decode the selected image."))

        val working = if (decoded.config == Bitmap.Config.HARDWARE) {
            decoded.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            decoded
        }
        rotated = rotateByExifIfNeeded(context, uri, working)

        val encoded = compressBitmapToFit(
            source = rotated,
            startMaxDimension = maxDimension,
            initialQuality = initialQuality,
            maxBase64Chars = maxBase64Chars
        )

        if (working !== decoded) working.recycle()
        if (rotated !== working && rotated !== decoded) rotated.recycle()
        decoded.recycle()

        if (encoded.length > maxBase64Chars || encoded.length < 64) {
            return@withContext Result.failure(
                IllegalStateException("Image is still too large after compression. Choose a different photo.")
            )
        }

        Result.success(encoded)
    } catch (e: Exception) {
        try {
            if (rotated != null && rotated !== decoded) rotated.recycle()
            decoded?.recycle()
        } catch (_: Exception) {
        }
        Result.failure(IllegalStateException(e.message ?: "Failed to process selected photo."))
    }
}

private fun decodeBitmapWithFallback(context: Context, uri: Uri, maxDimension: Int): Bitmap? {
    val resolver = context.contentResolver
    val streamBitmap = try {
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOptions)
        }
        val rawW = boundsOptions.outWidth
        val rawH = boundsOptions.outHeight
        if (rawW > 0 && rawH > 0) {
            var sampleSize = 1
            while (max(rawW / sampleSize, rawH / sampleSize) > maxDimension * 2) {
                sampleSize *= 2
            }
            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            }
        } else {
            null
        }
    } catch (_: Exception) {
        null
    }

    if (streamBitmap != null) return streamBitmap

    // Fallback to ImageDecoder on API 28+ (supports HEIC/HEIF and animated WebP cleanly)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        return try {
            val source = ImageDecoder.createSource(resolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.isMutableRequired = false
                val maxSide = max(info.size.width, info.size.height)
                if (maxSide > maxDimension * 2) {
                    val scale = (maxDimension * 2f) / maxSide.toFloat()
                    decoder.setTargetSize(
                        (info.size.width * scale).roundToInt().coerceAtLeast(1),
                        (info.size.height * scale).roundToInt().coerceAtLeast(1)
                    )
                }
            }
        } catch (_: Exception) {
            null
        }
    }
    return null
}

private fun compressBitmapToFit(
    source: Bitmap,
    startMaxDimension: Int,
    initialQuality: Int,
    maxBase64Chars: Int
): String {
    val targetDimensions = listOf(
        startMaxDimension,
        (startMaxDimension * 0.75f).roundToInt(),
        (startMaxDimension * 0.55f).roundToInt(),
        320
    ).distinct().filter { it >= 200 }

    val baos = ByteArrayOutputStream()
    var lastEncoded = ""

    for (dim in targetDimensions) {
        val candidate = scaleDownIfNeeded(source, dim)
        var quality = initialQuality
        while (quality >= 25) {
            baos.reset()
            candidate.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            val encoded = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            lastEncoded = encoded
            if (encoded.length <= maxBase64Chars) {
                if (candidate !== source) candidate.recycle()
                return encoded
            }
            quality -= 12
        }
        if (candidate !== source) candidate.recycle()
    }

    return lastEncoded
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
    val retriever = MediaMetadataRetriever()
    try {
        retriever.setDataSource(context, uri)
        val durationMs = retriever
            .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            ?.toLongOrNull() ?: 0L
        val durationSec = (durationMs / 1000L).toInt().coerceIn(0, 3600)

        val frameTimeUs = if (durationMs > 1000L) 500_000L else 0L
        val rawFrame = retriever.getFrameAtTime(frameTimeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            ?: retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            ?: retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST)
            ?: retriever.frameAtTime
            ?: return@withContext Result.failure(
                IllegalStateException("Could not extract a preview frame from that video.")
            )

        val encoded = compressBitmapToFit(
            source = rawFrame,
            startMaxDimension = maxDimension,
            initialQuality = initialQuality,
            maxBase64Chars = maxBase64Chars
        )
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
