package `in`.sitharaj.parcel

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Launcher for file picking and sharing operations from Compose
 */
public class ParcelLauncher(
    private val scope: CoroutineScope,
    private val onPickResult: (ParcelResult<ParcelFile>) -> Unit,
    private val onPickMultipleResult: (ParcelResult<List<ParcelFile>>) -> Unit,
    private val onShareResult: (ParcelResult<Unit>) -> Unit
) {
    // ==================== PICK ====================
    
    /**
     * Launch file picker for single file
     */
    public fun pickFile(config: PickConfig = PickConfig()) {
        scope.launch {
            val result = Parcel.pick(config)
            onPickResult(result)
        }
    }
    
    /**
     * Launch file picker for multiple files
     */
    public fun pickMultiple(config: PickConfig = PickConfig()) {
        scope.launch {
            val result = Parcel.pickMultiple(config)
            onPickMultipleResult(result)
        }
    }
    
    /**
     * Launch directory picker
     */
    public fun pickDirectory(title: String? = null, onResult: (ParcelResult<ParcelDirectory>) -> Unit) {
        scope.launch {
            val result = Parcel.pickDirectory(title)
            onResult(result)
        }
    }
    
    // ==================== SAVE ====================
    
    /**
     * Launch save file dialog
     */
    public fun saveFile(data: ByteArray, config: SaveConfig = SaveConfig(), onResult: (ParcelResult<ParcelFile>) -> Unit) {
        scope.launch {
            val result = Parcel.save(data, config)
            onResult(result)
        }
    }
    
    /**
     * Launch save text file dialog
     */
    public fun saveText(text: String, config: SaveConfig = SaveConfig(), onResult: (ParcelResult<ParcelFile>) -> Unit) {
        scope.launch {
            val result = Parcel.saveText(text, config)
            onResult(result)
        }
    }
    
    // ==================== CAMERA ====================
    
    /**
     * Capture photo with camera
     */
    public fun capturePhoto(config: CaptureConfig = CaptureConfig(), onResult: (ParcelResult<ParcelFile>) -> Unit) {
        scope.launch {
            val result = Parcel.capturePhoto(config)
            onResult(result)
        }
    }
    
    /**
     * Capture video with camera
     */
    public fun captureVideo(config: CaptureConfig = CaptureConfig(), onResult: (ParcelResult<ParcelFile>) -> Unit) {
        scope.launch {
            val result = Parcel.captureVideo(config)
            onResult(result)
        }
    }
    
    // ==================== SHARE ====================
    
    /**
     * Launch share sheet
     */
    public fun share(content: ShareContent) {
        scope.launch {
            val result = Parcel.share(content)
            onShareResult(result)
        }
    }
    
    // ==================== UTILITY ====================
    
    /**
     * Read file contents as bytes
     */
    public fun readBytes(file: ParcelFile, onResult: (ParcelResult<ByteArray>) -> Unit) {
        scope.launch {
            val result = Parcel.readBytes(file)
            onResult(result)
        }
    }
    
    /**
     * Read file contents as text
     */
    public fun readText(file: ParcelFile, onResult: (ParcelResult<String>) -> Unit) {
        scope.launch {
            val result = Parcel.readText(file)
            onResult(result)
        }
    }
}

/**
 * Remember a ParcelLauncher for Compose
 */
@Composable
public expect fun rememberParcelLauncher(
    onPickResult: (ParcelResult<ParcelFile>) -> Unit = {},
    onPickMultipleResult: (ParcelResult<List<ParcelFile>>) -> Unit = {},
    onShareResult: (ParcelResult<Unit>) -> Unit = {}
): ParcelLauncher
