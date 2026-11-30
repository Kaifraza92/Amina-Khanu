package `in`.alzuhraacademy.portal.data.repository

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import `in`.alzuhraacademy.portal.core.config.AppConfig
import `in`.alzuhraacademy.portal.data.local.CacheStats
import `in`.alzuhraacademy.portal.data.local.MediaDiskCache
import `in`.alzuhraacademy.portal.data.remote.ChatApiService
import `in`.alzuhraacademy.portal.data.remote.dto.AdminUserDto
import `in`.alzuhraacademy.portal.data.remote.dto.AdminUserUpdateRequestDto
import `in`.alzuhraacademy.portal.data.remote.dto.StoryActionRequestDto
import `in`.alzuhraacademy.portal.data.remote.dto.StoryDto
import `in`.alzuhraacademy.portal.data.remote.dto.StoryViewItemDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import okio.source
import java.io.File

class StoryRepository(
    private val context: Context,
    private val apiService: ChatApiService
) {
    private val _storiesByBatch = MutableStateFlow<Map<Int, List<StoryDto>>>(emptyMap())
    val storiesByBatch: StateFlow<Map<Int, List<StoryDto>>> = _storiesByBatch.asStateFlow()

    suspend fun refreshStories(): Result<Map<Int, List<StoryDto>>> = withContext(Dispatchers.IO) {
        try {
            val res = apiService.getStories()
            val body = res.body()
            if (res.isSuccessful && body?.success == true) {
                val parsed = body.storiesByBatch.mapNotNull { (key, list) ->
                    val batchId = key.toIntOrNull() ?: return@mapNotNull null
                    val fixedList = list.map { story ->
                        story.copy(mediaUrl = resolveStoryMediaUrl(story.mediaUrl))
                    }
                    batchId to fixedList
                }.toMap()
                _storiesByBatch.value = parsed
                Result.success(parsed)
            } else {
                Result.failure(IllegalStateException(body?.error ?: "Failed to load stories"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun markViewed(storyId: String) = withContext(Dispatchers.IO) {
        try {
            apiService.viewStory(body = StoryActionRequestDto(storyId = storyId))
            // Optimistically mark viewed locally
            _storiesByBatch.value = _storiesByBatch.value.mapValues { (_, list) ->
                list.map { if (it.id == storyId) it.copy(hasViewed = true) else it }
            }
        } catch (_: Exception) {
            // Non-fatal
        }
    }

    suspend fun replyToStory(storyId: String, replyText: String): Result<Unit> = withContext(Dispatchers.IO) {
        val clean = replyText.trim()
        if (clean.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Reply cannot be empty"))
        try {
            val res = apiService.replyToStory(
                body = StoryActionRequestDto(storyId = storyId, replyText = clean)
            )
            if (res.isSuccessful && res.body()?.success == true) {
                Result.success(Unit)
            } else {
                Result.failure(IllegalStateException(res.body()?.error ?: "Story reply failed"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchStoryViews(storyId: String): Result<List<StoryViewItemDto>> = withContext(Dispatchers.IO) {
        try {
            val res = apiService.getStoryViews(storyId = storyId)
            val body = res.body()
            if (res.isSuccessful && body?.success == true) {
                Result.success(body.views)
            } else {
                Result.failure(IllegalStateException(body?.error ?: "Unable to load views"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteStory(storyId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val res = apiService.deleteStory(body = StoryActionRequestDto(storyId = storyId))
            if (res.isSuccessful && res.body()?.success == true) {
                refreshStories()
                Result.success(Unit)
            } else {
                Result.failure(IllegalStateException(res.body()?.error ?: "Unable to delete story"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun uploadStory(
        batchId: Int,
        uri: Uri,
        fileName: String,
        mimeType: String?,
        caption: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val mediaType = (mimeType ?: "image/jpeg").toMediaTypeOrNull()
            val streamingBody = object : RequestBody() {
                override fun contentType(): MediaType? = mediaType
                override fun writeTo(sink: BufferedSink) {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        sink.writeAll(input.source())
                    } ?: throw IllegalStateException("Cannot read selected story media")
                }
            }
            val filePart = MultipartBody.Part.createFormData("file", fileName, streamingBody)
            val textMedia = "text/plain".toMediaTypeOrNull()
            val res = apiService.uploadStory(
                file = filePart,
                batchId = batchId.toString().toRequestBody(textMedia),
                caption = caption.toRequestBody(textMedia)
            )
            if (res.isSuccessful && res.body()?.success == true) {
                refreshStories()
                Result.success(Unit)
            } else {
                Result.failure(IllegalStateException(res.body()?.error ?: "Story publish failed"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun resolveStoryMediaUrl(raw: String): String {
        return when {
            raw.startsWith("http://") || raw.startsWith("https://") -> raw
            raw.startsWith("/") -> "${AppConfig.MAIN_SITE_URL}$raw"
            else -> "${AppConfig.CHAT_API_BASE_URL}$raw"
        }
    }
}

class MediaRepository(
    private val context: Context,
    private val okHttpClient: OkHttpClient,
    private val mediaDiskCache: MediaDiskCache
) {
    suspend fun getOrDownloadCachedFile(
        attachmentId: Long?,
        batchId: Int,
        url: String,
        fileName: String,
        mimeType: String,
        category: String?
    ): Result<File> = withContext(Dispatchers.IO) {
        val key = mediaDiskCache.buildCacheKey(attachmentId, url)
        mediaDiskCache.getCachedFile(key)?.let { return@withContext Result.success(it) }

        try {
            val request = Request.Builder().url(url).build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Download HTTP ${response.code}"))
                }
                val body = response.body ?: return@withContext Result.failure(IllegalStateException("Empty media body"))
                val length = body.contentLength().takeIf { it > 0L }
                val cached = mediaDiskCache.putStream(
                    cacheKey = key,
                    batchId = batchId,
                    fileName = fileName,
                    mimeType = mimeType,
                    category = category,
                    expectedSizeBytes = length,
                    stream = body.byteStream()
                )
                if (cached != null) {
                    Result.success(cached)
                } else {
                    // For files > 20MB or videos, write to temporary shared cache for immediate viewing
                    val tempDir = File(context.cacheDir, "shared").apply { mkdirs() }
                    val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                    val tempOut = File(tempDir, "${System.currentTimeMillis()}_$safeName")
                    tempOut.outputStream().use { out -> body.byteStream().copyTo(out) }
                    Result.success(tempOut)
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveToDeviceDownloads(
        url: String,
        fileName: String,
        mimeType: String,
        isImage: Boolean = false
    ): Result<Uri> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder().url(url).build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Download HTTP ${response.code}"))
                }
                val bytes = response.body?.bytes()
                    ?: return@withContext Result.failure(IllegalStateException("Empty response"))
                saveBytesToPublicStorage(bytes, fileName, mimeType, isImage)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveBytesToPublicStorage(
        bytes: ByteArray,
        fileName: String,
        mimeType: String,
        isImage: Boolean = false
    ): Result<Uri> = withContext(Dispatchers.IO) {
        try {
            val safeName = fileName.ifBlank { "alzuhra_${System.currentTimeMillis()}" }
                .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val collection = if (isImage) {
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                } else {
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI
                }
                val relPath = if (isImage) {
                    "${Environment.DIRECTORY_PICTURES}/AlZuhraPortal"
                } else {
                    "${Environment.DIRECTORY_DOWNLOADS}/AlZuhraPortal"
                }
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, safeName)
                    put(MediaStore.MediaColumns.MIME_TYPE, mimeType.ifBlank { "application/octet-stream" })
                    put(MediaStore.MediaColumns.RELATIVE_PATH, relPath)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val uri = context.contentResolver.insert(collection, values)
                    ?: return@withContext Result.failure(IllegalStateException("Unable to create MediaStore entry"))
                context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                context.contentResolver.update(uri, values, null, null)
                Result.success(uri)
            } else {
                val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
                if (!dir.exists()) dir.mkdirs()
                val outFile = File(dir, safeName)
                outFile.writeBytes(bytes)
                Result.success(Uri.fromFile(outFile))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getCacheStats(): CacheStats = mediaDiskCache.getCacheStats()

    suspend fun clearMediaCache() = mediaDiskCache.clearMediaCache()
}

class AdminRepository(
    private val apiService: ChatApiService
) {
    suspend fun listUsers(search: String, role: String): Result<List<AdminUserDto>> = withContext(Dispatchers.IO) {
        try {
            val res = apiService.listAdminUsers(search = search, role = role)
            val body = res.body()
            if (res.isSuccessful && body?.success == true) {
                Result.success(body.users)
            } else {
                Result.failure(IllegalStateException(body?.error ?: "Failed to fetch users (HTTP ${res.code()})"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateUser(request: AdminUserUpdateRequestDto): Result<String> = withContext(Dispatchers.IO) {
        try {
            val res = apiService.updateAdminUser(body = request)
            val body = res.body()
            if (res.isSuccessful && body?.success == true) {
                Result.success(body.message ?: "User updated successfully")
            } else {
                Result.failure(IllegalStateException(body?.error ?: body?.message ?: "Update failed (HTTP ${res.code()})"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

data class AudioPlaybackState(
    val activeUrl: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L
)

class AudioPlaybackController(private val context: Context) {
    private var exoPlayer: ExoPlayer? = null

    private val _state = MutableStateFlow(AudioPlaybackState())
    val state: StateFlow<AudioPlaybackState> = _state.asStateFlow()

    private fun ensurePlayer(): ExoPlayer {
        val existing = exoPlayer
        if (existing != null) return existing
        val created = ExoPlayer.Builder(context).build().apply {
            addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    _state.value = _state.value.copy(
                        isPlaying = isPlaying,
                        durationMs = duration.coerceAtLeast(0L)
                    )
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_ENDED) {
                        seekTo(0)
                        pause()
                        _state.value = _state.value.copy(isPlaying = false, positionMs = 0L)
                    } else if (playbackState == Player.STATE_READY) {
                        _state.value = _state.value.copy(durationMs = duration.coerceAtLeast(0L))
                    }
                }
            })
        }
        exoPlayer = created
        return created
    }

    fun togglePlayPause(url: String) {
        val player = ensurePlayer()
        if (_state.value.activeUrl == url) {
            if (player.isPlaying) {
                player.pause()
            } else {
                player.play()
            }
        } else {
            player.stop()
            player.setMediaItem(MediaItem.fromUri(url))
            player.prepare()
            player.play()
            _state.value = AudioPlaybackState(activeUrl = url, isPlaying = true, positionMs = 0L, durationMs = 0L)
        }
    }

    fun seekToFraction(url: String, fraction: Float) {
        val player = exoPlayer ?: return
        if (_state.value.activeUrl != url) return
        val dur = player.duration.coerceAtLeast(0L)
        if (dur > 0L) {
            val target = (dur * fraction.coerceIn(0f, 1f)).toLong()
            player.seekTo(target)
            _state.value = _state.value.copy(positionMs = target)
        }
    }

    fun refreshPosition() {
        val player = exoPlayer ?: return
        if (_state.value.activeUrl != null) {
            _state.value = _state.value.copy(
                positionMs = player.currentPosition.coerceAtLeast(0L),
                durationMs = player.duration.coerceAtLeast(0L),
                isPlaying = player.isPlaying
            )
        }
    }

    fun stopAll() {
        exoPlayer?.stop()
        _state.value = AudioPlaybackState()
    }

    fun release() {
        exoPlayer?.release()
        exoPlayer = null
        _state.value = AudioPlaybackState()
    }
}
