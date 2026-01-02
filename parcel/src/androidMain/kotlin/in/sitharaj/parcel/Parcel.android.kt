package `in`.sitharaj.parcel

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext
import `in`.sitharaj.parcel.FileType.Companion.toMimeTypes
import java.io.File
import java.util.UUID

/**
 * Android platform capabilities
 */
public actual object ParcelCapabilities {
    public actual val canCapturePhoto: Boolean = true
    public actual val canCaptureVideo: Boolean = true
    public actual val canPickDirectory: Boolean = true
    public actual val canShare: Boolean = true
    public actual val canReceive: Boolean = true
}

/**
 * Android-specific Parcel implementation state holder
 */
internal object ParcelAndroid {
    var currentActivity: ComponentActivity? = null
    var currentContext: Context? = null
    
    private val _receiveFlow = MutableSharedFlow<ParcelContent>(extraBufferCapacity = 1)
    val receiveFlow: Flow<ParcelContent> = _receiveFlow.asSharedFlow()
    
    // Result channels
    val pickResultChannel = Channel<ParcelResult<ParcelFile>>(Channel.CONFLATED)
    val pickMultipleResultChannel = Channel<ParcelResult<List<ParcelFile>>>(Channel.CONFLATED)
    val pickDirectoryResultChannel = Channel<ParcelResult<ParcelDirectory>>(Channel.CONFLATED)
    val saveResultChannel = Channel<ParcelResult<ParcelFile>>(Channel.CONFLATED)
    val capturePhotoResultChannel = Channel<ParcelResult<ParcelFile>>(Channel.CONFLATED)
    val captureVideoResultChannel = Channel<ParcelResult<ParcelFile>>(Channel.CONFLATED)
    
    // Launchers
    var pickLauncher: ActivityResultLauncher<Array<String>>? = null
    var pickMultipleLauncher: ActivityResultLauncher<Array<String>>? = null
    var pickDirectoryLauncher: ActivityResultLauncher<Uri?>? = null
    var createDocumentLauncher: ActivityResultLauncher<String>? = null
    var capturePhotoLauncher: ActivityResultLauncher<Uri>? = null
    var captureVideoLauncher: ActivityResultLauncher<Uri>? = null
    
    // Pending data for save/capture operations
    var pendingSaveData: ByteArray? = null
    var pendingPhotoUri: Uri? = null
    var pendingVideoUri: Uri? = null
    
    fun handleReceivedContent(content: ParcelContent) {
        _receiveFlow.tryEmit(content)
    }
    
    fun getFileInfo(context: Context, uri: Uri): ParcelFile {
        val cursor = context.contentResolver.query(uri, null, null, null, null)
        var name = uri.lastPathSegment ?: "unknown"
        var size = -1L
        
        cursor?.use {
            if (it.moveToFirst()) {
                val nameIndex = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = it.getColumnIndex(OpenableColumns.SIZE)
                if (nameIndex >= 0) name = it.getString(nameIndex) ?: name
                if (sizeIndex >= 0) size = it.getLong(sizeIndex)
            }
        }
        
        val mimeType = context.contentResolver.getType(uri)
        
        return ParcelFile(
            name = name,
            uri = uri.toString(),
            mimeType = mimeType,
            size = size
        )
    }
    
    fun createTempFileUri(context: Context, extension: String): Uri {
        val tempFile = File(context.cacheDir, "parcel_${UUID.randomUUID()}.$extension")
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.parcel.provider",
            tempFile
        )
    }
}

public actual object Parcel {
    
    // ==================== PICK OPERATIONS ====================
    
    public actual suspend fun pick(config: PickConfig): ParcelResult<ParcelFile> {
        val launcher = ParcelAndroid.pickLauncher
            ?: return ParcelResult.Error(IllegalStateException("Parcel not initialized. Use rememberParcelLauncher in Compose."))
        
        val mimeTypes = config.types.flatMap { it.toMimeTypes() }.toTypedArray()
        launcher.launch(mimeTypes)
        
        return ParcelAndroid.pickResultChannel.receive()
    }
    
    public actual suspend fun pickMultiple(config: PickConfig): ParcelResult<List<ParcelFile>> {
        val launcher = ParcelAndroid.pickMultipleLauncher
            ?: return ParcelResult.Error(IllegalStateException("Parcel not initialized. Use rememberParcelLauncher in Compose."))
        
        val mimeTypes = config.types.flatMap { it.toMimeTypes() }.toTypedArray()
        launcher.launch(mimeTypes)
        
        return ParcelAndroid.pickMultipleResultChannel.receive()
    }
    
    public actual suspend fun pickDirectory(title: String?): ParcelResult<ParcelDirectory> {
        val launcher = ParcelAndroid.pickDirectoryLauncher
            ?: return ParcelResult.Error(IllegalStateException("Parcel not initialized. Use rememberParcelLauncher in Compose."))
        
        launcher.launch(null)
        
        return ParcelAndroid.pickDirectoryResultChannel.receive()
    }
    
    // ==================== SAVE OPERATIONS ====================
    
    public actual suspend fun save(data: ByteArray, config: SaveConfig): ParcelResult<ParcelFile> {
        val launcher = ParcelAndroid.createDocumentLauncher
            ?: return ParcelResult.Error(IllegalStateException("Parcel not initialized. Use rememberParcelLauncher in Compose."))
        
        ParcelAndroid.pendingSaveData = data
        launcher.launch(config.suggestedName ?: "document")
        
        return ParcelAndroid.saveResultChannel.receive()
    }
    
    public actual suspend fun saveText(text: String, config: SaveConfig): ParcelResult<ParcelFile> {
        return save(text.encodeToByteArray(), config)
    }
    
    // ==================== CAMERA OPERATIONS ====================
    
    public actual suspend fun capturePhoto(config: CaptureConfig): ParcelResult<ParcelFile> {
        val context = ParcelAndroid.currentContext
            ?: return ParcelResult.Error(IllegalStateException("No context available"))
        val launcher = ParcelAndroid.capturePhotoLauncher
            ?: return ParcelResult.Error(IllegalStateException("Parcel not initialized. Use rememberParcelLauncher in Compose."))
        
        val photoUri = ParcelAndroid.createTempFileUri(context, "jpg")
        ParcelAndroid.pendingPhotoUri = photoUri
        launcher.launch(photoUri)
        
        return ParcelAndroid.capturePhotoResultChannel.receive()
    }
    
    public actual suspend fun captureVideo(config: CaptureConfig): ParcelResult<ParcelFile> {
        val context = ParcelAndroid.currentContext
            ?: return ParcelResult.Error(IllegalStateException("No context available"))
        val launcher = ParcelAndroid.captureVideoLauncher
            ?: return ParcelResult.Error(IllegalStateException("Parcel not initialized. Use rememberParcelLauncher in Compose."))
        
        val videoUri = ParcelAndroid.createTempFileUri(context, "mp4")
        ParcelAndroid.pendingVideoUri = videoUri
        launcher.launch(videoUri)
        
        return ParcelAndroid.captureVideoResultChannel.receive()
    }
    
    // ==================== SHARE OPERATIONS ====================
    
    public actual suspend fun share(content: ShareContent): ParcelResult<Unit> {
        val activity = ParcelAndroid.currentActivity
            ?: return ParcelResult.Error(IllegalStateException("No activity available"))
        
        return try {
            val intent = when (content) {
                is ShareContent.Text -> Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, content.text)
                    content.subject?.let { putExtra(Intent.EXTRA_SUBJECT, it) }
                }
                is ShareContent.Url -> Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, content.url)
                    content.title?.let { putExtra(Intent.EXTRA_SUBJECT, it) }
                }
                is ShareContent.File -> Intent(Intent.ACTION_SEND).apply {
                    type = content.mimeType ?: "*/*"
                    putExtra(Intent.EXTRA_STREAM, Uri.parse(content.uri))
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                is ShareContent.Files -> Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = content.mimeType ?: "*/*"
                    putParcelableArrayListExtra(
                        Intent.EXTRA_STREAM,
                        ArrayList(content.uris.map { Uri.parse(it) })
                    )
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                is ShareContent.Mixed -> Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    val text = buildString {
                        content.text?.let { append(it) }
                        if (content.text != null && content.url != null) append("\n\n")
                        content.url?.let { append(it) }
                    }
                    putExtra(Intent.EXTRA_TEXT, text)
                    content.title?.let { putExtra(Intent.EXTRA_SUBJECT, it) }
                }
            }
            
            val title = when (content) {
                is ShareContent.Text -> content.title
                is ShareContent.Url -> content.title
                is ShareContent.File -> content.title
                is ShareContent.Files -> content.title
                is ShareContent.Mixed -> content.title
            } ?: "Share via"
            
            activity.startActivity(Intent.createChooser(intent, title))
            ParcelResult.Success(Unit)
        } catch (e: Exception) {
            ParcelResult.Error(e)
        }
    }
    
    // ==================== RECEIVE OPERATIONS ====================
    
    public actual fun receiveFlow(): Flow<ParcelContent> = ParcelAndroid.receiveFlow
    
    // ==================== UTILITY ====================
    
    public actual suspend fun readBytes(file: ParcelFile): ParcelResult<ByteArray> = withContext(Dispatchers.IO) {
        val context = ParcelAndroid.currentContext
            ?: return@withContext ParcelResult.Error(IllegalStateException("No context available"))
        
        try {
            val uri = Uri.parse(file.uri)
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext ParcelResult.Error(Exception("Cannot read file"))
            ParcelResult.Success(bytes)
        } catch (e: Exception) {
            ParcelResult.Error(e)
        }
    }
    
    public actual suspend fun readText(file: ParcelFile): ParcelResult<String> {
        return readBytes(file).map { it.decodeToString() }
    }
}

@Composable
public actual fun rememberParcelLauncher(
    onPickResult: (ParcelResult<ParcelFile>) -> Unit,
    onPickMultipleResult: (ParcelResult<List<ParcelFile>>) -> Unit,
    onShareResult: (ParcelResult<Unit>) -> Unit
): ParcelLauncher {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val activity = context as? ComponentActivity
    
    DisposableEffect(activity, context) {
        ParcelAndroid.currentActivity = activity
        ParcelAndroid.currentContext = context
        onDispose {
            if (ParcelAndroid.currentActivity == activity) {
                ParcelAndroid.currentActivity = null
            }
            if (ParcelAndroid.currentContext == context) {
                ParcelAndroid.currentContext = null
            }
        }
    }
    
    // Pick single file
    val pickLauncher = activity?.let {
        androidx.activity.compose.rememberLauncherForActivityResult(
            ActivityResultContracts.OpenDocument()
        ) { uri ->
            val result = if (uri != null) {
                ParcelResult.Success(ParcelAndroid.getFileInfo(context, uri))
            } else {
                ParcelResult.Cancelled()
            }
            ParcelAndroid.pickResultChannel.trySend(result)
            onPickResult(result)
        }
    }
    
    // Pick multiple files
    val pickMultipleLauncher = activity?.let {
        androidx.activity.compose.rememberLauncherForActivityResult(
            ActivityResultContracts.OpenMultipleDocuments()
        ) { uris ->
            val result = if (uris.isNotEmpty()) {
                ParcelResult.Success(uris.map { ParcelAndroid.getFileInfo(context, it) })
            } else {
                ParcelResult.Cancelled()
            }
            ParcelAndroid.pickMultipleResultChannel.trySend(result)
            onPickMultipleResult(result)
        }
    }
    
    // Pick directory
    val pickDirectoryLauncher = activity?.let {
        androidx.activity.compose.rememberLauncherForActivityResult(
            ActivityResultContracts.OpenDocumentTree()
        ) { uri ->
            val result = if (uri != null) {
                val docFile = DocumentFile.fromTreeUri(context, uri)
                ParcelResult.Success(ParcelDirectory(
                    name = docFile?.name ?: "Unknown",
                    uri = uri.toString()
                ))
            } else {
                ParcelResult.Cancelled()
            }
            ParcelAndroid.pickDirectoryResultChannel.trySend(result)
        }
    }
    
    // Create/Save document
    val createDocumentLauncher = activity?.let {
        androidx.activity.compose.rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("*/*")
        ) { uri ->
            val result = if (uri != null) {
                val data = ParcelAndroid.pendingSaveData
                if (data != null) {
                    try {
                        context.contentResolver.openOutputStream(uri)?.use { it.write(data) }
                        ParcelResult.Success(ParcelAndroid.getFileInfo(context, uri))
                    } catch (e: Exception) {
                        ParcelResult.Error(e)
                    } finally {
                        ParcelAndroid.pendingSaveData = null
                    }
                } else {
                    ParcelResult.Error(Exception("No data to save"))
                }
            } else {
                ParcelResult.Cancelled()
            }
            ParcelAndroid.saveResultChannel.trySend(result)
        }
    }
    
    // Capture photo
    val capturePhotoLauncher = activity?.let {
        androidx.activity.compose.rememberLauncherForActivityResult(
            ActivityResultContracts.TakePicture()
        ) { success ->
            val uri = ParcelAndroid.pendingPhotoUri
            val result = if (success && uri != null) {
                ParcelResult.Success(ParcelAndroid.getFileInfo(context, uri))
            } else {
                ParcelResult.Cancelled()
            }
            ParcelAndroid.pendingPhotoUri = null
            ParcelAndroid.capturePhotoResultChannel.trySend(result)
        }
    }
    
    // Capture video
    val captureVideoLauncher = activity?.let {
        androidx.activity.compose.rememberLauncherForActivityResult(
            ActivityResultContracts.CaptureVideo()
        ) { success ->
            val uri = ParcelAndroid.pendingVideoUri
            val result = if (success && uri != null) {
                ParcelResult.Success(ParcelAndroid.getFileInfo(context, uri))
            } else {
                ParcelResult.Cancelled()
            }
            ParcelAndroid.pendingVideoUri = null
            ParcelAndroid.captureVideoResultChannel.trySend(result)
        }
    }
    
    DisposableEffect(
        pickLauncher, 
        pickMultipleLauncher, 
        pickDirectoryLauncher,
        createDocumentLauncher,
        capturePhotoLauncher,
        captureVideoLauncher
    ) {
        ParcelAndroid.pickLauncher = pickLauncher
        ParcelAndroid.pickMultipleLauncher = pickMultipleLauncher
        ParcelAndroid.pickDirectoryLauncher = pickDirectoryLauncher
        ParcelAndroid.createDocumentLauncher = createDocumentLauncher
        ParcelAndroid.capturePhotoLauncher = capturePhotoLauncher
        ParcelAndroid.captureVideoLauncher = captureVideoLauncher
        onDispose {
            ParcelAndroid.pickLauncher = null
            ParcelAndroid.pickMultipleLauncher = null
            ParcelAndroid.pickDirectoryLauncher = null
            ParcelAndroid.createDocumentLauncher = null
            ParcelAndroid.capturePhotoLauncher = null
            ParcelAndroid.captureVideoLauncher = null
        }
    }
    
    return remember(scope) {
        ParcelLauncher(scope, onPickResult, onPickMultipleResult, onShareResult)
    }
}
