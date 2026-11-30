package `in`.alzuhraacademy.portal.core.util

import `in`.alzuhraacademy.portal.core.config.AppConfig

data class UploadCandidate(
    val fileName: String,
    val sizeBytes: Long,
    val mimeType: String?,
    val videoDurationSeconds: Long? = null
)

sealed class UploadValidationResult {
    data object Valid : UploadValidationResult()
    data class Invalid(val reason: String) : UploadValidationResult()
}

object UploadValidator {
    val ALLOWED_EXTENSIONS = setOf(
        "jpg", "jpeg", "png", "gif", "webp",
        "pdf", "doc", "docx", "txt", "rtf", "odt",
        "mp3", "wav", "ogg", "m4a", "aac", "webm",
        "mp4", "mov", "mkv", "zip"
    )

    private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "gif", "webp")
    private val VIDEO_EXTENSIONS = setOf("mp4", "mov", "mkv")
    private val AUDIO_EXTENSIONS = setOf("mp3", "wav", "ogg", "m4a", "aac", "webm")

    fun validateBatch(candidates: List<UploadCandidate>): UploadValidationResult {
        if (candidates.isEmpty()) {
            return UploadValidationResult.Invalid("No files selected.")
        }
        if (candidates.size > AppConfig.MAX_UPLOAD_FILES) {
            return UploadValidationResult.Invalid("You can only select up to ${AppConfig.MAX_UPLOAD_FILES} files at once.")
        }
        for (item in candidates) {
            val res = validateSingle(item)
            if (res is UploadValidationResult.Invalid) return res
        }
        return UploadValidationResult.Valid
    }

    fun validateSingle(candidate: UploadCandidate): UploadValidationResult {
        val ext = candidate.fileName.substringAfterLast('.', "").lowercase()
        if (ext.isEmpty() || ext !in ALLOWED_EXTENSIONS) {
            return UploadValidationResult.Invalid("Unsupported file type: ${candidate.fileName}")
        }
        if (candidate.sizeBytes > AppConfig.MAX_UPLOAD_FILE_BYTES) {
            return UploadValidationResult.Invalid("${candidate.fileName} exceeds the 50 MB upload limit.")
        }
        val category = inferCategory(candidate.fileName, candidate.mimeType)
        if (category == "videos" && (candidate.videoDurationSeconds ?: 0L) > AppConfig.MAX_VIDEO_DURATION_SECONDS) {
            return UploadValidationResult.Invalid("${candidate.fileName} exceeds the 5-minute (300s) video limit.")
        }
        return UploadValidationResult.Valid
    }

    fun inferCategory(fileName: String, mimeType: String?): String {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        val mime = mimeType?.lowercase().orEmpty()
        return when {
            ext in IMAGE_EXTENSIONS || mime.startsWith("image/") -> "images"
            ext in VIDEO_EXTENSIONS || mime.startsWith("video/") -> "videos"
            ext in AUDIO_EXTENSIONS || mime.startsWith("audio/") -> "audio"
            else -> "documents"
        }
    }
}
