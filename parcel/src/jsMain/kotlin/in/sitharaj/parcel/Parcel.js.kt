package `in`.sitharaj.parcel

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.browser.document
import kotlinx.browser.window
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import org.w3c.dom.HTMLAnchorElement
import org.w3c.dom.HTMLInputElement
import org.w3c.dom.url.URL
import org.w3c.files.Blob
import org.w3c.files.BlobPropertyBag
import org.w3c.files.File
import org.w3c.files.FileReader
import org.w3c.files.get
import `in`.sitharaj.parcel.FileType.Companion.toMimeTypes
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlin.js.Promise

/**
 * JS/Web platform capabilities
 */
public actual object ParcelCapabilities {
    public actual val canCapturePhoto: Boolean = false // Requires getUserMedia - complex
    public actual val canCaptureVideo: Boolean = false
    public actual val canPickDirectory: Boolean = true // Via webkitdirectory
    public actual val canShare: Boolean = js("'share' in navigator") as Boolean
    public actual val canReceive: Boolean = false
}

private val _receiveFlow = MutableSharedFlow<ParcelContent>(extraBufferCapacity = 1)

public actual object Parcel {
    
    // ==================== PICK OPERATIONS ====================
    
    public actual suspend fun pick(config: PickConfig): ParcelResult<ParcelFile> {
        return suspendCoroutine { continuation ->
            val input = createFileInput(config, false)
            
            input.onchange = { _ ->
                val file = input.files?.get(0)
                if (file != null) {
                    continuation.resume(ParcelResult.Success(file.toParcelFile()))
                } else {
                    continuation.resume(ParcelResult.Cancelled())
                }
            }
            
            input.click()
        }
    }
    
    public actual suspend fun pickMultiple(config: PickConfig): ParcelResult<List<ParcelFile>> {
        return suspendCoroutine { continuation ->
            val input = createFileInput(config, true)
            
            input.onchange = { _ ->
                val files = input.files
                if (files != null && files.length > 0) {
                    val parcelFiles = (0 until files.length).mapNotNull { 
                        files.get(it)?.toParcelFile() 
                    }
                    continuation.resume(ParcelResult.Success(parcelFiles))
                } else {
                    continuation.resume(ParcelResult.Cancelled())
                }
            }
            
            input.click()
        }
    }
    
    public actual suspend fun pickDirectory(title: String?): ParcelResult<ParcelDirectory> {
        return suspendCoroutine { continuation ->
            val input = document.createElement("input") as HTMLInputElement
            input.type = "file"
            input.asDynamic().webkitdirectory = true
            
            input.onchange = { _ ->
                val files = input.files
                if (files != null && files.length > 0) {
                    val firstFile = files.get(0)
                    val webkitRelativePath = firstFile?.asDynamic().webkitRelativePath as? String
                    val dirName = webkitRelativePath?.split("/")?.firstOrNull() ?: "Selected Directory"
                    continuation.resume(ParcelResult.Success(ParcelDirectory(
                        name = dirName,
                        uri = dirName // Web doesn't provide real paths
                    )))
                } else {
                    continuation.resume(ParcelResult.Cancelled())
                }
            }
            
            input.click()
        }
    }
    
    // ==================== SAVE OPERATIONS ====================
    
    public actual suspend fun save(data: ByteArray, config: SaveConfig): ParcelResult<ParcelFile> {
        return try {
            val blob = Blob(arrayOf(data.toTypedArray()), BlobPropertyBag(type = config.mimeType))
            val url = URL.createObjectURL(blob)
            
            val anchor = document.createElement("a") as HTMLAnchorElement
            anchor.href = url
            anchor.download = config.suggestedName ?: "download"
            anchor.click()
            
            URL.revokeObjectURL(url)
            
            ParcelResult.Success(ParcelFile(
                name = config.suggestedName ?: "download",
                uri = url,
                mimeType = config.mimeType,
                size = data.size.toLong()
            ))
        } catch (e: Throwable) {
            ParcelResult.Error(Exception(e.message ?: "Save failed"))
        }
    }
    
    public actual suspend fun saveText(text: String, config: SaveConfig): ParcelResult<ParcelFile> {
        return save(text.encodeToByteArray(), config)
    }
    
    // ==================== CAMERA OPERATIONS ====================
    
    public actual suspend fun capturePhoto(config: CaptureConfig): ParcelResult<ParcelFile> {
        return ParcelResult.Error(UnsupportedOperationException("Camera capture not yet supported in Web. Use native input[type=file][capture=camera]."))
    }
    
    public actual suspend fun captureVideo(config: CaptureConfig): ParcelResult<ParcelFile> {
        return ParcelResult.Error(UnsupportedOperationException("Video capture not yet supported in Web."))
    }
    
    // ==================== SHARE OPERATIONS ====================
    
    public actual suspend fun share(content: ShareContent): ParcelResult<Unit> {
        return try {
            val navigator = window.navigator.asDynamic()
            
            if (navigator.share != undefined) {
                val shareData = js("({})")
                
                when (content) {
                    is ShareContent.Text -> {
                        shareData.text = content.text
                        content.title?.let { shareData.title = it }
                    }
                    is ShareContent.Url -> {
                        shareData.url = content.url
                        content.title?.let { shareData.title = it }
                    }
                    is ShareContent.Mixed -> {
                        content.text?.let { shareData.text = it }
                        content.url?.let { shareData.url = it }
                        content.title?.let { shareData.title = it }
                    }
                    is ShareContent.File, is ShareContent.Files -> {
                        // File sharing requires blobs - simplified for now
                        shareData.text = "Shared file(s)"
                    }
                }
                
                navigator.share(shareData)
                ParcelResult.Success(Unit)
            } else {
                // Fallback: copy to clipboard
                val text = when (content) {
                    is ShareContent.Text -> content.text
                    is ShareContent.Url -> content.url
                    is ShareContent.Mixed -> buildString {
                        content.text?.let { append(it) }
                        if (content.text != null && content.url != null) append("\n\n")
                        content.url?.let { append(it) }
                    }
                    is ShareContent.File -> content.uri
                    is ShareContent.Files -> content.uris.joinToString("\n")
                }
                window.navigator.clipboard.writeText(text)
                ParcelResult.Success(Unit)
            }
        } catch (e: Throwable) {
            ParcelResult.Error(Exception(e.message ?: "Share failed"))
        }
    }
    
    // ==================== RECEIVE OPERATIONS ====================
    
    public actual fun receiveFlow(): Flow<ParcelContent> = _receiveFlow.asSharedFlow()
    
    // ==================== UTILITY ====================
    
    public actual suspend fun readBytes(file: ParcelFile): ParcelResult<ByteArray> {
        // Web files are typically already loaded via File API
        return ParcelResult.Error(UnsupportedOperationException("Use FileReader API for web file reading"))
    }
    
    public actual suspend fun readText(file: ParcelFile): ParcelResult<String> {
        return ParcelResult.Error(UnsupportedOperationException("Use FileReader API for web file reading"))
    }
}

// ==================== HELPERS ====================

private fun createFileInput(config: PickConfig, multiple: Boolean): HTMLInputElement {
    val input = document.createElement("input") as HTMLInputElement
    input.type = "file"
    input.accept = config.types.flatMap { it.toMimeTypes() }.joinToString(",")
    input.multiple = multiple
    return input
}

private fun File.toParcelFile(): ParcelFile {
    return ParcelFile(
        name = this.name,
        uri = "", // Web files don't have persistent URIs
        mimeType = this.type.takeIf { it.isNotEmpty() },
        size = this.size.toLong()
    )
}

@Composable
public actual fun rememberParcelLauncher(
    onPickResult: (ParcelResult<ParcelFile>) -> Unit,
    onPickMultipleResult: (ParcelResult<List<ParcelFile>>) -> Unit,
    onShareResult: (ParcelResult<Unit>) -> Unit
): ParcelLauncher {
    val scope = rememberCoroutineScope()
    return remember(scope) {
        ParcelLauncher(scope, onPickResult, onPickMultipleResult, onShareResult)
    }
}
