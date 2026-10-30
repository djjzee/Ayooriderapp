package com.jcdevstudio.ayooriderapp.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.jcdevstudio.ayooriderapp.core.image.ImageUploadOptimizer
import com.jcdevstudio.ayooriderapp.ui.theme.AyooTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private fun createRegistrationCameraUri(context: Context): Uri {
    val dir = File(context.cacheDir, "registration_images").apply { mkdirs() }
    val file = File.createTempFile("ayoo_rider_", ".jpg", dir)
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

@Composable
fun RiderRegistrationDocumentPicker(
    title: String,
    hint: String,
    selected: Boolean,
    enabled: Boolean = true,
    onProcessingChanged: (Boolean) -> Unit = {},
    onImageReady: (ByteArray) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var processing by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }
    var cameraUri by remember { mutableStateOf<Uri?>(null) }

    fun optimize(uri: Uri) {
        processing = true
        onProcessingChanged(true)
        localError = null
        scope.launch {
            try {
                val optimized = withContext(Dispatchers.IO) {
                    val raw = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IllegalArgumentException("Unable to read selected image.")
                    ImageUploadOptimizer.toWebp(raw, maxSide = 1600, quality = 74)
                }
                onImageReady(optimized)
            } catch (e: Exception) {
                localError = e.message ?: "Unable to prepare image."
            } finally {
                processing = false
                onProcessingChanged(false)
            }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) optimize(uri)
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = cameraUri
        if (ok && uri != null) optimize(uri)
    }
    fun launchCamera() {
        try {
            val uri = createRegistrationCameraUri(context)
            cameraUri = uri
            cameraLauncher.launch(uri)
        } catch (_: Exception) {
            localError = "Unable to open camera. Allow camera access or use Upload."
        }
    }
    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) launchCamera() else localError = "Camera access is required to take a photo. You can also use Upload."
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
    ) {
        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f)) {
                    Text(title, fontSize = 18.sp, color = MaterialTheme.colorScheme.onSurface)
                    if (hint.isNotBlank()) Text(hint, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(if (selected) "✓ Added" else "", fontSize = 14.sp, color = if (selected) AyooTheme.colors.success else MaterialTheme.colorScheme.primary)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        if (androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.CAMERA) == android.content.pm.PackageManager.PERMISSION_GRANTED) launchCamera()
                        else cameraPermission.launch(android.Manifest.permission.CAMERA)
                    },
                    enabled = enabled && !processing,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) { Text(if (processing) "Preparing..." else "Take photo", fontSize = 14.sp) }
                OutlinedButton(
                    onClick = { galleryLauncher.launch("image/*") },
                    enabled = enabled && !processing,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(8.dp)
                ) { Text("Upload", fontSize = 14.sp) }
            }
            localError?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 14.sp) }
        }
    }
}
