package com.example.util

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * App-private local storage for device-picked roadtrip video clips.
 * Zero storage permissions required; keeps clip playback instant on the posting device
 * without bloating Firestore documents (1 MiB limit).
 */
object LocalClipStore {
    private const val PREFS_NAME = "msafara_local_clips"
    private const val CLIPS_DIR_NAME = "clips"
    private const val MAX_CLIP_BYTES = 40L * 1024L * 1024L // 40 MB safety cap

    private val DIRECT_VIDEO_EXTENSIONS = setOf("mp4", "m4v", "webm", "mov", "3gp", "mkv")

    private val _clipsVersion = MutableStateFlow(0)
    val clipsVersion: StateFlow<Int> = _clipsVersion.asStateFlow()

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun clipsDir(context: Context): File {
        val dir = File(context.applicationContext.filesDir, CLIPS_DIR_NAME)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    suspend fun saveClipForStory(
        context: Context,
        storyId: String,
        sourceUri: Uri
    ): Result<File> = withContext(Dispatchers.IO) {
        if (storyId.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Invalid post ID."))
        }
        val safeId = storyId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val targetFile = File(clipsDir(context), "clip_$safeId.mp4")
        try {
            val resolver = context.applicationContext.contentResolver
            var totalBytes = 0L
            resolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(targetFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        totalBytes += read
                        if (totalBytes > MAX_CLIP_BYTES) {
                            throw IllegalStateException("Video clip is larger than 40 MB. Choose a shorter clip for in-app saving.")
                        }
                        output.write(buffer, 0, read)
                    }
                    output.flush()
                }
            } ?: return@withContext Result.failure(IllegalStateException("Unable to read the selected video file."))

            if (totalBytes == 0L) {
                targetFile.delete()
                return@withContext Result.failure(IllegalStateException("Selected video file is empty."))
            }

            prefs(context).edit().putString(storyId, targetFile.absolutePath).apply()
            _clipsVersion.value += 1
            Result.success(targetFile)
        } catch (e: Exception) {
            if (targetFile.exists()) targetFile.delete()
            Result.failure(e)
        }
    }

    fun getLocalClipFile(context: Context, storyId: String): File? {
        if (storyId.isBlank()) return null
        val path = prefs(context).getString(storyId, null) ?: return null
        val file = File(path)
        return if (file.exists() && file.length() > 0L) file else null
    }

    fun deleteLocalClip(context: Context, storyId: String) {
        if (storyId.isBlank()) return
        val path = prefs(context).getString(storyId, null)
        if (!path.isNullOrBlank()) {
            try {
                File(path).delete()
            } catch (_: Exception) {
            }
        }
        prefs(context).edit().remove(storyId).apply()
        _clipsVersion.value += 1
    }

    fun isDirectVideoUrl(rawUrl: String): Boolean {
        val url = rawUrl.trim()
        if (!url.startsWith("https://")) return false
        val path = url.substringBefore('?').substringBefore('#').lowercase()
        val ext = path.substringAfterLast('.', "")
        return ext in DIRECT_VIDEO_EXTENSIONS
    }
}
