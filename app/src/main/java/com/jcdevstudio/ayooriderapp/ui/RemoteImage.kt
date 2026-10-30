package com.jcdevstudio.ayooriderapp.ui

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.jcdevstudio.ayooriderapp.R
import com.jcdevstudio.ayooriderapp.core.image.PhoneImageCache

@Composable
internal fun RiderRemoteImage(imageUrl: String?,  modifier: Modifier = Modifier, contentScale: ContentScale = ContentScale.Crop) {
    val context=LocalContext.current.applicationContext
    val resolved=remember(imageUrl) { imageUrl?.takeIf { it.isNotBlank() }?.let { PhoneImageCache.resolve(it.trim()) } }
    var bitmap by remember(resolved,1080) { mutableStateOf(PhoneImageCache.peek(resolved,1080)) }
    LaunchedEffect(resolved,1080) {
        if(resolved==null)return@LaunchedEffect
        repeat(3) { attempt ->
            val loaded=PhoneImageCache.load(context,resolved,1080)
            if(loaded!=null){bitmap=loaded;return@LaunchedEffect}
            if(bitmap!=null)return@LaunchedEffect
            kotlinx.coroutines.delay(if(attempt==0)1500L else 5000L)
        }
    }
    Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant),contentAlignment=Alignment.Center) {
        val ready=bitmap
        if(ready!=null)Image(ready.asImageBitmap(),null,Modifier.fillMaxSize(),contentScale=contentScale)
        else Icon(painterResource(R.drawable.ic_ayoo_image),"Image loading",tint=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.size(20.dp))
    }
}
