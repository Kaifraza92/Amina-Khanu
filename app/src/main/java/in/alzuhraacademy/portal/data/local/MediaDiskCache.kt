package `in`.alzuhraacademy.portal.data.local

import android.content.Context
import `in`.alzuhraacademy.portal.core.config.AppConfig
import `in`.alzuhraacademy.portal.data.local.dao.MediaCacheDao
import `in`.alzuhraacademy.portal.data.local.dao.MessageDao
import `in`.alzuhraacademy.portal.data.local.entity.MediaCacheIndexEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.security.MessageDigest

data class CacheStats(
    val messageCount: Int,
    val mediaCount: Int,
    val mediaBytes: Long
)

class MediaDiskCache(
    private val cacheRootDir: File,
    private val mediaCacheDao: MediaCacheDao,
    private val messageDao: MessageDao,
    private val maxSingleFileBytes: Long = AppConfig.MAX_MEDIA_FILE_BYTES,
    private val maxTotalBytes: Long = AppConfig.MAX_MEDIA_TOTAL_BYTES,
    private val maxItems: Int = AppConfig.MAX_MEDIA_ITEMS
) {
    constructor(context: Context, mediaCacheDao: MediaCacheDao, messageDao: MessageDao) : this(
        cacheRootDir = File(context.filesDir, "media_cache"),
        mediaCacheDao = mediaCacheDao,
        messageDao = messageDao
    )

    init {
        if (!cacheRootDir.exists()) {
            cacheRootDir.mkdirs()
        }
    }

    fun buildCacheKey(attachmentId: Long?, url: String): String {
        if (attachmentId != null && attachmentId > 0L) return "att_$attachmentId"
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(url.toByteArray())
            .joinToString("") { "%02x".format(it) }
            .take(24)
        return "url_$digest"
    }

    fun shouldSkipCaching(mimeType: String?, category: String?, sizeBytes: Long?): Boolean {
        val isVideo = category.equals("videos", ignoreCase = true) ||
            mimeType.orEmpty().startsWith("video/", ignoreCase = true)
        if (isVideo) return true
        if (sizeBytes != null && sizeBytes > maxSingleFileBytes) return true
        return false
    }

    suspend fun getCachedFile(cacheKey: String): File? = withContext(Dispatchers.IO) {
        val entry = mediaCacheDao.getByKey(cacheKey) ?: return@withContext null
        val file = File(entry.localPath)
        if (file.exists() && file.length() > 0L) {
            file
        } else {
            mediaCacheDao.deleteByKey(cacheKey)
            null
        }
    }

    suspend fun putBytes(
        cacheKey: String,
        batchId: Int,
        fileName: String,
        mimeType: String,
        category: String?,
        bytes: ByteArray,
        cachedAtMs: Long = System.currentTimeMillis()
    ): File? = withContext(Dispatchers.IO) {
        if (shouldSkipCaching(mimeType, category, bytes.size.toLong())) {
            return@withContext null
        }
        if (!cacheRootDir.exists()) cacheRootDir.mkdirs()
        val safeExt = fileName.substringAfterLast('.', "").lowercase()
            .filter { it.isLetterOrDigit() }
            .take(8)
        val outName = if (safeExt.isNotEmpty()) "${cacheKey}.$safeExt" else cacheKey
        val target = File(cacheRootDir, outName)
        target.writeBytes(bytes)

        mediaCacheDao.upsert(
            MediaCacheIndexEntity(
                cacheKey = cacheKey,
                batchId = batchId,
                localPath = target.absolutePath,
                mimeType = mimeType,
                sizeBytes = target.length(),
                fileName = fileName,
                cachedAtMs = cachedAtMs
            )
        )
        enforceBudget()
        target
    }

    suspend fun putStream(
        cacheKey: String,
        batchId: Int,
        fileName: String,
        mimeType: String,
        category: String?,
        expectedSizeBytes: Long?,
        stream: InputStream,
        cachedAtMs: Long = System.currentTimeMillis()
    ): File? = withContext(Dispatchers.IO) {
        if (shouldSkipCaching(mimeType, category, expectedSizeBytes)) {
            return@withContext null
        }
        if (!cacheRootDir.exists()) cacheRootDir.mkdirs()
        val safeExt = fileName.substringAfterLast('.', "").lowercase()
            .filter { it.isLetterOrDigit() }
            .take(8)
        val outName = if (safeExt.isNotEmpty()) "${cacheKey}.$safeExt" else cacheKey
        val tempFile = File(cacheRootDir, "$outName.tmp")
        val target = File(cacheRootDir, outName)

        var written = 0L
        var exceeded = false
        tempFile.outputStream().use { out ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val read = stream.read(buf)
                if (read <= 0) break
                written += read
                if (written > maxSingleFileBytes) {
                    exceeded = true
                    break
                }
                out.write(buf, 0, read)
            }
        }
        if (exceeded || written == 0L) {
            tempFile.delete()
            return@withContext null
        }
        if (target.exists()) target.delete()
        tempFile.renameTo(target)

        mediaCacheDao.upsert(
            MediaCacheIndexEntity(
                cacheKey = cacheKey,
                batchId = batchId,
                localPath = target.absolutePath,
                mimeType = mimeType,
                sizeBytes = target.length(),
                fileName = fileName,
                cachedAtMs = cachedAtMs
            )
        )
        enforceBudget()
        target
    }

    suspend fun enforceBudget() = withContext(Dispatchers.IO) {
        val entries = mediaCacheDao.getAllOldestFirst().toMutableList()
        var totalBytes = entries.sumOf { it.sizeBytes }
        var count = entries.size

        var index = 0
        while (index < entries.size && (count > maxItems || totalBytes > maxTotalBytes)) {
            val victim = entries[index]
            File(victim.localPath).delete()
            mediaCacheDao.deleteByKey(victim.cacheKey)
            totalBytes -= victim.sizeBytes
            count -= 1
            index += 1
        }
    }

    suspend fun getCacheStats(): CacheStats = withContext(Dispatchers.IO) {
        CacheStats(
            messageCount = messageDao.getTotalMessageCount(),
            mediaCount = mediaCacheDao.getCount(),
            mediaBytes = mediaCacheDao.getTotalBytes()
        )
    }

    suspend fun clearMediaCache() = withContext(Dispatchers.IO) {
        mediaCacheDao.clearAll()
        if (cacheRootDir.exists()) {
            cacheRootDir.listFiles()?.forEach { it.deleteRecursively() }
        }
    }
}
