package `in`.sitharaj.parcel

/**
 * File type filters for picking files
 */
public sealed interface FileType {
    /** All file types */
    public data object All : FileType
    
    /** Image files (jpg, png, gif, webp, etc.) */
    public data object Images : FileType
    
    /** Video files (mp4, mov, avi, etc.) */
    public data object Videos : FileType
    
    /** Audio files (mp3, wav, aac, etc.) */
    public data object Audio : FileType
    
    /** Document files (pdf, doc, txt, etc.) */
    public data object Documents : FileType
    
    /** Custom MIME types */
    public data class Custom(val mimeTypes: List<String>) : FileType
    
    public companion object {
        /**
         * Get MIME type patterns for this file type
         */
        public fun FileType.toMimeTypes(): List<String> = when (this) {
            is All -> listOf("*/*")
            is Images -> listOf("image/*")
            is Videos -> listOf("video/*")
            is Audio -> listOf("audio/*")
            is Documents -> listOf(
                "application/pdf",
                "application/msword",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "text/plain",
                "text/csv"
            )
            is Custom -> mimeTypes
        }
        
        /**
         * Get file extensions for this file type
         */
        public fun FileType.toExtensions(): List<String> = when (this) {
            is All -> emptyList()
            is Images -> listOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "heic")
            is Videos -> listOf("mp4", "mov", "avi", "mkv", "webm", "m4v")
            is Audio -> listOf("mp3", "wav", "aac", "flac", "ogg", "m4a")
            is Documents -> listOf("pdf", "doc", "docx", "txt", "csv", "xls", "xlsx")
            is Custom -> emptyList()
        }
    }
}

/**
 * Configuration for picking files
 */
public data class PickConfig(
    /** Types of files to show */
    val types: List<FileType> = listOf(FileType.All),
    /** Maximum number of files to pick (for multi-select) */
    val maxCount: Int = 1,
    /** Optional title for the picker */
    val title: String? = null,
    /** Initial directory path (platform-specific) */
    val initialDirectory: String? = null
) {
    public class Builder {
        private var types: List<FileType> = listOf(FileType.All)
        private var maxCount: Int = 1
        private var title: String? = null
        private var initialDirectory: String? = null
        
        public fun types(vararg fileTypes: FileType): Builder = apply { 
            this.types = fileTypes.toList() 
        }
        
        public fun maxCount(count: Int): Builder = apply { 
            this.maxCount = count 
        }
        
        public fun title(title: String): Builder = apply { 
            this.title = title 
        }
        
        public fun initialDirectory(path: String): Builder = apply {
            this.initialDirectory = path
        }
        
        public fun build(): PickConfig = PickConfig(types, maxCount, title, initialDirectory)
    }
    
    public companion object {
        public inline fun build(block: Builder.() -> Unit): PickConfig = 
            Builder().apply(block).build()
    }
}

/**
 * Configuration for saving files
 */
public data class SaveConfig(
    /** Suggested file name */
    val suggestedName: String? = null,
    /** MIME type of the file to save */
    val mimeType: String = "*/*",
    /** Optional title for the picker */
    val title: String? = null,
    /** Initial directory path */
    val initialDirectory: String? = null
) {
    public class Builder {
        private var suggestedName: String? = null
        private var mimeType: String = "*/*"
        private var title: String? = null
        private var initialDirectory: String? = null
        
        public fun suggestedName(name: String): Builder = apply {
            this.suggestedName = name
        }
        
        public fun mimeType(type: String): Builder = apply {
            this.mimeType = type
        }
        
        public fun title(title: String): Builder = apply {
            this.title = title
        }
        
        public fun initialDirectory(path: String): Builder = apply {
            this.initialDirectory = path
        }
        
        public fun build(): SaveConfig = SaveConfig(suggestedName, mimeType, title, initialDirectory)
    }
    
    public companion object {
        public inline fun build(block: Builder.() -> Unit): SaveConfig =
            Builder().apply(block).build()
    }
}

/**
 * Configuration for camera capture
 */
public data class CaptureConfig(
    /** Whether to use front camera by default */
    val useFrontCamera: Boolean = false,
    /** Video quality (for video capture) */
    val videoQuality: VideoQuality = VideoQuality.High,
    /** Maximum video duration in seconds (0 = no limit) */
    val maxDuration: Int = 0
) {
    public class Builder {
        private var useFrontCamera: Boolean = false
        private var videoQuality: VideoQuality = VideoQuality.High
        private var maxDuration: Int = 0
        
        public fun useFrontCamera(use: Boolean): Builder = apply {
            this.useFrontCamera = use
        }
        
        public fun videoQuality(quality: VideoQuality): Builder = apply {
            this.videoQuality = quality
        }
        
        public fun maxDuration(seconds: Int): Builder = apply {
            this.maxDuration = seconds
        }
        
        public fun build(): CaptureConfig = CaptureConfig(useFrontCamera, videoQuality, maxDuration)
    }
    
    public companion object {
        public inline fun build(block: Builder.() -> Unit): CaptureConfig =
            Builder().apply(block).build()
    }
}

/**
 * Video quality options
 */
public enum class VideoQuality {
    Low,
    Medium,
    High
}

/**
 * Represents a picked file
 */
public data class ParcelFile(
    /** File name with extension */
    val name: String,
    /** Platform-specific URI/path to the file */
    val uri: String,
    /** MIME type of the file, if known */
    val mimeType: String?,
    /** Size in bytes, or -1 if unknown */
    val size: Long = -1
)

/**
 * Represents a picked directory
 */
public data class ParcelDirectory(
    /** Directory name */
    val name: String,
    /** Platform-specific URI/path to the directory */
    val uri: String
)

/**
 * Result of a pick or share operation
 */
public sealed interface ParcelResult<out T> {
    /** Operation succeeded */
    public data class Success<T>(val data: T) : ParcelResult<T>
    
    /** User cancelled the operation */
    public data class Cancelled(val reason: String? = null) : ParcelResult<Nothing>
    
    /** Operation failed with an error */
    public data class Error(val exception: Throwable) : ParcelResult<Nothing>
}

/**
 * Extension to map ParcelResult
 */
public inline fun <T, R> ParcelResult<T>.map(transform: (T) -> R): ParcelResult<R> = when (this) {
    is ParcelResult.Success -> ParcelResult.Success(transform(data))
    is ParcelResult.Cancelled -> this
    is ParcelResult.Error -> this
}

/**
 * Extension to handle ParcelResult
 */
public inline fun <T> ParcelResult<T>.onSuccess(action: (T) -> Unit): ParcelResult<T> {
    if (this is ParcelResult.Success) action(data)
    return this
}

public inline fun <T> ParcelResult<T>.onError(action: (Throwable) -> Unit): ParcelResult<T> {
    if (this is ParcelResult.Error) action(exception)
    return this
}

public inline fun <T> ParcelResult<T>.onCancelled(action: () -> Unit): ParcelResult<T> {
    if (this is ParcelResult.Cancelled) action()
    return this
}

/**
 * Content that can be shared
 */
public sealed interface ShareContent {
    /** Share a single file */
    public data class File(
        val uri: String,
        val mimeType: String? = null,
        val title: String? = null
    ) : ShareContent
    
    /** Share multiple files */
    public data class Files(
        val uris: List<String>,
        val mimeType: String? = null,
        val title: String? = null
    ) : ShareContent
    
    /** Share text content */
    public data class Text(
        val text: String,
        val subject: String? = null,
        val title: String? = null
    ) : ShareContent
    
    /** Share a URL */
    public data class Url(
        val url: String,
        val title: String? = null
    ) : ShareContent
    
    /** Share mixed content (text and URL) */
    public data class Mixed(
        val text: String? = null,
        val url: String? = null,
        val title: String? = null
    ) : ShareContent
}

/**
 * Content received from external share
 */
public sealed interface ParcelContent {
    /** Received file(s) */
    public data class ReceivedFiles(val files: List<ParcelFile>) : ParcelContent
    
    /** Received text */
    public data class ReceivedText(val text: String, val subject: String? = null) : ParcelContent
    
    /** Received URL */
    public data class ReceivedUrl(val url: String, val title: String? = null) : ParcelContent
}

/**
 * Platform capabilities
 */
public expect object ParcelCapabilities {
    /** Whether camera capture is supported */
    public val canCapturePhoto: Boolean
    
    /** Whether video capture is supported */
    public val canCaptureVideo: Boolean
    
    /** Whether directory picking is supported */
    public val canPickDirectory: Boolean
    
    /** Whether native share is supported */
    public val canShare: Boolean
    
    /** Whether receiving shared content is supported */
    public val canReceive: Boolean
}
