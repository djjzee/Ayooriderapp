package com.jcdevstudio.ayooriderapp.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jcdevstudio.ayooriderapp.core.notification.RiderPush
import com.jcdevstudio.ayooriderapp.ui.theme.AyooTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class RiderNotice(val id:Long,val title:String,val message:String,val created:String,val unread:Boolean)

@Composable
fun RiderNotificationCenter(onClose:()->Unit) {
    val context=LocalContext.current
    var notices by remember{mutableStateOf<List<RiderNotice>>(emptyList())}
    var loading by remember{mutableStateOf(true)}
    LaunchedEffect(Unit){while(true){val json=withContext(Dispatchers.IO){RiderPush.history(context)};val a=json?.optJSONObject("data")?.optJSONArray("notifications");notices=buildList{if(a!=null)for(i in 0 until a.length()){val n=a.getJSONObject(i);add(RiderNotice(n.getLong("id"),n.optString("title"),n.optString("message"),n.optString("created_at"),n.isNull("read_at")))}};loading=false;kotlinx.coroutines.delay(5_000)}}
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.navigationBarsPadding()) {
            RiderPageHeader("Notifications", onBack = onClose)
            if (loading || notices.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (loading) CircularProgressIndicator(color = AyooTheme.colors.progressActive)
                    else Text("No notifications yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(notices, key = { it.id }) { notice ->
                        Card(onClick = {
                            RiderPush.markRead(context, notice.id)
                            RiderPush.open(context, notice.id)
                            onClose()
                        }, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, AyooTheme.colors.divider)) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(notice.title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall,
                                        fontWeight = if (notice.unread) FontWeight.Bold else FontWeight.Medium)
                                    if (notice.unread) Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.primaryContainer) {
                                        Text("New", Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            style = MaterialTheme.typography.labelSmall, color = AyooTheme.colors.navigationActive)
                                    }
                                }
                                Text(notice.message, maxLines = 4, overflow = TextOverflow.Ellipsis)
                                Text(notice.created, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}
