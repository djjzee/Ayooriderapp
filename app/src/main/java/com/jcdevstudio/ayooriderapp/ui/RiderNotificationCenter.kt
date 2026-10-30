package com.jcdevstudio.ayooriderapp.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jcdevstudio.ayooriderapp.core.notification.RiderPush
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class RiderNotice(val id:Long,val title:String,val message:String,val created:String,val unread:Boolean)

@Composable
fun RiderNotificationCenter(onClose:()->Unit) {
    val context=LocalContext.current
    var notices by remember{mutableStateOf<List<RiderNotice>>(emptyList())}
    var loading by remember{mutableStateOf(true)}
    LaunchedEffect(Unit){while(true){val json=withContext(Dispatchers.IO){RiderPush.history(context)};val a=json?.optJSONObject("data")?.optJSONArray("notifications");notices=buildList{if(a!=null)for(i in 0 until a.length()){val n=a.getJSONObject(i);add(RiderNotice(n.getLong("id"),n.optString("title"),n.optString("message"),n.optString("created_at"),n.isNull("read_at")))}};loading=false;kotlinx.coroutines.delay(5_000)}}
    Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background){Column(Modifier.statusBarsPadding().padding(16.dp)){Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("Notifications",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold);TextButton(onClick=onClose){Text("Close")}}
        if(loading)CircularProgressIndicator() else if(notices.isEmpty())Text("No Rider notifications yet.",color=MaterialTheme.colorScheme.onSurfaceVariant) else LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)){items(notices,key={it.id}){n->Card(Modifier.fillMaxWidth().clickable{RiderPush.markRead(context,n.id);RiderPush.open(context,n.id);onClose()},colors=CardDefaults.cardColors(containerColor=if(n.unread)MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)){Column(Modifier.padding(16.dp)){Text(n.title,fontWeight=if(n.unread)FontWeight.Bold else FontWeight.Medium);Spacer(Modifier.height(4.dp));Text(n.message,maxLines=2,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis);Spacer(Modifier.height(6.dp));Text(n.created,style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}}}}
    }}
}
