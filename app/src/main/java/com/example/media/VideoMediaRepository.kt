package com.example.media

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.example.BuildConfig
import com.example.calling.WebSocketSignalingService
import com.example.model.ImportedVideoMedia
import com.example.model.VideoCropAspect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

sealed class VideoUploadState {
    object Idle : VideoUploadState()
    object Validating : VideoUploadState()
    data class Uploading(val progress: Float, val bytesSent: Long, val totalBytes: Long) : VideoUploadState()
    data class Success(val remoteMediaUrl: String, val remoteThumbnailUrl: String? = null) : VideoUploadState()
    data class Failed(val message: String, val canRetry: Boolean = true) : VideoUploadState()
}

data class VideoValidationResult(
    val isValid: Boolean,
    val errorMessage: String? = null,
    val resolvedMimeType: String = "video/mp4"
)

class VideoMediaRepository(private val context: Context? = null) {

    companion object {
        const val MAX_VIDEO_SIZE_BYTES = 100L * 1024L * 1024L // 100 MB
        val SUPPORTED_MIME_TYPES = setOf(
            "video/mp4",
            "video/quicktime",
            "video/webm",
            "video/3gpp",
            "video/x-matroska",
            "video/mpeg"
        )
        val SUPPORTED_EXTENSIONS = setOf("mp4", "mov", "webm", "3gp", "mkv", "m4v")

        fun validateVideoSpec(
            mimeType: String?,
            fileName: String?,
            sizeBytes: Long
        ): VideoValidationResult {
            if (sizeBytes <= 0L) {
                return VideoValidationResult(
                    isValid = false,
                    errorMessage = "Selected video file is empty or unreadable."
                )
            }
            if (sizeBytes > MAX_VIDEO_SIZE_BYTES) {
                val mb = sizeBytes / (1024f * 1024f)
                return VideoValidationResult(
                    isValid = false,
                    errorMessage = "Video is too large (${String.format("%.1f", mb)} MB). Maximum allowed size is 100 MB."
                )
            }

            val cleanMime = mimeType?.lowercase()?.trim().orEmpty()
            val ext = fileName?.substringAfterLast('.', "")?.lowercase()?.trim().orEmpty()

            val mimeOk = cleanMime in SUPPORTED_MIME_TYPES || cleanMime.startsWith("video/")
            val extOk = ext in SUPPORTED_EXTENSIONS

            if (!mimeOk && !extOk) {
                return VideoValidationResult(
                    isValid = false,
                    errorMessage = "Unsupported video format. Please choose an MP4, MOV, WebM, 3GP, or MKV file."
                )
            }

            val finalMime = when {
                cleanMime.startsWith("video/") -> cleanMime
                ext == "mov" -> "video/quicktime"
                ext == "webm" -> "video/webm"
                ext == "3gp" -> "video/3gpp"
                ext == "mkv" -> "video/x-matroska"
                else -> "video/mp4"
            }

            return VideoValidationResult(isValid = true, resolvedMimeType = finalMime)
        }

        fun formatFileSize(bytes: Long): String {
            return when {
                bytes >= 1024L * 1024L -> String.format("%.1f MB", bytes / (1024.0 * 1024.0))
                bytes >= 1024L -> "${bytes / 1024L} KB"
                else -> "$bytes B"
            }
        }

        fun resolveHttpEndpoint(path: String): String {
            val rawSignalingUrl = try { BuildConfig.SIGNALING_SERVER_URL } catch (_: Throwable) { null }
                ?: System.getenv("SIGNALING_SERVER_URL")
                ?: "ws://10.0.2.2:8080/ws"
            val signalingUrl = WebSocketSignalingService.normalizeWebSocketUrl(rawSignalingUrl)
            return if (signalingUrl.startsWith("wss://", ignoreCase = true)) {
                signalingUrl.replace("wss://", "https://").replace("/ws", path)
            } else {
                signalingUrl.replace("ws://", "http://").replace("/ws", path)
            }
        }
    }

    private val uploadClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(120, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    private val _uploadState = MutableStateFlow<VideoUploadState>(VideoUploadState.Idle)
    val uploadState: StateFlow<VideoUploadState> = _uploadState.asStateFlow()

    private val _importedVideo = MutableStateFlow<ImportedVideoMedia?>(null)
    val importedVideo: StateFlow<ImportedVideoMedia?> = _importedVideo.asStateFlow()

    fun clearImportedVideo() {
        _importedVideo.value = null
        _uploadState.value = VideoUploadState.Idle
    }

    fun updateTrimRange(startMs: Long, endMs: Long) {
        _importedVideo.value = _importedVideo.value?.let { vid ->
            val clampedStart = startMs.coerceIn(0L, (vid.durationMs - 500L).coerceAtLeast(0L))
            val clampedEnd = endMs.coerceIn((clampedStart + 500L).coerceAtMost(vid.durationMs), vid.durationMs)
            vid.copy(trimStartMs = clampedStart, trimEndMs = clampedEnd)
        }
    }

    fun updateCropAspect(aspect: VideoCropAspect) {
        _importedVideo.value = _importedVideo.value?.copy(cropAspect = aspect)
    }

    fun selectThumbnail(path: String) {
        _importedVideo.value = _importedVideo.value?.copy(selectedThumbnailPath = path)
    }

    fun toggleVideoMute() {
        _importedVideo.value = _importedVideo.value?.let { it.copy(isMuted = !it.isMuted) }
    }

    suspend fun importAndInspectVideo(uri: Uri): Result<ImportedVideoMedia> = withContext(Dispatchers.IO) {
        val ctx = context ?: return@withContext Result.failure(IllegalStateException("Application context unavailable"))
        _uploadState.value = VideoUploadState.Validating

        try {
            // Persist SAF permission if available so playback survives recomposition/restart
            try {
                ctx.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {}

            var displayName = "video_${System.currentTimeMillis()}.mp4"
            var sizeBytes = 0L
            val mimeType = ctx.contentResolver.getType(uri)

            ctx.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0) {
                        displayName = cursor.getString(nameIdx) ?: displayName
                    }
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        sizeBytes = cursor.getLong(sizeIdx)
                    }
                }
            }

            if (sizeBytes <= 0L) {
                ctx.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                    if (afd.length > 0L) sizeBytes = afd.length
                }
            }

            val validation = validateVideoSpec(mimeType, displayName, sizeBytes)
            if (!validation.isValid) {
                val msg = validation.errorMessage ?: "Invalid video file."
                _uploadState.value = VideoUploadState.Failed(msg, canRetry = false)
                return@withContext Result.failure(IllegalArgumentException(msg))
            }

            // Copy to app cache if content:// URI might be ephemeral (e.g. Photo Picker)
            val playableLocalUri = copyToCacheIfNeeded(ctx, uri, displayName) ?: uri.toString()

            var durationMs = 0L
            var width = 1080
            var height = 1920
            val thumbPaths = mutableListOf<String>()

            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(ctx, Uri.parse(playableLocalUri))
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()?.coerceAtLeast(1000L) ?: 15000L
                width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                    ?.toIntOrNull()?.coerceAtLeast(1) ?: 1080
                height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                    ?.toIntOrNull()?.coerceAtLeast(1) ?: 1920

                // Extract 4 frame thumbnails for thumbnail selection
                val thumbDir = File(ctx.cacheDir, "video_thumbs").apply { mkdirs() }
                val batchPrefix = "thumb_${System.currentTimeMillis()}"
                val fractions = listOf(0.05, 0.30, 0.60, 0.85)
                fractions.forEachIndexed { idx, frac ->
                    val timeUs = ((durationMs * frac).toLong() * 1000L).coerceAtLeast(0L)
                    val frame = try {
                        retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    } catch (_: Exception) {
                        null
                    }
                    if (frame != null) {
                        val outFile = File(thumbDir, "${batchPrefix}_$idx.jpg")
                        FileOutputStream(outFile).use { fos ->
                            frame.compress(Bitmap.CompressFormat.JPEG, 85, fos)
                        }
                        frame.recycle()
                        thumbPaths.add(Uri.fromFile(outFile).toString())
                    }
                }
            } catch (_: Exception) {
                if (durationMs <= 0L) durationMs = 15000L
            } finally {
                try {
                    retriever.release()
                } catch (_: Exception) {}
            }

            val media = ImportedVideoMedia(
                localUri = playableLocalUri,
                displayName = displayName,
                mimeType = validation.resolvedMimeType,
                sizeBytes = sizeBytes,
                durationMs = durationMs,
                width = width,
                height = height,
                thumbnailPaths = thumbPaths,
                selectedThumbnailPath = thumbPaths.firstOrNull(),
                trimStartMs = 0L,
                trimEndMs = durationMs,
                cropAspect = VideoCropAspect.ORIGINAL
            )
            _importedVideo.value = media
            _uploadState.value = VideoUploadState.Idle
            Result.success(media)
        } catch (e: Exception) {
            val err = e.message ?: "Failed to import selected video."
            _uploadState.value = VideoUploadState.Failed(err, canRetry = false)
            Result.failure(e)
        }
    }

    private fun copyToCacheIfNeeded(ctx: Context, uri: Uri, displayName: String): String? {
        return try {
            val importDir = File(ctx.cacheDir, "imported_videos").apply { mkdirs() }
            val safeName = displayName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val dest = File(importDir, "${System.currentTimeMillis()}_$safeName")
            ctx.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    val buffer = ByteArray(65536)
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        output.write(buffer, 0, read)
                    }
                }
            } ?: return null
            if (dest.exists() && dest.length() > 0L) Uri.fromFile(dest).toString() else null
        } catch (_: Exception) {
            null
        }
    }

    suspend fun uploadCurrentVideo(userId: String): Result<ImportedVideoMedia> = withContext(Dispatchers.IO) {
        val current = _importedVideo.value
            ?: return@withContext Result.failure(IllegalStateException("No video selected to upload"))
        val ctx = context ?: return@withContext Result.failure(IllegalStateException("Application context unavailable"))

        try {
            val videoUri = Uri.parse(current.localUri)
            val totalSize = if (current.sizeBytes > 0L) current.sizeBytes else {
                File(videoUri.path ?: "").takeIf { it.exists() }?.length() ?: 1L
            }

            _uploadState.value = VideoUploadState.Uploading(0f, 0L, totalSize)

            val streamingBody = object : RequestBody() {
                override fun contentType(): MediaType = current.mimeType.toMediaType()
                override fun contentLength(): Long = totalSize
                override fun writeTo(sink: BufferedSink) {
                    val buffer = ByteArray(65536)
                    var uploaded = 0L
                    val input = if (videoUri.scheme == "file" && videoUri.path != null) {
                        File(videoUri.path!!).inputStream()
                    } else {
                        ctx.contentResolver.openInputStream(videoUri)
                    } ?: throw IllegalStateException("Cannot read video stream")

                    input.use { stream ->
                        var read: Int
                        while (stream.read(buffer).also { read = it } != -1) {
                            sink.write(buffer, 0, read)
                            uploaded += read
                            val progress = (uploaded.toFloat() / totalSize.toFloat()).coerceIn(0f, 1f)
                            _uploadState.value = VideoUploadState.Uploading(progress, uploaded, totalSize)
                        }
                    }
                }
            }

            val req = Request.Builder()
                .url(resolveHttpEndpoint("/api/media/upload"))
                .addHeader("X-File-Name", current.displayName)
                .addHeader("X-User-Id", userId)
                .addHeader("X-Media-Kind", "video")
                .post(streamingBody)
                .build()

            val remoteMediaPath = uploadClient.newCall(req).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Upload failed (HTTP ${resp.code})")
                }
                val json = JSONObject(bodyStr)
                if (json.optString("status") != "ok") {
                    throw IllegalStateException(json.optString("message", "Upload rejected by server"))
                }
                json.getString("mediaUrl")
            }

            val fullMediaUrl = resolveHttpEndpoint(remoteMediaPath)

            // Upload selected thumbnail frame if present
            var fullThumbUrl: String? = null
            current.selectedThumbnailPath?.let { thumbStr ->
                try {
                    val thumbFile = File(Uri.parse(thumbStr).path ?: "")
                    if (thumbFile.exists() && thumbFile.length() > 0L) {
                        val thumbBytes = thumbFile.readBytes()
                        val thumbBody = object : RequestBody() {
                            override fun contentType(): MediaType = "image/jpeg".toMediaType()
                            override fun contentLength(): Long = thumbBytes.size.toLong()
                            override fun writeTo(sink: BufferedSink) {
                                sink.write(thumbBytes)
                            }
                        }
                        val thumbReq = Request.Builder()
                            .url(resolveHttpEndpoint("/api/media/upload"))
                            .addHeader("X-File-Name", thumbFile.name)
                            .addHeader("X-User-Id", userId)
                            .addHeader("X-Media-Kind", "thumbnail")
                            .post(thumbBody)
                            .build()
                        uploadClient.newCall(thumbReq).execute().use { tResp ->
                            if (tResp.isSuccessful) {
                                val tJson = JSONObject(tResp.body?.string().orEmpty())
                                val relThumb = tJson.optString("mediaUrl", "")
                                if (relThumb.isNotBlank()) {
                                    fullThumbUrl = resolveHttpEndpoint(relThumb)
                                }
                            }
                        }
                    }
                } catch (_: Exception) {}
            }

            val updated = current.copy(
                remoteMediaUrl = fullMediaUrl,
                remoteThumbnailUrl = fullThumbUrl
            )
            _importedVideo.value = updated
            _uploadState.value = VideoUploadState.Success(fullMediaUrl, fullThumbUrl)
            Result.success(updated)
        } catch (e: Exception) {
            val err = e.message ?: "Upload failed due to network error"
            _uploadState.value = VideoUploadState.Failed(err, canRetry = true)
            Result.failure(e)
        }
    }

    suspend fun uploadUriMedia(
        uri: Uri,
        userId: String,
        kind: String = "chat"
    ): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
        val ctx = context ?: return@withContext Result.failure(IllegalStateException("Application context unavailable"))
        try {
            val mimeType = ctx.contentResolver.getType(uri)?.lowercase()?.trim().orEmpty()
            val mediaType = if (mimeType.startsWith("video/")) "video" else "image"
            var displayName = if (mediaType == "video") "clip_${System.currentTimeMillis()}.mp4" else "img_${System.currentTimeMillis()}.jpg"
            var sizeBytes = 0L

            ctx.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0) {
                        displayName = cursor.getString(nameIdx) ?: displayName
                    }
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        sizeBytes = cursor.getLong(sizeIdx)
                    }
                }
            }

            if (mediaType == "video") {
                val spec = validateVideoSpec(mimeType, displayName, if (sizeBytes > 0L) sizeBytes else 1L)
                if (!spec.isValid) {
                    return@withContext Result.failure(IllegalArgumentException(spec.errorMessage ?: "Unsupported video"))
                }
            } else if (sizeBytes > 25L * 1024L * 1024L) {
                return@withContext Result.failure(IllegalArgumentException("Image exceeds 25 MB limit."))
            }

            val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext Result.failure(IllegalStateException("Cannot read selected file"))
            if (bytes.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("Selected media file is empty."))
            }

            val resolvedContentType = if (mimeType.isNotBlank()) mimeType else if (mediaType == "video") "video/mp4" else "image/jpeg"
            val body = object : RequestBody() {
                override fun contentType(): MediaType = resolvedContentType.toMediaType()
                override fun contentLength(): Long = bytes.size.toLong()
                override fun writeTo(sink: BufferedSink) {
                    sink.write(bytes)
                }
            }
            val req = Request.Builder()
                .url(resolveHttpEndpoint("/api/media/upload"))
                .addHeader("X-File-Name", displayName)
                .addHeader("X-User-Id", userId)
                .addHeader("X-Media-Kind", kind)
                .post(body)
                .build()

            uploadClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Upload failed (HTTP ${resp.code})"))
                }
                val json = JSONObject(raw.ifBlank { "{}" })
                if (json.optString("status") != "ok") {
                    return@withContext Result.failure(IllegalStateException(json.optString("message", "Upload rejected")))
                }
                val rel = json.getString("mediaUrl")
                Result.success(resolveHttpEndpoint(rel) to mediaType)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
