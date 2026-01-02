package `in`.sitharaj.parcel

import kotlinx.coroutines.flow.Flow

/**
 * Parcel - Complete Cross-platform File Operations
 * 
 * A unified API for file picking, saving, capturing, and sharing across all platforms.
 * 
 * ## Picking Files
 * ```kotlin
 * val result = Parcel.pick(PickConfig.build { 
 *     types(FileType.Images) 
 * })
 * ```
 * 
 * ## Saving Files
 * ```kotlin
 * val result = Parcel.save(data, SaveConfig.build {
 *     suggestedName("document.pdf")
 *     mimeType("application/pdf")
 * })
 * ```
 * 
 * ## Camera Capture
 * ```kotlin
 * val photo = Parcel.capturePhoto()
 * val video = Parcel.captureVideo(CaptureConfig.build {
 *     maxDuration(60)
 * })
 * ```
 * 
 * ## Sharing Content
 * ```kotlin
 * Parcel.share(ShareContent.Text(text = "Hello!"))
 * ```
 */
public expect object Parcel {
    
    // ==================== PICK OPERATIONS ====================
    
    /**
     * Pick a single file
     * 
     * @param config Configuration for the file picker
     * @return Result containing the picked file or cancellation/error
     */
    public suspend fun pick(config: PickConfig = PickConfig()): ParcelResult<ParcelFile>
    
    /**
     * Pick multiple files
     * 
     * @param config Configuration for the file picker
     * @return Result containing the picked files or cancellation/error
     */
    public suspend fun pickMultiple(config: PickConfig = PickConfig()): ParcelResult<List<ParcelFile>>
    
    /**
     * Pick a directory
     * 
     * @param title Optional title for the picker
     * @return Result containing the picked directory or cancellation/error
     */
    public suspend fun pickDirectory(title: String? = null): ParcelResult<ParcelDirectory>
    
    // ==================== SAVE OPERATIONS ====================
    
    /**
     * Save data to a file chosen by user
     * 
     * @param data The byte array to save
     * @param config Configuration for the save dialog
     * @return Result containing the saved file path or cancellation/error
     */
    public suspend fun save(data: ByteArray, config: SaveConfig = SaveConfig()): ParcelResult<ParcelFile>
    
    /**
     * Save text to a file chosen by user
     * 
     * @param text The text content to save
     * @param config Configuration for the save dialog
     * @return Result containing the saved file path or cancellation/error
     */
    public suspend fun saveText(text: String, config: SaveConfig = SaveConfig()): ParcelResult<ParcelFile>
    
    // ==================== CAMERA OPERATIONS ====================
    
    /**
     * Capture a photo using the camera
     * 
     * @param config Configuration for camera capture
     * @return Result containing the captured photo or cancellation/error
     */
    public suspend fun capturePhoto(config: CaptureConfig = CaptureConfig()): ParcelResult<ParcelFile>
    
    /**
     * Capture a video using the camera
     * 
     * @param config Configuration for video capture
     * @return Result containing the captured video or cancellation/error
     */
    public suspend fun captureVideo(config: CaptureConfig = CaptureConfig()): ParcelResult<ParcelFile>
    
    // ==================== SHARE OPERATIONS ====================
    
    /**
     * Share content with other apps
     * 
     * @param content The content to share
     * @return Result indicating success or failure
     */
    public suspend fun share(content: ShareContent): ParcelResult<Unit>
    
    // ==================== RECEIVE OPERATIONS ====================
    
    /**
     * Flow of content received from external shares
     * 
     * Observe this flow to handle content shared from other apps.
     * Only available on platforms that support it (Android, iOS).
     */
    public fun receiveFlow(): Flow<ParcelContent>
    
    // ==================== UTILITY ====================
    
    /**
     * Read content from a ParcelFile URI
     * 
     * @param file The file to read
     * @return Result containing the file bytes or error
     */
    public suspend fun readBytes(file: ParcelFile): ParcelResult<ByteArray>
    
    /**
     * Read text content from a ParcelFile URI
     * 
     * @param file The file to read
     * @return Result containing the text content or error
     */
    public suspend fun readText(file: ParcelFile): ParcelResult<String>
}
