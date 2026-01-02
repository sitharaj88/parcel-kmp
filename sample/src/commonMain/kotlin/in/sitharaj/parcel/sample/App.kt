package `in`.sitharaj.parcel.sample

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import `in`.sitharaj.parcel.*

@Composable
fun App() {
    var statusMessage by remember { mutableStateOf("Ready") }
    var pickedFiles by remember { mutableStateOf<List<ParcelFile>>(emptyList()) }
    var selectedDirectory by remember { mutableStateOf<ParcelDirectory?>(null) }
    
    val launcher = rememberParcelLauncher(
        onPickResult = { result ->
            result.onSuccess { file ->
                pickedFiles = listOf(file)
                statusMessage = "✅ Picked: ${file.name}"
            }.onCancelled {
                statusMessage = "⚠️ Cancelled"
            }.onError { e ->
                statusMessage = "❌ Error: ${e.message}"
            }
        },
        onPickMultipleResult = { result ->
            result.onSuccess { files ->
                pickedFiles = files
                statusMessage = "✅ Picked ${files.size} files"
            }.onCancelled {
                statusMessage = "⚠️ Cancelled"
            }.onError { e ->
                statusMessage = "❌ Error: ${e.message}"
            }
        },
        onShareResult = { result ->
            result.onSuccess {
                statusMessage = "✅ Shared successfully"
            }.onCancelled {
                statusMessage = "⚠️ Share cancelled"
            }.onError { e ->
                statusMessage = "❌ Share error: ${e.message}"
            }
        }
    )
    
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFF7C4DFF),
            surface = Color(0xFF1E1E1E),
            background = Color(0xFF121212)
        )
    ) {
        Scaffold(
            topBar = { TopBar() },
            containerColor = MaterialTheme.colorScheme.background
        ) { padding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Status Card
                item {
                    StatusCard(statusMessage)
                }
                
                // Pick Files Section
                item {
                    SectionCard(title = "📥 Pick Files") {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            ActionButton(
                                text = "Pick Image",
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    launcher.pickFile(PickConfig.build {
                                        types(FileType.Images)
                                        title("Select an image")
                                    })
                                }
                            )
                            ActionButton(
                                text = "Pick Any",
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    launcher.pickFile(PickConfig.build {
                                        types(FileType.All)
                                    })
                                }
                            )
                        }
                        
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            ActionButton(
                                text = "Pick Multiple",
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    launcher.pickMultiple(PickConfig.build {
                                        types(FileType.Images, FileType.Documents)
                                        maxCount(5)
                                    })
                                }
                            )
                            ActionButton(
                                text = "Pick Folder",
                                modifier = Modifier.weight(1f),
                                enabled = ParcelCapabilities.canPickDirectory,
                                onClick = {
                                    launcher.pickDirectory("Select folder") { result ->
                                        result.onSuccess { dir ->
                                            selectedDirectory = dir
                                            statusMessage = "📁 Selected: ${dir.name}"
                                        }.onCancelled {
                                            statusMessage = "⚠️ Cancelled"
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
                
                // Save Files Section
                item {
                    SectionCard(title = "💾 Save Files") {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            ActionButton(
                                text = "Save Text",
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    val text = "Hello from Parcel!\n\nTimestamp: ${System.currentTimeMillis()}"
                                    launcher.saveText(text, SaveConfig.build {
                                        suggestedName("hello.txt")
                                        mimeType("text/plain")
                                    }) { result ->
                                        result.onSuccess { file ->
                                            statusMessage = "✅ Saved: ${file.name}"
                                        }.onError { e ->
                                            statusMessage = "❌ Save error: ${e.message}"
                                        }
                                    }
                                }
                            )
                            ActionButton(
                                text = "Save JSON",
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    val json = """{"library": "Parcel", "version": "1.0.0", "platforms": ["Android", "iOS", "Desktop"]}"""
                                    launcher.saveFile(json.encodeToByteArray(), SaveConfig.build {
                                        suggestedName("data.json")
                                        mimeType("application/json")
                                    }) { result ->
                                        result.onSuccess { file ->
                                            statusMessage = "✅ Saved: ${file.name}"
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
                
                // Camera Section
                item {
                    SectionCard(title = "📷 Camera Capture") {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            ActionButton(
                                text = "Take Photo",
                                modifier = Modifier.weight(1f),
                                enabled = ParcelCapabilities.canCapturePhoto,
                                onClick = {
                                    launcher.capturePhoto(CaptureConfig.build {
                                        useFrontCamera(false)
                                    }) { result ->
                                        result.onSuccess { photo ->
                                            pickedFiles = listOf(photo)
                                            statusMessage = "📸 Photo: ${photo.name}"
                                        }.onCancelled {
                                            statusMessage = "⚠️ Cancelled"
                                        }
                                    }
                                }
                            )
                            ActionButton(
                                text = "Record Video",
                                modifier = Modifier.weight(1f),
                                enabled = ParcelCapabilities.canCaptureVideo,
                                onClick = {
                                    launcher.captureVideo(CaptureConfig.build {
                                        maxDuration(30)
                                        videoQuality(VideoQuality.High)
                                    }) { result ->
                                        result.onSuccess { video ->
                                            pickedFiles = listOf(video)
                                            statusMessage = "🎬 Video: ${video.name}"
                                        }
                                    }
                                }
                            )
                        }
                        
                        if (!ParcelCapabilities.canCapturePhoto) {
                            Text(
                                "Camera not available on this platform",
                                color = Color.Gray,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }
                    }
                }
                
                // Share Section
                item {
                    SectionCard(title = "📤 Share Content") {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            ActionButton(
                                text = "Share Text",
                                modifier = Modifier.weight(1f),
                                enabled = ParcelCapabilities.canShare,
                                onClick = {
                                    launcher.share(ShareContent.Text(
                                        text = "Check out Parcel - the ultimate file picker for KMP!",
                                        subject = "Parcel Library"
                                    ))
                                }
                            )
                            ActionButton(
                                text = "Share URL",
                                modifier = Modifier.weight(1f),
                                enabled = ParcelCapabilities.canShare,
                                onClick = {
                                    launcher.share(ShareContent.Url(
                                        url = "https://github.com/sitharaj88/parcel-kmp",
                                        title = "Parcel on GitHub"
                                    ))
                                }
                            )
                        }
                        
                        if (pickedFiles.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            ActionButton(
                                text = "Share Selected File",
                                enabled = ParcelCapabilities.canShare,
                                onClick = {
                                    pickedFiles.firstOrNull()?.let { file ->
                                        launcher.share(ShareContent.File(
                                            uri = file.uri,
                                            mimeType = file.mimeType
                                        ))
                                    }
                                }
                            )
                        }
                    }
                }
                
                // Selected Directory
                if (selectedDirectory != null) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF2D2D2D))
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("📁 Selected Directory", fontWeight = FontWeight.Bold, color = Color.White)
                                Text(selectedDirectory?.name ?: "", color = Color.Gray)
                                Text(selectedDirectory?.uri ?: "", color = Color.Gray, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                
                // Picked Files List
                if (pickedFiles.isNotEmpty()) {
                    item {
                        Text(
                            "📄 Picked Files (${pickedFiles.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                    
                    items(pickedFiles) { file ->
                        FileCard(file = file, launcher = launcher) { msg ->
                            statusMessage = msg
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TopBar() {
    TopAppBar(
        title = { Text("📦 Parcel Demo", fontWeight = FontWeight.Bold) },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color(0xFF7C4DFF),
            titleContentColor = Color.White
        )
    )
}

@Composable
fun StatusCard(message: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF2D2D2D))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Status: ", color = Color.Gray)
            Text(message, color = Color.White, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
fun SectionCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF2D2D2D))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
fun ActionButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color(0xFF7C4DFF),
            disabledContainerColor = Color(0xFF444444)
        )
    ) {
        Text(text)
    }
}

@Composable
fun FileCard(
    file: ParcelFile,
    launcher: ParcelLauncher,
    onStatus: (String) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF3D3D3D))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val icon = when {
                    file.mimeType?.startsWith("image") == true -> "🖼️"
                    file.mimeType?.startsWith("video") == true -> "🎬"
                    file.mimeType?.startsWith("audio") == true -> "🎵"
                    file.mimeType?.contains("pdf") == true -> "📄"
                    else -> "📁"
                }
                Text(icon, style = MaterialTheme.typography.headlineMedium)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(file.name, color = Color.White, fontWeight = FontWeight.Medium)
                    Text(
                        "${file.mimeType ?: "Unknown"} • ${formatSize(file.size)}",
                        color = Color.Gray,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        launcher.readText(file) { result ->
                            result.onSuccess { content ->
                                val preview = if (content.length > 100) content.take(100) + "..." else content
                                onStatus("📖 Content: $preview")
                            }.onError { e ->
                                onStatus("❌ Read error: ${e.message}")
                            }
                        }
                    },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF7C4DFF))
                ) {
                    Text("Read")
                }
            }
        }
    }
}

fun formatSize(bytes: Long): String {
    return when {
        bytes < 0 -> "Unknown"
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> "${bytes / 1024} KB"
        else -> "${bytes / (1024 * 1024)} MB"
    }
}
