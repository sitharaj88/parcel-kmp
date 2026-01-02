package `in`.sitharaj.parcel

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import java.awt.datatransfer.StringSelection
import java.io.File
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter
import `in`.sitharaj.parcel.FileType.Companion.toExtensions

/**
 * Desktop platform capabilities
 */
public actual object ParcelCapabilities {
    public actual val canCapturePhoto: Boolean = false // No camera on desktop
    public actual val canCaptureVideo: Boolean = false
    public actual val canPickDirectory: Boolean = true
    public actual val canShare: Boolean = true // Via clipboard/open
    public actual val canReceive: Boolean = false
}

private val _receiveFlow = MutableSharedFlow<ParcelContent>(extraBufferCapacity = 1)

public actual object Parcel {
    
    // ==================== PICK OPERATIONS ====================
    
    public actual suspend fun pick(config: PickConfig): ParcelResult<ParcelFile> = withContext(Dispatchers.IO) {
        try {
            val chooser = createFileChooser(config, JFileChooser.FILES_ONLY, false)
            val result = chooser.showOpenDialog(null)
            
            when (result) {
                JFileChooser.APPROVE_OPTION -> {
                    ParcelResult.Success(chooser.selectedFile.toParcelFile())
                }
                JFileChooser.CANCEL_OPTION -> ParcelResult.Cancelled()
                else -> ParcelResult.Error(Exception("File selection failed"))
            }
        } catch (e: Exception) {
            ParcelResult.Error(e)
        }
    }
    
    public actual suspend fun pickMultiple(config: PickConfig): ParcelResult<List<ParcelFile>> = withContext(Dispatchers.IO) {
        try {
            val chooser = createFileChooser(config, JFileChooser.FILES_ONLY, true)
            val result = chooser.showOpenDialog(null)
            
            when (result) {
                JFileChooser.APPROVE_OPTION -> {
                    val files = chooser.selectedFiles.map { it.toParcelFile() }
                    if (files.isNotEmpty()) ParcelResult.Success(files)
                    else ParcelResult.Cancelled()
                }
                JFileChooser.CANCEL_OPTION -> ParcelResult.Cancelled()
                else -> ParcelResult.Error(Exception("File selection failed"))
            }
        } catch (e: Exception) {
            ParcelResult.Error(e)
        }
    }
    
    public actual suspend fun pickDirectory(title: String?): ParcelResult<ParcelDirectory> = withContext(Dispatchers.IO) {
        try {
            val chooser = JFileChooser().apply {
                dialogTitle = title ?: "Select Directory"
                fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
                isAcceptAllFileFilterUsed = false
            }
            
            val result = chooser.showOpenDialog(null)
            
            when (result) {
                JFileChooser.APPROVE_OPTION -> {
                    val dir = chooser.selectedFile
                    ParcelResult.Success(ParcelDirectory(
                        name = dir.name,
                        uri = dir.absolutePath
                    ))
                }
                JFileChooser.CANCEL_OPTION -> ParcelResult.Cancelled()
                else -> ParcelResult.Error(Exception("Directory selection failed"))
            }
        } catch (e: Exception) {
            ParcelResult.Error(e)
        }
    }
    
    // ==================== SAVE OPERATIONS ====================
    
    public actual suspend fun save(data: ByteArray, config: SaveConfig): ParcelResult<ParcelFile> = withContext(Dispatchers.IO) {
        try {
            val chooser = JFileChooser().apply {
                dialogTitle = config.title ?: "Save File"
                fileSelectionMode = JFileChooser.FILES_ONLY
                config.suggestedName?.let { selectedFile = File(it) }
                config.initialDirectory?.let { currentDirectory = File(it) }
            }
            
            val result = chooser.showSaveDialog(null)
            
            when (result) {
                JFileChooser.APPROVE_OPTION -> {
                    val file = chooser.selectedFile
                    file.writeBytes(data)
                    ParcelResult.Success(file.toParcelFile())
                }
                JFileChooser.CANCEL_OPTION -> ParcelResult.Cancelled()
                else -> ParcelResult.Error(Exception("Save failed"))
            }
        } catch (e: Exception) {
            ParcelResult.Error(e)
        }
    }
    
    public actual suspend fun saveText(text: String, config: SaveConfig): ParcelResult<ParcelFile> {
        return save(text.encodeToByteArray(), config)
    }
    
    // ==================== CAMERA OPERATIONS ====================
    
    public actual suspend fun capturePhoto(config: CaptureConfig): ParcelResult<ParcelFile> {
        return ParcelResult.Error(UnsupportedOperationException("Camera not available on Desktop"))
    }
    
    public actual suspend fun captureVideo(config: CaptureConfig): ParcelResult<ParcelFile> {
        return ParcelResult.Error(UnsupportedOperationException("Camera not available on Desktop"))
    }
    
    // ==================== SHARE OPERATIONS ====================
    
    public actual suspend fun share(content: ShareContent): ParcelResult<Unit> = withContext(Dispatchers.IO) {
        try {
            when (content) {
                is ShareContent.Text -> {
                    val clipboard = java.awt.Toolkit.getDefaultToolkit().systemClipboard
                    clipboard.setContents(StringSelection(content.text), null)
                    ParcelResult.Success(Unit)
                }
                is ShareContent.Url -> {
                    if (Desktop.isDesktopSupported()) {
                        Desktop.getDesktop().browse(java.net.URI(content.url))
                    }
                    ParcelResult.Success(Unit)
                }
                is ShareContent.File -> {
                    if (Desktop.isDesktopSupported()) {
                        Desktop.getDesktop().open(File(content.uri))
                    }
                    ParcelResult.Success(Unit)
                }
                is ShareContent.Files -> {
                    if (Desktop.isDesktopSupported()) {
                        content.uris.forEach { Desktop.getDesktop().open(File(it)) }
                    }
                    ParcelResult.Success(Unit)
                }
                is ShareContent.Mixed -> {
                    val text = buildString {
                        content.text?.let { append(it) }
                        if (content.text != null && content.url != null) append("\n\n")
                        content.url?.let { append(it) }
                    }
                    val clipboard = java.awt.Toolkit.getDefaultToolkit().systemClipboard
                    clipboard.setContents(StringSelection(text), null)
                    ParcelResult.Success(Unit)
                }
            }
        } catch (e: Exception) {
            ParcelResult.Error(e)
        }
    }
    
    // ==================== RECEIVE OPERATIONS ====================
    
    public actual fun receiveFlow(): Flow<ParcelContent> = _receiveFlow.asSharedFlow()
    
    // ==================== UTILITY ====================
    
    public actual suspend fun readBytes(file: ParcelFile): ParcelResult<ByteArray> = withContext(Dispatchers.IO) {
        try {
            val bytes = File(file.uri).readBytes()
            ParcelResult.Success(bytes)
        } catch (e: Exception) {
            ParcelResult.Error(e)
        }
    }
    
    public actual suspend fun readText(file: ParcelFile): ParcelResult<String> {
        return readBytes(file).map { it.decodeToString() }
    }
}

// ==================== HELPERS ====================

private fun createFileChooser(config: PickConfig, mode: Int, multiSelect: Boolean): JFileChooser {
    return JFileChooser().apply {
        dialogTitle = config.title ?: "Select File${if (multiSelect) "s" else ""}"
        fileSelectionMode = mode
        isMultiSelectionEnabled = multiSelect
        config.initialDirectory?.let { currentDirectory = File(it) }
        
        config.types.forEach { type ->
            val extensions = type.toExtensions()
            if (extensions.isNotEmpty()) {
                addChoosableFileFilter(FileNameExtensionFilter(
                    getTypeDescription(type),
                    *extensions.toTypedArray()
                ))
            }
        }
    }
}

private fun getTypeDescription(type: FileType): String = when (type) {
    is FileType.All -> "All Files"
    is FileType.Images -> "Images"
    is FileType.Videos -> "Videos"
    is FileType.Audio -> "Audio"
    is FileType.Documents -> "Documents"
    is FileType.Custom -> "Custom"
}

private fun File.toParcelFile(): ParcelFile {
    val mimeType = when (extension.lowercase()) {
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "gif" -> "image/gif"
        "pdf" -> "application/pdf"
        "txt" -> "text/plain"
        "mp4" -> "video/mp4"
        "mp3" -> "audio/mpeg"
        "doc", "docx" -> "application/msword"
        else -> null
    }
    
    return ParcelFile(
        name = name,
        uri = absolutePath,
        mimeType = mimeType,
        size = length()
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
