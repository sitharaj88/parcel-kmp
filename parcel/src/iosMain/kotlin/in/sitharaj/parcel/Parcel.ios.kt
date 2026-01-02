package `in`.sitharaj.parcel

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext
import platform.Foundation.*
import platform.UIKit.*
import platform.UniformTypeIdentifiers.*
import platform.Photos.*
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
            
            val delegate = object : NSObject(), UIDocumentPickerDelegateProtocol {
                override fun documentPicker(
                    controller: UIDocumentPickerViewController,
                    didPickDocumentsAtURLs: List<*>
                ) {
                    @Suppress("UNCHECKED_CAST")
                    val urls = didPickDocumentsAtURLs as? List<NSURL>
                    val url = urls?.firstOrNull()
                    
                    if (url != null) {
                        val file = urlToParcelFile(url)
                        continuation.resume(ParcelResult.Success(file))
                    } else {
                        continuation.resume(ParcelResult.Cancelled())
                    }
                }
                
                override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) {
                    continuation.resume(ParcelResult.Cancelled())
                }
            }
            
            picker.delegate = delegate
            picker.allowsMultipleSelection = false
            
            presentViewController(picker)
        }
    }
    
    public actual suspend fun pickMultiple(config: PickConfig): ParcelResult<List<ParcelFile>> {
        return suspendCoroutine { continuation ->
            val types = config.types.flatMap { getUTTypes(it) }
            
            val picker = UIDocumentPickerViewController(
                forOpeningContentTypes = types,
                asCopy = true
            )
            
            val delegate = object : NSObject(), UIDocumentPickerDelegateProtocol {
                override fun documentPicker(
                    controller: UIDocumentPickerViewController,
                    didPickDocumentsAtURLs: List<*>
                ) {
                    @Suppress("UNCHECKED_CAST")
                    val urls = didPickDocumentsAtURLs as? List<NSURL>
                    
                    if (!urls.isNullOrEmpty()) {
                        val files = urls.map { urlToParcelFile(it) }
                        continuation.resume(ParcelResult.Success(files))
                    } else {
                        continuation.resume(ParcelResult.Cancelled())
                    }
                }
                
                override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) {
                    continuation.resume(ParcelResult.Cancelled())
                }
            }
            
            picker.delegate = delegate
            picker.allowsMultipleSelection = true
            
            presentViewController(picker)
        }
    }
    
    public actual suspend fun pickDirectory(title: String?): ParcelResult<ParcelDirectory> {
        return suspendCoroutine { continuation ->
            val picker = UIDocumentPickerViewController(
                forOpeningContentTypes = listOf(UTTypeFolder),
                asCopy = false
            )
            
            val delegate = object : NSObject(), UIDocumentPickerDelegateProtocol {
                override fun documentPicker(
                    controller: UIDocumentPickerViewController,
                    didPickDocumentsAtURLs: List<*>
                ) {
                    @Suppress("UNCHECKED_CAST")
                    val urls = didPickDocumentsAtURLs as? List<NSURL>
                    val url = urls?.firstOrNull()
                    
                    if (url != null) {
                        continuation.resume(ParcelResult.Success(ParcelDirectory(
                            name = url.lastPathComponent ?: "Unknown",
                            uri = url.path ?: ""
                        )))
                    } else {
                        continuation.resume(ParcelResult.Cancelled())
                    }
                }
                
                override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) {
                    continuation.resume(ParcelResult.Cancelled())
                }
            }
            
            picker.delegate = delegate
            presentViewController(picker)
        }
    }
    
    // ==================== SAVE OPERATIONS ====================
    
    public actual suspend fun save(data: ByteArray, config: SaveConfig): ParcelResult<ParcelFile> {
        return withContext(Dispatchers.Default) {
            try {
                val fileName = config.suggestedName ?: "document"
                val tempDir = NSTemporaryDirectory()
                val filePath = "$tempDir$fileName"
                val nsData = data.toNSData()
                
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
            val imagePicker = UIImagePickerController()
            imagePicker.sourceType = UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypeCamera
            imagePicker.mediaTypes = listOf("public.image")
            imagePicker.cameraDevice = if (config.useFrontCamera) {
                UIImagePickerControllerCameraDevice.UIImagePickerControllerCameraDeviceFront
            } else {
                UIImagePickerControllerCameraDevice.UIImagePickerControllerCameraDeviceRear
            }
            
            val delegate = object : NSObject(), UIImagePickerControllerDelegateProtocol, UINavigationControllerDelegateProtocol {
                override fun imagePickerController(
                    picker: UIImagePickerController,
                    didFinishPickingMediaWithInfo: Map<Any?, *>
                ) {
                    picker.dismissViewControllerAnimated(true, null)
                    
                    val imageUrl = didFinishPickingMediaWithInfo[UIImagePickerControllerImageURL] as? NSURL
                    if (imageUrl != null) {
                        continuation.resume(ParcelResult.Success(urlToParcelFile(imageUrl)))
                    } else {
                        // Save image manually if URL not provided
                        val image = didFinishPickingMediaWithInfo[UIImagePickerControllerOriginalImage] as? UIImage
                        if (image != null) {
                            val data = UIImageJPEGRepresentation(image, 0.9)
                            val fileName = "photo_${NSDate().timeIntervalSince1970.toLong()}.jpg"
                            val path = "${NSTemporaryDirectory()}$fileName"
                            data?.writeToFile(path, atomically = true)
                            continuation.resume(ParcelResult.Success(ParcelFile(
                                name = fileName,
                                uri = path,
                                mimeType = "image/jpeg",
                                size = data?.length?.toLong() ?: -1
                            )))
                        } else {
                            continuation.resume(ParcelResult.Error(Exception("Failed to capture photo")))
                        }
                    }
                }
                
                override fun imagePickerControllerDidCancel(picker: UIImagePickerController) {
                    picker.dismissViewControllerAnimated(true, null)
                    continuation.resume(ParcelResult.Cancelled())
                }
            }
            
            imagePicker.delegate = delegate
            presentViewController(imagePicker)
        }
    }
    
    public actual suspend fun captureVideo(config: CaptureConfig): ParcelResult<ParcelFile> {
        return suspendCoroutine { continuation ->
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
            imagePicker.videoQuality = when (config.videoQuality) {
                VideoQuality.Low -> UIImagePickerControllerQualityType.UIImagePickerControllerQualityTypeLow
                VideoQuality.Medium -> UIImagePickerControllerQualityType.UIImagePickerControllerQualityTypeMedium
                VideoQuality.High -> UIImagePickerControllerQualityType.UIImagePickerControllerQualityTypeHigh
            }
            
            val delegate = object : NSObject(), UIImagePickerControllerDelegateProtocol, UINavigationControllerDelegateProtocol {
                override fun imagePickerController(
                    picker: UIImagePickerController,
                    didFinishPickingMediaWithInfo: Map<Any?, *>
                ) {
                    picker.dismissViewControllerAnimated(true, null)
                    val mediaUrl = didFinishPickingMediaWithInfo[UIImagePickerControllerMediaURL] as? NSURL
                    if (mediaUrl != null) {
                        continuation.resume(ParcelResult.Success(urlToParcelFile(mediaUrl)))
                    } else {
                        continuation.resume(ParcelResult.Error(Exception("Failed to capture video")))
                    }
                }
                
                override fun imagePickerControllerDidCancel(picker: UIImagePickerController) {
                    picker.dismissViewControllerAnimated(true, null)
                    continuation.resume(ParcelResult.Cancelled())
                }
            }
            
            imagePicker.delegate = delegate
            presentViewController(imagePicker)
        }
    }
    
    // ==================== SHARE OPERATIONS ====================
    
    public actual suspend fun share(content: ShareContent): ParcelResult<Unit> {
        return suspendCoroutine { continuation ->
            val items: List<Any> = when (content) {
                is ShareContent.Text -> listOf(content.text)
                is ShareContent.Url -> listOf(NSURL.URLWithString(content.url) ?: content.url)
                is ShareContent.File -> listOf(NSURL.fileURLWithPath(content.uri))
                is ShareContent.Files -> content.uris.map { NSURL.fileURLWithPath(it) }
                is ShareContent.Mixed -> buildList {
                    content.text?.let { add(it) }
                    content.url?.let { add(NSURL.URLWithString(it) ?: it) }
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
    
    public actual suspend fun readBytes(file: ParcelFile): ParcelResult<ByteArray> = withContext(Dispatchers.Default) {
        try {
            val data = NSData.dataWithContentsOfFile(file.uri)
            if (data != null) {
                ParcelResult.Success(data.toByteArray())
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

private fun ByteArray.toNSData(): NSData {
    return NSData.create(bytes = this.toUByteArray().toTypedArray().toNSArray(), length = this.size.toULong())
}

private fun NSData.toByteArray(): ByteArray {
    return ByteArray(this.length.toInt()).apply {
        usePinned { pinned ->
            memcpy(pinned.addressOf(0), this@toByteArray.bytes, this@toByteArray.length)
        }
    }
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
