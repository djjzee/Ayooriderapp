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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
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
    var cameraUri by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<Uri?>(null) }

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
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(title, fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                    if (hint.isNotBlank()) Text(hint, fontSize = 15.sp, lineHeight = 20.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(if (processing) "Preparing…" else if (selected) "Added" else "Required", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (selected && !processing) AyooTheme.colors.success else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        if (androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.CAMERA) == android.content.pm.PackageManager.PERMISSION_GRANTED) launchCamera()
                        else cameraPermission.launch(android.Manifest.permission.CAMERA)
                    },
                    enabled = enabled && !processing,
                    modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) { Text(if (selected) "Retake" else "Take photo", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
                OutlinedButton(
                    onClick = { galleryLauncher.launch("image/*") },
                    enabled = enabled && !processing,
                    modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                    shape = RoundedCornerShape(10.dp)
                ) { Text(if (selected) "Replace" else "Upload", color = AyooTheme.colors.navigationActive, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
            }
            localError?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 15.sp, lineHeight = 20.sp) }
        }
    }
}
