package com.jcdevstudio.ayooriderapp.ui

import androidx.compose.ui.platform.LocalContext
import com.jcdevstudio.ayooriderapp.core.image.PhoneImageCache

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jcdevstudio.ayooriderapp.core.config.AppEnvironment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

@Composable
internal fun AyooProfilePhoto(path: String?, size: Dp = 78.dp) {
    val context=LocalContext.current.applicationContext
    var bitmap by remember(path) { mutableStateOf(PhoneImageCache.peek(path,384)) }
    LaunchedEffect(path) {
        if(path.isNullOrBlank())return@LaunchedEffect
        repeat(3) { attempt ->
            val loaded=PhoneImageCache.load(context,path,384)
            if(loaded!=null){bitmap=loaded;return@LaunchedEffect}
            if(bitmap!=null)return@LaunchedEffect
            kotlinx.coroutines.delay(if(attempt==0)1500L else 5000L)
        }
    }
    Box(Modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
        val b = bitmap
        if (b != null) Image(b.asImageBitmap(), contentDescription = "Profile photo", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Icon(Icons.Filled.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(size * 0.52f))
    }
}
