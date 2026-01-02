package `in`.sitharaj.parcel

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * WASM platform capabilities (limited)
 */
public actual object ParcelCapabilities {
    public actual val canCapturePhoto: Boolean = false
    public actual val canCaptureVideo: Boolean = false
    public actual val canPickDirectory: Boolean = false
    public actual val canShare: Boolean = false
    public actual val canReceive: Boolean = false
}

private val _receiveFlow = MutableSharedFlow<ParcelContent>(extraBufferCapacity = 1)

/**
 * WASM implementation - limited functionality
 * 
 * WASM has restricted browser API access compared to JS.
 * For full web functionality, use the JS target.
 */
public actual object Parcel {
    
    private val notSupported = UnsupportedOperationException(
        "This operation is not supported in WASM. Use the JS target for web file operations."
    )
    
    // ==================== PICK OPERATIONS ====================
    
    public actual suspend fun pick(config: PickConfig): ParcelResult<ParcelFile> {
        return ParcelResult.Error(notSupported)
    }
    
    public actual suspend fun pickMultiple(config: PickConfig): ParcelResult<List<ParcelFile>> {
        return ParcelResult.Error(notSupported)
    }
    
    public actual suspend fun pickDirectory(title: String?): ParcelResult<ParcelDirectory> {
        return ParcelResult.Error(notSupported)
    }
    
    // ==================== SAVE OPERATIONS ====================
    
    public actual suspend fun save(data: ByteArray, config: SaveConfig): ParcelResult<ParcelFile> {
        return ParcelResult.Error(notSupported)
    }
    
    public actual suspend fun saveText(text: String, config: SaveConfig): ParcelResult<ParcelFile> {
        return ParcelResult.Error(notSupported)
    }
    
    // ==================== CAMERA OPERATIONS ====================
    
    public actual suspend fun capturePhoto(config: CaptureConfig): ParcelResult<ParcelFile> {
        return ParcelResult.Error(notSupported)
    }
    
    public actual suspend fun captureVideo(config: CaptureConfig): ParcelResult<ParcelFile> {
        return ParcelResult.Error(notSupported)
    }
    
    // ==================== SHARE OPERATIONS ====================
    
    public actual suspend fun share(content: ShareContent): ParcelResult<Unit> {
        return ParcelResult.Error(notSupported)
    }
    
    // ==================== RECEIVE OPERATIONS ====================
    
    public actual fun receiveFlow(): Flow<ParcelContent> = _receiveFlow.asSharedFlow()
    
    // ==================== UTILITY ====================
    
    public actual suspend fun readBytes(file: ParcelFile): ParcelResult<ByteArray> {
        return ParcelResult.Error(notSupported)
    }
    
    public actual suspend fun readText(file: ParcelFile): ParcelResult<String> {
        return ParcelResult.Error(notSupported)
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
