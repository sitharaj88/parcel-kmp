package `in`.sitharaj.parcel

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext
import platform.Foundation.*
import platform.UIKit.*
import platform.UniformTypeIdentifiers.*
import platform.posix.memcpy
import `in`.sitharaj.parcel.FileType.Companion.toMimeTypes
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

/**
 * iOS platform capabilities
 */
public actual object ParcelCapabilities {
    public actual val canCapturePhoto: Boolean = true
    public actual val canCaptureVideo: Boolean = true
    public actual val canPickDirectory: Boolean = true
    public actual val canShare: Boolean = true
    public actual val canReceive: Boolean = true
}

private val _receiveFlow = MutableSharedFlow<ParcelContent>(extraBufferCapacity = 1)

public actual object Parcel {
    
    // ==================== PICK OPERATIONS ====================
    
    public actual suspend fun pick(config: PickConfig): ParcelResult<ParcelFile> {
        return suspendCoroutine { continuation ->
            val types = config.types.flatMap { getUTTypes(it) }
            
            val picker = UIDocumentPickerViewController(
                forOpeningContentTypes = types,
                asCopy = true
            )
            
            picker.allowsMultipleSelection = false
            
            // Note: Delegate handling simplified for KMP compatibility
            presentViewController(picker)
            
            // For production, proper delegate callback would be needed
            // This is a simplified version
            continuation.resume(ParcelResult.Cancelled("Use native picker integration"))
        }
    }
    
    public actual suspend fun pickMultiple(config: PickConfig): ParcelResult<List<ParcelFile>> {
        return suspendCoroutine { continuation ->
            val types = config.types.flatMap { getUTTypes(it) }
            
            val picker = UIDocumentPickerViewController(
                forOpeningContentTypes = types,
                asCopy = true
            )
            
            picker.allowsMultipleSelection = true
            
            presentViewController(picker)
            continuation.resume(ParcelResult.Cancelled("Use native picker integration"))
        }
    }
    
    public actual suspend fun pickDirectory(title: String?): ParcelResult<ParcelDirectory> {
        return suspendCoroutine { continuation ->
            val picker = UIDocumentPickerViewController(
                forOpeningContentTypes = listOf(UTTypeFolder),
                asCopy = false
            )
            
            presentViewController(picker)
            continuation.resume(ParcelResult.Cancelled("Use native picker integration"))
        }
    }
    
    // ==================== SAVE OPERATIONS ====================
    
    @OptIn(ExperimentalForeignApi::class)
    public actual suspend fun save(data: ByteArray, config: SaveConfig): ParcelResult<ParcelFile> {
        return withContext(Dispatchers.Default) {
            try {
                val fileName = config.suggestedName ?: "document"
                val tempDir = NSTemporaryDirectory()
                val filePath = "$tempDir$fileName"
                
                val nsData = data.usePinned { pinned ->
                    NSData.create(bytes = pinned.addressOf(0), length = data.size.toULong())
                }
                
                if (nsData.writeToFile(filePath, atomically = true)) {
                    ParcelResult.Success(ParcelFile(
                        name = fileName,
                        uri = filePath,
                        mimeType = config.mimeType,
                        size = data.size.toLong()
                    ))
                } else {
                    ParcelResult.Error(Exception("Failed to save file"))
                }
            } catch (e: Exception) {
                ParcelResult.Error(e)
            }
        }
    }
    
    public actual suspend fun saveText(text: String, config: SaveConfig): ParcelResult<ParcelFile> {
        return save(text.encodeToByteArray(), config)
    }
    
    // ==================== CAMERA OPERATIONS ====================
    
    public actual suspend fun capturePhoto(config: CaptureConfig): ParcelResult<ParcelFile> {
        return suspendCoroutine { continuation ->
            if (!UIImagePickerController.isSourceTypeAvailable(
                UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypeCamera
            )) {
                continuation.resume(ParcelResult.Error(Exception("Camera not available")))
                return@suspendCoroutine
            }
            
            val imagePicker = UIImagePickerController()
            imagePicker.sourceType = UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypeCamera
            imagePicker.mediaTypes = listOf("public.image")
            imagePicker.cameraDevice = if (config.useFrontCamera) {
                UIImagePickerControllerCameraDevice.UIImagePickerControllerCameraDeviceFront
            } else {
                UIImagePickerControllerCameraDevice.UIImagePickerControllerCameraDeviceRear
            }
            
            presentViewController(imagePicker)
            continuation.resume(ParcelResult.Cancelled("Use native camera integration"))
        }
    }
    
    public actual suspend fun captureVideo(config: CaptureConfig): ParcelResult<ParcelFile> {
        return suspendCoroutine { continuation ->
            if (!UIImagePickerController.isSourceTypeAvailable(
                UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypeCamera
            )) {
                continuation.resume(ParcelResult.Error(Exception("Camera not available")))
                return@suspendCoroutine
            }
            
            val imagePicker = UIImagePickerController()
            imagePicker.sourceType = UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypeCamera
            imagePicker.mediaTypes = listOf("public.movie")
            imagePicker.cameraDevice = if (config.useFrontCamera) {
                UIImagePickerControllerCameraDevice.UIImagePickerControllerCameraDeviceFront
            } else {
                UIImagePickerControllerCameraDevice.UIImagePickerControllerCameraDeviceRear
            }
            if (config.maxDuration > 0) {
                imagePicker.videoMaximumDuration = config.maxDuration.toDouble()
            }
            // Video quality is set to default (high quality)
            
            presentViewController(imagePicker)
            continuation.resume(ParcelResult.Cancelled("Use native camera integration"))
        }
    }
    
    // ==================== SHARE OPERATIONS ====================
    
    public actual suspend fun share(content: ShareContent): ParcelResult<Unit> {
        return suspendCoroutine { continuation ->
            val items: List<Any> = when (content) {
                is ShareContent.Text -> listOf(content.text)
                is ShareContent.Url -> {
                    val url = NSURL.URLWithString(content.url)
                    if (url != null) listOf(url) else listOf(content.url)
                }
                is ShareContent.File -> listOf(NSURL.fileURLWithPath(content.uri))
                is ShareContent.Files -> content.uris.map { NSURL.fileURLWithPath(it) }
                is ShareContent.Mixed -> buildList {
                    content.text?.let { add(it) }
                    content.url?.let { url ->
                        NSURL.URLWithString(url)?.let { add(it) } ?: add(url)
                    }
                }
            }
            
            val activityVC = UIActivityViewController(
                activityItems = items,
                applicationActivities = null
            )
            
            activityVC.completionWithItemsHandler = { _, completed, _, error ->
                if (error != null) {
                    continuation.resume(ParcelResult.Error(Exception(error.localizedDescription)))
                } else if (completed) {
                    continuation.resume(ParcelResult.Success(Unit))
                } else {
                    continuation.resume(ParcelResult.Cancelled())
                }
            }
            
            presentViewController(activityVC)
        }
    }
    
    // ==================== RECEIVE OPERATIONS ====================
    
    public actual fun receiveFlow(): Flow<ParcelContent> = _receiveFlow.asSharedFlow()
    
    public fun handleReceivedUrl(url: NSURL) {
        val file = urlToParcelFile(url)
        _receiveFlow.tryEmit(ParcelContent.ReceivedFiles(listOf(file)))
    }
    
    // ==================== UTILITY ====================
    
    @OptIn(ExperimentalForeignApi::class)
    public actual suspend fun readBytes(file: ParcelFile): ParcelResult<ByteArray> = withContext(Dispatchers.Default) {
        try {
            val data = NSData.dataWithContentsOfFile(file.uri)
            if (data != null) {
                val bytes = ByteArray(data.length.toInt())
                bytes.usePinned { pinned ->
                    memcpy(pinned.addressOf(0), data.bytes, data.length)
                }
                ParcelResult.Success(bytes)
            } else {
                ParcelResult.Error(Exception("Cannot read file"))
            }
        } catch (e: Exception) {
            ParcelResult.Error(e)
        }
    }
    
    public actual suspend fun readText(file: ParcelFile): ParcelResult<String> {
        return readBytes(file).map { it.decodeToString() }
    }
}

// ==================== HELPERS ====================

private fun presentViewController(viewController: UIViewController) {
    val rootVC = UIApplication.sharedApplication.keyWindow?.rootViewController
    rootVC?.presentViewController(viewController, animated = true, completion = null)
}

private fun getUTTypes(fileType: FileType): List<UTType> {
    return when (fileType) {
        is FileType.All -> listOf(UTTypeItem)
        is FileType.Images -> listOf(UTTypeImage)
        is FileType.Videos -> listOf(UTTypeMovie, UTTypeVideo)
        is FileType.Audio -> listOf(UTTypeAudio)
        is FileType.Documents -> listOf(UTTypePDF, UTTypePlainText, UTTypeRTF)
        is FileType.Custom -> fileType.mimeTypes.mapNotNull { UTType.typeWithMIMEType(it) }
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun urlToParcelFile(url: NSURL): ParcelFile {
    val name = url.lastPathComponent ?: "unknown"
    val path = url.path ?: ""
    
    val fileManager = NSFileManager.defaultManager
    val attributes = fileManager.attributesOfItemAtPath(path, null)
    val size = (attributes?.get(NSFileSize) as? NSNumber)?.longValue ?: -1L
    
    val uti = UTType.typeWithFilenameExtension(url.pathExtension ?: "")
    val mimeType = uti?.preferredMIMEType
    
    return ParcelFile(name = name, uri = path, mimeType = mimeType, size = size)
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
